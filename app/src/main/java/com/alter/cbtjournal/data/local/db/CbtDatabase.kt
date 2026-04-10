package com.alter.cbtjournal.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.alter.cbtjournal.data.local.db.dao.ActionItemDao
import com.alter.cbtjournal.data.local.db.dao.AutomaticThoughtDao
import com.alter.cbtjournal.data.local.db.dao.EmotionDao
import com.alter.cbtjournal.data.local.db.dao.JournalEntryDao
import com.alter.cbtjournal.data.local.db.dao.TherapySessionDao
import com.alter.cbtjournal.data.local.db.entity.ActionItemEntity
import com.alter.cbtjournal.data.local.db.entity.AutomaticThoughtEntity
import com.alter.cbtjournal.data.local.db.entity.EmotionEntity
import com.alter.cbtjournal.data.local.db.entity.JournalEntryEntity
import com.alter.cbtjournal.data.local.db.entity.TherapySessionEntity

@Database(
    entities = [
        JournalEntryEntity::class,
        EmotionEntity::class,
        AutomaticThoughtEntity::class,
        TherapySessionEntity::class,
        ActionItemEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class CbtDatabase : RoomDatabase() {
    abstract fun journalEntryDao(): JournalEntryDao
    abstract fun emotionDao(): EmotionDao
    abstract fun automaticThoughtDao(): AutomaticThoughtDao
    abstract fun therapySessionDao(): TherapySessionDao
    abstract fun actionItemDao(): ActionItemDao
}
