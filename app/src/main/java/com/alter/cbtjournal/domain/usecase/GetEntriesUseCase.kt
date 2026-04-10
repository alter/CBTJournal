package com.alter.cbtjournal.domain.usecase

import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.JournalRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetEntriesUseCase @Inject constructor(
    private val repository: JournalRepository
) {
    operator fun invoke(): Flow<List<JournalEntry>> = repository.getAllEntries()

    fun byPhase(phase: String): Flow<List<JournalEntry>> = repository.getEntriesByPhase(phase)
}
