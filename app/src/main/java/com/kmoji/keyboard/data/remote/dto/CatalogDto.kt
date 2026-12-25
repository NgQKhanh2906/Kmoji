package com.kmoji.keyboard.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CatalogDto(
    @SerialName("schema_version")
    val schemaVersion: Int,
    @SerialName("catalog_version")
    val catalogVersion: Long,
    @SerialName("updated_at")
    val updatedAt: String,
    @SerialName("categories")
    val categories: List<CatalogCategoryDto> = emptyList(),
    @SerialName("packs")
    val packs: List<CatalogPackDto> = emptyList()
)

@Serializable
data class CatalogCategoryDto(
    @SerialName("id")
    val id: String,
    @SerialName("label")
    val label: String
)

@Serializable
data class CatalogPackDto(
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
    @SerialName("sticker_count")
    val stickerCount: Int = 0,
    @SerialName("size_bytes")
    val sizeBytes: Long = 0L,
    @SerialName("sha256")
    val sha256: String,
    @SerialName("cover_url")
    val coverUrl: String,
    @SerialName("manifest_url")
    val manifestUrl: String,
    @SerialName("download_url")
    val downloadUrl: String,
    @SerialName("preview_urls")
    val previewUrls: List<String> = emptyList(),
    @SerialName("sample_tags")
    val sampleTags: List<String> = emptyList()
)
