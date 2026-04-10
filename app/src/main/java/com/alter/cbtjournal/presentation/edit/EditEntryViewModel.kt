package com.alter.cbtjournal.presentation.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alter.cbtjournal.domain.model.AlternativeThought
import com.alter.cbtjournal.domain.model.AutomaticThought
import com.alter.cbtjournal.domain.model.Emotion
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.usecase.CreateEntryFromDictationUseCase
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
class EditEntryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getEntryById: GetEntryByIdUseCase,
    private val updateEntry: UpdateEntryUseCase,
    private val createEntry: CreateEntryFromDictationUseCase
) : ViewModel() {

    private val route = savedStateHandle.toRoute<NavKey.EditEntry>()
    private val _state = MutableStateFlow(EditEntryState())
    val state: StateFlow<EditEntryState> = _state.asStateFlow()

    init {
        route.entryId?.let { loadEntry(it) } ?: _state.update { it.copy(isLoading = false) }
    }

    fun onSituationChanged(text: String) = _state.update { it.copy(situation = text) }
    fun onOutcomeNotesChanged(text: String) = _state.update { it.copy(outcomeNotes = text) }

    fun onAddEmotion(name: String, intensity: Int) {
        _state.update { s -> s.copy(emotions = s.emotions + Emotion(name = name, intensityBefore = intensity)) }
    }

    fun onRemoveEmotion(index: Int) {
        _state.update { s -> s.copy(emotions = s.emotions.toMutableList().apply { removeAt(index) }) }
    }

    fun onAddThought(text: String, isHot: Boolean, beliefRating: Int) {
        val thought = AutomaticThought(text = text, isHotThought = isHot, beliefRatingBefore = beliefRating)
        _state.update { s -> s.copy(automaticThoughts = s.automaticThoughts + thought) }
    }

    fun onRemoveThought(index: Int) {
        _state.update { s -> s.copy(automaticThoughts = s.automaticThoughts.toMutableList().apply { removeAt(index) }) }
    }

    fun onAddEvidenceFor(text: String) {
        _state.update { s -> s.copy(evidenceFor = s.evidenceFor + text) }
    }

    fun onRemoveEvidenceFor(index: Int) {
        _state.update { s -> s.copy(evidenceFor = s.evidenceFor.toMutableList().apply { removeAt(index) }) }
    }

    fun onAddEvidenceAgainst(text: String) {
        _state.update { s -> s.copy(evidenceAgainst = s.evidenceAgainst + text) }
    }

    fun onRemoveEvidenceAgainst(index: Int) {
        _state.update { s -> s.copy(evidenceAgainst = s.evidenceAgainst.toMutableList().apply { removeAt(index) }) }
    }

    fun onAddAlternativeThought(text: String, beliefRating: Int) {
        _state.update { s ->
            s.copy(alternativeThoughts = s.alternativeThoughts + AlternativeThought(text, beliefRating))
        }
    }

    fun onRemoveAlternativeThought(index: Int) {
        _state.update { s ->
            s.copy(alternativeThoughts = s.alternativeThoughts.toMutableList().apply { removeAt(index) })
        }
    }

    fun save() {
        if (_state.value.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                val s = _state.value
                if (s.entryId != null) {
                    val existing = getEntryById(s.entryId)
                    val entry = JournalEntry(
                        id = s.entryId,
                        situationDate = s.situationDate,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                        updatedAt = 0,
                        situation = s.situation,
                        rawDictation = s.rawDictation,
                        phase = existing?.phase ?: if (s.situation.isNotBlank()) EntryPhase.PHASE_1_COMPLETE else EntryPhase.DRAFT,
                        emotions = s.emotions,
                        automaticThoughts = s.automaticThoughts,
                        evidenceFor = s.evidenceFor,
                        evidenceAgainst = s.evidenceAgainst,
                        alternativeThoughts = s.alternativeThoughts,
                        outcomeEmotions = existing?.outcomeEmotions ?: emptyList(),
                        outcomeNotes = s.outcomeNotes,
                        therapySession = existing?.therapySession
                    )
                    updateEntry(entry)
                } else {
                    val entry = JournalEntry(
                        id = 0,
                        situationDate = s.situationDate,
                        createdAt = 0,
                        updatedAt = 0,
                        situation = s.situation,
                        rawDictation = s.rawDictation,
                        phase = if (s.situation.isNotBlank()) EntryPhase.PHASE_1_COMPLETE else EntryPhase.DRAFT,
                        emotions = s.emotions,
                        automaticThoughts = s.automaticThoughts,
                        evidenceFor = s.evidenceFor,
                        evidenceAgainst = s.evidenceAgainst,
                        alternativeThoughts = s.alternativeThoughts,
                        outcomeNotes = s.outcomeNotes
                    )
                    createEntry(entry)
                }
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

    private fun loadEntry(id: Long) {
        viewModelScope.launch {
            val entry = getEntryById(id)
            if (entry != null) {
                _state.update {
                    EditEntryState(
                        isLoading = false,
                        entryId = entry.id,
                        situationDate = entry.situationDate,
                        situation = entry.situation,
                        rawDictation = entry.rawDictation,
                        phase = entry.phase,
                        emotions = entry.emotions,
                        automaticThoughts = entry.automaticThoughts,
                        evidenceFor = entry.evidenceFor,
                        evidenceAgainst = entry.evidenceAgainst,
                        alternativeThoughts = entry.alternativeThoughts,
                        outcomeNotes = entry.outcomeNotes
                    )
                }
            } else {
                _state.update { it.copy(isLoading = false) }
            }
        }
    }
}
