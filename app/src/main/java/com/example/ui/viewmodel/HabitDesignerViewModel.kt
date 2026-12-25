package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.HabitDefinitionEntity
import com.example.data.local.HabitProgressEntity
import com.example.data.model.CustomHabitInput
import com.example.data.model.PresetHabitPlan
import com.example.data.repository.HabitChangeSnapshot
import com.example.data.repository.HabitDesignerRepository
import com.example.domain.DateUtil
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HabitDesignerUndoEvent(
    val message: String,
    val snapshot: HabitChangeSnapshot
)

class HabitDesignerViewModel(
    private val repository: HabitDesignerRepository
) : ViewModel() {
    val plans: List<PresetHabitPlan> = repository.presetPlans
    val habits: StateFlow<List<HabitDefinitionEntity>> = repository.allHabitsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val logs = repository.allHabitLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val progress: StateFlow<List<HabitProgressEntity>> = repository.allProgressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val taskDefinitions = repository.allTaskDefinitionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _today = MutableStateFlow(DateUtil.todayIso())
    val today: StateFlow<String> = _today.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages = _message.asSharedFlow()
    private val _undoEvents = MutableSharedFlow<HabitDesignerUndoEvent>(extraBufferCapacity = 1)
    val undoEvents = _undoEvents.asSharedFlow()

    fun applyPlan(plan: PresetHabitPlan, selectedIds: Set<String>, replaceExisting: Boolean) {
        perform {
            val result = repository.applyPlan(plan, selectedIds, replaceExisting)
            _message.emit(
                if (replaceExisting) {
                    "Plan applied. ${result.pausedTaskCount} other routine tasks paused."
                } else {
                    "Added ${result.addedHabitNames.size} habits to your routine."
                }
            )
        }
    }

    fun createOrUpdateCustomHabit(input: CustomHabitInput) = saveCustomHabit(input)

    fun saveCustomHabit(input: CustomHabitInput) {
        perform {
            repository.createOrUpdateCustomHabit(input)
            _message.emit(if (input.id == null) "Habit created." else "Habit updated.")
        }
    }

    fun setHabitStatus(habitId: Long, date: String, status: String) {
        perform { repository.setHabitStatus(habitId, date, status) }
    }

    fun saveNumericProgress(habitId: Long, date: String, amount: Double, note: String) {
        perform {
            repository.saveNumericProgress(habitId, date, amount, note)
            _message.emit("Progress saved.")
        }
    }

    fun setHabitActive(habitId: Long, active: Boolean, archive: Boolean = false) {
        perform {
            val snapshot = repository.setHabitActive(habitId, active, archive)
            when {
                archive -> _undoEvents.emit(HabitDesignerUndoEvent("\"${snapshot.habit.name}\" deleted.", snapshot))
                !active -> _undoEvents.emit(HabitDesignerUndoEvent("\"${snapshot.habit.name}\" paused.", snapshot))
                else -> _message.emit("\"${snapshot.habit.name}\" resumed.")
            }
        }
    }

    fun undoChange(event: HabitDesignerUndoEvent) {
        perform {
            repository.restoreHabit(event.snapshot)
            _message.emit("\"${event.snapshot.habit.name}\" restored.")
        }
    }

    fun undoArchive(event: HabitDesignerUndoEvent) = undoChange(event)

    fun dismissError() {
        _error.value = null
    }

    fun progressFor(habitId: Long, date: String): HabitProgressEntity? =
        progress.value.firstOrNull { it.habitId == habitId && it.scheduledDate == date }

    private fun perform(action: suspend () -> Unit) {
        viewModelScope.launch {
            if (_busy.value) return@launch
            _busy.value = true
            _error.value = null
            try {
                action()
            } catch (error: IllegalArgumentException) {
                _error.value = error.message ?: "Check the entered information and try again."
            } catch (error: IllegalStateException) {
                _error.value = error.message ?: "This habit could not be changed."
            } finally {
                _busy.value = false
            }
        }
    }

    companion object {
        fun factory(repository: HabitDesignerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HabitDesignerViewModel(repository) as T
            }
    }
}
