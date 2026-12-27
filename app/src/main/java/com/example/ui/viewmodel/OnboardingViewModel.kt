package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.BuiltInRoutineDrafts
import com.example.data.ai.DraftTask
import com.example.data.ai.RoutineDraft
import com.example.data.ai.RoutineDraftValidationResult
import com.example.data.ai.RoutineDraftValidator
import com.example.data.ai.RoutineGeneratorService
import com.example.data.ai.RoutineIntakeRequest
import com.example.data.ai.RoutineSection
import com.example.data.ai.RoutineTimeUtils
import com.example.data.repository.OnboardingApplyConfig
import com.example.data.repository.OnboardingApplyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val userName: String = "",
    val dayEndMinutes: Int = 1410,
    val intake: RoutineIntakeRequest = RoutineIntakeRequest(),
    val activeDraft: RoutineDraft? = null,
    val validation: RoutineDraftValidationResult = RoutineDraftValidationResult(isValid = true),
    val isGenerating: Boolean = false,
    val isApplying: Boolean = false,
    val errorMessage: String? = null,
    val isRemoteAiConfigured: Boolean = false
)

class OnboardingViewModel(
    private val applyRepository: OnboardingApplyRepository,
    private val generatorService: RoutineGeneratorService
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(isRemoteAiConfigured = generatorService.isRemoteConfigured)
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updateUserName(name: String) {
        _uiState.update {
            it.copy(
                userName = name,
                intake = it.intake.copy(userName = name)
            )
        }
    }

    fun updateIntake(transform: (RoutineIntakeRequest) -> RoutineIntakeRequest) {
        _uiState.update { state ->
            val next = transform(state.intake)
            state.copy(
                userName = next.userName,
                intake = next,
                errorMessage = null
            )
        }
    }

    fun loadDefault26Draft() {
        val draft = BuiltInRoutineDrafts.default26()
        _uiState.update {
            it.copy(
                activeDraft = draft,
                validation = RoutineDraftValidator.validate(draft),
                errorMessage = null
            )
        }
    }

    fun loadStarterLightDraft() {
        val draft = BuiltInRoutineDrafts.starterLight()
        _uiState.update {
            it.copy(
                activeDraft = draft,
                validation = RoutineDraftValidator.validate(draft),
                errorMessage = null
            )
        }
    }

    fun generateAiDraft(onReady: () -> Unit) {
        val request = _uiState.value.intake.copy(userName = _uiState.value.userName.trim())
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val result = generatorService.generateRoutine(request)
                val validation = RoutineDraftValidator.validate(result.draft)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        activeDraft = result.draft,
                        validation = validation
                    )
                }
                onReady()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.message ?: "Could not generate a routine draft. Try again."
                    )
                }
            }
        }
    }

    fun toggleTaskEnabled(taskId: String) {
        updateDraftTasks { tasks ->
            tasks.map { if (it.id == taskId) it.copy(enabled = !it.enabled) else it }
        }
    }

    fun updateTaskTime(taskId: String, minutesOfDay: Int?) {
        val formatted = RoutineTimeUtils.formatMinutes(minutesOfDay)
        updateDraftTasks { tasks ->
            tasks.map { if (it.id == taskId) it.copy(startTime = formatted) else it }
        }
    }

    fun updateTaskSection(taskId: String, section: RoutineSection) {
        updateDraftTasks { tasks ->
            tasks.map { if (it.id == taskId) it.copy(section = section) else it }
        }
    }

    fun updateTaskReminderLead(taskId: String, leadMinutes: Int) {
        updateDraftTasks { tasks ->
            tasks.map { if (it.id == taskId) it.copy(reminderLeadMinutes = leadMinutes.coerceIn(0, 120)) else it }
        }
    }

    fun updateTaskTitleAndDuration(taskId: String, title: String, durationMinutes: Int) {
        updateDraftTasks { tasks ->
            tasks.map {
                if (it.id == taskId) {
                    it.copy(title = title.trim(), durationMinutes = durationMinutes.coerceIn(0, 720))
                } else it
            }
        }
    }

    fun addCustomDraftTask(
        title: String,
        section: RoutineSection,
        startTimeMinutes: Int?,
        durationMinutes: Int
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val newTask = DraftTask(
            id = "custom_${System.currentTimeMillis()}",
            title = trimmed,
            section = section,
            startTime = RoutineTimeUtils.formatMinutes(startTimeMinutes),
            durationMinutes = durationMinutes.coerceIn(0, 720),
            priority = "MEDIUM",
            iconName = "check_circle",
            enabled = true
        )
        updateDraftTasks { it + newTask }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun applyCurrentDraft(onCompleted: () -> Unit = {}) {
        val state = _uiState.value
        val draft = state.activeDraft ?: return
        val validation = RoutineDraftValidator.validate(draft)
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    validation = validation,
                    errorMessage = validation.errors.firstOrNull() ?: "Please fix the highlighted issues."
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isApplying = true, errorMessage = null) }
            try {
                applyRepository.applyRoutineDraft(
                    draft = draft,
                    config = OnboardingApplyConfig(
                        userName = state.userName.ifBlank { state.intake.userName },
                        dayEndMinutes = state.dayEndMinutes,
                        waterTargetMl = state.intake.waterTargetMl,
                        proteinTargetGrams = state.intake.proteinTargetGrams
                    )
                )
                _uiState.update { it.copy(isApplying = false) }
                onCompleted()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isApplying = false,
                        errorMessage = e.message ?: "Failed to apply routine. Please try again."
                    )
                }
            }
        }
    }

    private fun updateDraftTasks(transform: (List<DraftTask>) -> List<DraftTask>) {
        _uiState.update { state ->
            val current = state.activeDraft ?: return@update state
            val updated = current.copy(tasks = transform(current.tasks))
            state.copy(
                activeDraft = updated,
                validation = RoutineDraftValidator.validate(updated),
                errorMessage = null
            )
        }
    }

    companion object {
        fun factory(
            applyRepository: OnboardingApplyRepository,
            generatorService: RoutineGeneratorService
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                OnboardingViewModel(applyRepository, generatorService) as T
        }
    }
}
