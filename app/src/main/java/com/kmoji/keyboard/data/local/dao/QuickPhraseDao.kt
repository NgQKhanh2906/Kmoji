package com.kmoji.keyboard.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickPhraseDao {

    @Query("SELECT * FROM quick_phrases ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<QuickPhraseEntity>>

    @Query("SELECT COUNT(*) FROM quick_phrases")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(phrase: QuickPhraseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(phrases: List<QuickPhraseEntity>)

    @Update
    suspend fun update(phrase: QuickPhraseEntity)

    @Query(
        "UPDATE quick_phrases SET sort_order = :sortOrder, updated_at = :updatedAt " +
            "WHERE id = :id"
    )
    suspend fun updateSortOrder(id: Long, sortOrder: Int, updatedAt: Long)

    @Query("DELETE FROM quick_phrases WHERE id = :id")
    suspend fun deleteById(id: Long)
}
