package com.kmoji.keyboard.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PackManifestDto(
    @SerialName("schema_version")
    val schemaVersion: Int,
    @SerialName("pack_id")
    val packId: String,
    @SerialName("name")
    val name: String,
    @SerialName("author")
    val author: String = "",
    @SerialName("license")
    val license: String = "CC0",
    @SerialName("attribution_url")
    val attributionUrl: String = "",
    @SerialName("category")
    val category: String = "custom",
    @SerialName("version")
    val version: Int = 1,
    @SerialName("cover_file")
    val coverFile: String = "cover.webp",
    @SerialName("stickers")
    val stickers: List<PackStickerDto> = emptyList()
)

@Serializable
data class PackStickerDto(
    @SerialName("sticker_id")
    val stickerId: String,
    @SerialName("file")
    val file: String,
    @SerialName("sha256")
    val sha256: String,
    @SerialName("mime_type")
    val mimeType: String = "image/webp",
    @SerialName("width")
    val width: Int = 512,
    @SerialName("height")
    val height: Int = 512,
    @SerialName("size_bytes")
    val sizeBytes: Long = 0L,
    @SerialName("position")
    val position: Int = 0,
    @SerialName("tags")
    val tags: List<String> = emptyList()
)
