package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.data.repository.VietnameseTagNormalizer
import kotlinx.coroutines.Dispatchers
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
class StickerRepositoryReadTest {

    private lateinit var database: KmojiDatabase
    private var fakeNowMs: Long = 1_700_000_000L
    private lateinit var repository: StickerRepository

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        fakeNowMs = 1_700_000_000L
        repository = StickerRepository(
            database = database,
            stickerFileStore = StickerFileStore(context),
            gifCacheStore = GifCacheStore.create(context),
            pngCacheStore = PngCacheStore.create(context),
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun searchStickersFtsMatchesVietnameseAccentedAndUnaccentedAndBlocksInjection(): Unit = runBlocking {
        seedPackAndStickers()

        val unaccented = repository.searchStickersFts("het cuu")
        assertThat(unaccented.map { it.stickerId }).containsExactly("stk_het_cuu")

        val accented = repository.searchStickersFts("hết cứu")
        assertThat(accented.map { it.stickerId }).containsExactly("stk_het_cuu")

        val dStroke = repository.searchStickersFts("di dau")
        assertThat(dStroke.map { it.stickerId }).containsExactly("stk_di_dau")

        val injection = repository.searchStickersFts("\"*) OR 1=1--")
        assertThat(injection).isEmpty()

        val symbolsOnly = repository.searchStickersFts("\"*:()^--")
        assertThat(symbolsOnly).isEmpty()
    }

    @Test
    fun suggestStickersForWordRespectsMinLengthAndLimit(): Unit = runBlocking {
        seedPackAndStickers()

        assertThat(repository.suggestStickersForWord("h")).isEmpty()
        assertThat(repository.suggestStickersForWord("   ")).isEmpty()

        val suggestions = repository.suggestStickersForWord("ngủ", limit = 2)
        assertThat(suggestions).hasSize(2)
        assertThat(suggestions.map { it.stickerId }).containsExactly("stk_ngu_3", "stk_ngu_2").inOrder()
    }

    @Test
    fun toggleFavoriteAndRecordUsageUpdateFlowsImmediately(): Unit = runBlocking {
        seedPackAndStickers()

        assertThat(repository.observeFavoriteStickers().first()).isEmpty()
        assertThat(repository.observeRecentStickers().first()).isEmpty()

        val toggledOn = repository.toggleFavorite("stk_het_cuu")
        assertThat(toggledOn).isTrue()
        assertThat(repository.observeFavoriteStickers().first().map { it.stickerId })
            .containsExactly("stk_het_cuu")

        val toggledOff = repository.toggleFavorite("stk_het_cuu")
        assertThat(toggledOff).isFalse()
        assertThat(repository.observeFavoriteStickers().first()).isEmpty()

        assertThat(repository.toggleFavorite("non_existent")).isFalse()

        fakeNowMs = 1_700_001_000L
        repository.recordStickerUsage("stk_di_dau")
        fakeNowMs = 1_700_002_000L
        repository.recordStickerUsage("stk_het_cuu")
        fakeNowMs = 1_700_003_000L
        repository.recordStickerUsage("stk_di_dau")

        val recents = repository.observeRecentStickers().first()
        assertThat(recents.map { it.stickerId }).containsExactly("stk_di_dau", "stk_het_cuu").inOrder()
        assertThat(database.stickerDao().getRecentSticker("stk_di_dau")?.useCount).isEqualTo(2)

        // Unknown sticker ID must be ignored safely without violating foreign key constraints.
        repository.recordStickerUsage("unknown_sticker_id")
        assertThat(repository.observeRecentStickers().first()).hasSize(2)
    }

    @Test
    fun observeVisiblePacksFiltersHiddenAndOrdersCustomFirst(): Unit = runBlocking {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = "pack_catalog_a",
                name = "Catalog A",
                sourceType = "CATALOG",
                isVisibleOnKeyboard = true,
                sortOrder = 0,
                installedAt = 100L,
                updatedAt = 100L
            )
        )
        dao.insertPack(
            StickerPackEntity(
                packId = "pack_hidden",
                name = "Hidden Pack",
                sourceType = "CATALOG",
                isVisibleOnKeyboard = false,
                sortOrder = 1,
                installedAt = 100L,
                updatedAt = 100L
            )
        )
        dao.insertPack(
            StickerPackEntity(
                packId = "custom_default",
                name = "Của tôi",
                sourceType = "CUSTOM",
                isVisibleOnKeyboard = true,
                sortOrder = 5,
                installedAt = 100L,
                updatedAt = 100L
            )
        )

        val visible = repository.observeVisiblePacks().first()
        assertThat(visible.map { it.packId }).containsExactly("custom_default", "pack_catalog_a").inOrder()

        val all = repository.observeAllPacks().first()
        assertThat(all.map { it.packId }).containsExactly("custom_default", "pack_catalog_a", "pack_hidden")
    }

    private suspend fun seedPackAndStickers() {
        val dao = database.stickerDao()
        dao.insertPack(
            StickerPackEntity(
                packId = "kmoji_vn_daily",
                name = "VN Daily",
                sourceType = "BUNDLED",
                installedAt = 1_000L,
                updatedAt = 1_000L
            )
        )
        val fixtures = listOf(
            "stk_het_cuu" to "hết cứu, toang, chịu",
            "stk_di_dau" to "đi đâu, đùa, hỏi",
            "stk_ngu_1" to "ngủ, buồn ngủ, mệt",
            "stk_ngu_2" to "ngủ gật, đêm khuya",
            "stk_ngu_3" to "ngủ ngon, chúc ngủ ngon"
        )
        val entities = fixtures.mapIndexed { index, (id, tagsRaw) ->
            StickerEntity(
                stickerId = id,
                packId = "kmoji_vn_daily",
                filePath = "packs/kmoji_vn_daily/$id.webp",
                fileSha256 = "sha_$id",
                tagsRaw = VietnameseTagNormalizer.cleanRawTags(tagsRaw),
                tagsNormalized = VietnameseTagNormalizer.normalize(tagsRaw),
                position = index + 1,
                createdAt = 1_000L + index
            )
        }
        dao.insertStickers(entities)
    }
}
