package com.kmoji.keyboard.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "clipboard_items",
    indices = [
        Index(
            value = ["content_hash"],
            unique = true,
            name = "idx_clipboard_content_hash"
        ),
        Index(
            value = ["is_pinned", "last_used_at"],
            name = "idx_clipboard_pinned_time"
        )
    ]
)
data class ClipboardItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "content_hash")
    val contentHash: String,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long
)
