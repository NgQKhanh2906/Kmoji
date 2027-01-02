// Hosts both GifCacheStore and shared internal LruMediaCache per TASK-11 file specification.
@file:Suppress("TooManyFunctions")

package com.kmoji.keyboard.data.local

import android.content.Context
import java.io.File
import java.util.Locale

class GifCacheStore(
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
        const val DEFAULT_MAX_BYTES = 50L * 1024L * 1024L
        const val CACHE_DIR_NAME = "gif_cache"
        const val FILE_EXTENSION = "gif"

        fun create(context: Context, maxBytes: Long = DEFAULT_MAX_BYTES): GifCacheStore {
            val cacheDir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)
            return GifCacheStore(cacheDir = cacheDir, maxBytes = maxBytes)
        }
    }
}

internal class LruMediaCache(
    private val cacheDir: File,
    fileExtension: String,
    private val maxBytes: Long
) {

    private val lock = Any()
    private val normalizedExtension = fileExtension.lowercase(Locale.ROOT)

    init {
        require(maxBytes > 0L) { "maxBytes must be positive" }
        require(EXTENSION_REGEX.matches(normalizedExtension)) { "Invalid cache file extension" }
    }

    fun get(sha256: String): File? = synchronized(lock) {
        val target = fileFor(sha256)
        if (!target.isFile) {
            return null
        }
        target.setLastModified(System.currentTimeMillis())
        target
    }

    fun fileFor(sha256: String): File {
        require(SHA256_KEY_REGEX.matches(sha256)) { "Invalid cache key: expected 1-128 hex characters" }
        val normalizedKey = sha256.lowercase(Locale.ROOT)
        val baseDir = cacheDir.canonicalFile
        val target = File(baseDir, "$normalizedKey.$normalizedExtension").canonicalFile
        val basePrefix = if (baseDir.path.endsWith(File.separator)) {
            baseDir.path
        } else {
            "${baseDir.path}${File.separator}"
        }
        if (!target.path.startsWith(basePrefix)) {
            throw SecurityException("Cache path escapes cacheDir")
        }
        return target
    }

    fun put(sha256: String, bytes: ByteArray, lastModifiedMs: Long? = null): File = synchronized(lock) {
        val target = fileFor(sha256)
        val baseDir = ensureCacheDir()
        val tempFile = File.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX, baseDir)
        try {
            tempFile.writeBytes(bytes)
            moveTempFile(tempFile, target)
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
        target.setLastModified(lastModifiedMs ?: System.currentTimeMillis())
        evictIfNeeded()
        target
    }

    private fun moveTempFile(tempFile: File, target: File) {
        if (tempFile.renameTo(target)) {
            return
        }
        if (target.exists()) {
            target.delete()
        }
        if (!tempFile.renameTo(target)) {
            tempFile.copyTo(target, overwrite = true)
        }
    }

    fun evictIfNeeded(): Unit = synchronized(lock) {
        val files = listCacheFiles()
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) {
            return
        }
        val sorted = files.sortedWith(compareBy<File>({ it.lastModified() }, { it.name }))
        for (file in sorted) {
            if (total <= maxBytes) {
                break
            }
            val size = file.length()
            if (file.delete()) {
                total -= size
            }
        }
    }

    fun totalSizeBytes(): Long = synchronized(lock) {
        listCacheFiles().sumOf { it.length() }
    }

    fun deleteBySha256List(sha256List: List<String>): Int = synchronized(lock) {
        var deletedCount = 0
        for (sha256 in sha256List) {
            val target = fileFor(sha256)
            if (target.exists() && target.delete()) {
                deletedCount++
            }
        }
        deletedCount
    }

    fun clearAll(): Boolean = synchronized(lock) {
        val baseDir = cacheDir.canonicalFile
        if (!baseDir.exists()) {
            return true
        }
        val children = baseDir.listFiles().orEmpty()
        var allDeleted = true
        for (child in children) {
            val deleted = if (child.isDirectory) child.deleteRecursively() else child.delete()
            if (!deleted) {
                allDeleted = false
            }
        }
        allDeleted
    }

    private fun ensureCacheDir(): File {
        val baseDir = cacheDir.canonicalFile
        if (!baseDir.exists()) {
            baseDir.mkdirs()
        }
        return baseDir
    }

    private fun listCacheFiles(): List<File> {
        val baseDir = cacheDir.canonicalFile
        if (!baseDir.isDirectory) {
            return emptyList()
        }
        val suffix = ".$normalizedExtension"
        return baseDir.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(suffix) }
    }

    private companion object {
        val SHA256_KEY_REGEX = Regex("^[a-fA-F0-9]{1,128}$")
        val EXTENSION_REGEX = Regex("^[a-z0-9]{1,10}$")
        const val TEMP_FILE_PREFIX = "kmoji_"
        const val TEMP_FILE_SUFFIX = ".tmp"
    }
}
