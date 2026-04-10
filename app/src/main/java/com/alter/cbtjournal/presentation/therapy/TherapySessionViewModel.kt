package com.alter.cbtjournal.presentation.therapy

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alter.cbtjournal.domain.model.ActionItem
import com.alter.cbtjournal.domain.model.CognitiveDistortion
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.TherapySession
import com.alter.cbtjournal.domain.usecase.GetEntryByIdUseCase
import com.alter.cbtjournal.domain.usecase.UpdateEntryUseCase
import com.alter.cbtjournal.presentation.navigation.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TherapySessionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getEntryById: GetEntryByIdUseCase,
    private val updateEntry: UpdateEntryUseCase
) : ViewModel() {

    private val route = savedStateHandle.toRoute<NavKey.TherapySession>()
    private val _state = MutableStateFlow(TherapySessionState())
    val state: StateFlow<TherapySessionState> = _state.asStateFlow()

    init {
        loadEntry()
    }

    fun onTherapistNotesChanged(text: String) = _state.update { it.copy(therapistNotes = text) }
    fun onRevisedThoughtsChanged(text: String) = _state.update { it.copy(revisedThoughts = text) }
    fun onBehavioralExperimentsChanged(text: String) = _state.update { it.copy(behavioralExperiments = text) }
    fun onKeyInsightsChanged(text: String) = _state.update { it.copy(keyInsights = text) }

    fun toggleDistortion(distortion: CognitiveDistortion) {
        _state.update { s ->
            val updated = s.selectedDistortions.toMutableSet()
            if (distortion in updated) updated.remove(distortion) else updated.add(distortion)
            s.copy(selectedDistortions = updated)
        }
    }

    fun addActionItem(description: String, dueDate: Long?) {
        _state.update { s ->
            s.copy(actionItems = s.actionItems + ActionItem(description = description, dueDate = dueDate))
        }
    }

    fun removeActionItem(index: Int) {
        _state.update { s ->
            s.copy(actionItems = s.actionItems.toMutableList().apply { removeAt(index) })
        }
    }

    fun toggleActionItemCompleted(index: Int) {
        _state.update { s ->
            val items = s.actionItems.toMutableList()
            items[index] = items[index].copy(isCompleted = !items[index].isCompleted)
            s.copy(actionItems = items)
        }
    }

    fun save() {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                val s = _state.value
                val entry = getEntryById(route.entryId)
                if (entry == null) {
                    _state.update { it.copy(error = "Запись не найдена") }
                    return@launch
                }
                val session = TherapySession(
                    id = entry.therapySession?.id ?: 0,
                    sessionDate = s.sessionDate,
                    therapistNotes = s.therapistNotes,
                    cognitiveDistortions = s.selectedDistortions.toList(),
                    revisedThoughts = s.revisedThoughts.ifBlank { null },
                    behavioralExperiments = s.behavioralExperiments.ifBlank { null },
                    keyInsights = s.keyInsights.ifBlank { null },
                    actionItems = s.actionItems
                )
                updateEntry(entry.copy(
                    phase = EntryPhase.PHASE_2_COMPLETE,
                    therapySession = session
                ))
                _state.update { it.copy(saved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Ошибка сохранения") }
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    fun onSavedConsumed() {
        _state.update { it.copy(saved = false) }
    }

    private fun loadEntry() {
        viewModelScope.launch {
            val entry = getEntryById(route.entryId)
            if (entry != null) {
                val session = entry.therapySession
                _state.update {
                    TherapySessionState(
                        isLoading = false,
                        entryId = entry.id,
                        sessionDate = session?.sessionDate ?: System.currentTimeMillis(),
                        therapistNotes = session?.therapistNotes ?: "",
                        selectedDistortions = session?.cognitiveDistortions?.toSet() ?: emptySet(),
                        revisedThoughts = session?.revisedThoughts ?: "",
                        behavioralExperiments = session?.behavioralExperiments ?: "",
                        keyInsights = session?.keyInsights ?: "",
                        actionItems = session?.actionItems ?: emptyList()
                    )
                }
            } else {
                _state.update { it.copy(isLoading = false) }
            }
        }
    }
}
