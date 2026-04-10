package com.alter.cbtjournal.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.alter.cbtjournal.data.local.db.entity.EmotionEntity

@Dao
interface EmotionDao {
    @Query("SELECT * FROM emotions WHERE entryId = :entryId")
    suspend fun getEmotionsByEntryId(entryId: Long): List<EmotionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmotions(emotions: List<EmotionEntity>)

    @Update
    suspend fun updateEmotion(emotion: EmotionEntity)

    @Query("DELETE FROM emotions WHERE entryId = :entryId")
    suspend fun deleteEmotionsByEntryId(entryId: Long)
}
