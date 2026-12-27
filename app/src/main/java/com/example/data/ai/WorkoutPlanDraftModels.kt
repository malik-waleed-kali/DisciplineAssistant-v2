package com.example.data.ai

import com.example.data.local.ExerciseDefinitionEntity
import com.example.data.local.UserWorkoutData
import com.example.data.local.WorkoutDayPlanEntity
import com.squareup.moshi.JsonClass

enum class WorkoutGoal(val displayName: String) {
    FAT_LOSS("Fat Loss"),
    MUSCLE_GAIN("Muscle Gain"),
    RECOMPOSITION("Recomposition"),
    MAINTENANCE("Maintenance")
}

enum class ExperienceLevel(val displayName: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced")
}

enum class EquipmentType(val displayName: String) {
    FULL_GYM("Full Gym"),
    DUMBBELLS("Dumbbells"),
    BODYWEIGHT("Bodyweight")
}

enum class WorkoutPlanSource(val badgeLabel: String) {
    AI_REMOTE("AI Workout Draft"),
    OFFLINE_FALLBACK("Offline Draft"),
    DEFAULT_7_DAY("Default 7-Day Split")
}

@JsonClass(generateAdapter = true)
data class WorkoutIntakeInput(
    val heightCm: Int = 175,
    val weightKg: Double = 70.0,
    val goal: WorkoutGoal = WorkoutGoal.MUSCLE_GAIN,
    val experienceLevel: ExperienceLevel = ExperienceLevel.INTERMEDIATE,
    val daysPerWeek: Int = 4, // 3..5
    val equipment: EquipmentType = EquipmentType.FULL_GYM,
    val injuryNotes: String = ""
) {
    fun validationError(): String? {
        if (heightCm !in 100..250) return "Enter a height between 100 and 250 cm."
        if (!weightKg.isFinite() || weightKg !in 25.0..300.0) return "Enter a weight between 25 and 300 kg."
        if (daysPerWeek !in 3..5) return "Choose between 3 and 5 training days per week."
        return null
    }
}

@JsonClass(generateAdapter = true)
data class ExerciseDraft(
    val id: String,
    val name: String,
    val muscleGroup: String = "General",
    val targetSets: Int = 3,
    val targetRepsMin: Int = 8,
    val targetRepsMax: Int = 12,
    val restSeconds: Int = 90,
    val instructions: String = "",
    val isEnabled: Boolean = true
)

@JsonClass(generateAdapter = true)
data class DayPlanDraft(
    val cycleDay: Int, // 1..7
    val label: String,
    val title: String,
    val isRestDay: Boolean = false,
    val recoveryChecklist: List<String> = emptyList(),
    val exercises: List<ExerciseDraft> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WorkoutPlanDraft(
    val planName: String,
    val summary: String = "",
    val source: WorkoutPlanSource = WorkoutPlanSource.OFFLINE_FALLBACK,
    val fallbackReason: String? = null,
    val suggestedProteinGrams: Int? = null,
    val suggestedWaterMl: Int? = null,
    val days: List<DayPlanDraft> = emptyList()
) {
    val trainingDayCount: Int get() = days.count { !it.isRestDay }
    val restDayCount: Int get() = days.count { it.isRestDay }
    val enabledExerciseCount: Int get() = days.filter { !it.isRestDay }.sumOf { d -> d.exercises.count { it.isEnabled } }
}

data class WorkoutPlanValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
)

object WorkoutPlanDraftValidator {

    fun validate(draft: WorkoutPlanDraft): WorkoutPlanValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (draft.planName.isBlank()) {
            errors.add("Plan name cannot be empty.")
        }

        if (draft.days.size != 7) {
            errors.add("Workout plan must contain exactly 7 days (found ${draft.days.size}).")
        }

        val dayNumbers = draft.days.map { it.cycleDay }
        val missingDays = (1..7).filter { it !in dayNumbers }
        if (missingDays.isNotEmpty()) {
            errors.add("Missing cycle day(s): ${missingDays.joinToString()}.")
        }
        val duplicateDays = dayNumbers.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
        if (duplicateDays.isNotEmpty()) {
            errors.add("Duplicate cycle day(s): ${duplicateDays.joinToString()}.")
        }

        val seenExerciseIds = mutableSetOf<String>()
        var trainingDaysWithExercises = 0

