package com.kmoji.keyboard.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions

@Fts4(
    contentEntity = StickerEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61
)
@Entity(tableName = "stickers_fts")
data class StickerFtsEntity(
    @ColumnInfo(name = "tags_raw")
    val tagsRaw: String,
    @ColumnInfo(name = "tags_normalized")
    val tagsNormalized: String
)
