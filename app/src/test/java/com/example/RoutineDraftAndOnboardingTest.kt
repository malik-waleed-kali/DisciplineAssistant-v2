package com.example

import com.example.data.ai.BuiltInRoutineDrafts
import com.example.data.ai.DraftSource
import com.example.data.ai.DraftTask
import com.example.data.ai.GeminiProxyGenerator
import com.example.data.ai.IntakeRole
import com.example.data.ai.OfflineRuleBasedGenerator
import com.example.data.ai.RoutineDraft
import com.example.data.ai.RoutineDraftValidator
import com.example.data.ai.RoutineIntakeRequest
import com.example.data.ai.RoutineSection
import com.example.data.model.PrayerType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RoutineDraftAndOnboardingTest {

    @Test
    fun default26AndStarterLightDraftsPassValidation() {
        val defaultDraft = BuiltInRoutineDrafts.default26()
        val defaultResult = RoutineDraftValidator.validate(defaultDraft, requireAllFardPrayers = true)
        assertEquals(26, defaultDraft.tasks.size)
        assertTrue(defaultResult.errors.toString(), defaultResult.isValid)

        val starter = BuiltInRoutineDrafts.starterLight()
        val starterResult = RoutineDraftValidator.validate(starter)
        assertEquals(5, starter.tasks.size)
        assertTrue(starterResult.errors.toString(), starterResult.isValid)
    }

    @Test
    fun validatorRejectsEmptyDuplicateTitlesAndInvalidTimeFormats() {
        val draft = RoutineDraft(
            planName = "Test Draft",
            tasks = listOf(
                DraftTask(id = "1", title = "   ", section = RoutineSection.EARLY_MORNING, startTime = "05:00"),
                DraftTask(id = "2", title = "Morning Walk", section = RoutineSection.EARLY_MORNING, startTime = "24:00"),
                DraftTask(id = "3", title = "morning walk", section = RoutineSection.EVENING, startTime = "5:30")
            )
        )
        val result = RoutineDraftValidator.validate(draft)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("empty title", ignoreCase = true) })
        assertTrue(result.errors.any { it.contains("Duplicate task title", ignoreCase = true) })
        assertTrue(result.errors.any { it.contains("24:00") })
        assertTrue(result.errors.any { it.contains("5:30") })
    }

    @Test
    fun validatorEnforcesPrayerNamePreservationAndRequiredPrayers() {
        val renamedPrayerDraft = RoutineDraft(
            planName = "Prayer Check",
            tasks = listOf(
                DraftTask(
                    id = "p1",
                    title = "Morning Meditation",
                    section = RoutineSection.EARLY_MORNING,
                    startTime = "05:30",
                    linkedPrayerType = PrayerType.FAJR.name
                )
            )
        )
        val result = RoutineDraftValidator.validate(renamedPrayerDraft, requireAllFardPrayers = true)
        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("preserve the prayer name", ignoreCase = true) })
        assertTrue(result.errors.any { it.contains("Missing required prayer", ignoreCase = true) })
    }

    @Test
    fun conflictDetectionFlagsOverlappingWindows() {
        val tasks = listOf(
            DraftTask(id = "a", title = "Study", section = RoutineSection.AFTER_SCHOOL, startTime = "14:00", durationMinutes = 60),
            DraftTask(id = "b", title = "Lunch", section = RoutineSection.AFTER_SCHOOL, startTime = "14:30", durationMinutes = 30),
            DraftTask(id = "c", title = "Dinner", section = RoutineSection.EVENING, startTime = "20:00", durationMinutes = 30)
        )
        val conflicts = RoutineDraftValidator.detectTimeConflicts(tasks)
        assertEquals(1, conflicts.size)
        assertTrue(conflicts.single().message.contains("Study"))
        assertTrue(conflicts.single().message.contains("Lunch"))
    }

    @Test
    fun offlineRuleBasedGeneratorProducesValidConflictFreeDraft() = runTest {
        val request = RoutineIntakeRequest(
            userName = "Waleed",
            role = IntakeRole.STUDENT,
            wakeTime = "04:30",
            sleepTime = "21:30",
            includeFivePrayers = true,
            includeTahajjud = true,
            includeGym = true,
            focusMinutes = 45
        )
        val result = OfflineRuleBasedGenerator().generateRoutine(request)
        assertTrue(result.usedOfflineFallback)
        assertEquals(DraftSource.OFFLINE_FALLBACK, result.draft.source)
        val validation = RoutineDraftValidator.validate(result.draft, requireAllFardPrayers = true)
        assertTrue(validation.errors.toString(), validation.isValid)
        assertTrue(result.draft.tasks.any { it.isGymTask })
        assertTrue(result.draft.tasks.any { it.linkedPrayerType == PrayerType.TAHAJJUD.name })
    }

    @Test
    fun geminiProxyGeneratorFallsBackWhenUnconfiguredOfflineOrMalformed() = runTest {
        val request = RoutineIntakeRequest(includeFivePrayers = true)

        // 1. No endpoint configured
        val unconfigured = GeminiProxyGenerator(endpointUrlProvider = { null }).generateRoutine(request)
        assertTrue(unconfigured.usedOfflineFallback)
        assertEquals(DraftSource.OFFLINE_FALLBACK, unconfigured.draft.source)
        assertNotNull(unconfigured.fallbackReason)

        // 2. Network IOException
        val offline = GeminiProxyGenerator(
            endpointUrlProvider = { "https://example.invalid/routine" },
            httpPost = { _, _, _ -> throw IOException("No internet") }
        ).generateRoutine(request)
        assertTrue(offline.usedOfflineFallback)
        assertTrue(offline.fallbackReason.orEmpty().contains("Offline", ignoreCase = true))

        // 3. Malformed JSON
        val badJson = GeminiProxyGenerator(
            endpointUrlProvider = { "https://example.invalid/routine" },
            httpPost = { _, _, _ -> "{not valid json" }
        ).generateRoutine(request)
        assertTrue(badJson.usedOfflineFallback)
        assertTrue(badJson.fallbackReason.orEmpty().contains("parse", ignoreCase = true))

        // 4. Valid JSON missing required prayers -> fails validation -> falls back
        val missingPrayers = GeminiProxyGenerator(
            endpointUrlProvider = { "https://example.invalid/routine" },
            httpPost = { _, _, _ ->
                """{"planName":"Partial","tasks":[{"id":"1","title":"Wake Up","section":"EARLY_MORNING","startTime":"05:00","durationMinutes":15}]}"""
            }
        ).generateRoutine(request)
        assertTrue(missingPrayers.usedOfflineFallback)
        assertTrue(missingPrayers.fallbackReason.orEmpty().contains("validation", ignoreCase = true))
    }

    @Test
    fun geminiProxyGeneratorParsesValidStructuredJsonResponse() = runTest {
        val request = RoutineIntakeRequest(includeFivePrayers = false, includeGym = false)
        val mockJson = """
            ```json
            {
              "planName": "Custom AI Routine",
              "summary": "Balanced weekday plan",
              "tasks": [
                {"id": "t1", "title": "Wake Up", "section": "EARLY_MORNING", "startTime": "06:00", "durationMinutes": 15, "priority": "HIGH"},
                {"id": "t2", "title": "Deep Work", "section": "AFTER_SCHOOL", "startTime": "14:00", "durationMinutes": 60, "priority": "HIGH"},
                {"id": "t3", "title": "Sleep", "section": "NIGHT", "startTime": "22:30", "durationMinutes": 30, "priority": "HIGH"}
              ]
            }
            ```
        """.trimIndent()
        val result = GeminiProxyGenerator(
            endpointUrlProvider = { "https://example.invalid/routine" },
            httpPost = { _, _, _ -> mockJson }
        ).generateRoutine(request)

        assertFalse(result.usedOfflineFallback)
        assertEquals(DraftSource.AI_REMOTE, result.draft.source)
        assertEquals(3, result.draft.tasks.size)
        assertEquals("Custom AI Routine", result.draft.planName)
    }
}
