package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.HabitDefinitionEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.TaskOccurrenceEntity
import com.example.data.local.UserRoutineData
import com.example.data.local.UserWorkoutData
import com.example.data.repository.DisciplineRepository
import com.example.data.repository.HabitDesignerRepository
import com.example.domain.DateUtil
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HabitDesignerRepositoryTest {

    @Test
    fun mergeKeepsExtraTasksAndReplacePausesThemWithoutDeletingHistory() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = PreferencesManager(context)
        preferences.markUserJsonSeedApplied(UserRoutineData.SEED_VERSION_KEY)
        preferences.markUserWorkoutSeedApplied(UserWorkoutData.SEED_VERSION_KEY)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val disciplineRepository = DisciplineRepository(context, database, preferences)
            val designerRepository = HabitDesignerRepository(context, database, disciplineRepository)
            val corePlan = designerRepository.presetPlans.first { it.id == "core_26" }
            designerRepository.applyPlan(corePlan, corePlan.habits.map { it.id }.toSet(), replaceExisting = false)

            assertTrue(database.taskDao().getDefinitionById(27L)?.isActive == true)
            assertEquals(1275, database.taskDao().getDefinitionById(26L)?.startTimeMinutes)
            assertEquals(
                26,
                database.habitAndFocusDao().getAllHabitsOnce().count { it.sourcePresetId == "core_26" }
            )

            val historicalOccurrence = TaskOccurrenceEntity(
                taskId = 27,
                scheduledDate = "2026-02-01",
                titleSnapshot = "Walnuts",
                categorySnapshot = "NUTRITION",
                sectionSnapshot = "EARLY_MORNING",
                iconSnapshot = "restaurant",
                prioritySnapshot = "HIGH",
                isMandatorySnapshot = true,
                status = "COMPLETED"
            )
            database.taskDao().insertOccurrenceIgnore(historicalOccurrence)
            val starterPlan = designerRepository.presetPlans.first { it.id == "starter_light" }
            designerRepository.applyPlan(
                starterPlan,
                starterPlan.habits.map { it.id }.toSet(),
                replaceExisting = true
            )

            val additionalTask = database.taskDao().getDefinitionById(27L)
            val todayOccurrence = database.taskDao().getOccurrenceByTaskAndDate(27L, DateUtil.todayIso())
            val preservedHistory = database.taskDao().getOccurrenceByTaskAndDate(27L, "2026-02-01")
            assertNotNull(additionalTask)
            assertFalse(additionalTask?.isActive == true)
            assertTrue(todayOccurrence?.isDisabledForDate == true)
            assertEquals("COMPLETED", preservedHistory?.status)
            assertFalse(preservedHistory?.isDisabledForDate == true)
        } finally {
            database.close()
        }
    }

    @Test
    fun numericProgressCanBeCorrectedAndMaintainsItsUniqueHabitDateRow() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = PreferencesManager(context)
        preferences.markUserJsonSeedApplied(UserRoutineData.SEED_VERSION_KEY)
        preferences.markUserWorkoutSeedApplied(UserWorkoutData.SEED_VERSION_KEY)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val disciplineRepository = DisciplineRepository(context, database, preferences)
            val designerRepository = HabitDesignerRepository(context, database, disciplineRepository)
            val habitId = database.habitAndFocusDao().insertHabit(
                HabitDefinitionEntity(
                    name = "Reading",
                    isCustom = true,
                    trackingType = "NUMERIC_TARGET",
                    targetValue = 30.0,
                    targetUnit = "minutes"
                )
            )
            val date = DateUtil.todayIso()

            designerRepository.saveNumericProgress(habitId, date, 15.0, "First entry")
            designerRepository.saveNumericProgress(habitId, date, 30.0, "Corrected")

            val progress = database.habitAndFocusDao().getHabitProgress(habitId, date)
            val logs = database.habitAndFocusDao().getAllHabitLogsOnce()
                .filter { it.habitId == habitId && it.scheduledDate == date }
            assertEquals(30.0, progress?.actualValue ?: 0.0, 0.0)
            assertEquals("Corrected", progress?.note)
            assertEquals(1, logs.size)
            assertEquals("COMPLETED", logs.single().status)
        } finally {
            database.close()
        }
    }
}
