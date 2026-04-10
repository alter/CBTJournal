package com.alter.cbtjournal.domain.repository

import com.alter.cbtjournal.domain.model.JournalEntry
import kotlinx.coroutines.flow.Flow

interface JournalRepository {
    fun getAllEntries(): Flow<List<JournalEntry>>
    fun getEntriesByPhase(phase: String): Flow<List<JournalEntry>>
    suspend fun getEntryById(id: Long): JournalEntry?
    suspend fun getAllEntryIds(): List<Long>
    suspend fun createEntry(entry: JournalEntry): Long
    suspend fun updateEntry(entry: JournalEntry)
    suspend fun deleteEntry(id: Long)
    suspend fun getEntriesByDateRange(startDate: Long, endDate: Long): List<JournalEntry>
}
