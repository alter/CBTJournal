package com.alter.cbtjournal.domain.usecase

import com.alter.cbtjournal.domain.repository.JournalRepository
import com.alter.cbtjournal.domain.model.JournalEntry
import javax.inject.Inject

class UpdateEntryUseCase @Inject constructor(
    private val repository: JournalRepository
) {
    suspend operator fun invoke(entry: JournalEntry) {
        repository.updateEntry(entry.copy(updatedAt = System.currentTimeMillis()))
    }
}
