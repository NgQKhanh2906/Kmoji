package com.kmoji.keyboard.data.repository

import android.database.sqlite.SQLiteException
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Coordinates reactive reads, FTS4 Vietnamese search, favorites, and recent usage tracking
 * over [KmojiDatabase].
 */
@Suppress("TooManyFunctions")
class StickerRepository(
    database: KmojiDatabase,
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

    companion object {
        const val DEFAULT_RECENT_LIMIT = 48
        const val DEFAULT_SEARCH_LIMIT = 40
        const val DEFAULT_SUGGEST_LIMIT = 2
        private const val MAX_QUERY_LIMIT = 200
        private const val MAX_SUGGEST_LIMIT = 10
        private const val MIN_SUGGEST_TOKEN_LENGTH = 2
    }
}
