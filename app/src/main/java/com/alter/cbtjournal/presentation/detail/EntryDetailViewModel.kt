package com.alter.cbtjournal.presentation.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alter.cbtjournal.domain.usecase.DeleteEntryUseCase
import com.alter.cbtjournal.domain.usecase.GetEntryByIdUseCase
import com.alter.cbtjournal.domain.repository.JournalRepository
import com.alter.cbtjournal.presentation.navigation.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EntryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getEntryById: GetEntryByIdUseCase,
    private val deleteEntry: DeleteEntryUseCase,
    private val repository: JournalRepository
) : ViewModel() {

    private val route = savedStateHandle.toRoute<NavKey.EntryDetail>()
    private val _state = MutableStateFlow(EntryDetailState())
    val state: StateFlow<EntryDetailState> = _state.asStateFlow()

    init {
        loadEntry(route.entryId)
        loadAllIds()
    }

    fun navigateToPrevious(): Long? {
        val s = _state.value
        if (!s.hasPrevious) return null
        val prevId = s.allEntryIds[s.currentIndex - 1]
        loadEntry(prevId)
        return prevId
    }

    fun navigateToNext(): Long? {
        val s = _state.value
        if (!s.hasNext) return null
        val nextId = s.allEntryIds[s.currentIndex + 1]
        loadEntry(nextId)
        return nextId
    }

    fun onDelete() {
        val id = _state.value.entry?.id ?: return
        viewModelScope.launch {
            deleteEntry(id)
            _state.update { it.copy(deleted = true) }
        }
    }

    fun onDeletedConsumed() {
        _state.update { it.copy(deleted = false) }
    }

    private fun loadEntry(id: Long) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val entry = getEntryById(id)
            _state.update { state ->
                val currentIndex = if (state.allEntryIds.isNotEmpty()) state.allEntryIds.indexOf(id) else state.currentIndex
                state.copy(entry = entry, isLoading = false, currentIndex = currentIndex)
            }
        }
    }

    private fun loadAllIds() {
        viewModelScope.launch {
            val ids = repository.getAllEntryIds()
            _state.update { state ->
                val currentEntryId = state.entry?.id ?: route.entryId
                val idx = ids.indexOf(currentEntryId)
                state.copy(allEntryIds = ids, currentIndex = idx)
            }
        }
    }
}
