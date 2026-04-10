package com.alter.cbtjournal.domain.usecase

import com.alter.cbtjournal.domain.model.EntryPhase
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.JournalRepository
import javax.inject.Inject

class CreateEntryFromDictationUseCase @Inject constructor(
    private val repository: JournalRepository
) {
    suspend operator fun invoke(structuredEntry: JournalEntry): Long {
        val now = System.currentTimeMillis()
        return repository.createEntry(
            structuredEntry.copy(
                createdAt = now,
                updatedAt = now,
                phase = when {
                    structuredEntry.phase == EntryPhase.DRAFT -> EntryPhase.DRAFT
                    structuredEntry.situation.isNotBlank() -> EntryPhase.PHASE_1_COMPLETE
                    else -> EntryPhase.DRAFT
                }
            )
        )
    }
}
