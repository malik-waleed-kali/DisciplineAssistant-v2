package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BuiltInWorkoutDrafts
import com.example.data.ai.ExerciseDraft
import com.example.data.ai.WorkoutIntakeInput
import com.example.data.ai.WorkoutPlanDraft
import com.example.data.ai.WorkoutPlanDraftValidator
import com.example.data.ai.WorkoutPlanGeneratorService
import com.example.data.ai.WorkoutPlanValidationResult
import com.example.data.repository.GymOnboardingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GymOnboardingStep {
    CHOICE,
    AI_INTAKE,
    REVIEW
}

data class GymOnboardingUiState(
    val step: GymOnboardingStep = GymOnboardingStep.CHOICE,
    val intake: WorkoutIntakeInput = WorkoutIntakeInput(),
    val activeDraft: WorkoutPlanDraft? = null,
    val validation: WorkoutPlanValidationResult = WorkoutPlanValidationResult(isValid = true),
    val applyProteinSuggestion: Boolean = false, // Always unchecked by default — never auto-overwrite
    val applyWaterSuggestion: Boolean = false,   // Always unchecked by default — never auto-overwrite
    val isGenerating: Boolean = false,
    val isApplying: Boolean = false,
    val errorMessage: String? = null,
    val isRemoteAiConfigured: Boolean = false
)

class GymOnboardingViewModel(
    private val repository: GymOnboardingRepository,
    private val generatorService: WorkoutPlanGeneratorService
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GymOnboardingUiState(isRemoteAiConfigured = generatorService.isRemoteConfigured)
    )
    val uiState: StateFlow<GymOnboardingUiState> = _uiState.asStateFlow()

    fun openChoice() {
        _uiState.update { it.copy(step = GymOnboardingStep.CHOICE, errorMessage = null) }
    }

    fun openAiIntake() {
        _uiState.update { it.copy(step = GymOnboardingStep.AI_INTAKE, errorMessage = null) }
    }

    fun useDefault7DaySplit() {
        val draft = BuiltInWorkoutDrafts.default7DaySplit()
        _uiState.update {
            it.copy(
                step = GymOnboardingStep.REVIEW,
                activeDraft = draft,
                validation = WorkoutPlanDraftValidator.validate(draft),
                applyProteinSuggestion = false,
                applyWaterSuggestion = false,
                errorMessage = null
            )
        }
    }

    fun updateIntake(transform: (WorkoutIntakeInput) -> WorkoutIntakeInput) {
        _uiState.update { it.copy(intake = transform(it.intake), errorMessage = null) }
    }

    fun toggleApplyProteinSuggestion(checked: Boolean) {
        _uiState.update { it.copy(applyProteinSuggestion = checked) }
    }

    fun toggleApplyWaterSuggestion(checked: Boolean) {
        _uiState.update { it.copy(applyWaterSuggestion = checked) }
    }

    fun generatePlanDraft() {
        val input = _uiState.value.intake
        val inputError = input.validationError()
        if (inputError != null) {
            _uiState.update { it.copy(errorMessage = inputError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val result = generatorService.generatePlan(input)
                val validation = WorkoutPlanDraftValidator.validate(result.draft)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        step = GymOnboardingStep.REVIEW,
                        activeDraft = result.draft,
                        validation = validation,
                        applyProteinSuggestion = false,
                        applyWaterSuggestion = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.message ?: "Could not generate a workout plan draft."
                    )
                }
            }
        }
    }

    fun updateExercise(
        cycleDay: Int,
        exerciseId: String,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetRepsMin: Int,
        targetRepsMax: Int,
        restSeconds: Int
    ) {
        updateDayExercises(cycleDay) { list ->
            list.map { ex ->
                if (ex.id == exerciseId) {
                    val safeMin = targetRepsMin.coerceAtLeast(1)
                    ex.copy(
                        name = name.trim(),
                        muscleGroup = muscleGroup.trim().ifBlank { "General" },
                        targetSets = targetSets.coerceIn(1, 15),
                        targetRepsMin = safeMin,
                        targetRepsMax = targetRepsMax.coerceAtLeast(safeMin),
                        restSeconds = restSeconds.coerceIn(15, 600)
                    )
                } else ex
            }
        }
    }

    fun deleteExercise(cycleDay: Int, exerciseId: String) {
        updateDayExercises(cycleDay) { list ->
            list.filterNot { it.id == exerciseId }
        }
    }

    fun moveExercise(cycleDay: Int, exerciseId: String, delta: Int) {
        updateDayExercises(cycleDay) { list ->
            val idx = list.indexOfFirst { it.id == exerciseId }
            val targetIdx = idx + delta
            if (idx < 0 || targetIdx !in list.indices) return@updateDayExercises list
            val mutable = list.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(targetIdx, item)
            mutable
        }
    }

    fun addExercise(
        cycleDay: Int,
        name: String,
        muscleGroup: String,
        targetSets: Int,
        targetRepsMin: Int,
        targetRepsMax: Int,
        restSeconds: Int
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val safeMin = targetRepsMin.coerceAtLeast(1)
        val newEx = ExerciseDraft(
            id = "custom_d${cycleDay}_${System.currentTimeMillis()}",
            name = trimmed,
            muscleGroup = muscleGroup.trim().ifBlank { "General" },
            targetSets = targetSets.coerceIn(1, 15),
            targetRepsMin = safeMin,
            targetRepsMax = targetRepsMax.coerceAtLeast(safeMin),
            restSeconds = restSeconds.coerceIn(15, 600),
            isEnabled = true
        )
        updateDayExercises(cycleDay) { it + newEx }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun approveAndApply(onApplied: () -> Unit = {}) {
        val state = _uiState.value
        val draft = state.activeDraft ?: return
        val validation = WorkoutPlanDraftValidator.validate(draft)
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    validation = validation,
                    errorMessage = validation.errors.firstOrNull() ?: "Fix validation errors before applying."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, errorMessage = null) }
            try {
                repository.applyWorkoutPlan(
                    draft = draft,
                    applyProteinSuggestion = state.applyProteinSuggestion,
                    applyWaterSuggestion = state.applyWaterSuggestion
                )
                _uiState.update { it.copy(isApplying = false) }
                onApplied()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        errorMessage = e.message ?: "Failed to save workout plan."
                    )
                }
            }
        }
    }

    private fun updateDayExercises(cycleDay: Int, transform: (List<ExerciseDraft>) -> List<ExerciseDraft>) {
        _uiState.update { state ->
            val draft = state.activeDraft ?: return@update state
            val updated = draft.copy(
                days = draft.days.map { day ->
                    if (day.cycleDay == cycleDay && !day.isRestDay) {
                        day.copy(exercises = transform(day.exercises))
                    } else day
                }
            )
            state.copy(
                activeDraft = updated,
                validation = WorkoutPlanDraftValidator.validate(updated),
                errorMessage = null
            )
        }
    }

    companion object {
        fun factory(
            repository: GymOnboardingRepository,
            generatorService: WorkoutPlanGeneratorService
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                GymOnboardingViewModel(repository, generatorService) as T
        }
    }
}
