package com.kmoji.keyboard.data.local

import android.content.Context
import android.os.StatFs
import com.kmoji.keyboard.security.InputSanitizer
import java.io.File
import java.security.MessageDigest

class StickerFileStore(
    private val context: Context,
    private val availableBytesProvider: (File) -> Long = { dir -> StatFs(dir.path).availableBytes }
) {

    val packsRootDir: File
        get() = File(context.filesDir, PACKS_DIR_NAME)

    val customPacksRootDir: File
        get() = File(context.filesDir, CUSTOM_PACKS_DIR_NAME)

    val gifCacheDir: File
        get() = File(context.cacheDir, GIF_CACHE_DIR_NAME)

    val pngCacheDir: File
        get() = File(context.cacheDir, PNG_CACHE_DIR_NAME)

    val cameraTempDir: File
        get() = File(context.cacheDir, CAMERA_TEMP_DIR_NAME)

    fun hasEnoughStorage(minBytes: Long = MIN_STORAGE_BYTES): Boolean {
        require(minBytes >= 0L) { "minBytes must be non-negative" }
        val filesDir = context.filesDir
        if (!filesDir.exists()) {
            filesDir.mkdirs()
        }
        return availableBytesProvider(filesDir) >= minBytes
    }

    fun packDir(packId: String): File {
        require(InputSanitizer.validatePackId(packId)) { "Invalid packId: $packId" }
        return resolveSafeSubpath(packsRootDir, packId)
    }

    fun customPackDir(packId: String): File {
        require(InputSanitizer.validatePackId(packId)) { "Invalid packId: $packId" }
        return resolveSafeSubpath(customPacksRootDir, packId)
    }

    fun cameraTempFile(fileName: String): File {
        return resolveSafeSubpath(cameraTempDir, fileName)
    }

    fun resolveRelativeFile(relativePath: String): File {
        return resolveSafeSubpath(context.filesDir, relativePath)
    }

    fun resolveSafeSubpath(baseDir: File, relativePath: String): File {
        val invalidReason = when {
            relativePath.isBlank() -> "Relative path must not be blank"
            relativePath.contains('\u0000') -> "Relative path must not contain null byte"
            relativePath.startsWith('/') || relativePath.startsWith('\\') -> "Absolute path is not allowed"
            relativePath.split('/', '\\').any { it == ".." } -> "Path traversal is not allowed"
            else -> null
        }
        if (invalidReason != null) {
            throw SecurityException(invalidReason)
        }
        val canonicalBase = baseDir.canonicalFile
        val target = File(canonicalBase, relativePath).canonicalFile
        val basePrefix = canonicalBase.path + File.separator
        if (!target.path.startsWith(basePrefix)) {
            throw SecurityException("Resolved path escapes base directory")
        }
        return target
    }

    fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(HASH_BUFFER_SIZE)
        file.inputStream().use { input ->
            var bytesRead = input.read(buffer)
            while (bytesRead != -1) {
                digest.update(buffer, 0, bytesRead)
                bytesRead = input.read(buffer)
            }
        }
        return digest.digest().toLowerHex()
    }

    fun calculateSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).toLowerHex()
    }

    fun deleteDirectoryRecursively(dir: File): Boolean {
        val target = dir.canonicalFile
        val filesPrefix = context.filesDir.canonicalFile.path + File.separator
        val cachePrefix = context.cacheDir.canonicalFile.path + File.separator
        val isInsideAllowedRoot = target.path.startsWith(filesPrefix) || target.path.startsWith(cachePrefix)
        if (!isInsideAllowedRoot) {
            throw SecurityException("Refusing to delete path outside app files/cache roots")
        }
        return if (!target.exists()) true else target.deleteRecursively()
    }

    private fun ByteArray.toLowerHex(): String {
        val result = CharArray(size * 2)
        for (index in indices) {
            val value = this[index].toInt() and BYTE_MASK
            result[index * 2] = HEX_CHARS[value ushr NIBBLE_SHIFT]
            result[index * 2 + 1] = HEX_CHARS[value and NIBBLE_MASK]
        }
        return String(result)
    }

    companion object {
        const val MIN_STORAGE_BYTES: Long = 50L * 1024L * 1024L
        const val PACKS_DIR_NAME: String = "packs"
        const val CUSTOM_PACKS_DIR_NAME: String = "custom_packs"
        const val GIF_CACHE_DIR_NAME: String = "gif_cache"
        const val PNG_CACHE_DIR_NAME: String = "png_cache"
        const val CAMERA_TEMP_DIR_NAME: String = "camera_temp"
        private const val HASH_BUFFER_SIZE: Int = 8192
        private const val HEX_CHARS: String = "0123456789abcdef"
        private const val BYTE_MASK: Int = 0xFF
        private const val NIBBLE_MASK: Int = 0x0F
        private const val NIBBLE_SHIFT: Int = 4
    }
}
