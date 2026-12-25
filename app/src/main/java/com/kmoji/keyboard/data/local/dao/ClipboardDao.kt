package com.kmoji.keyboard.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {

    @Query("SELECT * FROM clipboard_items ORDER BY is_pinned DESC, last_used_at DESC")
    fun observeAll(): Flow<List<ClipboardItemEntity>>

    @Query("SELECT * FROM clipboard_items WHERE content_hash = :contentHash LIMIT 1")
    suspend fun getByContentHash(contentHash: String): ClipboardItemEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: ClipboardItemEntity): Long

    @Query("UPDATE clipboard_items SET last_used_at = :lastUsedAt WHERE id = :id")
    suspend fun touchById(id: Long, lastUsedAt: Long)

    @Query("UPDATE clipboard_items SET is_pinned = :isPinned WHERE id = :id")
    suspend fun setPinned(id: Long, isPinned: Boolean)

    @Query("SELECT COUNT(*) FROM clipboard_items WHERE is_pinned = 1")
    suspend fun countPinned(): Int

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_items WHERE is_pinned = 0")
    suspend fun deleteAllUnpinned()

    @Query(
        "DELETE FROM clipboard_items WHERE is_pinned = 0 AND id NOT IN (" +
            "SELECT id FROM clipboard_items WHERE is_pinned = 0 " +
            "ORDER BY last_used_at DESC LIMIT :keepLimit)"
    )
    suspend fun trimUnpinnedClipboard(keepLimit: Int = 30)
}
