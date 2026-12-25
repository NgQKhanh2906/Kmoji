package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.repository.StickerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StickerRepositoryCrudTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: KmojiDatabase
    private lateinit var fileStore: StickerFileStore
    private lateinit var gifCacheStore: GifCacheStore
    private lateinit var pngCacheStore: PngCacheStore
    private lateinit var repository: StickerRepository
    private var fakeNowMs: Long = 1_700_000_000L

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        database = KmojiDatabase.createInMemory(context)
        fileStore = StickerFileStore(context) { StickerFileStore.MIN_STORAGE_BYTES * 4L }
        gifCacheStore = GifCacheStore(fileStore.gifCacheDir)
        pngCacheStore = PngCacheStore(fileStore.pngCacheDir)
        fakeNowMs = 1_700_000_000L
        repository = StickerRepository(
            database = database,
            stickerFileStore = fileStore,
            gifCacheStore = gifCacheStore,
            pngCacheStore = pngCacheStore,
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createAndRenamePackRejectEmptyAndOverLengthNames(): Unit = runBlocking {
        assertThat(repository.createCustomPack("").isFailure).isTrue()
        assertThat(repository.createCustomPack("   ").isFailure).isTrue()
        assertThat(repository.createCustomPack("a".repeat(41)).isFailure).isTrue()

        val created = repository.createCustomPack("  Bộ Meme Của Tôi  ").getOrThrow()
        assertThat(created.name).isEqualTo("Bộ Meme Của Tôi")
        assertThat(created.sourceType).isEqualTo("CUSTOM")
        assertThat(fileStore.customPackDir(created.packId).isDirectory).isTrue()

        assertThat(repository.renamePack(created.packId, "").isFailure).isTrue()
        assertThat(repository.renamePack(created.packId, "x".repeat(41)).isFailure).isTrue()

        fakeNowMs = 1_700_000_500L
        assertThat(repository.renamePack(created.packId, "Bộ 40 ký tự hợp lệ").isSuccess).isTrue()
        assertThat(repository.getPackById(created.packId)?.name).isEqualTo("Bộ 40 ký tự hợp lệ")
    }

    @Test
    fun saveCustomStickerCreatesDefaultPackChecksStorageAndUpdatesFts(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val lowStorageRepo = StickerRepository(
            database = database,
            stickerFileStore = StickerFileStore(context) { StickerFileStore.MIN_STORAGE_BYTES - 1L },
            gifCacheStore = gifCacheStore,
            pngCacheStore = pngCacheStore,
            ioDispatcher = Dispatchers.Unconfined,
            clockMs = { fakeNowMs }
        )
        val sourceFile = createTempWebp("sample_01.webp", byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))

        val lowStorageResult = lowStorageRepo.saveCustomSticker(
            sourceWebpFile = sourceFile,
            tagsRaw = "hết cứu, đi ngủ"
        )
        assertThat(lowStorageResult.isFailure).isTrue()
        assertThat(lowStorageResult.exceptionOrNull()?.message).isEqualTo(StickerRepository.ERROR_STORAGE_LOW)

        val saved = repository.saveCustomSticker(
            sourceWebpFile = sourceFile,
            tagsRaw = "hết cứu,  đi ngủ, het cuu"
        ).getOrThrow()

        assertThat(saved.packId).isEqualTo(StickerRepository.DEFAULT_CUSTOM_PACK_ID)
        assertThat(saved.tagsRaw).isEqualTo("hết cứu, đi ngủ")
        assertThat(saved.tagsNormalized).isEqualTo("het cuu di ngu")
        assertThat(fileStore.resolveRelativeFile(saved.filePath).isFile).isTrue()

        val defaultPack = requireNotNull(repository.getPackById(StickerRepository.DEFAULT_CUSTOM_PACK_ID))
        assertThat(defaultPack.stickerCount).isEqualTo(1)
        assertThat(defaultPack.sizeBytes).isEqualTo(8L)
        assertThat(defaultPack.coverPath).isEqualTo(saved.filePath)

        assertThat(repository.searchStickersFts("het cuu").map { it.stickerId })
            .containsExactly(saved.stickerId)

        assertThat(repository.updateStickerTags(saved.stickerId, "đùa xíu, cười").isSuccess).isTrue()
        assertThat(repository.searchStickersFts("het cuu")).isEmpty()
        assertThat(repository.searchStickersFts("dua xiu").map { it.stickerId })
            .containsExactly(saved.stickerId)
    }

    @Test
    fun moveStickerToPackUpdatesCountsAndFilesForBothPacks(): Unit = runBlocking {
        val packA = repository.createCustomPack("Pack A").getOrThrow()
        val packB = repository.createCustomPack("Pack B").getOrThrow()

        val file1 = createTempWebp("s1.webp", ByteArray(100) { 1 })
        val file2 = createTempWebp("s2.webp", ByteArray(250) { 2 })
        val s1 = repository.saveCustomSticker(packA.packId, file1, "mèo").getOrThrow()
        val s2 = repository.saveCustomSticker(packA.packId, file2, "chó").getOrThrow()

        assertThat(repository.getPackById(packA.packId)?.stickerCount).isEqualTo(2)
        assertThat(repository.getPackById(packB.packId)?.stickerCount).isEqualTo(0)

        assertThat(repository.moveStickerToPack(s1.stickerId, packB.packId).isSuccess).isTrue()

        val updatedA = requireNotNull(repository.getPackById(packA.packId))
        val updatedB = requireNotNull(repository.getPackById(packB.packId))
        assertThat(updatedA.stickerCount).isEqualTo(1)
        assertThat(updatedA.sizeBytes).isEqualTo(250L)
        assertThat(updatedA.coverPath).isEqualTo(s2.filePath)
        assertThat(updatedB.stickerCount).isEqualTo(1)
        assertThat(updatedB.sizeBytes).isEqualTo(100L)

        val movedSticker = requireNotNull(repository.getStickerById(s1.stickerId))
        assertThat(movedSticker.packId).isEqualTo(packB.packId)
        assertThat(fileStore.resolveRelativeFile(movedSticker.filePath).isFile).isTrue()
        assertThat(fileStore.resolveRelativeFile(s1.filePath).exists()).isFalse()
    }

    @Test
    fun updatePackOrderVisibilityAndDeletePackCleanDbFilesAndCaches(): Unit = runBlocking {
        val pack1 = repository.createCustomPack("Alpha").getOrThrow()
        val pack2 = repository.createCustomPack("Beta").getOrThrow()
        val s1 = repository.saveCustomSticker(
            packId = pack1.packId,
            sourceWebpFile = createTempWebp("alpha_1.webp", ByteArray(64) { 7 }),
            tagsRaw = "alpha"
        ).getOrThrow()
        val s2 = repository.saveCustomSticker(
            packId = pack1.packId,
            sourceWebpFile = createTempWebp("alpha_2.webp", ByteArray(32) { 9 }),
            tagsRaw = "beta"
        ).getOrThrow()

        gifCacheStore.put(s1.fileSha256, byteArrayOf(1, 2, 3))
        pngCacheStore.put(s1.fileSha256, byteArrayOf(4, 5, 6))
        gifCacheStore.put(s2.fileSha256, byteArrayOf(7, 8, 9))
        repository.recordStickerUsage(s1.stickerId)

        repository.updatePackOrder(listOf(pack2.packId, pack1.packId))
        val ordered = repository.observeVisiblePacks().first()
        assertThat(ordered.map { it.packId }).containsExactly(pack2.packId, pack1.packId).inOrder()

        repository.setPackVisibility(pack2.packId, visible = false)
        assertThat(repository.observeVisiblePacks().first().map { it.packId }).containsExactly(pack1.packId)

        assertThat(repository.deleteSticker(s2.stickerId).isSuccess).isTrue()
        assertThat(repository.getStickerById(s2.stickerId)).isNull()
        assertThat(repository.getPackById(pack1.packId)?.stickerCount).isEqualTo(1)
        assertThat(gifCacheStore.get(s2.fileSha256)).isNull()
        assertThat(fileStore.resolveRelativeFile(s2.filePath).exists()).isFalse()

        val pack1Dir = fileStore.customPackDir(pack1.packId)
        assertThat(pack1Dir.isDirectory).isTrue()
        assertThat(repository.deletePack(pack1.packId).isSuccess).isTrue()

        assertThat(repository.getPackById(pack1.packId)).isNull()
        assertThat(repository.getStickerById(s1.stickerId)).isNull()
        assertThat(database.stickerDao().getRecentSticker(s1.stickerId)).isNull()
        assertThat(pack1Dir.exists()).isFalse()
        assertThat(gifCacheStore.get(s1.fileSha256)).isNull()
        assertThat(pngCacheStore.get(s1.fileSha256)).isNull()
    }

    private fun createTempWebp(name: String, bytes: ByteArray): File {
        return tempFolder.newFile(name).apply { writeBytes(bytes) }
    }
}
