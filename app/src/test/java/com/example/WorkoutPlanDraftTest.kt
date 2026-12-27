package com.example

import com.example.data.ai.BuiltInWorkoutDrafts
import com.example.data.ai.DayPlanDraft
import com.example.data.ai.EquipmentType
import com.example.data.ai.ExerciseDraft
import com.example.data.ai.ExperienceLevel
import com.example.data.ai.GeminiWorkoutProxyGenerator
import com.example.data.ai.OfflineWorkoutFallbackGenerator
import com.example.data.ai.WorkoutGoal
import com.example.data.ai.WorkoutIntakeInput
import com.example.data.ai.WorkoutPlanDraft
import com.example.data.ai.WorkoutPlanDraftValidator
import com.example.data.ai.WorkoutPlanSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class WorkoutPlanDraftTest {

    @Test
    fun default7DaySplitIsValidAndPreservesRestDays() {
        val draft = BuiltInWorkoutDrafts.default7DaySplit()
        assertEquals(7, draft.days.size)
        assertEquals(3, draft.restDayCount)
        assertEquals(4, draft.trainingDayCount)
        assertTrue(WorkoutPlanDraftValidator.validate(draft).isValid)
    }

    @Test
    fun validatorRejectsInvalidSetsRepsRestAndMissingDays() {
        val badDraft = WorkoutPlanDraft(
            planName = "Invalid Plan",
            days = listOf(
                DayPlanDraft(
                    cycleDay = 1,
                    label = "Day 1",
                    title = "Upper",
                    isRestDay = false,
                    exercises = listOf(
                        ExerciseDraft(
                            id = "e1",
                            name = "Bench Press",
                            targetSets = 0,
                            targetRepsMin = 12,
                            targetRepsMax = 8,
                            restSeconds = 5
                        )
                    )
                )
            )
        )
        val result = WorkoutPlanDraftValidator.validate(badDraft)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("exactly 7 days", ignoreCase = true) })
        assertTrue(result.errors.any { it.contains("sets", ignoreCase = true) })
        assertTrue(result.errors.any { it.contains("rep range", ignoreCase = true) })
        assertTrue(result.errors.any { it.contains("rest time", ignoreCase = true) })
    }

    @Test
    fun offlineGeneratorBuildsValidPlansAcrossGoalsAndDaysPerWeek() = runTest {
        val generator = OfflineWorkoutFallbackGenerator()
        val cases = listOf(
            WorkoutIntakeInput(goal = WorkoutGoal.FAT_LOSS, daysPerWeek = 3, equipment = EquipmentType.BODYWEIGHT),
            WorkoutIntakeInput(goal = WorkoutGoal.MUSCLE_GAIN, daysPerWeek = 4, equipment = EquipmentType.FULL_GYM, experienceLevel = ExperienceLevel.ADVANCED),
            WorkoutIntakeInput(goal = WorkoutGoal.MAINTENANCE, daysPerWeek = 5, equipment = EquipmentType.DUMBBELLS)
        )
        cases.forEach { input ->
            val result = generator.generatePlan(input)
            assertTrue(result.usedOfflineFallback)
            assertEquals(WorkoutPlanSource.OFFLINE_FALLBACK, result.draft.source)
            assertEquals(input.daysPerWeek, result.draft.trainingDayCount)
            assertEquals(7 - input.daysPerWeek, result.draft.restDayCount)
            assertTrue(WorkoutPlanDraftValidator.validate(result.draft).isValid)
            assertNotNull(result.draft.suggestedProteinGrams)
            assertNotNull(result.draft.suggestedWaterMl)
        }
    }

    @Test
    fun proxyGeneratorFallsBackWhenUnconfiguredOfflineOrMalformed() = runTest {
        val input = WorkoutIntakeInput(goal = WorkoutGoal.RECOMPOSITION, daysPerWeek = 4)

        val unconfigured = GeminiWorkoutProxyGenerator(endpointUrlProvider = { null }).generatePlan(input)
        assertTrue(unconfigured.usedOfflineFallback)
        assertEquals(WorkoutPlanSource.OFFLINE_FALLBACK, unconfigured.draft.source)

        val offline = GeminiWorkoutProxyGenerator(
            endpointUrlProvider = { "https://example.invalid/workout" },
            httpPost = { _, _, _ -> throw IOException("No network") }
        ).generatePlan(input)
        assertTrue(offline.usedOfflineFallback)
        assertTrue(offline.fallbackReason.orEmpty().contains("Offline", ignoreCase = true))

        val malformed = GeminiWorkoutProxyGenerator(
            endpointUrlProvider = { "https://example.invalid/workout" },
            httpPost = { _, _, _ -> "{bad json" }
        ).generatePlan(input)
        assertTrue(malformed.usedOfflineFallback)
        assertTrue(malformed.fallbackReason.orEmpty().contains("parse", ignoreCase = true))
    }
}
