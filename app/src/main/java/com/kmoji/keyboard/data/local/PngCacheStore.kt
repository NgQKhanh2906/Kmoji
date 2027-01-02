package com.kmoji.keyboard.data.local

import android.content.Context
import java.io.File

class PngCacheStore(
    cacheDir: File,
    maxBytes: Long = DEFAULT_MAX_BYTES
) {

    private val delegate = LruMediaCache(
        cacheDir = cacheDir,
        fileExtension = FILE_EXTENSION,
        maxBytes = maxBytes
    )

    fun get(sha256: String): File? = delegate.get(sha256)

    fun fileFor(sha256: String): File = delegate.fileFor(sha256)

    fun put(sha256: String, bytes: ByteArray, lastModifiedMs: Long? = null): File {
        return delegate.put(sha256, bytes, lastModifiedMs)
    }

    fun evictIfNeeded() {
        delegate.evictIfNeeded()
    }

    fun totalSizeBytes(): Long = delegate.totalSizeBytes()

    fun deleteBySha256List(sha256List: List<String>): Int = delegate.deleteBySha256List(sha256List)

    fun clearAll(): Boolean = delegate.clearAll()

    companion object {
        const val DEFAULT_MAX_BYTES = 30L * 1024L * 1024L
        const val CACHE_DIR_NAME = "png_cache"
        const val FILE_EXTENSION = "png"

        fun create(context: Context, maxBytes: Long = DEFAULT_MAX_BYTES): PngCacheStore {
            val cacheDir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
            return PngCacheStore(cacheDir = cacheDir, maxBytes = maxBytes)
        }
    }
}
