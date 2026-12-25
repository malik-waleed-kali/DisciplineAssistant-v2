package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DailyModeOverrideEntity
import com.example.data.local.ExerciseDefinitionEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.HabitDefinitionEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.TaskDefinitionEntity
import com.example.data.local.TaskOccurrenceEntity
import com.example.data.local.WorkoutSessionEntity
import com.example.data.local.WorkoutSetLogEntity
import com.example.data.repository.DisciplineRepository
import com.example.domain.BackupPayload
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRestoreTest {

    @Test
    fun mergeRemapsImportedEntityIdsAndPreservesRelationships() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = PreferencesManager(context)
        preferences.markUserJsonSeedApplied(com.example.data.local.UserRoutineData.SEED_VERSION_KEY)
        preferences.markUserWorkoutSeedApplied(com.example.data.local.UserWorkoutData.SEED_VERSION_KEY)

        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val localTaskId = database.taskDao().insertDefinition(
                TaskDefinitionEntity(
                    id = 1,
                    title = "Local task",
                    category = "ROUTINE",
                    section = "EARLY_MORNING"
                )
            )
            val localExerciseId = database.workoutDao().insertExercise(
                ExerciseDefinitionEntity(
                    id = 1,
                    cycleDay = 1,
                    name = "Local exercise",
                    muscleGroup = "Back",
                    targetSets = 1,
                    targetRepsMin = 1,
                    targetRepsMax = 2
                )
            )
            val localSessionId = database.workoutDao().insertSession(
                WorkoutSessionEntity(
                    id = 1,
                    cycleDay = 1,
                    dayTitleSnapshot = "Local workout",
                    scheduledDate = "2026-12-20",
                    startTimestamp = 1
                )
            )
            val localHabitId = database.habitAndFocusDao().insertHabit(
                HabitDefinitionEntity(id = 1, name = "Local habit")
            )

            database.taskDao().insertOccurrenceIgnore(
                TaskOccurrenceEntity(
                    taskId = localTaskId,
                    scheduledDate = "2026-12-20",
                    titleSnapshot = "Local task",
                    categorySnapshot = "ROUTINE",
                    sectionSnapshot = "EARLY_MORNING",
                    iconSnapshot = "check_circle",
                    prioritySnapshot = "MEDIUM",
                    isMandatorySnapshot = false
                )
            )
            database.workoutDao().insertSetLog(
                WorkoutSetLogEntity(
                    sessionId = localSessionId,
                    exerciseId = localExerciseId,
                    exerciseNameSnapshot = "Local exercise",
                    setNumber = 1,
                    weightKg = 10.0,
                    reps = 8
                )
            )
            database.habitAndFocusDao().upsertHabitLog(
                HabitLogEntity(habitId = localHabitId, scheduledDate = "2026-12-20")
            )

            val repository = DisciplineRepository(context, database, preferences)
            repository.restoreFromBackup(
                BackupPayload(
                    taskDefinitions = listOf(
                        TaskDefinitionEntity(
                            id = 1,
                            title = "Imported task",
                            category = "ROUTINE",
                            section = "EARLY_MORNING"
                        )
                    ),
                    taskOccurrences = listOf(
                        TaskOccurrenceEntity(
                            taskId = 1,
                            scheduledDate = "2026-12-21",
                            titleSnapshot = "Imported task",
                            categorySnapshot = "ROUTINE",
                            sectionSnapshot = "EARLY_MORNING",
                            iconSnapshot = "check_circle",
                            prioritySnapshot = "MEDIUM",
                            isMandatorySnapshot = false
                        )
                    ),
                    exercises = listOf(
                        ExerciseDefinitionEntity(
                            id = 1,
                            cycleDay = 2,
                            name = "Imported exercise",
                            muscleGroup = "Chest",
                            targetSets = 1,
                            targetRepsMin = 1,
                            targetRepsMax = 2
                        )
                    ),
                    workoutSessions = listOf(
                        WorkoutSessionEntity(
                            id = 1,
                            cycleDay = 2,
                            dayTitleSnapshot = "Imported workout",
                            scheduledDate = "2026-12-21",
                            startTimestamp = 2
                        )
                    ),
                    workoutSetLogs = listOf(
                        WorkoutSetLogEntity(
                            sessionId = 1,
                            exerciseId = 1,
                            exerciseNameSnapshot = "Imported exercise",
                            setNumber = 1,
                            weightKg = 20.0,
                            reps = 10
                        )
                    ),
                    habits = listOf(HabitDefinitionEntity(id = 1, name = "Imported habit")),
                    habitLogs = listOf(HabitLogEntity(habitId = 1, scheduledDate = "2026-12-21")),
                    focusSessions = listOf(
                        FocusSessionEntity(
                            taskId = 1,
                            taskTitleSnapshot = "Imported task",
                            scheduledDate = "2026-12-21",
                            plannedMinutes = 25,
                            actualSeconds = 1500
                        )
                    ),
                    dailyModeOverrides = listOf(
                        DailyModeOverrideEntity(date = "2026-12-21", mode = "LIGHT")
                    )
                ),
                replaceExisting = false
            )

            val importedTask = database.taskDao().getAllDefinitionsOnce()
                .single { it.title == "Imported task" }
            val importedOccurrence = database.taskDao().getOccurrenceByTaskAndDate(
                importedTask.id,
                "2026-12-21"
            )
            assertNotEquals(localTaskId, importedTask.id)
            assertEquals(importedTask.id, importedOccurrence?.taskId)

            val importedSession = database.workoutDao().getAllSessionsOnce()
                .single { it.dayTitleSnapshot == "Imported workout" }
            val importedExercise = database.workoutDao().getAllExercisesOnce()
                .single { it.name == "Imported exercise" }
            val importedSet = database.workoutDao().getAllSetLogsOnce()
                .single { it.exerciseNameSnapshot == "Imported exercise" }
            assertNotEquals(localSessionId, importedSession.id)
            assertNotEquals(localExerciseId, importedExercise.id)
            assertEquals(importedSession.id, importedSet.sessionId)
            assertEquals(importedExercise.id, importedSet.exerciseId)

            val importedHabit = database.habitAndFocusDao().getAllHabitsOnce()
                .single { it.name == "Imported habit" }
            val importedHabitLog = database.habitAndFocusDao().getAllHabitLogsOnce()
                .single { it.scheduledDate == "2026-12-21" }
            assertNotEquals(localHabitId, importedHabit.id)
            assertEquals(importedHabit.id, importedHabitLog.habitId)
            assertEquals(importedTask.id, database.habitAndFocusDao().getAllFocusSessionsOnce().single().taskId)
            assertEquals("LIGHT", database.reviewDao().getModeForDateOnce("2026-12-21")?.mode)
        } finally {
            database.close()
        }
    }
}
