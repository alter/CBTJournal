package com.alter.cbtjournal.domain.usecase

import android.net.Uri
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.ExportRepository
import javax.inject.Inject

class ExportEntriesUseCase @Inject constructor(
    private val exportRepository: ExportRepository
) {
    suspend fun toJson(entries: List<JournalEntry>, uri: Uri) =
        exportRepository.exportToJson(entries, uri)

    suspend fun toCsv(entries: List<JournalEntry>, uri: Uri) =
        exportRepository.exportToCsv(entries, uri)
}
