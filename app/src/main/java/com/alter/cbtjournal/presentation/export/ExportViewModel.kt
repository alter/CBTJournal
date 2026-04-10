package com.alter.cbtjournal.presentation.export

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.JournalRepository
import com.alter.cbtjournal.domain.usecase.ExportEntriesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExportState(
    val isExporting: Boolean = false,
    val exported: Boolean = false,
    val error: String? = null,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val entryCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExportViewModel @Inject constructor(
    private val repository: JournalRepository,
    private val exportEntries: ExportEntriesUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ExportState())
    val state: StateFlow<ExportState> = _state.asStateFlow()

    private val _dateRange = MutableStateFlow<Pair<Long, Long>?>(null)

    private val _entriesToExport = MutableStateFlow<List<JournalEntry>>(emptyList())

    init {
        _dateRange
            .flatMapLatest { range ->
                if (range == null) {
                    repository.getAllEntries()
                } else {
                    flow { emit(repository.getEntriesByDateRange(range.first, range.second)) }
                }
            }
            .onEach { entries ->
                _entriesToExport.value = entries
                _state.update { it.copy(entryCount = entries.size) }
            }
            .launchIn(viewModelScope)
    }

    fun setDateRange(start: Long?, end: Long?) {
        _state.update { it.copy(startDate = start, endDate = end) }
        _dateRange.value = if (start != null && end != null) Pair(start, end) else null
    }

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, error = null, exported = false) }
            try {
                val entries = _entriesToExport.value
                exportEntries.toJson(entries, uri)
                _state.update { it.copy(isExporting = false, exported = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isExporting = false, error = e.message) }
            }
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isExporting = true, error = null, exported = false) }
            try {
                val entries = _entriesToExport.value
                exportEntries.toCsv(entries, uri)
                _state.update { it.copy(isExporting = false, exported = true) }
            } catch (e: Exception) {
                _state.update { it.copy(isExporting = false, error = e.message) }
            }
        }
    }
}
