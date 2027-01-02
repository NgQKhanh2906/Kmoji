package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.entity.CatalogCacheEntity
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import com.kmoji.keyboard.data.local.entity.KaomojiRecentEntity
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.local.entity.RecentStickerEntity
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerFtsEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import org.junit.Test
import java.io.File

class EntitiesCompilationTest {

    // Room annotations (@Entity, @Fts4, @ForeignKey, @Index, @ColumnInfo) use RetentionPolicy.CLASS
    // in androidx.room:room-common 2.6.1, so they are inspected from source like ManifestSecurityTest.
    private fun readEntitySource(fileName: String): String {
        val relativePath = "java/com/kmoji/keyboard/data/local/entity/$fileName"
        val candidates = listOf(
            File("src/main/$relativePath"),
            File("app/src/main/$relativePath")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate src/main/$relativePath from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun stickerPackEntityHasExpectedDefaultsAndSchemaAnnotations() {
        val pack = StickerPackEntity(
            packId = "custom_default",
            name = "Cua toi",
            installedAt = 1000L,
            updatedAt = 2000L
        )
        assertThat(pack.author).isEmpty()
        assertThat(pack.license).isEqualTo("CC0")
        assertThat(pack.attributionUrl).isEmpty()
        assertThat(pack.category).isEqualTo("custom")
        assertThat(pack.sourceType).isEqualTo("CUSTOM")
        assertThat(pack.version).isEqualTo(1)
        assertThat(pack.coverPath).isEmpty()
        assertThat(pack.isVisibleOnKeyboard).isTrue()
        assertThat(pack.sortOrder).isEqualTo(0)
        assertThat(pack.stickerCount).isEqualTo(0)
        assertThat(pack.sizeBytes).isEqualTo(0L)
        assertThat(pack.sha256).isNull()

        val source = readEntitySource("StickerPackEntity.kt")
        assertThat(source).contains("tableName = \"sticker_packs\"")
        assertThat(source).contains("name = \"idx_packs_visible_sort\"")
        assertThat(source).contains("value = [\"is_visible_on_keyboard\", \"sort_order\"]")
        val expectedColumns = listOf(
            "pack_id", "name", "author", "license", "attribution_url", "category",
            "source_type", "version", "cover_path", "is_visible_on_keyboard",
            "sort_order", "sticker_count", "size_bytes", "sha256", "installed_at", "updated_at"
        )
        expectedColumns.forEach { col ->
            assertThat(source).contains("@ColumnInfo(name = \"$col\")")
        }
    }

    @Test
    fun stickerEntityHasExpectedDefaultsCascadeForeignKeyAndIndices() {
        val sticker = StickerEntity(
            stickerId = "stk_01",
            packId = "custom_default",
            filePath = "custom_packs/custom_default/stk_01.webp",
            fileSha256 = "abc123",
            createdAt = 1000L
        )
        assertThat(sticker.mimeType).isEqualTo("image/webp")
        assertThat(sticker.width).isEqualTo(512)
        assertThat(sticker.height).isEqualTo(512)
        assertThat(sticker.sizeBytes).isEqualTo(0L)
        assertThat(sticker.tagsRaw).isEmpty()
        assertThat(sticker.tagsNormalized).isEmpty()
        assertThat(sticker.isFavorite).isFalse()
        assertThat(sticker.position).isEqualTo(0)

        val source = readEntitySource("StickerEntity.kt")
        assertThat(source).contains("tableName = \"stickers\"")
        assertThat(source).contains("entity = StickerPackEntity::class")
        assertThat(source).contains("parentColumns = [\"pack_id\"]")
        assertThat(source).contains("childColumns = [\"pack_id\"]")
        assertThat(source).contains("onDelete = ForeignKey.CASCADE")
        assertThat(source).contains("name = \"idx_stickers_pack_pos\"")
        assertThat(source).contains("name = \"idx_stickers_favorite\"")
        assertThat(source).contains("name = \"idx_stickers_sha256\"")
        assertThat(source).doesNotContain("WHERE")
    }

    @Test
    fun stickerFtsEntityLinksToStickerEntityWithUnicode61() {
        val fts = StickerFtsEntity(
            tagsRaw = "het cuu",
            tagsNormalized = "het cuu"
        )
        assertThat(fts.tagsRaw).isEqualTo("het cuu")
        assertThat(fts.tagsNormalized).isEqualTo("het cuu")

        val source = readEntitySource("StickerFtsEntity.kt")
        assertThat(source).contains("@Fts4(")
        assertThat(source).contains("contentEntity = StickerEntity::class")
        assertThat(source).contains("tokenizer = FtsOptions.TOKENIZER_UNICODE61")
        assertThat(source).contains("tableName = \"stickers_fts\"")
        assertThat(source).contains("@ColumnInfo(name = \"tags_raw\")")
        assertThat(source).contains("@ColumnInfo(name = \"tags_normalized\")")
        assertThat(source).doesNotContain("rowid")
    }

    @Test
    fun recentStickerEntityHasExpectedDefaultsCascadeAndIndex() {
        val recent = RecentStickerEntity(
            stickerId = "stk_01",
            lastUsedAt = 1500L
        )
        assertThat(recent.useCount).isEqualTo(1)

        val source = readEntitySource("RecentStickerEntity.kt")
        assertThat(source).contains("tableName = \"recent_stickers\"")
        assertThat(source).contains("entity = StickerEntity::class")
        assertThat(source).contains("parentColumns = [\"sticker_id\"]")
        assertThat(source).contains("childColumns = [\"sticker_id\"]")
        assertThat(source).contains("onDelete = ForeignKey.CASCADE")
        assertThat(source).contains("name = \"idx_recent_last_used\"")
    }

    @Test
    fun clipboardItemEntityHasExpectedDefaultsAndUniqueContentHashIndex() {
        val item = ClipboardItemEntity(
            content = "Xin chao",
            contentHash = "hash_01",
            createdAt = 1000L,
            lastUsedAt = 1000L
        )
        assertThat(item.id).isEqualTo(0L)
        assertThat(item.isPinned).isFalse()

        val source = readEntitySource("ClipboardItemEntity.kt")
        assertThat(source).contains("tableName = \"clipboard_items\"")
        assertThat(source).contains("@PrimaryKey(autoGenerate = true)")
        assertThat(source).contains("value = [\"content_hash\"]")
        assertThat(source).contains("unique = true")
        assertThat(source).contains("name = \"idx_clipboard_content_hash\"")
        assertThat(source).contains("name = \"idx_clipboard_pinned_time\"")
    }

    @Test
    fun quickPhraseEntityHasExpectedDefaultsAndSortIndex() {
        val phrase = QuickPhraseEntity(
            label = "Cam on",
            content = "Cam on ban nhieu!",
            createdAt = 1000L,
            updatedAt = 1000L
        )
        assertThat(phrase.id).isEqualTo(0L)
        assertThat(phrase.sortOrder).isEqualTo(0)

        val source = readEntitySource("QuickPhraseEntity.kt")
        assertThat(source).contains("tableName = \"quick_phrases\"")
        assertThat(source).contains("@PrimaryKey(autoGenerate = true)")
        assertThat(source).contains("value = [\"sort_order\", \"id\"]")
        assertThat(source).contains("name = \"idx_quick_phrases_sort\"")
    }

    @Test
    fun kaomojiRecentEntityHasExpectedDefaultsAndLastUsedIndex() {
        val kaomoji = KaomojiRecentEntity(
            kaomojiText = "(^_^)",
            lastUsedAt = 1000L
        )
        assertThat(kaomoji.category).isEqualTo("decor")
        assertThat(kaomoji.useCount).isEqualTo(1)

        val source = readEntitySource("KaomojiRecentEntity.kt")
        assertThat(source).contains("tableName = \"kaomoji_recents\"")
        assertThat(source).contains("@ColumnInfo(name = \"kaomoji_text\")")
        assertThat(source).contains("value = [\"last_used_at\"]")
        assertThat(source).contains("name = \"idx_kaomoji_last_used\"")
    }

    @Test
    fun catalogCacheEntityHasExpectedDefaultsAndTableAnnotation() {
        val cache = CatalogCacheEntity(
            cacheKey = "catalog_main",
            payloadJson = "{}",
            fetchedAt = 1000L
        )
        assertThat(cache.etag).isNull()

        val source = readEntitySource("CatalogCacheEntity.kt")
        assertThat(source).contains("tableName = \"catalog_cache\"")
        assertThat(source).contains("@ColumnInfo(name = \"cache_key\")")
        assertThat(source).contains("@ColumnInfo(name = \"payload_json\")")
        assertThat(source).contains("@ColumnInfo(name = \"fetched_at\")")
    }
}
