package com.kmoji.keyboard.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.BundledPackSeeder
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.StickerFileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BundledPackSeederTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: KmojiDatabase
    private lateinit var fileStore: StickerFileStore
    private lateinit var preferences: KmojiPreferences
    private lateinit var testScope: CoroutineScope
    private lateinit var seeder: BundledPackSeeder

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        fileStore = StickerFileStore(context)
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { tempFolder.newFile("seeder_prefs.preferences_pb") }
        )
        preferences = KmojiPreferences(dataStore)
        seeder = BundledPackSeeder(context, database, fileStore, preferences)
    }

    @After
    fun tearDown() {
        database.close()
        testScope.cancel()
    }

    @Test
    fun seedIfNeededCopiesBundledPacksAndQuickPhrasesOnFirstRun(): Unit = runBlocking {
        val seeded = seeder.seedIfNeeded()
        assertThat(seeded).isTrue()

        val packs = database.stickerDao().observeAllPacks().first()
        assertThat(packs).hasSize(2)
        val fluentStickers = database.stickerDao()
            .observeStickersInPack(BundledPackSeeder.FLUENT_PACK_ID)
            .first()
        val vnStickers = database.stickerDao()
            .observeStickersInPack(BundledPackSeeder.VN_DAILY_PACK_ID)
            .first()
        assertThat(fluentStickers).hasSize(EXPECTED_FLUENT_COUNT)
        assertThat(vnStickers).hasSize(EXPECTED_VN_COUNT)
        assertThat(fluentStickers.size + vnStickers.size).isEqualTo(EXPECTED_TOTAL_STICKERS)

        packs.forEach { pack ->
            assertThat(pack.sourceType).isEqualTo("BUNDLED")
            assertThat(fileStore.resolveRelativeFile(pack.coverPath).exists()).isTrue()
        }
        (fluentStickers + vnStickers).forEach { sticker ->
            val physicalFile = fileStore.resolveRelativeFile(sticker.filePath)
            assertThat(physicalFile.exists()).isTrue()
            assertThat(fileStore.calculateSha256(physicalFile)).isEqualTo(sticker.fileSha256)
        }
        val firstFluent = fluentStickers.first()
        assertThat(firstFluent.tagsNormalized).contains("cuoi")

        assertThat(database.quickPhraseDao().count()).isEqualTo(EXPECTED_QUICK_PHRASE_COUNT)
        assertThat(preferences.prefsFlow.first().bundledSeedVersion)
            .isEqualTo(BundledPackSeeder.CURRENT_BUNDLED_SEED_VERSION)
    }

    @Test
    fun seedIfNeededIsIdempotentOnSecondRun(): Unit = runBlocking {
        val firstRun = seeder.seedIfNeeded()
        val secondRun = seeder.seedIfNeeded()

        assertThat(firstRun).isTrue()
        assertThat(secondRun).isFalse()
        assertThat(database.stickerDao().observeAllPacks().first()).hasSize(2)
        val fluentCount = database.stickerDao()
            .countStickersInPack(BundledPackSeeder.FLUENT_PACK_ID)
        val vnCount = database.stickerDao()
            .countStickersInPack(BundledPackSeeder.VN_DAILY_PACK_ID)
        assertThat(fluentCount + vnCount).isEqualTo(EXPECTED_TOTAL_STICKERS)
        assertThat(database.quickPhraseDao().count()).isEqualTo(EXPECTED_QUICK_PHRASE_COUNT)
    }

    @Test
    fun bundledAssetsMeetKaomojiCountAndWebpBudget() {
        val kaomojiRaw = context.assets.open("kaomoji.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val kaomojiJson = JSONObject(kaomojiRaw)
        val expectedCategories = listOf("happy", "sad", "shock", "love", "decor")
        var totalKaomoji = 0
        expectedCategories.forEach { category ->
            val items = kaomojiJson.getJSONArray(category)
            assertThat(items.length()).isEqualTo(EXPECTED_KAOMOJI_PER_CATEGORY)
            totalKaomoji += items.length()
        }
        assertThat(totalKaomoji).isEqualTo(EXPECTED_TOTAL_KAOMOJI)

        val packIds = listOf(BundledPackSeeder.FLUENT_PACK_ID, BundledPackSeeder.VN_DAILY_PACK_ID)
        var totalWebpBytes = 0L
        var webpCount = 0
        packIds.forEach { packId ->
            val entries = context.assets.list("bundled_packs/$packId").orEmpty()
            entries.filter { it.endsWith(".webp") }.forEach { fileName ->
                context.assets.open("bundled_packs/$packId/$fileName").use { stream ->
                    totalWebpBytes += stream.readBytes().size.toLong()
                }
                webpCount += 1
            }
        }
        assertThat(webpCount).isEqualTo(EXPECTED_TOTAL_WEBP_FILES)
        assertThat(totalWebpBytes).isLessThan(MAX_BUNDLED_WEBP_BYTES)
    }

    companion object {
        private const val EXPECTED_FLUENT_COUNT: Int = 16
        private const val EXPECTED_VN_COUNT: Int = 14
        private const val EXPECTED_TOTAL_STICKERS: Int = 30
        private const val EXPECTED_TOTAL_WEBP_FILES: Int = 32
        private const val EXPECTED_QUICK_PHRASE_COUNT: Int = 8
        private const val EXPECTED_KAOMOJI_PER_CATEGORY: Int = 9
        private const val EXPECTED_TOTAL_KAOMOJI: Int = 45
        private const val MAX_BUNDLED_WEBP_BYTES: Long = 1_800_000L
    }
}
