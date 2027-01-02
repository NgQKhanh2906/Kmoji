package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.KmojiFileProvider
import com.kmoji.keyboard.data.local.StickerFileStore
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StickerFileStoreTest {

    @Test
    fun fileProviderReturnsContentUriForAllFiveConfiguredDirs() {
        val context = RuntimeEnvironment.getApplication()
        val store = StickerFileStore(context)
        val targets = listOf(
            File(store.packsRootDir, "kmoji_vn_daily/01_ok.webp"),
            File(store.customPacksRootDir, "custom_default/item.webp"),
            File(store.gifCacheDir, "abc123.gif"),
            File(store.pngCacheDir, "abc123.png"),
            File(store.cameraTempDir, "capture.jpg")
        )

        val expectedAuthority = KmojiFileProvider.authority(context)
        for (target in targets) {
            target.parentFile?.mkdirs()
            target.writeText("test")
            val uri = KmojiFileProvider.getUriForFile(context, target)
            assertThat(uri.scheme).isEqualTo("content")
            assertThat(uri.authority).isEqualTo(expectedAuthority)
        }
    }

    @Test
    fun fileProviderRejectsFileOutsideConfiguredSubdirectories() {
        val context = RuntimeEnvironment.getApplication()
        val secretFile = File(context.filesDir, "db_secret.txt").apply {
            parentFile?.mkdirs()
            writeText("secret")
        }

        assertThrows(IllegalArgumentException::class.java) {
            KmojiFileProvider.getUriForFile(context, secretFile)
        }
    }

    @Test
    fun resolveSafeSubpathBlocksTraversalAndInvalidPaths() {
        val context = RuntimeEnvironment.getApplication()
        val store = StickerFileStore(context)
        val baseDir = File(store.packsRootDir, "pack_a").apply { mkdirs() }

        val invalidPaths = listOf(
            "../evil",
            "a/../../evil",
            "",
            "   ",
            "bad\u0000name.webp",
            "/etc/passwd",
            "\\windows\\system32"
        )
        for (path in invalidPaths) {
            assertThrows(SecurityException::class.java) {
                store.resolveSafeSubpath(baseDir, path)
            }
        }

        val valid = store.resolveSafeSubpath(baseDir, "sub/sticker.webp")
        assertThat(valid.canonicalPath).startsWith(baseDir.canonicalPath + File.separator)
    }

    @Test
    fun packDirRejectsInvalidOrTraversalPackId() {
        val context = RuntimeEnvironment.getApplication()
        val store = StickerFileStore(context)

        assertThrows(IllegalArgumentException::class.java) {
            store.packDir("../bad")
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.customPackDir("../bad")
        }
    }

    @Test
    fun calculateSha256MatchesKnownAbcVector() {
        val context = RuntimeEnvironment.getApplication()
        val store = StickerFileStore(context)
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        val payload = "abc".toByteArray(Charsets.UTF_8)

        assertThat(store.calculateSha256(payload)).isEqualTo(expected)

        val tempFile = store.cameraTempFile("hash_check.txt").apply {
            parentFile?.mkdirs()
            writeBytes(payload)
        }
        assertThat(store.calculateSha256(tempFile)).isEqualTo(expected)
    }

    @Test
    fun hasEnoughStorageChecksFiftyMegabyteThreshold() {
        val context = RuntimeEnvironment.getApplication()
        val belowThreshold = StickerFileStore(context) { StickerFileStore.MIN_STORAGE_BYTES - 1L }
        val exactThreshold = StickerFileStore(context) { StickerFileStore.MIN_STORAGE_BYTES }
        val aboveThreshold = StickerFileStore(context) { StickerFileStore.MIN_STORAGE_BYTES + 1024L }

        assertThat(belowThreshold.hasEnoughStorage()).isFalse()
        assertThat(exactThreshold.hasEnoughStorage()).isTrue()
        assertThat(aboveThreshold.hasEnoughStorage()).isTrue()
    }

    @Test
    fun deleteDirectoryRecursivelyRestrictsToAppSubdirectories() {
        val context = RuntimeEnvironment.getApplication()
        val store = StickerFileStore(context)
        val packDir = store.packDir("kmoji_temp_pack").apply { mkdirs() }
        File(packDir, "sample.webp").writeText("data")

        assertThat(store.deleteDirectoryRecursively(packDir)).isTrue()
        assertThat(packDir.exists()).isFalse()

        assertThrows(SecurityException::class.java) {
            store.deleteDirectoryRecursively(context.filesDir)
        }
        assertThrows(SecurityException::class.java) {
            store.deleteDirectoryRecursively(context.cacheDir)
        }
    }
}
