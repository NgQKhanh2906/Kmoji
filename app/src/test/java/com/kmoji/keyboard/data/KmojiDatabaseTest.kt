package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.entity.CatalogCacheEntity
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KmojiDatabaseTest {

    private lateinit var database: KmojiDatabase

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun fts4SyncsOnInsertUpdateAndDelete(): Unit = runBlocking {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = "pack_fts",
                name = "FTS Pack",
                installedAt = 1000L,
                updatedAt = 1000L
            )
        )
        dao.insertSticker(
            StickerEntity(
                stickerId = "stk_fts_1",
                packId = "pack_fts",
                filePath = "packs/pack_fts/01.webp",
                fileSha256 = "sha_fts_1",
                tagsRaw = "buồn bã",
                tagsNormalized = "buon ba",
                createdAt = 1000L
            )
        )

        assertThat(dao.searchStickersFts("buon*").map { it.stickerId }).containsExactly("stk_fts_1")

        dao.updateStickerTags("stk_fts_1", "vui vẻ", "vui ve")
        assertThat(dao.searchStickersFts("buon*")).isEmpty()
        assertThat(dao.searchStickersFts("vui*").map { it.stickerId }).containsExactly("stk_fts_1")

        dao.deleteStickerById("stk_fts_1")
        assertThat(dao.searchStickersFts("vui*")).isEmpty()
    }

    @Test
    fun deletingPackCascadesToStickersAndRecents(): Unit = runBlocking {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = "pack_cascade",
                name = "Cascade Pack",
                installedAt = 1000L,
                updatedAt = 1000L
            )
        )
        dao.insertSticker(
            StickerEntity(
                stickerId = "stk_cas_1",
                packId = "pack_cascade",
                filePath = "packs/pack_cascade/01.webp",
                fileSha256 = "sha_cas_1",
                createdAt = 1000L
            )
        )
        dao.upsertRecentSticker("stk_cas_1", 2000L)

        assertThat(dao.getStickerById("stk_cas_1")).isNotNull()
        assertThat(dao.getRecentSticker("stk_cas_1")).isNotNull()

        dao.deletePackById("pack_cascade")

        assertThat(dao.getStickerById("stk_cas_1")).isNull()
        assertThat(dao.getRecentSticker("stk_cas_1")).isNull()
        assertThat(dao.countStickersInPack("pack_cascade")).isEqualTo(0)
    }

    @Test
    fun upsertRecentStickerIncrementsUseCountAndUpdatesTimestamp(): Unit = runBlocking {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = "pack_recent",
                name = "Recent Pack",
                installedAt = 1000L,
                updatedAt = 1000L
            )
        )
        dao.insertSticker(
            StickerEntity(
                stickerId = "stk_rec_1",
                packId = "pack_recent",
                filePath = "packs/pack_recent/01.webp",
                fileSha256 = "sha_rec_1",
                createdAt = 1000L
            )
        )

        dao.upsertRecentSticker("stk_rec_1", 1000L)
        val first = dao.getRecentSticker("stk_rec_1")
        assertThat(first?.useCount).isEqualTo(1)
        assertThat(first?.lastUsedAt).isEqualTo(1000L)

        dao.upsertRecentSticker("stk_rec_1", 5000L)
        val second = dao.getRecentSticker("stk_rec_1")
        assertThat(second?.useCount).isEqualTo(2)
        assertThat(second?.lastUsedAt).isEqualTo(5000L)
    }

    @Test
    fun trimUnpinnedClipboardKeepsLatest30UnpinnedAndAllPinned(): Unit = runBlocking {
        val clipboardDao = database.clipboardDao()
        for (i in 1..5) {
            clipboardDao.insert(
                ClipboardItemEntity(
                    content = "pinned_$i",
                    contentHash = "hash_pinned_$i",
                    isPinned = true,
                    createdAt = i.toLong(),
                    lastUsedAt = i.toLong()
                )
            )
        }
        for (i in 100..139) {
            clipboardDao.insert(
                ClipboardItemEntity(
                    content = "normal_$i",
                    contentHash = "hash_normal_$i",
                    isPinned = false,
                    createdAt = i.toLong(),
                    lastUsedAt = i.toLong()
                )
            )
        }

        clipboardDao.trimUnpinnedClipboard(30)

        val remaining = clipboardDao.observeAll().first()
        val pinned = remaining.filter { it.isPinned }
        val unpinned = remaining.filterNot { it.isPinned }

        assertThat(remaining).hasSize(35)
        assertThat(pinned).hasSize(5)
        assertThat(unpinned).hasSize(30)
        assertThat(unpinned.map { it.lastUsedAt }).containsExactlyElementsIn(110L..139L)
    }

    @Test
    fun fts4SearchOn200StickersCompletesWithin20Ms(): Unit = runBlocking {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = "pack_perf",
                name = "Perf Pack",
                installedAt = 1000L,
                updatedAt = 1000L
            )
        )
        val stickers = (1..200).map { i ->
            val tags = if (i % 10 == 0) "het cuu $i" else "meme thuong $i"
            StickerEntity(
                stickerId = "stk_perf_$i",
                packId = "pack_perf",
                filePath = "packs/pack_perf/$i.webp",
                fileSha256 = "sha_perf_$i",
                tagsRaw = tags,
                tagsNormalized = tags,
                createdAt = i.toLong()
            )
        }
        dao.insertStickers(stickers)

        // Warm-up query to avoid cold JIT overhead in latency assertion.
        dao.searchStickersFts("het*")

        val startNanos = System.nanoTime()
        val results = dao.searchStickersFts("het*")
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0

        assertThat(results).hasSize(20)
        assertThat(elapsedMs).isLessThan(20.0)
    }

    @Test
    fun foreignKeysPragmaEnabledAndAuxiliaryDaosWork(): Unit = runBlocking {
        val fkEnabled = database.openHelper.writableDatabase.query("PRAGMA foreign_keys").use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
        assertThat(fkEnabled).isEqualTo(1)

        val cacheDao = database.catalogCacheDao()
        cacheDao.upsert(
            CatalogCacheEntity(
                cacheKey = "catalog_main",
                etag = "\"v1\"",
                payloadJson = "{}",
                fetchedAt = 1000L
            )
        )
        cacheDao.updateFetchedAt("catalog_main", 2500L)
        assertThat(cacheDao.getByKey("catalog_main")?.fetchedAt).isEqualTo(2500L)
        cacheDao.deleteByKey("catalog_main")
        assertThat(cacheDao.getByKey("catalog_main")).isNull()

        val kaomojiDao = database.kaomojiRecentDao()
        kaomojiDao.upsertRecent("(^_^)", "happy", 1000L)
        kaomojiDao.upsertRecent("(^_^)", "love", 2000L)
        val kaomojiList = kaomojiDao.observeRecent().first()
        assertThat(kaomojiList).hasSize(1)
        assertThat(kaomojiList.first().useCount).isEqualTo(2)
        assertThat(kaomojiList.first().category).isEqualTo("love")
        kaomojiDao.clearAll()
        assertThat(kaomojiDao.observeRecent().first()).isEmpty()

        val phraseDao = database.quickPhraseDao()
        val phraseId = phraseDao.insert(
            QuickPhraseEntity(
                label = "Xin chao",
                content = "Chao ban nha!",
                sortOrder = 1,
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )
        assertThat(phraseDao.count()).isEqualTo(1)
        phraseDao.updateSortOrder(phraseId, 5, 2000L)
        assertThat(phraseDao.observeAll().first().first().sortOrder).isEqualTo(5)
        phraseDao.deleteById(phraseId)
        assertThat(phraseDao.count()).isEqualTo(0)
    }
}
