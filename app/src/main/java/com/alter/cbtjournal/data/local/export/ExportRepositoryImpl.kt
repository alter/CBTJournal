package com.alter.cbtjournal.data.local.export

import android.content.Context
import android.net.Uri
import com.alter.cbtjournal.domain.model.JournalEntry
import com.alter.cbtjournal.domain.repository.ExportRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : ExportRepository {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    override suspend fun exportToJson(entries: List<JournalEntry>, uri: Uri): Unit = withContext(Dispatchers.IO) {
        val exportData = entries.map { entry ->
            ExportEntry(
                id = entry.id,
                situationDate = entry.situationDate,
                createdAt = entry.createdAt,
                situation = entry.situation,
                phase = entry.phase.name,
                emotions = entry.emotions.map { "${it.name}:${it.intensityBefore}" },
                thoughts = entry.automaticThoughts.map {
                    "${if (it.isHotThought) "[HOT] " else ""}${it.text} (${it.beliefRatingBefore}%)"
                },
                evidenceFor = entry.evidenceFor,
                evidenceAgainst = entry.evidenceAgainst,
                alternativeThoughts = entry.alternativeThoughts.map { "${it.text} (${it.beliefRating}%)" },
                outcomeNotes = entry.outcomeNotes
            )
        }
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw java.io.IOException("Cannot open output stream")
        stream.use { output ->
            output.write(json.encodeToString(exportData).toByteArray())
        }
    }

    override suspend fun exportToCsv(entries: List<JournalEntry>, uri: Uri): Unit = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: throw java.io.IOException("Cannot open output stream")
        stream.use { output ->
            output.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            val header = "ID,Дата,Ситуация,Фаза,Эмоции,Мысли,За,Против,Альтернативы,Заметки\n"
            output.write(header.toByteArray())
            entries.forEach { entry ->
                val line = listOf(
                    entry.id.toString(),
                    entry.situationDate.toString(),
                    entry.situation.csvEscape(),
                    entry.phase.name,
                    entry.emotions.joinToString("; ") { "${it.name}:${it.intensityBefore}%" }.csvEscape(),
                    entry.automaticThoughts.joinToString("; ") { it.text }.csvEscape(),
                    entry.evidenceFor.joinToString("; ").csvEscape(),
                    entry.evidenceAgainst.joinToString("; ").csvEscape(),
                    entry.alternativeThoughts.joinToString("; ") { it.text }.csvEscape(),
                    (entry.outcomeNotes ?: "").csvEscape()
                ).joinToString(",") + "\n"
                output.write(line.toByteArray())
            }
        }
    }

    private fun String.csvEscape(): String =
        if (contains(",") || contains("\"") || contains("\n"))
            "\"${replace("\"", "\"\"")}\""
        else this

    @Serializable
    private data class ExportEntry(
        val id: Long,
        val situationDate: Long,
        val createdAt: Long,
        val situation: String,
        val phase: String,
        val emotions: List<String>,
        val thoughts: List<String>,
        val evidenceFor: List<String>,
        val evidenceAgainst: List<String>,
        val alternativeThoughts: List<String>,
        val outcomeNotes: String?
    )
}
