package com.kmoji.keyboard.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "kaomoji_recents",
    indices = [
        Index(
            value = ["last_used_at"],
            name = "idx_kaomoji_last_used"
        )
    ]
)
data class KaomojiRecentEntity(
    @PrimaryKey
    @ColumnInfo(name = "kaomoji_text")
    val kaomojiText: String,
    @ColumnInfo(name = "category")
    val category: String = "decor",
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long,
    @ColumnInfo(name = "use_count")
    val useCount: Int = 1
)
