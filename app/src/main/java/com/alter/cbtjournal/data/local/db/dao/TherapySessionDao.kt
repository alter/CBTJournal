package com.alter.cbtjournal.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.alter.cbtjournal.data.local.db.entity.TherapySessionEntity

@Dao
interface TherapySessionDao {
    @Query("SELECT * FROM therapy_sessions WHERE entryId = :entryId")
    suspend fun getSessionByEntryId(entryId: Long): TherapySessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: TherapySessionEntity): Long

    @Update
    suspend fun updateSession(session: TherapySessionEntity)

    @Query("DELETE FROM therapy_sessions WHERE entryId = :entryId")
    suspend fun deleteSessionByEntryId(entryId: Long)
}
