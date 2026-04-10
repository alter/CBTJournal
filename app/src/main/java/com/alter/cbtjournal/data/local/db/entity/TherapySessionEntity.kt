package com.alter.cbtjournal.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "therapy_sessions",
    foreignKeys = [ForeignKey(
        entity = JournalEntryEntity::class,
        parentColumns = ["id"],
        childColumns = ["entryId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["entryId"], unique = true)]
)
data class TherapySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val sessionDate: Long,
    val therapistNotes: String = "",
    val cognitiveDistortions: String = "[]",
    val revisedThoughts: String? = null,
    val behavioralExperiments: String? = null,
    val keyInsights: String? = null
)