        draft.days.forEach { day ->
            if (day.cycleDay !in 1..7) {
                errors.add("Invalid cycleDay ${day.cycleDay} (must be 1–7).")
            }
            if (day.label.isBlank() || day.title.isBlank()) {
                errors.add("Day ${day.cycleDay} must have a non-empty label and title.")
            }
            if (day.isRestDay) {
                if (day.exercises.any { it.isEnabled }) {
                    warnings.add("Day ${day.cycleDay} is marked as Rest & Recovery; its exercises will be ignored.")
                }
            } else {
                val enabled = day.exercises.filter { it.isEnabled }
                if (enabled.isEmpty()) {
                    warnings.add("Day ${day.cycleDay} (${day.title}) has no active exercises.")
                } else {
                    trainingDaysWithExercises++
                }
                enabled.forEachIndexed { idx, ex ->
                    val label = ex.name.trim().ifBlank { "Day ${day.cycleDay} Exercise #${idx + 1}" }
                    if (ex.id.isBlank() || !seenExerciseIds.add(ex.id)) {
                        errors.add("Duplicate or blank exercise ID for \"$label\".")
                    }
                    if (ex.name.isBlank()) {
                        errors.add("Day ${day.cycleDay} exercise #${idx + 1} has an empty name.")
                    }
                    if (ex.targetSets !in 1..15) {
                        errors.add("\"$label\" must have between 1 and 15 sets (got ${ex.targetSets}).")
                    }
                    if (ex.targetRepsMin < 1) {
                        errors.add("\"$label\" must have minimum reps >= 1 (got ${ex.targetRepsMin}).")
                    }
                    if (ex.targetRepsMax < ex.targetRepsMin || ex.targetRepsMax > 300) {
                        errors.add("\"$label\" has invalid rep range ${ex.targetRepsMin}–${ex.targetRepsMax}.")
                    }
                    if (ex.restSeconds !in 15..600) {
                        errors.add("\"$label\" rest time must be 15–600 seconds (got ${ex.restSeconds}s).")
                    }
                }
            }
        }

        if (trainingDaysWithExercises == 0) {
            errors.add("Include at least one training day with an active exercise.")
        }

        draft.suggestedProteinGrams?.let { g ->
            if (g !in 20..400) warnings.add("Suggested protein ($g g) is outside typical range (20–400 g).")
        }
        draft.suggestedWaterMl?.let { ml ->
            if (ml !in 500..10000) warnings.add("Suggested water ($ml ml) is outside typical range (500–10000 ml).")
        }

        return WorkoutPlanValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings
        )
    }

    /** Ensures Day 1..7 ordering and rest-day integrity before applying to Room. */
    fun normalizeForApply(draft: WorkoutPlanDraft): WorkoutPlanDraft =
        draft.copy(
            days = draft.days
                .sortedBy { it.cycleDay }
                .map { day ->
                    if (day.isRestDay) {
                        day.copy(
                            title = day.title.ifBlank { "Rest & Recovery" },
                            exercises = emptyList()
                        )
                    } else {
                        day.copy(
                            exercises = day.exercises.filter { it.isEnabled }.map {
                                it.copy(
                                    name = it.name.trim(),
                                    muscleGroup = it.muscleGroup.trim().ifBlank { "General" },
                                    instructions = it.instructions.trim()
                                )
                            }
                        )
                    }
                }
        )
}

object BuiltInWorkoutDrafts {
    /**
     * Loads the existing default 7-day split template:
     * Day 1 Upper (A) / Day 2 Lower (A) / Day 3 Rest / Day 4 Upper (B) /
     * Day 5 Lower (B) / Day 6 Rest / Day 7 Rest.
     */
    fun default7DaySplit(): WorkoutPlanDraft {
        val plansByDay: Map<Int, WorkoutDayPlanEntity> = UserWorkoutData.dayPlans().associateBy { it.cycleDay }
        val exercisesByDay: Map<Int, List<ExerciseDefinitionEntity>> = UserWorkoutData.exercises().groupBy { it.cycleDay }

        val days = (1..7).map { cycleDay ->
            val plan = plansByDay[cycleDay]
            val isRest = plan?.isRestDay ?: (cycleDay in listOf(3, 6, 7))
            val recovery = plan?.recoveryChecklistText
                ?.lines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
                .ifEmpty {
                    if (isRest) listOf("Light walking (15–20 min)", "Mobility & stretching", "Sleep & hydration")
                    else emptyList()
                }
            val exercises = if (isRest) emptyList() else {
                exercisesByDay[cycleDay].orEmpty()
                    .sortedBy { it.sortOrder }
                    .map { ex ->
                        ExerciseDraft(
                            id = "default_ex_${ex.id}",
                            name = ex.name,
                            muscleGroup = ex.muscleGroup,
                            targetSets = ex.targetSets,
                            targetRepsMin = ex.targetRepsMin,
                            targetRepsMax = ex.targetRepsMax,
                            restSeconds = ex.restSeconds,
                            instructions = ex.instructions,
                            isEnabled = true
                        )
                    }
            }
            DayPlanDraft(
                cycleDay = cycleDay,
                label = plan?.label ?: "Day $cycleDay",
                title = plan?.title ?: if (isRest) "Rest & Recovery" else "Training Day $cycleDay",
                isRestDay = isRest,
                recoveryChecklist = recovery,
                exercises = exercises
            )
        }

        return WorkoutPlanDraft(
            planName = "Default 7-Day Split",
            summary = "Upper (A) / Lower (A) / Rest / Upper (B) / Lower (B) / Rest / Rest — your built-in V-Taper & Lower template.",
            source = WorkoutPlanSource.DEFAULT_7_DAY,
            days = days
        )
    }
}
