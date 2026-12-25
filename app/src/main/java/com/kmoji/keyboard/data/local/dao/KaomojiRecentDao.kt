package com.kmoji.keyboard.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.kmoji.keyboard.data.local.entity.KaomojiRecentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KaomojiRecentDao {

    @Query("SELECT * FROM kaomoji_recents ORDER BY last_used_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 24): Flow<List<KaomojiRecentEntity>>

    @Query(
        "INSERT INTO kaomoji_recents (kaomoji_text, category, last_used_at, use_count) " +
            "VALUES (:kaomojiText, :category, :nowMs, 1) " +
            "ON CONFLICT(kaomoji_text) DO UPDATE SET " +
            "category = excluded.category, last_used_at = excluded.last_used_at, " +
            "use_count = use_count + 1"
    )
    suspend fun upsertRecent(kaomojiText: String, category: String, nowMs: Long)

    @Query(
        "DELETE FROM kaomoji_recents WHERE kaomoji_text NOT IN (" +
            "SELECT kaomoji_text FROM kaomoji_recents " +
            "ORDER BY last_used_at DESC LIMIT :keepLimit)"
    )
    suspend fun trimRecent(keepLimit: Int = 24)

    @Query("DELETE FROM kaomoji_recents")
    suspend fun clearAll()
}
