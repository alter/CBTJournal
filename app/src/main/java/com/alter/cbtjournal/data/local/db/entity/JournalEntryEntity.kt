package com.alter.cbtjournal.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val situationDate: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val situation: String,
    val rawDictation: String = "",
    val phase: String = "DRAFT",
    val evidenceFor: String = "[]",
    val evidenceAgainst: String = "[]",
    val alternativeThoughts: String = "[]",
    val outcomeEmotions: String = "[]",
    val outcomeNotes: String? = null
)
