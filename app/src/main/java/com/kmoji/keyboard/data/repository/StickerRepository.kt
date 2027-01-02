package com.kmoji.keyboard.data.repository

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Coordinates reactive reads, FTS4 Vietnamese search, favorites, recents, and atomic
 * Room + filesystem + media-cache CRUD operations for sticker packs and stickers.
 */
@Suppress("TooManyFunctions")
class StickerRepository(
    private val database: KmojiDatabase,
    private val stickerFileStore: StickerFileStore,
    private val gifCacheStore: GifCacheStore,
    private val pngCacheStore: PngCacheStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    private val stickerDao = database.stickerDao()

    fun observeVisiblePacks(): Flow<List<StickerPackEntity>> = stickerDao.observeVisiblePacks()

    fun observeAllPacks(): Flow<List<StickerPackEntity>> = stickerDao.observeAllPacks()

    fun observeStickersInPack(packId: String): Flow<List<StickerEntity>> =
        stickerDao.observeStickersInPack(packId)

    fun observeRecentStickers(limit: Int = DEFAULT_RECENT_LIMIT): Flow<List<StickerEntity>> {
        val safeLimit = limit.coerceIn(1, MAX_QUERY_LIMIT)
        return stickerDao.observeRecentStickers(safeLimit)
    }

    fun observeFavoriteStickers(): Flow<List<StickerEntity>> = stickerDao.observeFavoriteStickers()

    suspend fun getPackById(packId: String): StickerPackEntity? = withContext(ioDispatcher) {
        stickerDao.getPackById(packId)
    }

    suspend fun getStickerById(stickerId: String): StickerEntity? = withContext(ioDispatcher) {
        stickerDao.getStickerById(stickerId)
    }

    suspend fun searchStickersFts(
        rawQuery: String,
        limit: Int = DEFAULT_SEARCH_LIMIT
    ): List<StickerEntity> = withContext(ioDispatcher) {
        val ftsQuery = VietnameseTagNormalizer.buildFtsPrefixQuery(rawQuery)
            ?: return@withContext emptyList()
        val safeLimit = limit.coerceIn(1, MAX_QUERY_LIMIT)
        try {
            stickerDao.searchStickersFts(ftsQuery, safeLimit)
        } catch (_: SQLiteException) {
            emptyList()
        }
    }

    suspend fun suggestStickersForWord(
        word: String,
        limit: Int = DEFAULT_SUGGEST_LIMIT
    ): List<StickerEntity> = withContext(ioDispatcher) {
        val normalized = VietnameseTagNormalizer.normalize(word)
        val lastToken = normalized.substringAfterLast(' ').trim()
        if (lastToken.length < MIN_SUGGEST_TOKEN_LENGTH) {
            return@withContext emptyList()
        }
        searchStickersFts(lastToken, limit.coerceIn(1, MAX_SUGGEST_LIMIT))
    }

    suspend fun recordStickerUsage(stickerId: String): Unit = withContext(ioDispatcher) {
        val existing = stickerDao.getStickerById(stickerId) ?: return@withContext
        stickerDao.upsertRecentSticker(existing.stickerId, clockMs())
    }

    suspend fun toggleFavorite(stickerId: String): Boolean = withContext(ioDispatcher) {
        val existing = stickerDao.getStickerById(stickerId) ?: return@withContext false
        val nextState = !existing.isFavorite
        stickerDao.setStickerFavorite(existing.stickerId, nextState)
        nextState
    }

    suspend fun createCustomPack(name: String): Result<StickerPackEntity> = withContext(ioDispatcher) {
        val trimmed = validatePackName(name).getOrElse { return@withContext Result.failure(it) }
        val nowMs = clockMs()
        val packId = "custom_${UUID.randomUUID().toString().replace("-", "").take(CUSTOM_ID_SUFFIX_LENGTH)}"
        val entity = StickerPackEntity(
            packId = packId,
            name = trimmed,
            author = DEFAULT_CUSTOM_AUTHOR,
            license = LICENSE_USER_OWNED,
            category = CATEGORY_CUSTOM,
            sourceType = SOURCE_TYPE_CUSTOM,
            version = 1,
            coverPath = "",
            isVisibleOnKeyboard = true,
            sortOrder = 0,
            stickerCount = 0,
            sizeBytes = 0L,
            sha256 = null,
            installedAt = nowMs,
            updatedAt = nowMs
        )
        try {
            val packDir = stickerFileStore.customPackDir(packId)
            if (!packDir.exists()) {
                packDir.mkdirs()
            }
            database.withTransaction {
                stickerDao.insertPack(entity)
            }
            Result.success(entity)
        } catch (error: IOException) {
            Result.failure(error)
        } catch (error: SecurityException) {
            Result.failure(error)
        } catch (error: SQLiteException) {
            Result.failure(error)
        }
    }

    suspend fun renamePack(packId: String, newName: String): Result<Unit> = withContext(ioDispatcher) {
        val trimmed = validatePackName(newName).getOrElse { return@withContext Result.failure(it) }
        if (!InputSanitizer.validatePackId(packId)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid packId"))
        }
        val existing = stickerDao.getPackById(packId)
            ?: return@withContext Result.failure(NoSuchElementException("Pack not found: $packId"))
        database.withTransaction {
            stickerDao.renamePack(existing.packId, trimmed, clockMs())
        }
        Result.success(Unit)
    }

    suspend fun saveCustomSticker(
        packId: String = DEFAULT_CUSTOM_PACK_ID,
        sourceWebpFile: File,
        tagsRaw: String,
        width: Int = DEFAULT_STICKER_SIZE_PX,
        height: Int = DEFAULT_STICKER_SIZE_PX
    ): Result<StickerEntity> = withContext(ioDispatcher) {
        validateCustomStickerInput(packId, sourceWebpFile, width, height)
            .onFailure { return@withContext Result.failure(it) }

        val stickerId = UUID.randomUUID().toString()
        val fileName = "$stickerId.webp"
        val relativePath = "${StickerFileStore.CUSTOM_PACKS_DIR_NAME}/$packId/$fileName"
        val destFile = copyStickerToCustomDir(packId, fileName, sourceWebpFile)
            .getOrElse { return@withContext Result.failure(it) }

        persistCustomStickerEntity(
            packId = packId,
            stickerId = stickerId,
            relativePath = relativePath,
            destFile = destFile,
            tagsRaw = tagsRaw,
            width = width,
            height = height
        )
    }

    suspend fun updateStickerTags(stickerId: String, tagsRaw: String): Result<Unit> =
        withContext(ioDispatcher) {
            val existing = stickerDao.getStickerById(stickerId)
                ?: return@withContext Result.failure(NoSuchElementException("Sticker not found: $stickerId"))
            val cleaned = VietnameseTagNormalizer.cleanRawTags(tagsRaw)
            val normalized = VietnameseTagNormalizer.normalize(cleaned)
            database.withTransaction {
                stickerDao.updateStickerTags(existing.stickerId, cleaned, normalized)
            }
            Result.success(Unit)
        }

    suspend fun moveStickerToPack(stickerId: String, targetPackId: String): Result<Unit> =
        withContext(ioDispatcher) {
            if (!InputSanitizer.validatePackId(targetPackId)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid targetPackId"))
            }
            val sticker = stickerDao.getStickerById(stickerId)
                ?: return@withContext Result.failure(NoSuchElementException("Sticker not found: $stickerId"))
            val targetPack = stickerDao.getPackById(targetPackId)
                ?: return@withContext Result.failure(NoSuchElementException("Pack not found: $targetPackId"))
            if (sticker.packId == targetPack.packId) {
                return@withContext Result.success(Unit)
            }
            performStickerMove(sticker, targetPack)
        }

    suspend fun updatePackOrder(orderedPackIds: List<String>): Unit = withContext(ioDispatcher) {
        val nowMs = clockMs()
        val distinctIds = orderedPackIds.distinct()
        database.withTransaction {
            distinctIds.forEachIndexed { index, packId ->
                stickerDao.updatePackSortOrder(packId, index, nowMs)
            }
        }
    }

    suspend fun setPackVisibility(packId: String, visible: Boolean): Unit = withContext(ioDispatcher) {
        stickerDao.setPackVisibility(packId, visible, clockMs())
    }

    suspend fun deletePack(packId: String): Result<Unit> = withContext(ioDispatcher) {
        if (!InputSanitizer.validatePackId(packId)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid packId"))
        }
        val pack = stickerDao.getPackById(packId)
            ?: return@withContext Result.failure(NoSuchElementException("Pack not found: $packId"))
        val sha256List = stickerDao.getFileSha256sByPack(packId)

        database.withTransaction {
            stickerDao.deletePackById(packId)
        }
        clearMediaCaches(sha256List)
        deletePackDirectory(pack)
        Result.success(Unit)
    }

    suspend fun deleteSticker(stickerId: String): Result<Unit> = withContext(ioDispatcher) {
        val sticker = stickerDao.getStickerById(stickerId)
            ?: return@withContext Result.failure(NoSuchElementException("Sticker not found: $stickerId"))
        val nowMs = clockMs()

        database.withTransaction {
            stickerDao.deleteStickerById(sticker.stickerId)
            recomputePackStats(sticker.packId, nowMs, removedCoverCandidate = sticker.filePath)
        }
        deletePhysicalStickerFile(sticker.filePath)
        clearMediaCaches(listOf(sticker.fileSha256))
        Result.success(Unit)
    }

    private fun validatePackName(rawName: String): Result<String> {
        val trimmed = rawName.trim()
        return when {
            trimmed.isEmpty() -> Result.failure(IllegalArgumentException("Pack name must not be blank"))
            trimmed.length > MAX_PACK_NAME_LENGTH -> Result.failure(
                IllegalArgumentException("Pack name exceeds $MAX_PACK_NAME_LENGTH characters")
            )
            else -> Result.success(trimmed)
        }
    }

    private fun validateCustomStickerInput(
        packId: String,
        sourceWebpFile: File,
        width: Int,
        height: Int
    ): Result<Unit> {
        return when {
            !InputSanitizer.validatePackId(packId) ->
                Result.failure(IllegalArgumentException("Invalid packId: $packId"))
            !stickerFileStore.hasEnoughStorage() ->
                Result.failure(IllegalStateException(ERROR_STORAGE_LOW))
            !sourceWebpFile.isFile || sourceWebpFile.length() <= 0L ->
                Result.failure(IllegalArgumentException("Source sticker file is missing or empty"))
            width <= 0 || height <= 0 ->
                Result.failure(IllegalArgumentException("Sticker dimensions must be positive"))
            else -> Result.success(Unit)
        }
    }

    private fun copyStickerToCustomDir(packId: String, fileName: String, sourceFile: File): Result<File> {
        return try {
            val packDir = stickerFileStore.customPackDir(packId)
            if (!packDir.exists()) {
                packDir.mkdirs()
            }
            val destFile = stickerFileStore.resolveSafeSubpath(packDir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)
            Result.success(destFile)
        } catch (error: IOException) {
            Result.failure(error)
        } catch (error: SecurityException) {
            Result.failure(error)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun persistCustomStickerEntity(
        packId: String,
        stickerId: String,
        relativePath: String,
        destFile: File,
        tagsRaw: String,
        width: Int,
        height: Int
    ): Result<StickerEntity> {
        val nowMs = clockMs()
        val cleanedTags = VietnameseTagNormalizer.cleanRawTags(tagsRaw)
        val normalizedTags = VietnameseTagNormalizer.normalize(cleanedTags)
        val fileSha256 = stickerFileStore.calculateSha256(destFile)
        val entity = StickerEntity(
            stickerId = stickerId,
            packId = packId,
            filePath = relativePath,
            fileSha256 = fileSha256,
            mimeType = DEFAULT_MIME_TYPE,
            width = width,
            height = height,
            sizeBytes = destFile.length(),
            tagsRaw = cleanedTags,
            tagsNormalized = normalizedTags,
            isFavorite = false,
            position = 0,
            createdAt = nowMs
        )
        return try {
            database.withTransaction {
                ensureTargetPackForCustomSave(packId, nowMs)
                stickerDao.insertSticker(entity)
                recomputePackStats(packId, nowMs)
            }
            Result.success(entity)
        } catch (error: NoSuchElementException) {
            destFile.delete()
            Result.failure(error)
        } catch (error: SQLiteException) {
            destFile.delete()
            Result.failure(error)
        }
    }

    private suspend fun ensureTargetPackForCustomSave(packId: String, nowMs: Long) {
        if (packId == DEFAULT_CUSTOM_PACK_ID) {
            stickerDao.insertPackIfAbsent(
                StickerPackEntity(
                    packId = DEFAULT_CUSTOM_PACK_ID,
                    name = DEFAULT_CUSTOM_PACK_NAME,
                    author = DEFAULT_CUSTOM_AUTHOR,
                    license = LICENSE_USER_OWNED,
                    category = CATEGORY_CUSTOM,
                    sourceType = SOURCE_TYPE_CUSTOM,
                    version = 1,
                    coverPath = "",
                    isVisibleOnKeyboard = true,
                    sortOrder = 0,
                    stickerCount = 0,
                    sizeBytes = 0L,
                    sha256 = null,
                    installedAt = nowMs,
                    updatedAt = nowMs
                )
            )
            return
        }
        if (stickerDao.getPackById(packId) == null) {
            throw NoSuchElementException("Pack not found: $packId")
        }
    }

    private suspend fun performStickerMove(
        sticker: StickerEntity,
        targetPack: StickerPackEntity
    ): Result<Unit> {
        val nowMs = clockMs()
        val movedFiles = movePhysicalFileIfPresent(sticker, targetPack)
            .getOrElse { return Result.failure(it) }
        val newRelativePath = movedFiles?.newRelativePath ?: sticker.filePath
        return try {
            database.withTransaction {
                if (newRelativePath != sticker.filePath) {
                    stickerDao.moveStickerToPackWithPath(sticker.stickerId, targetPack.packId, newRelativePath)
                } else {
                    stickerDao.moveStickerToPack(sticker.stickerId, targetPack.packId)
                }
                recomputePackStats(sticker.packId, nowMs, removedCoverCandidate = sticker.filePath)
                recomputePackStats(targetPack.packId, nowMs)
            }
            movedFiles?.oldFile?.delete()
            Result.success(Unit)
        } catch (error: SQLiteException) {
            movedFiles?.newFile?.delete()
            Result.failure(error)
        }
    }

    private fun movePhysicalFileIfPresent(
        sticker: StickerEntity,
        targetPack: StickerPackEntity
    ): Result<MovedFilePair?> {
        val oldFile = try {
            stickerFileStore.resolveRelativeFile(sticker.filePath)
        } catch (_: SecurityException) {
            return Result.success(null)
        }
        if (!oldFile.isFile) {
            return Result.success(null)
        }
        return try {
            val targetDir = resolvePackDir(targetPack)
            if (!targetDir.exists()) {
                targetDir.mkdirs()
            }
            val fileName = oldFile.name
            val destFile = stickerFileStore.resolveSafeSubpath(targetDir, fileName)
            val rootName = if (targetPack.sourceType == SOURCE_TYPE_CUSTOM) {
                StickerFileStore.CUSTOM_PACKS_DIR_NAME
            } else {
                StickerFileStore.PACKS_DIR_NAME
            }
            val newRelativePath = "$rootName/${targetPack.packId}/$fileName"
            if (oldFile.canonicalFile != destFile.canonicalFile) {
                oldFile.copyTo(destFile, overwrite = true)
            }
            Result.success(MovedFilePair(oldFile, destFile, newRelativePath))
        } catch (error: IOException) {
            Result.failure(error)
        } catch (error: SecurityException) {
            Result.failure(error)
        }
    }

    private suspend fun recomputePackStats(
        packId: String,
        nowMs: Long,
        removedCoverCandidate: String? = null
    ) {
        val pack = stickerDao.getPackById(packId) ?: return
        val count = stickerDao.countStickersInPack(packId)
        val totalSize = stickerDao.sumStickerSizeBytesInPack(packId)
        val updatedCover = when {
            count == 0 -> ""
            pack.coverPath.isBlank() || pack.coverPath == removedCoverCandidate ->
                stickerDao.getFirstStickerFilePath(packId).orEmpty()
            else -> pack.coverPath
        }
        stickerDao.updatePackStats(
            packId = packId,
            stickerCount = count,
            sizeBytes = totalSize,
            coverPath = updatedCover,
            updatedAt = nowMs
        )
    }

    private fun resolvePackDir(pack: StickerPackEntity): File {
        return if (pack.sourceType == SOURCE_TYPE_CUSTOM) {
            stickerFileStore.customPackDir(pack.packId)
        } else {
            stickerFileStore.packDir(pack.packId)
        }
    }

    private fun deletePackDirectory(pack: StickerPackEntity) {
        try {
            stickerFileStore.deleteDirectoryRecursively(resolvePackDir(pack))
        } catch (_: SecurityException) {
            // Directory outside allowed app roots is never deleted.
        }
    }

    private fun deletePhysicalStickerFile(relativePath: String) {
        try {
            val file = stickerFileStore.resolveRelativeFile(relativePath)
            if (file.isFile) {
                file.delete()
            }
        } catch (_: SecurityException) {
            // Invalid path is ignored safely.
        }
    }

    private fun clearMediaCaches(sha256List: List<String>) {
        val validKeys = sha256List.filter { CACHE_KEY_REGEX.matches(it) }
        if (validKeys.isEmpty()) {
            return
        }
        gifCacheStore.deleteBySha256List(validKeys)
        pngCacheStore.deleteBySha256List(validKeys)
    }

    private data class MovedFilePair(
        val oldFile: File,
        val newFile: File,
        val newRelativePath: String
    )

    companion object {
        const val DEFAULT_CUSTOM_PACK_ID = "custom_default"
        const val DEFAULT_CUSTOM_PACK_NAME = "Của tôi"
        const val MAX_PACK_NAME_LENGTH = 40
        const val ERROR_STORAGE_LOW = "KMOJI_ERR_STORAGE_LOW"
        const val DEFAULT_RECENT_LIMIT = 48
        const val DEFAULT_SEARCH_LIMIT = 40
        const val DEFAULT_SUGGEST_LIMIT = 2

        private const val SOURCE_TYPE_CUSTOM = "CUSTOM"
        private const val CATEGORY_CUSTOM = "custom"
        private const val LICENSE_USER_OWNED = "USER_OWNED"
        private const val DEFAULT_CUSTOM_AUTHOR = "Kmoji User"
        private const val DEFAULT_MIME_TYPE = "image/webp"
        private const val DEFAULT_STICKER_SIZE_PX = 512
        private const val CUSTOM_ID_SUFFIX_LENGTH = 16
        private const val MAX_QUERY_LIMIT = 200
        private const val MAX_SUGGEST_LIMIT = 10
        private const val MIN_SUGGEST_TOKEN_LENGTH = 2
        private val CACHE_KEY_REGEX = Regex("^[a-fA-F0-9]{1,128}$")
    }
}
