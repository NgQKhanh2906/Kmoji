package com.kmoji.keyboard.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sticker_packs",
    indices = [
        Index(
            value = ["is_visible_on_keyboard", "sort_order"],
            name = "idx_packs_visible_sort"
        )
    ]
)
data class StickerPackEntity(
    @PrimaryKey
    @ColumnInfo(name = "pack_id")
    val packId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "author")
    val author: String = "",
    @ColumnInfo(name = "license")
    val license: String = "CC0",
    @ColumnInfo(name = "attribution_url")
    val attributionUrl: String = "",
    @ColumnInfo(name = "category")
    val category: String = "custom",
    @ColumnInfo(name = "source_type")
    val sourceType: String = "CUSTOM",
    @ColumnInfo(name = "version")
    val version: Int = 1,
    @ColumnInfo(name = "cover_path")
    val coverPath: String = "",
    @ColumnInfo(name = "is_visible_on_keyboard")
    val isVisibleOnKeyboard: Boolean = true,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "sticker_count")
    val stickerCount: Int = 0,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long = 0L,
    @ColumnInfo(name = "sha256")
    val sha256: String? = null,
    @ColumnInfo(name = "installed_at")
    val installedAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
