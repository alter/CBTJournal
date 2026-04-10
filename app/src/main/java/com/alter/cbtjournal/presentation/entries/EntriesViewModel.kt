package com.alter.cbtjournal.presentation.entries

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.usecase.DeleteEntryUseCase
import com.alter.cbtjournal.domain.usecase.GetEntriesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EntriesViewModel @Inject constructor(
    private val getEntries: GetEntriesUseCase,
    private val deleteEntry: DeleteEntryUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(EntriesState())
    val state: StateFlow<EntriesState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        loadEntries()
    }

    fun onPhaseFilterChanged(phase: EntryPhase?) {
        _state.update { it.copy(selectedPhaseFilter = phase) }
        loadEntries()
    }

    fun onDeleteEntry(id: Long) {
        viewModelScope.launch { deleteEntry(id) }
    }

    private fun loadEntries() {
        loadJob?.cancel()
        _state.update { it.copy(isLoading = true) }
        loadJob = viewModelScope.launch {
            val flow = _state.value.selectedPhaseFilter?.let { getEntries.byPhase(it.name) }
                ?: getEntries()
            flow.collectLatest { entries ->
                _state.update { it.copy(entries = entries, isLoading = false) }
            }
        }
    }
}
