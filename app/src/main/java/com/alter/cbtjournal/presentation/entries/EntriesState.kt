package com.alter.cbtjournal.presentation.entries

import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry

data class EntriesState(
    val entries: List<JournalEntry> = emptyList(),
    val isLoading: Boolean = true,
    val selectedPhaseFilter: EntryPhase? = null
)
