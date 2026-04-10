package com.alter.cbtjournal.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.alter.cbtjournal.data.local.db.entity.AutomaticThoughtEntity

@Dao
interface AutomaticThoughtDao {
    @Query("SELECT * FROM automatic_thoughts WHERE entryId = :entryId")
    suspend fun getThoughtsByEntryId(entryId: Long): List<AutomaticThoughtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThoughts(thoughts: List<AutomaticThoughtEntity>)

    @Update
    suspend fun updateThought(thought: AutomaticThoughtEntity)

    @Query("DELETE FROM automatic_thoughts WHERE entryId = :entryId")
    suspend fun deleteThoughtsByEntryId(entryId: Long)
}
