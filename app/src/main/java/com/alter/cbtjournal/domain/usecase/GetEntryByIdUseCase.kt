package com.alter.cbtjournal.domain.usecase

import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.JournalRepository
import javax.inject.Inject

class GetEntryByIdUseCase @Inject constructor(
    private val repository: JournalRepository
) {
    suspend operator fun invoke(id: Long): JournalEntry? = repository.getEntryById(id)
}
