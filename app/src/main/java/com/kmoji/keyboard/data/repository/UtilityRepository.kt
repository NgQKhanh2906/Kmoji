package com.kmoji.keyboard.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import com.kmoji.keyboard.data.local.entity.KaomojiRecentEntity
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.security.InputSanitizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/**
 * Manages local Clipboard history, Kaomoji catalog/recents, and Quick Phrases with
 * strict bounds (4000 chars, 30 unpinned FIFO, 20 max pinned, 24 recent kaomoji).
 */
@Suppress("TooManyFunctions")
class UtilityRepository(
    private val context: Context,
    private val database: KmojiDatabase,
    private val stickerFileStore: StickerFileStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    private val clipboardDao = database.clipboardDao()
    private val kaomojiRecentDao = database.kaomojiRecentDao()
    private val quickPhraseDao = database.quickPhraseDao()

    fun observeClipboardItems(): Flow<List<ClipboardItemEntity>> = clipboardDao.observeAll()

    suspend fun saveClipboardText(rawText: String): Result<ClipboardItemEntity?> =
        withContext(ioDispatcher) {
            val sanitized = InputSanitizer.sanitizeClipboardText(rawText)
                ?: return@withContext Result.success(null)
            val contentHash = stickerFileStore.calculateSha256(sanitized.toByteArray(Charsets.UTF_8))
            val nowMs = clockMs()
            val saved = database.withTransaction {
                val existing = clipboardDao.getByContentHash(contentHash)
                if (existing != null) {
                    clipboardDao.touchById(existing.id, nowMs)
                    existing.copy(lastUsedAt = nowMs)
                } else {
                    val insertedId = clipboardDao.insert(
                        ClipboardItemEntity(
                            content = sanitized,
                            contentHash = contentHash,
                            isPinned = false,
                            createdAt = nowMs,
                            lastUsedAt = nowMs
                        )
                    )
                    clipboardDao.trimUnpinnedClipboard(MAX_UNPINNED_CLIPBOARD_ITEMS)
                    clipboardDao.getByContentHash(contentHash) ?: ClipboardItemEntity(
                        id = insertedId,
                        content = sanitized,
                        contentHash = contentHash,
                        isPinned = false,
                        createdAt = nowMs,
                        lastUsedAt = nowMs
                    )
                }
            }
            Result.success(saved)
        }

    suspend fun setClipboardPinned(id: Long, pinned: Boolean): Result<Unit> =
        withContext(ioDispatcher) {
            val target = clipboardDao.observeAll().first().firstOrNull { it.id == id }
                ?: return@withContext Result.failure(NoSuchElementException("Clipboard item not found: $id"))
            if (pinned && !target.isPinned && clipboardDao.countPinned() >= MAX_PINNED_CLIPBOARD_ITEMS) {
                return@withContext Result.failure(IllegalStateException(ERROR_CLIPBOARD_PIN_LIMIT))
            }
            database.withTransaction {
                clipboardDao.setPinned(target.id, pinned)
                if (!pinned) {
                    clipboardDao.trimUnpinnedClipboard(MAX_UNPINNED_CLIPBOARD_ITEMS)
                }
            }
            Result.success(Unit)
        }

    suspend fun deleteClipboardItem(id: Long): Unit = withContext(ioDispatcher) {
        clipboardDao.deleteById(id)
    }

    suspend fun clearUnpinnedClipboard(): Unit = withContext(ioDispatcher) {
        clipboardDao.deleteAllUnpinned()
    }

    fun observeRecentKaomoji(limit: Int = MAX_RECENT_KAOMOJI): Flow<List<KaomojiRecentEntity>> {
        val safeLimit = limit.coerceIn(1, MAX_RECENT_KAOMOJI)
        return kaomojiRecentDao.observeRecent(safeLimit)
    }

    suspend fun recordKaomojiUsage(
        kaomojiText: String,
        category: String = DEFAULT_KAOMOJI_CATEGORY
    ): Unit = withContext(ioDispatcher) {
        val trimmed = kaomojiText.trim()
        if (trimmed.isEmpty()) {
            return@withContext
        }
        val normalizedCategory = category.trim().ifEmpty { DEFAULT_KAOMOJI_CATEGORY }
        val nowMs = clockMs()
        database.withTransaction {
            kaomojiRecentDao.upsertRecent(trimmed, normalizedCategory, nowMs)
            kaomojiRecentDao.trimRecent(MAX_RECENT_KAOMOJI)
        }
    }

    suspend fun clearRecentKaomoji(): Unit = withContext(ioDispatcher) {
        kaomojiRecentDao.clearAll()
    }

    suspend fun loadKaomojiCatalog(): Map<String, List<String>> = withContext(ioDispatcher) {
        val rawJson = try {
            context.assets.open(KAOMOJI_ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: IOException) {
            return@withContext emptyMap()
        }
        parseKaomojiCatalog(rawJson)
    }

    fun observeQuickPhrases(): Flow<List<QuickPhraseEntity>> = quickPhraseDao.observeAll()

    suspend fun addQuickPhrase(label: String, content: String): Result<QuickPhraseEntity> =
        withContext(ioDispatcher) {
            val validated = validateQuickPhrase(label, content)
                .getOrElse { return@withContext Result.failure(it) }
            val nowMs = clockMs()
            val entity = database.withTransaction {
                val nextOrder = quickPhraseDao.count() + 1
                val draft = QuickPhraseEntity(
                    label = validated.first,
                    content = validated.second,
                    sortOrder = nextOrder,
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
                val id = quickPhraseDao.insert(draft)
                draft.copy(id = id)
            }
            Result.success(entity)
        }

    suspend fun updateQuickPhrase(
        id: Long,
        label: String,
        content: String,
        sortOrder: Int
    ): Result<Unit> = withContext(ioDispatcher) {
        val validated = validateQuickPhrase(label, content)
            .getOrElse { return@withContext Result.failure(it) }
        val existing = quickPhraseDao.observeAll().first().firstOrNull { it.id == id }
            ?: return@withContext Result.failure(NoSuchElementException("Quick phrase not found: $id"))
        val updated = existing.copy(
            label = validated.first,
            content = validated.second,
            sortOrder = sortOrder,
            updatedAt = clockMs()
        )
        quickPhraseDao.update(updated)
        Result.success(Unit)
    }

    suspend fun updateQuickPhraseOrder(orderedIds: List<Long>): Unit = withContext(ioDispatcher) {
        val nowMs = clockMs()
        val distinctIds = orderedIds.distinct()
        database.withTransaction {
            distinctIds.forEachIndexed { index, id ->
                quickPhraseDao.updateSortOrder(id, index + 1, nowMs)
            }
        }
    }

    suspend fun deleteQuickPhrase(id: Long): Unit = withContext(ioDispatcher) {
        quickPhraseDao.deleteById(id)
    }

    private fun validateQuickPhrase(label: String, content: String): Result<Pair<String, String>> {
        val cleanLabel = label.trim()
        val cleanContent = content.trim()
        return when {
            cleanLabel.isEmpty() -> Result.failure(IllegalArgumentException("Label must not be blank"))
            cleanLabel.length > MAX_QUICK_PHRASE_LABEL_LENGTH -> Result.failure(
                IllegalArgumentException("Label exceeds $MAX_QUICK_PHRASE_LABEL_LENGTH characters")
            )
            cleanContent.isEmpty() -> Result.failure(IllegalArgumentException("Content must not be blank"))
            cleanContent.length > MAX_QUICK_PHRASE_CONTENT_LENGTH -> Result.failure(
                IllegalArgumentException("Content exceeds $MAX_QUICK_PHRASE_CONTENT_LENGTH characters")
            )
            else -> Result.success(cleanLabel to cleanContent)
        }
    }

    private fun parseKaomojiCatalog(rawJson: String): Map<String, List<String>> {
        return try {
            val root = JSONObject(rawJson)
            val result = LinkedHashMap<String, List<String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val category = keys.next()
                val array = root.optJSONArray(category) ?: continue
                result[category] = extractNonBlankStrings(array)
            }
            result
        } catch (_: JSONException) {
            emptyMap()
        }
    }

    private fun extractNonBlankStrings(array: JSONArray): List<String> {
        val items = ArrayList<String>(array.length())
        for (index in 0 until array.length()) {
            val value = array.optString(index, "").trim()
            if (value.isNotEmpty()) {
                items.add(value)
            }
        }
        return items
    }

    companion object {
        const val MAX_UNPINNED_CLIPBOARD_ITEMS = 30
        const val MAX_PINNED_CLIPBOARD_ITEMS = 20
        const val MAX_RECENT_KAOMOJI = 24
        const val MAX_QUICK_PHRASE_LABEL_LENGTH = 24
        const val MAX_QUICK_PHRASE_CONTENT_LENGTH = 500
        const val DEFAULT_KAOMOJI_CATEGORY = "decor"
        const val ERROR_CLIPBOARD_PIN_LIMIT = "KMOJI_ERR_CLIPBOARD_PIN_LIMIT"
        private const val KAOMOJI_ASSET_PATH = "kaomoji.json"
    }
}
