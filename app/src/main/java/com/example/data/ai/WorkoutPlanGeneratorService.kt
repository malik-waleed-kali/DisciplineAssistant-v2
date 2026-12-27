package com.example.data.ai

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class WorkoutGenerationResult(
    val draft: WorkoutPlanDraft,
    val usedOfflineFallback: Boolean,
    val fallbackReason: String? = null
)

interface WorkoutPlanGeneratorService {
    val isRemoteConfigured: Boolean
    suspend fun generatePlan(input: WorkoutIntakeInput): WorkoutGenerationResult
}

/**
 * Deterministic offline workout generator with sensible Fat Loss, Muscle Gain,
 * Recomposition, and Maintenance templates for 3–5 days/week and Full Gym, Dumbbells,
 * or Bodyweight equipment. Rest days are always explicitly marked as Rest & Recovery.
 */
class OfflineWorkoutFallbackGenerator : WorkoutPlanGeneratorService {
    override val isRemoteConfigured: Boolean = false

    override suspend fun generatePlan(input: WorkoutIntakeInput): WorkoutGenerationResult =
        WorkoutGenerationResult(
            draft = buildDraft(input, fallbackReason = null),
            usedOfflineFallback = true,
            fallbackReason = null
        )

    fun buildDraft(input: WorkoutIntakeInput, fallbackReason: String?): WorkoutPlanDraft {
        val daysCount = input.daysPerWeek.coerceIn(3, 5)
        val sets = when (input.experienceLevel) {
            ExperienceLevel.BEGINNER -> 3
            ExperienceLevel.INTERMEDIATE -> 3
            ExperienceLevel.ADVANCED -> 4
        }
        val (repMin, repMax, restCompound) = when (input.goal) {
            WorkoutGoal.FAT_LOSS -> Triple(10, 15, 75)
            WorkoutGoal.MUSCLE_GAIN -> Triple(8, 12, 90)
            WorkoutGoal.RECOMPOSITION -> Triple(8, 12, 90)
            WorkoutGoal.MAINTENANCE -> Triple(8, 12, 90)
        }
        val restIsolation = if (input.goal == WorkoutGoal.FAT_LOSS) 45 else 60
        val injuryNote = input.injuryNotes.trim()
        val extraHint = if (injuryNote.isNotEmpty()) "Mindful of note: ${injuryNote.take(80)}" else ""

        fun ex(
            day: Int,
            idx: Int,
            name: String,
            muscle: String,
            customSets: Int = sets,
            rMin: Int = repMin,
            rMax: Int = repMax,
            rest: Int = restCompound,
            note: String = ""
        ) = ExerciseDraft(
            id = "offline_d${day}_e${idx}",
            name = name,
            muscleGroup = muscle,
            targetSets = customSets,
            targetRepsMin = rMin,
            targetRepsMax = rMax,
            restSeconds = rest,
            instructions = note,
            isEnabled = true
        )

        val upperA = when (input.equipment) {
            EquipmentType.FULL_GYM -> listOf(
                ex(1, 1, "Incline Dumbbell Press", "Chest"),
                ex(1, 2, "Lat Pulldown", "Back"),
                ex(1, 3, "Flat Bench Press", "Chest"),
                ex(1, 4, "Seated Cable Row", "Back"),
                ex(1, 5, "Dumbbell Shoulder Press", "Shoulder"),
                ex(1, 6, "Lateral Raise", "Shoulder", rMin = 12, rMax = 15, rest = restIsolation)
            )
            EquipmentType.DUMBBELLS -> listOf(
                ex(1, 1, "Dumbbell Floor Press", "Chest"),
                ex(1, 2, "One-Arm Dumbbell Row", "Back"),
                ex(1, 3, "Dumbbell Shoulder Press", "Shoulder"),
                ex(1, 4, "Incline Dumbbell Fly", "Chest", rMin = 10, rMax = 15, rest = restIsolation),
                ex(1, 5, "Lateral Raise", "Shoulder", rMin = 12, rMax = 15, rest = restIsolation),
                ex(1, 6, "Dumbbell Curl", "Arms", rMin = 10, rMax = 12, rest = restIsolation)
            )
            EquipmentType.BODYWEIGHT -> listOf(
                ex(1, 1, "Push-Ups", "Chest"),
                ex(1, 2, "Inverted Row / Towel Row", "Back"),
                ex(1, 3, "Pike Push-Ups", "Shoulder"),
                ex(1, 4, "Diamond Push-Ups", "Arms", rMin = 8, rMax = 15, rest = restIsolation),
                ex(1, 5, "Superman Hold", "Back", rMin = 20, rMax = 40, rest = 45, note = "Log hold seconds in reps field.")
            )
        }

        val lowerA = when (input.equipment) {
            EquipmentType.FULL_GYM -> listOf(
                ex(2, 1, "Back Squat", "Legs", rest = restCompound + 30),
                ex(2, 2, "Romanian Deadlift", "Hamstrings", rest = restCompound + 15),
                ex(2, 3, "Leg Press", "Legs"),
                ex(2, 4, "Leg Curl", "Hamstrings", rMin = 10, rMax = 15, rest = restIsolation),
                ex(2, 5, "Standing Calf Raises", "Calves", rMin = 12, rMax = 15, rest = restIsolation),
                ex(2, 6, "Plank", "Core", rMin = 30, rMax = 60, rest = 45, note = "Log hold seconds in reps field.")
            )
            EquipmentType.DUMBBELLS -> listOf(
                ex(2, 1, "Goblet Squat", "Legs"),
                ex(2, 2, "Dumbbell Romanian Deadlift", "Hamstrings"),
                ex(2, 3, "Reverse Lunges", "Legs", rMin = 10, rMax = 12),
                ex(2, 4, "Glute Bridge", "Glutes", rMin = 12, rMax = 15, rest = restIsolation),
                ex(2, 5, "Dumbbell Calf Raises", "Calves", rMin = 12, rMax = 20, rest = restIsolation),
                ex(2, 6, "Plank", "Core", rMin = 30, rMax = 60, rest = 45, note = "Log hold seconds in reps field.")
            )
            EquipmentType.BODYWEIGHT -> listOf(
                ex(2, 1, "Bodyweight Squat", "Legs", rMin = 15, rMax = 20),
                ex(2, 2, "Split Squat", "Legs", rMin = 10, rMax = 15),
                ex(2, 3, "Single-Leg Glute Bridge", "Hamstrings", rMin = 12, rMax = 15, rest = restIsolation),
                ex(2, 4, "Standing Calf Raises", "Calves", rMin = 15, rMax = 25, rest = 45),
                ex(2, 5, "Plank", "Core", rMin = 30, rMax = 60, rest = 45, note = "Log hold seconds in reps field.")
            )
        }

        val upperB = when (input.equipment) {
            EquipmentType.FULL_GYM -> listOf(
                ex(4, 1, "Flat Bench Press", "Chest"),
                ex(4, 2, "Barbell Row", "Back"),
                ex(4, 3, "Overhead Press", "Shoulder"),
                ex(4, 4, "Cable Face Pull", "Shoulder", rMin = 12, rMax = 15, rest = restIsolation),
                ex(4, 5, "Hammer Curl", "Arms", rMin = 10, rMax = 12, rest = restIsolation),
                ex(4, 6, "Triceps Pushdown", "Arms", rMin = 10, rMax = 12, rest = restIsolation)
            )
            EquipmentType.DUMBBELLS -> listOf(
                ex(4, 1, "Incline Dumbbell Press", "Chest"),
                ex(4, 2, "Bent-Over Dumbbell Row", "Back"),
                ex(4, 3, "Arnold Press", "Shoulder"),
                ex(4, 4, "Rear Delt Fly", "Shoulder", rMin = 12, rMax = 15, rest = restIsolation),
                ex(4, 5, "Hammer Curl", "Arms", rMin = 10, rMax = 12, rest = restIsolation),
                ex(4, 6, "Overhead Triceps Extension", "Arms", rMin = 10, rMax = 12, rest = restIsolation)
            )
            EquipmentType.BODYWEIGHT -> listOf(
                ex(4, 1, "Decline Push-Ups", "Chest"),
                ex(4, 2, "Doorway / Table Row", "Back"),
                ex(4, 3, "Pseudo Planche Lean", "Shoulder", rMin = 20, rMax = 40, rest = 60, note = "Log hold seconds."),
                ex(4, 4, "Triceps Dips", "Arms", rMin = 8, rMax = 15, rest = restIsolation),
                ex(4, 5, "Dead Bug", "Core", rMin = 10, rMax = 14, rest = 45)
            )
        }

        val lowerB = when (input.equipment) {
            EquipmentType.FULL_GYM -> listOf(
                ex(5, 1, "Leg Press", "Legs"),
                ex(5, 2, "Romanian Deadlift", "Hamstrings"),
                ex(5, 3, "Walking Lunges", "Legs", rMin = 10, rMax = 12),
                ex(5, 4, "Leg Extension", "Quads", rMin = 12, rMax = 15, rest = restIsolation),
                ex(5, 5, "Seated Calf Raises", "Calves", rMin = 12, rMax = 15, rest = restIsolation),
                ex(5, 6, "Hanging Knee Raises", "Core", rMin = 10, rMax = 15, rest = 45)
            )
            EquipmentType.DUMBBELLS -> listOf(
                ex(5, 1, "Bulgarian Split Squat", "Legs"),
                ex(5, 2, "Dumbbell Deadlift", "Hamstrings"),
                ex(5, 3, "Step-Ups", "Legs", rMin = 10, rMax = 12),
                ex(5, 4, "Single-Leg Calf Raises", "Calves", rMin = 12, rMax = 15, rest = restIsolation),
                ex(5, 5, "Russian Twists", "Core", rMin = 14, rMax = 20, rest = 45)
            )
            EquipmentType.BODYWEIGHT -> listOf(
                ex(5, 1, "Wall Sit", "Legs", rMin = 30, rMax = 60, rest = 60, note = "Log hold seconds."),
                ex(5, 2, "Alternating Lunges", "Legs", rMin = 12, rMax = 16),
                ex(5, 3, "Hip Thrust", "Glutes", rMin = 15, rMax = 20),
                ex(5, 4, "Single-Leg Calf Raises", "Calves", rMin = 12, rMax = 20, rest = 45),
                ex(5, 5, "Hollow Body Hold", "Core", rMin = 20, rMax = 40, rest = 45, note = "Log hold seconds.")
            )
        }

        val conditioningDay = listOf(
            ex(6, 1, if (input.goal == WorkoutGoal.FAT_LOSS) "Incline Brisk Walk / Intervals" else "Light Cardio / Core", "Conditioning", customSets = 1, rMin = 20, rMax = 30, rest = 60, note = "Log minutes in reps field."),
            ex(6, 2, "Plank", "Core", customSets = 3, rMin = 30, rMax = 60, rest = 45, note = "Log hold seconds."),
            ex(6, 3, "Bird Dog", "Core", customSets = 2, rMin = 10, rMax = 12, rest = 45)
        )

        val defaultRecovery = if (input.goal == WorkoutGoal.FAT_LOSS) {
            listOf("20–30 min brisk walk", "Full-body stretching (10 min)", "Hydration & 7–8h sleep")
        } else {
            listOf("Light walk (15 min)", "Mobility & foam rolling", "Prioritize sleep & protein intake")
        }

        fun restDay(day: Int) = DayPlanDraft(
            cycleDay = day,
            label = "Day $day",
            title = "Rest & Recovery",
            isRestDay = true,
            recoveryChecklist = defaultRecovery,
            exercises = emptyList()
        )

        fun trainDay(day: Int, title: String, list: List<ExerciseDraft>) = DayPlanDraft(
            cycleDay = day,
            label = "Day $day",
            title = title,
            isRestDay = false,
            exercises = list.mapIndexed { idx, item -> item.copy(id = "offline_d${day}_e${idx + 1}") }
        )

        val days = when (daysCount) {
            3 -> listOf(
                trainDay(1, "Full Body Strength (A)", upperA.take(3) + lowerA.take(3)),
                restDay(2),
                trainDay(3, "Lower & Core Focus", lowerB),
                restDay(4),
                trainDay(5, "Upper Body Focus", upperB),
                restDay(6),
                restDay(7)
            )
            5 -> listOf(
                trainDay(1, "Upper Body (A)", upperA),
                trainDay(2, "Lower Body (A)", lowerA),
                restDay(3),
                trainDay(4, "Upper Body (B)", upperB),
                trainDay(5, "Lower Body (B)", lowerB),
                trainDay(6, if (input.goal == WorkoutGoal.FAT_LOSS) "Metabolic Conditioning & Core" else "Arms, Shoulders & Core", conditioningDay),
                restDay(7)
            )
            else -> listOf(
                trainDay(1, "Upper Body (A)", upperA),
                trainDay(2, "Lower Body (A)", lowerA),
                restDay(3),
                trainDay(4, "Upper Body (B)", upperB),
                trainDay(5, "Lower Body (B)", lowerB),
                restDay(6),
                restDay(7)
            )
        }

        // Optional nutrition suggestions — NEVER auto-applied without user checkbox approval
        val proteinFactor = when (input.goal) {
            WorkoutGoal.FAT_LOSS -> 1.8
            WorkoutGoal.MUSCLE_GAIN -> 1.8
            WorkoutGoal.RECOMPOSITION -> 1.7
            WorkoutGoal.MAINTENANCE -> 1.5
        }
        val suggestedProtein = (input.weightKg * proteinFactor).roundToInt().coerceIn(60, 260)
        val suggestedWater = ((input.weightKg * 35.0) / 100.0).roundToInt() * 100

        val summary = buildString {
            append("${input.goal.displayName} • ${daysCount} training days/week • ${input.equipment.displayName}.")
            if (extraHint.isNotEmpty()) append(" $extraHint")
        }

        return WorkoutPlanDraft(
            planName = "${input.goal.displayName} ${daysCount}-Day Split",
            summary = summary,
            source = WorkoutPlanSource.OFFLINE_FALLBACK,
            fallbackReason = fallbackReason,
            suggestedProteinGrams = suggestedProtein,
            suggestedWaterMl = suggestedWater.coerceIn(1800, 5000),
            days = days
        )
    }
}

