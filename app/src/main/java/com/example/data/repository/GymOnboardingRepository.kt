package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.ai.BuiltInWorkoutDrafts
import com.example.data.ai.WorkoutPlanDraft
import com.example.data.ai.WorkoutPlanDraftValidator
import com.example.data.local.AppDatabase
import com.example.data.local.ExerciseDefinitionEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.UserWorkoutData
import com.example.data.local.WorkoutDayPlanEntity

class GymOnboardingRepository(
    private val db: AppDatabase,
    private val prefs: PreferencesManager
) {
    private val workoutDao = db.workoutDao()

    /**
     * Applies a verified 7-day workout plan to Room inside a single transaction
     * without touching historical workout_sessions or workout_set_logs.
     *
     * Protein and water targets are ONLY updated when the user explicitly opts in
     * via [applyProteinSuggestion] / [applyWaterSuggestion].
     */
    suspend fun applyWorkoutPlan(
        draft: WorkoutPlanDraft,
        applyProteinSuggestion: Boolean = false,
        applyWaterSuggestion: Boolean = false
    ) {
        val validation = WorkoutPlanDraftValidator.validate(draft)
        require(validation.isValid) {
            validation.errors.firstOrNull() ?: "Workout plan draft has validation errors."
        }
        val normalized = WorkoutPlanDraftValidator.normalizeForApply(draft)

        db.withTransaction {
            workoutDao.deleteAllExercises()
            normalized.days.forEach { day ->
                workoutDao.upsertDayPlan(
                    WorkoutDayPlanEntity(
                        cycleDay = day.cycleDay,
                        label = day.label.trim(),
                        title = if (day.isRestDay) day.title.ifBlank { "Rest & Recovery" } else day.title.trim(),
                        isRestDay = day.isRestDay,
                        recoveryChecklistText = if (day.isRestDay) {
                            day.recoveryChecklist.joinToString("\n").trim()
                        } else "",
                        isConfiguredByUser = true
                    )
                )
                if (!day.isRestDay) {
                    day.exercises.forEachIndexed { idx, ex ->
                        workoutDao.insertExercise(
                            ExerciseDefinitionEntity(
                                cycleDay = day.cycleDay,
                                name = ex.name.trim(),
                                muscleGroup = ex.muscleGroup.trim().ifBlank { "General" },
                                targetSets = ex.targetSets.coerceIn(1, 15),
                                targetRepsMin = ex.targetRepsMin.coerceAtLeast(1),
                                targetRepsMax = ex.targetRepsMax.coerceAtLeast(ex.targetRepsMin.coerceAtLeast(1)),
                                restSeconds = ex.restSeconds.coerceIn(15, 600),
                                instructions = ex.instructions.trim(),
                                sortOrder = idx + 1
                            )
                        )
                    }
                }
            }
        }

        // Prevent DisciplineRepository.applyUserWorkoutSeedIfNeeded() from overwriting the chosen plan
        prefs.markUserWorkoutSeedApplied(UserWorkoutData.SEED_VERSION_KEY)

        prefs.updateSettings { current ->
            current.copy(
                gymPlanConfigured = true,
                proteinTargetGrams = if (applyProteinSuggestion && normalized.suggestedProteinGrams != null) {
                    normalized.suggestedProteinGrams.coerceIn(20, 400)
                } else current.proteinTargetGrams,
                waterTargetMl = if (applyWaterSuggestion && normalized.suggestedWaterMl != null) {
                    normalized.suggestedWaterMl.coerceIn(500, 10000)
                } else current.waterTargetMl
            )
        }
    }

    suspend fun applyDefault7DaySplit() {
        applyWorkoutPlan(BuiltInWorkoutDrafts.default7DaySplit())
    }
}
