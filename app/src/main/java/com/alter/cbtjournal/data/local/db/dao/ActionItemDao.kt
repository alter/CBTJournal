package com.alter.cbtjournal.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.alter.cbtjournal.data.local.db.entity.ActionItemEntity

@Dao
interface ActionItemDao {
    @Query("SELECT * FROM action_items WHERE sessionId = :sessionId")
    suspend fun getActionItemsBySessionId(sessionId: Long): List<ActionItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActionItems(items: List<ActionItemEntity>)

    @Update
    suspend fun updateActionItem(item: ActionItemEntity)

    @Query("DELETE FROM action_items WHERE sessionId = :sessionId")
    suspend fun deleteActionItemsBySessionId(sessionId: Long)
}