/**
 * Calls a configurable backend proxy endpoint (no hardcoded API keys) for structured
 * JSON workout plan generation. Falls back deterministically to [OfflineWorkoutFallbackGenerator]
 * if unconfigured, offline, unparseable, or invalid.
 */
class GeminiWorkoutProxyGenerator(
    private val endpointUrlProvider: () -> String? = { null },
    private val bearerTokenProvider: () -> String? = { null },
    private val offlineFallback: OfflineWorkoutFallbackGenerator = OfflineWorkoutFallbackGenerator(),
    private val httpPost: suspend (url: String, headers: Map<String, String>, body: String) -> String = ::defaultHttpPost
) : WorkoutPlanGeneratorService {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val draftAdapter = moshi.adapter(WorkoutPlanDraft::class.java)
    private val requestAdapter = moshi.adapter(ProxyWorkoutRequest::class.java)
    private val envelopeAdapter = moshi.adapter(ProxyWorkoutEnvelope::class.java)

    override val isRemoteConfigured: Boolean
        get() = !endpointUrlProvider()?.trim().isNullOrBlank()

    override suspend fun generatePlan(input: WorkoutIntakeInput): WorkoutGenerationResult {
        val endpoint = endpointUrlProvider()?.trim().orEmpty()
        if (endpoint.isBlank()) {
            return fallback(input, "No AI proxy endpoint configured. Generated an offline workout draft.")
        }
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) {
            return fallback(input, "Invalid AI proxy URL. Generated an offline workout draft.")
        }

        val payload = requestAdapter.toJson(
            ProxyWorkoutRequest(
                prompt = buildPrompt(input),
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
            return fallback(input, "Offline or unreachable AI service. Generated an offline workout draft.")
        } catch (e: Exception) {
            return fallback(input, "AI service failed (${e.javaClass.simpleName}). Generated an offline workout draft.")
        }

        val parsed = try {
            parseDraft(rawResponse)
        } catch (e: Exception) {
            return fallback(input, "Could not parse AI workout JSON. Generated an offline draft.")
        } ?: return fallback(input, "AI returned an empty workout plan. Generated an offline draft.")

        val normalized = parsed.copy(
            source = WorkoutPlanSource.AI_REMOTE,
            fallbackReason = null,
            days = parsed.days.map { day ->
                day.copy(
                    exercises = day.exercises.mapIndexed { idx, ex ->
                        ex.copy(
                            id = ex.id.ifBlank { "ai_d${day.cycleDay}_e${idx + 1}" },
                            name = ex.name.trim(),
                            muscleGroup = ex.muscleGroup.trim().ifBlank { "General" }
                        )
                    }
                )
            }
        )

        val validation = WorkoutPlanDraftValidator.validate(normalized)
        if (!validation.isValid) {
            val firstErr = validation.errors.firstOrNull() ?: "Invalid plan structure"
            return fallback(input, "AI draft failed validation ($firstErr). Generated an offline draft.")
        }

        return WorkoutGenerationResult(
            draft = normalized,
            usedOfflineFallback = false,
            fallbackReason = null
        )
    }

    private fun parseDraft(raw: String): WorkoutPlanDraft? {
        val cleaned = stripFence(raw)
        val directResult = runCatching { draftAdapter.fromJson(cleaned) }
        val direct = directResult.getOrNull()
        if (direct != null && direct.days.isNotEmpty()) return direct
        val envelope = envelopeAdapter.fromJson(cleaned)
        val nested = envelope?.draftJson
            ?: envelope?.text
            ?: envelope?.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            ?: run {
                directResult.exceptionOrNull()?.let { throw it }
                return null
            }
        return draftAdapter.fromJson(stripFence(nested))
    }

    private fun stripFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    private fun fallback(input: WorkoutIntakeInput, reason: String): WorkoutGenerationResult =
        WorkoutGenerationResult(
            draft = offlineFallback.buildDraft(input, fallbackReason = reason),
            usedOfflineFallback = true,
            fallbackReason = reason
        )

    private fun buildPrompt(input: WorkoutIntakeInput): String = buildString {
        appendLine("Return ONLY valid JSON matching WorkoutPlanDraft:")
        appendLine("""{"planName":string,"summary":string,"suggestedProteinGrams":int|null,"suggestedWaterMl":int|null,"days":[{"cycleDay":1..7,"label":string,"title":string,"isRestDay":bool,"recoveryChecklist":[string],"exercises":[{"id":string,"name":string,"muscleGroup":string,"targetSets":1..15,"targetRepsMin":int,"targetRepsMax":int,"restSeconds":15..600,"instructions":string,"isEnabled":true}]}]}""")
        appendLine("Rules: Exactly 7 days (cycleDay 1..7). Rest days must set isRestDay=true and exercises=[].")
        appendLine("User profile: height=${input.heightCm}cm, weight=${input.weightKg}kg, goal=${input.goal.name}, experience=${input.experienceLevel.name}, daysPerWeek=${input.daysPerWeek}, equipment=${input.equipment.name}.")
        if (input.injuryNotes.isNotBlank()) {
            appendLine("Injury/limitation notes (avoid aggravating movements): ${input.injuryNotes.trim().take(240)}")
        }
    }

    @JsonClass(generateAdapter = true)
    data class ProxyWorkoutRequest(
        val prompt: String,
        val responseMimeType: String = "application/json"
    )

    @JsonClass(generateAdapter = true)
    data class ProxyWorkoutEnvelope(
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
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IOException("HTTP $code from AI proxy")
                text
            } finally {
                connection.disconnect()
            }
        }
    }
}
