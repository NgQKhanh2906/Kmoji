package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.PngCacheStore
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MediaCacheStoreTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun gifCacheEvictsOldestEntryWhenMaxBytesExceeded() {
        val store = GifCacheStore(cacheDir = tempFolder.newFolder("gif_lru"), maxBytes = 100L)
        val payload = ByteArray(40) { it.toByte() }

        store.put("aaaa01", payload, lastModifiedMs = 1_000_000L)
        store.put("bbbb02", payload, lastModifiedMs = 1_005_000L)
        store.put("cccc03", payload, lastModifiedMs = 1_010_000L)

        assertThat(store.fileFor("aaaa01").exists()).isFalse()
        assertThat(store.get("aaaa01")).isNull()
        assertThat(store.fileFor("bbbb02").isFile).isTrue()
        assertThat(store.fileFor("cccc03").isFile).isTrue()
        assertThat(store.totalSizeBytes()).isEqualTo(80L)
        assertThat(store.totalSizeBytes()).isAtMost(100L)
    }

    @Test
    fun pngCacheEvictsOldestEntryWhenMaxBytesExceeded() {
        val store = PngCacheStore(cacheDir = tempFolder.newFolder("png_lru"), maxBytes = 100L)
        val payload = ByteArray(40) { it.toByte() }

        store.put("1111aa", payload, lastModifiedMs = 1_000_000L)
        store.put("2222bb", payload, lastModifiedMs = 1_005_000L)
        store.put("3333cc", payload, lastModifiedMs = 1_010_000L)

        assertThat(store.fileFor("1111aa").exists()).isFalse()
        assertThat(store.get("1111aa")).isNull()
        assertThat(store.fileFor("2222bb").isFile).isTrue()
        assertThat(store.fileFor("3333cc").isFile).isTrue()
        assertThat(store.totalSizeBytes()).isEqualTo(80L)
        assertThat(store.totalSizeBytes()).isAtMost(100L)
    }

    @Test
    fun getRefreshesRecencySoAccessedFileIsNotEvicted() {
        val store = GifCacheStore(cacheDir = tempFolder.newFolder("gif_touch"), maxBytes = 100L)
        val payload = ByteArray(40) { 1 }

        store.put("a1", payload, lastModifiedMs = 1_000_000L)
        store.put("b2", payload, lastModifiedMs = 1_005_000L)

        val touched = store.get("a1")
        assertThat(touched).isNotNull()
        assertThat(touched?.lastModified()).isGreaterThan(1_005_000L)

        store.put("c3", payload, lastModifiedMs = 1_010_000L)

        assertThat(store.fileFor("a1").isFile).isTrue()
        assertThat(store.fileFor("b2").exists()).isFalse()
        assertThat(store.fileFor("c3").isFile).isTrue()
        assertThat(store.totalSizeBytes()).isEqualTo(80L)
    }

    @Test
    fun deleteBySha256ListRemovesOnlyRequestedEntries() {
        val store = PngCacheStore(cacheDir = tempFolder.newFolder("png_delete"), maxBytes = 500L)
        val payload = ByteArray(25) { 2 }

        store.put("aa11", payload, lastModifiedMs = 1_000_000L)
        store.put("bb22", payload, lastModifiedMs = 1_005_000L)
        store.put("cc33", payload, lastModifiedMs = 1_010_000L)

        val deletedCount = store.deleteBySha256List(listOf("aa11", "cc33", "dd44"))

        assertThat(deletedCount).isEqualTo(2)
        assertThat(store.fileFor("aa11").exists()).isFalse()
        assertThat(store.fileFor("bb22").isFile).isTrue()
        assertThat(store.fileFor("cc33").exists()).isFalse()
        assertThat(store.totalSizeBytes()).isEqualTo(25L)
    }

    @Test
    fun clearAllRemovesAllEntriesAndResetsTotalSize() {
        val store = GifCacheStore(cacheDir = tempFolder.newFolder("gif_clear"), maxBytes = 500L)
        val payload = ByteArray(30) { 3 }

        store.put("deadbeef", payload, lastModifiedMs = 1_000_000L)
        store.put("cafebabe", payload, lastModifiedMs = 1_005_000L)

        val cleared = store.clearAll()

        assertThat(cleared).isTrue()
        assertThat(store.totalSizeBytes()).isEqualTo(0L)
        assertThat(store.get("deadbeef")).isNull()
        assertThat(store.get("cafebabe")).isNull()
    }

    @Test
    fun invalidAndTraversalKeysThrowIllegalArgumentException() {
        val gifStore = GifCacheStore(cacheDir = tempFolder.newFolder("gif_invalid"), maxBytes = 100L)
        val pngStore = PngCacheStore(cacheDir = tempFolder.newFolder("png_invalid"), maxBytes = 100L)
        val invalidKeys = listOf("../evil", "", "not_hex!", "a".repeat(129))

        for (key in invalidKeys) {
            assertThrowsIllegalArgument { gifStore.fileFor(key) }
            assertThrowsIllegalArgument { gifStore.get(key) }
            assertThrowsIllegalArgument { gifStore.put(key, ByteArray(1)) }
            assertThrowsIllegalArgument { pngStore.fileFor(key) }
            assertThrowsIllegalArgument { pngStore.deleteBySha256List(listOf(key)) }
        }
    }

    @Test
    fun putNormalizesHexKeyCaseAndOverwritesExistingEntry() {
        val store = GifCacheStore(cacheDir = tempFolder.newFolder("gif_overwrite"), maxBytes = 100L)

        store.put("ABCDEF", ByteArray(20) { 1 }, lastModifiedMs = 1_000_000L)
        store.put("abcdef", ByteArray(35) { 2 }, lastModifiedMs = 1_005_000L)

        assertThat(store.totalSizeBytes()).isEqualTo(35L)
        assertThat(store.fileFor("ABCDEF").name).isEqualTo("abcdef.gif")
        assertThat(store.fileFor("abcdef").readBytes()).isEqualTo(ByteArray(35) { 2 })
    }

    private fun assertThrowsIllegalArgument(block: () -> Unit) {
        var threw = false
        try {
            block()
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertThat(threw).isTrue()
    }
}
