package com.example.data.ai

import com.example.data.model.PrayerType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class IntakeRole(val displayName: String) {
    STUDENT("Student"),
    PROFESSIONAL("Working"),
    ATHLETE("Fitness Focus"),
    BALANCED("Balanced")
}

data class RoutineIntakeRequest(
    val userName: String = "",
    val role: IntakeRole = IntakeRole.STUDENT,
    val wakeTime: String = "05:00",
    val sleepTime: String = "22:00",
    val scheduleBlockStart: String? = "08:00",
    val scheduleBlockEnd: String? = "13:30",
    val includeFivePrayers: Boolean = true,
    val includeTahajjud: Boolean = false,
    val includeQuran: Boolean = true,
    val includeGym: Boolean = true,
    val gymTime: String = "18:00",
    val focusMinutes: Int = 45,
    val waterTargetMl: Int = 2500,
    val proteinTargetGrams: Int = 120,
    val goalsNote: String = ""
)

data class RoutineGenerationResult(
    val draft: RoutineDraft,
    val usedOfflineFallback: Boolean,
    val fallbackReason: String? = null
)

interface RoutineGeneratorService {
    val isRemoteConfigured: Boolean
    suspend fun generateRoutine(request: RoutineIntakeRequest): RoutineGenerationResult
}

/**
 * Deterministic offline rule-based generator used whenever there is no internet,
 * no proxy/API key configured, or remote JSON parsing/validation fails.
 */
class OfflineRuleBasedGenerator : RoutineGeneratorService {
    override val isRemoteConfigured: Boolean = false

    override suspend fun generateRoutine(request: RoutineIntakeRequest): RoutineGenerationResult =
        RoutineGenerationResult(
            draft = buildDraft(request, fallbackReason = null),
            usedOfflineFallback = true,
            fallbackReason = null
        )

