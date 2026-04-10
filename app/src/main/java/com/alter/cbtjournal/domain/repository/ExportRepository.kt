package com.alter.cbtjournal.domain.repository

import android.net.Uri
import com.alter.cbtjournal.domain.model.JournalEntry

interface ExportRepository {
    suspend fun exportToJson(entries: List<JournalEntry>, uri: Uri)
    suspend fun exportToCsv(entries: List<JournalEntry>, uri: Uri)
}
