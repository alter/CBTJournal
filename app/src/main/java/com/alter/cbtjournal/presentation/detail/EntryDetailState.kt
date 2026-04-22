package com.alter.cbtjournal.presentation.detail

import com.alter.cbtjournal.domain.model.JournalEntry

data class EntryDetailState(
    val entry: JournalEntry? = null,
    val isLoading: Boolean = true,
    val allEntryIds: List<Long> = emptyList(),
    val currentIndex: Int = -1,
    val deleted: Boolean = false,
    val isLlmReady: Boolean = false,
    val isAnalyzing: Boolean = false,
    val analyzeError: String? = null,
    val analyzeDebugDump: String? = null
) {
    val hasPrevious: Boolean get() = currentIndex > 0 && currentIndex <= allEntryIds.lastIndex
    val hasNext: Boolean get() = currentIndex >= 0 && currentIndex < allEntryIds.lastIndex
}