    fun buildDraft(request: RoutineIntakeRequest, fallbackReason: String?): RoutineDraft {
        val wakeMin = (RoutineTimeUtils.parseToMinutes(request.wakeTime) ?: 300).coerceIn(180, 660)
        val rawSleepMin = RoutineTimeUtils.parseToMinutes(request.sleepTime) ?: 1320
        val sleepMin = if (rawSleepMin <= wakeMin + 360) 1320 else rawSleepMin.coerceIn(1080, 1410)
        val gymMin = (RoutineTimeUtils.parseToMinutes(request.gymTime) ?: 1080).coerceIn(900, sleepMin - 150)

        val tasks = mutableListOf<DraftTask>()
        var cursor = wakeMin

        fun addTask(
            id: String,
            title: String,
            description: String,
            category: String,
            section: RoutineSection,
            startMin: Int,
            duration: Int,
            priority: String = "MEDIUM",
            icon: String = "check_circle",
            mandatory: Boolean = false,
            linkedPrayer: PrayerType? = null,
            isGym: Boolean = false,
            repeatType: String = "DAILY"
        ): Int {
            val safeStart = startMin.coerceIn(0, 1439 - duration.coerceAtLeast(1))
            tasks.add(
                DraftTask(
                    id = id,
                    title = title,
                    description = description,
                    category = category,
                    section = section,
                    startTime = RoutineTimeUtils.formatMinutes(safeStart),
                    durationMinutes = duration,
                    priority = priority,
                    iconName = icon,
                    isMandatory = mandatory,
                    linkedPrayerType = linkedPrayer?.name,
                    isGymTask = isGym,
                    repeatType = repeatType,
                    reminderLeadMinutes = if (linkedPrayer != null) 5 else 10,
                    enabled = true
                )
            )
            return safeStart + duration
        }

        // ---- EARLY MORNING ----
        cursor = addTask(
            id = "gen_wake",
            title = "Wake Up",
            description = "Wake up on time and start calm",
            category = "ROUTINE",
            section = RoutineSection.EARLY_MORNING,
            startMin = cursor,
            duration = 10,
            priority = "HIGH",
            icon = "alarm",
            mandatory = true
        )
        cursor = addTask(
            id = "gen_hydrate_am",
            title = "Morning Water",
            description = "Rehydrate right after waking up",
            category = "NUTRITION",
            section = RoutineSection.EARLY_MORNING,
            startMin = cursor,
            duration = 10,
            priority = "MEDIUM",
            icon = "water_drop"
        )
        if (request.includeTahajjud) {
            cursor = addTask(
                id = "gen_tahajjud",
                title = "Tahajjud Prayer",
                description = "Optional night prayer with reflection",
                category = "SPIRITUAL",
                section = RoutineSection.EARLY_MORNING,
                startMin = cursor,
                duration = 20,
                priority = "HIGH",
                icon = "mosque",
                linkedPrayer = PrayerType.TAHAJJUD
            )
        }
        if (request.includeFivePrayers) {
            cursor = addTask(
                id = "gen_fajr",
                title = "Fajr Prayer",
                description = "Perform Fajr prayer on time",
                category = "SPIRITUAL",
                section = RoutineSection.EARLY_MORNING,
                startMin = cursor,
                duration = 20,
                priority = "HIGH",
                icon = "mosque",
                mandatory = true,
                linkedPrayer = PrayerType.FAJR
            )
        }
        if (request.includeQuran) {
            cursor = addTask(
                id = "gen_quran",
                title = "Quran Recitation",
                description = "Daily recitation with calm reflection",
                category = "SPIRITUAL",
                section = RoutineSection.EARLY_MORNING,
                startMin = cursor,
                duration = 20,
                priority = "HIGH",
                icon = "menu_book",
                mandatory = true
            )
        }
        cursor = addTask(
            id = "gen_breakfast",
            title = "Healthy Breakfast",
            description = "Protein-rich meal to fuel your morning",
            category = "NUTRITION",
            section = RoutineSection.EARLY_MORNING,
            startMin = cursor + 5,
            duration = 25,
            priority = "MEDIUM",
            icon = "restaurant"
        )
        if (request.role == IntakeRole.STUDENT || request.role == IntakeRole.PROFESSIONAL) {
            val blockTitle = if (request.role == IntakeRole.STUDENT) "Prepare for School" else "Plan Top 3 Priorities"
            val blockStart = RoutineTimeUtils.parseToMinutes(request.scheduleBlockStart)
                ?.takeIf { it >= cursor } ?: cursor + 5
            addTask(
                id = "gen_prep_day",
                title = blockTitle,
                description = if (request.role == IntakeRole.STUDENT) "Pack essentials and head out ready"
                else "Pick your top 3 focused outcomes for today",
                category = if (request.role == IntakeRole.STUDENT) "SCHOOL" else "ROUTINE",
                section = RoutineSection.EARLY_MORNING,
                startMin = (blockStart - 25).coerceAtLeast(cursor),
                duration = 25,
                priority = "HIGH",
                icon = if (request.role == IntakeRole.STUDENT) "school" else "auto_awesome",
                mandatory = true,
                repeatType = "WEEKDAYS"
            )
        }

        // ---- AFTER SCHOOL / MIDDAY ----
        val middayAnchor = (RoutineTimeUtils.parseToMinutes(request.scheduleBlockEnd) ?: 810).coerceIn(720, 930)
        var afterCursor = middayAnchor
        if (request.includeFivePrayers) {
            afterCursor = addTask(
                id = "gen_zuhr",
                title = "Zuhr Prayer",
                description = "Perform Zuhr prayer",
                category = "SPIRITUAL",
                section = RoutineSection.AFTER_SCHOOL,
                startMin = afterCursor,
                duration = 20,
                priority = "HIGH",
                icon = "mosque",
                mandatory = true,
                linkedPrayer = PrayerType.ZUHR
            )
        }
        afterCursor = addTask(
            id = "gen_lunch",
            title = "Balanced Lunch",
            description = "Whole foods and steady hydration",
            category = "NUTRITION",
            section = RoutineSection.AFTER_SCHOOL,
            startMin = afterCursor + 5,
            duration = 35,
            priority = "MEDIUM",
            icon = "restaurant"
        )
        if (request.focusMinutes > 0) {
            afterCursor = addTask(
                id = "gen_focus",
                title = if (request.role == IntakeRole.STUDENT) "Focused Study Session" else "Deep Focus Block",
                description = "Uninterrupted session on your key goal",
                category = "SCHOOL",
                section = RoutineSection.AFTER_SCHOOL,
                startMin = afterCursor + 10,
                duration = request.focusMinutes.coerceIn(15, 120),
                priority = "HIGH",
                icon = "self_improvement",
                mandatory = true
            )
        }
        addTask(
            id = "gen_rest",
            title = "Afternoon Rest",
            description = "Short recharge nap or quiet break",
            category = "SLEEP",
            section = RoutineSection.AFTER_SCHOOL,
            startMin = (afterCursor + 10).coerceAtMost(980),
            duration = if (request.role == IntakeRole.ATHLETE) 60 else 45,
            priority = "MEDIUM",
            icon = "bedtime"
        )

        // ---- EVENING ----
        var eveningCursor = 1020 // 17:00
        if (request.includeFivePrayers) {
            eveningCursor = addTask(
                id = "gen_asr",
                title = "Asr Prayer",
                description = "Perform Asr prayer with calm focus",
                category = "SPIRITUAL",
                section = RoutineSection.EVENING,
                startMin = eveningCursor,
                duration = 20,
                priority = "HIGH",
                icon = "mosque",
                mandatory = true,
                linkedPrayer = PrayerType.ASR
            )
        }
        if (request.includeGym) {
            val workoutStart = maxOf(eveningCursor + 10, gymMin)
            eveningCursor = addTask(
                id = "gen_gym",
                title = "Gym Workout",
                description = "Follow your active training split",
                category = "FITNESS",
                section = RoutineSection.EVENING,
                startMin = workoutStart,
                duration = 60,
                priority = "HIGH",
                icon = "fitness_center",
                mandatory = true,
                isGym = true
            )
        } else {
            eveningCursor = addTask(
                id = "gen_walk",
                title = "Evening Walk",
                description = "Light movement and fresh air",
                category = "FITNESS",
                section = RoutineSection.EVENING,
                startMin = eveningCursor + 15,
                duration = 30,
                priority = "MEDIUM",
                icon = "fitness_center"
            )
        }
        val maghribStart = maxOf(eveningCursor + 10, 1140)
        if (request.includeFivePrayers) {
            eveningCursor = addTask(
                id = "gen_maghrib",
                title = "Maghrib Prayer",
                description = "Perform Maghrib prayer at sunset",
                category = "SPIRITUAL",
                section = RoutineSection.EVENING,
                startMin = maghribStart,
                duration = 20,
                priority = "HIGH",
                icon = "mosque",
                mandatory = true,
                linkedPrayer = PrayerType.MAGHRIB
            )
        }
        addTask(
            id = "gen_dinner",
            title = "Healthy Dinner",
            description = "Balanced evening meal to support protein goal (${request.proteinTargetGrams}g)",
            category = "NUTRITION",
            section = RoutineSection.EVENING,
            startMin = (eveningCursor + 10).coerceAtMost(sleepMin - 95),
            duration = 30,
            priority = "MEDIUM",
            icon = "restaurant"
        )

        // ---- NIGHT ----
        val nightStart = (sleepMin - 90).coerceAtLeast(eveningCursor + 45)
        var nightCursor = nightStart
        if (request.includeFivePrayers) {
            nightCursor = addTask(
                id = "gen_isha",
                title = "Isha Prayer",
                description = "Perform Isha prayer calmly",
                category = "SPIRITUAL",
                section = RoutineSection.NIGHT,
                startMin = nightCursor,
                duration = 20,
                priority = "HIGH",
                icon = "mosque",
                mandatory = true,
                linkedPrayer = PrayerType.ISHA
            )
        }
        nightCursor = addTask(
            id = "gen_reflect",
            title = "Evening Reflection",
            description = "Review today's wins and prepare tomorrow",
            category = "MINDFULNESS",
            section = RoutineSection.NIGHT,
            startMin = (nightCursor + 5).coerceAtMost(sleepMin - 20),
            duration = 15,
            priority = "MEDIUM",
            icon = "auto_awesome"
        )
        addTask(
            id = "gen_sleep",
            title = "Sleep",
            description = "Screen-free wind-down and full recovery",
            category = "SLEEP",
            section = RoutineSection.NIGHT,
            startMin = maxOf(sleepMin, nightCursor),
            duration = 30,
            priority = "HIGH",
            icon = "bedtime",
            mandatory = true
        )

        val goalSuffix = request.goalsNote.trim().takeIf { it.isNotEmpty() }?.let { " • Focus: ${it.take(40)}" }.orEmpty()
        return RoutineDraft(
            planName = "${request.role.displayName} Daily Routine",
            summary = "Offline deterministic draft built from your wake/sleep window (${request.wakeTime}–${request.sleepTime})$goalSuffix.",
            source = DraftSource.OFFLINE_FALLBACK,
            fallbackReason = fallbackReason,
            tasks = tasks
        )
    }
}

