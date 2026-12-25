package com.kmoji.keyboard.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "stickers",
    foreignKeys = [
        ForeignKey(
            entity = StickerPackEntity::class,
            parentColumns = ["pack_id"],
            childColumns = ["pack_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["pack_id", "position", "created_at"],
            name = "idx_stickers_pack_pos"
        ),
        Index(
            value = ["is_favorite", "created_at"],
            name = "idx_stickers_favorite"
        ),
        Index(
            value = ["file_sha256"],
            name = "idx_stickers_sha256"
        )
    ]
)
data class StickerEntity(
    @PrimaryKey
    @ColumnInfo(name = "sticker_id")
    val stickerId: String,
    @ColumnInfo(name = "pack_id")
    val packId: String,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    @ColumnInfo(name = "file_sha256")
    val fileSha256: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String = "image/webp",
    @ColumnInfo(name = "width")
    val width: Int = 512,
    @ColumnInfo(name = "height")
    val height: Int = 512,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long = 0L,
    @ColumnInfo(name = "tags_raw")
    val tagsRaw: String = "",
    @ColumnInfo(name = "tags_normalized")
    val tagsNormalized: String = "",
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "position")
    val position: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
