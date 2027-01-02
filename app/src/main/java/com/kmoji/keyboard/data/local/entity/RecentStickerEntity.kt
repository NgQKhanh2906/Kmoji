package com.kmoji.keyboard.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recent_stickers",
    foreignKeys = [
        ForeignKey(
            entity = StickerEntity::class,
            parentColumns = ["sticker_id"],
            childColumns = ["sticker_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["last_used_at"],
            name = "idx_recent_last_used"
        )
    ]
)
data class RecentStickerEntity(
    @PrimaryKey
    @ColumnInfo(name = "sticker_id")
    val stickerId: String,
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long,
    @ColumnInfo(name = "use_count")
    val useCount: Int = 1
)