/**
 * Calls a configurable backend proxy endpoint with structured JSON output instructions.
 * Never embeds hardcoded API keys or secrets. Automatically falls back to
 * [OfflineRuleBasedGenerator] if unconfigured, offline, or parsing/validation fails.
 */
class GeminiProxyGenerator(
    private val endpointUrlProvider: () -> String? = { null },
    private val bearerTokenProvider: () -> String? = { null },
    private val offlineFallback: OfflineRuleBasedGenerator = OfflineRuleBasedGenerator(),
    private val httpPost: suspend (url: String, headers: Map<String, String>, body: String) -> String = ::defaultHttpPost
) : RoutineGeneratorService {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val draftAdapter = moshi.adapter(RoutineDraft::class.java)
    private val proxyRequestAdapter = moshi.adapter(ProxyPromptRequest::class.java)
    private val proxyEnvelopeAdapter = moshi.adapter(ProxyResponseEnvelope::class.java)

    override val isRemoteConfigured: Boolean
        get() = !endpointUrlProvider()?.trim().isNullOrBlank()

    override suspend fun generateRoutine(request: RoutineIntakeRequest): RoutineGenerationResult {
        val endpoint = endpointUrlProvider()?.trim().orEmpty()
        if (endpoint.isBlank()) {
            return fallback(request, "No AI proxy endpoint is configured. Generated an offline routine draft.")
        }
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) {
            return fallback(request, "Invalid AI proxy URL. Generated an offline routine draft.")
        }

        val requiredPrayers = buildSet {
            if (request.includeFivePrayers) addAll(PrayerType.entries.filter { it.isFard })
            if (request.includeTahajjud) add(PrayerType.TAHAJJUD)
        }

        val payload = proxyRequestAdapter.toJson(
            ProxyPromptRequest(
                prompt = buildStructuredPrompt(request),
                responseMimeType = "application/json"
            )
        )
        val headers = buildMap {
            put("Content-Type", "application/json")
            bearerTokenProvider()?.trim()?.takeIf { it.isNotEmpty() }?.let { token ->
                put("Authorization", "Bearer $token")
            }
        }

        val rawResponse = try {
            httpPost(endpoint, headers, payload)
        } catch (e: IOException) {
            return fallback(request, "Offline or unreachable AI service. Generated an offline routine draft.")
        } catch (e: Exception) {
            return fallback(request, "AI service failed (${e.javaClass.simpleName}). Generated an offline routine draft.")
        }

        val parsedDraft = try {
            parseDraftFromResponse(rawResponse)
        } catch (e: Exception) {
            return fallback(request, "Could not parse AI response as a valid routine. Generated an offline draft.")
        } ?: return fallback(request, "AI returned an empty routine draft. Generated an offline draft.")

        val normalized = parsedDraft.copy(
            source = DraftSource.AI_REMOTE,
            fallbackReason = null,
            tasks = parsedDraft.tasks.mapIndexed { idx, task ->
                task.copy(
                    id = task.id.ifBlank { "ai_${idx + 1}" },
                    title = task.title.trim(),
                    category = RoutineDraftValidator.sanitizeCategory(task.category),
                    priority = RoutineDraftValidator.sanitizePriority(task.priority),
                    repeatType = RoutineDraftValidator.sanitizeRepeatType(task.repeatType)
                )
            }
        )

        val validation = RoutineDraftValidator.validate(
            draft = normalized,
            requiredPrayerTypes = requiredPrayers
        )
        if (!validation.isValid) {
            val firstError = validation.errors.firstOrNull() ?: "Validation failed"
            return fallback(request, "AI draft failed validation ($firstError). Generated an offline draft.")
        }

        return RoutineGenerationResult(
            draft = normalized,
            usedOfflineFallback = false,
            fallbackReason = null
        )
    }

    internal fun parseDraftFromResponse(rawResponse: String): RoutineDraft? {
        val cleanedDirect = stripMarkdownFence(rawResponse)
        // First try direct RoutineDraft JSON
        val directResult = runCatching { draftAdapter.fromJson(cleanedDirect) }
        val direct = directResult.getOrNull()
        if (direct != null && direct.tasks.isNotEmpty()) return direct
        // Then try envelope shape (`{ "draftJson": "..." }` or Gemini `candidates[0].content.parts[0].text`)
        val envelope = proxyEnvelopeAdapter.fromJson(cleanedDirect)
        val nestedJson = envelope?.draftJson
            ?: envelope?.text
            ?: envelope?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            ?: run {
                directResult.exceptionOrNull()?.let { throw it }
                return null
            }
        return draftAdapter.fromJson(stripMarkdownFence(nestedJson))
    }

    private fun stripMarkdownFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun fallback(request: RoutineIntakeRequest, reason: String): RoutineGenerationResult =
        RoutineGenerationResult(
            draft = offlineFallback.buildDraft(request, fallbackReason = reason),
            usedOfflineFallback = true,
            fallbackReason = reason
        )

    private fun buildStructuredPrompt(request: RoutineIntakeRequest): String = buildString {
        appendLine("Return ONLY valid JSON matching RoutineDraft:")
        appendLine("""{"planName":string,"summary":string,"tasks":[{"id":string,"title":string,"description":string,"category":"SPIRITUAL|HEALTH|FITNESS|NUTRITION|SCHOOL|SLEEP|MINDFULNESS|ROUTINE","section":"EARLY_MORNING|AFTER_SCHOOL|EVENING|NIGHT","startTime":"HH:mm","durationMinutes":int,"priority":"HIGH|MEDIUM|LOW","iconName":string,"isMandatory":bool,"linkedPrayerType":"TAHAJJUD|FAJR|ZUHR|ASR|MAGHRIB|ISHA|null","isGymTask":bool,"repeatType":"DAILY|WEEKDAYS","reminderLeadMinutes":int,"enabled":true}]}""")
        appendLine("Rules: No duplicate or empty titles. Use 24-hour HH:mm times without overlaps.")
        appendLine("If prayers are included, keep their exact prayer name in title and set linkedPrayerType.")
        appendLine("Profile: role=${request.role.name}, wake=${request.wakeTime}, sleep=${request.sleepTime}")
        if (!request.scheduleBlockStart.isNullOrBlank() && !request.scheduleBlockEnd.isNullOrBlank()) {
            appendLine("Primary busy block: ${request.scheduleBlockStart}-${request.scheduleBlockEnd}")
        }
        appendLine("Include 5 fard prayers: ${request.includeFivePrayers}, Tahajjud: ${request.includeTahajjud}, Quran: ${request.includeQuran}")
        appendLine("Include Gym: ${request.includeGym} (preferred time ${request.gymTime}), Focus minutes: ${request.focusMinutes}")
        if (request.goalsNote.isNotBlank()) {
            appendLine("User goals: ${request.goalsNote.trim().take(240)}")
        }
    }

    @JsonClass(generateAdapter = true)
    data class ProxyPromptRequest(
        val prompt: String,
        val responseMimeType: String = "application/json"
    )

    @JsonClass(generateAdapter = true)
    data class ProxyResponseEnvelope(
        val draftJson: String? = null,
        val text: String? = null,
        val candidates: List<Candidate>? = null
    ) {
        @JsonClass(generateAdapter = true)
        data class Candidate(val content: Content? = null)

        @JsonClass(generateAdapter = true)
        data class Content(val parts: List<Part>? = null)

        @JsonClass(generateAdapter = true)
        data class Part(val text: String? = null)
    }

    companion object {
        private suspend fun defaultHttpPost(
            url: String,
            headers: Map<String, String>,
            body: String
        ): String = withContext(Dispatchers.IO) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            try {
                connection.outputStream.use { out ->
                    out.write(body.toByteArray(Charsets.UTF_8))
                }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    throw IOException("HTTP $code from AI proxy")
                }
                text
            } finally {
                connection.disconnect()
            }
        }
    }
}
