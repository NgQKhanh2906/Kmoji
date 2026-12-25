package com.kmoji.keyboard.data.local

import android.content.Context
import androidx.room.withTransaction
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer
import java.util.Locale

class BundledPackSeeder(
    private val context: Context,
    private val database: KmojiDatabase,
    private val fileStore: StickerFileStore,
    private val preferences: KmojiPreferences
) {

    suspend fun seedIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val currentVersion = preferences.prefsFlow.first().bundledSeedVersion
        val existingFluent = database.stickerDao().getPackById(FLUENT_PACK_ID)
        if (currentVersion >= CURRENT_BUNDLED_SEED_VERSION && existingFluent != null) {
            return@withContext false
        }

        val nowMs = System.currentTimeMillis()
        val seededPacks = BUNDLED_PACK_IDS.mapIndexed { sortOrder, packId ->
            preparePackFromAssets(packId, sortOrder, nowMs)
        }
        val quickPhrases = readQuickPhrasesFromAssets(nowMs)

        database.withTransaction {
            val stickerDao = database.stickerDao()
            val quickPhraseDao = database.quickPhraseDao()
            seededPacks.forEach { seeded ->
                stickerDao.insertPack(seeded.pack)
                stickerDao.insertStickers(seeded.stickers)
            }
            if (quickPhraseDao.count() == 0 && quickPhrases.isNotEmpty()) {
                quickPhraseDao.insertAll(quickPhrases)
            }
        }

        preferences.setBundledSeedVersion(CURRENT_BUNDLED_SEED_VERSION)
        true
    }

    private fun preparePackFromAssets(
        packId: String,
        sortOrder: Int,
        nowMs: Long
    ): SeededPackPayload {
        val assetPackDir = "$BUNDLED_ASSETS_DIR/$packId"
        val manifestJson = JSONObject(readAssetText("$assetPackDir/$MANIFEST_FILE_NAME"))
        val targetPackDir = fileStore.packDir(packId)
        if (!targetPackDir.exists()) {
            targetPackDir.mkdirs()
        }

        val coverFileName = manifestJson.optString("cover_file", DEFAULT_COVER_FILE)
        copyAssetFile("$assetPackDir/$coverFileName", targetPackDir, coverFileName)
        val relativeCoverPath = "${StickerFileStore.PACKS_DIR_NAME}/$packId/$coverFileName"

        val stickersArray = manifestJson.getJSONArray("stickers")
        val stickers = mutableListOf<StickerEntity>()
        var totalSizeBytes = 0L
        for (index in 0 until stickersArray.length()) {
            val item = stickersArray.getJSONObject(index)
            val entity = copyAndBuildSticker(
                targetPackDir = targetPackDir,
                packId = packId,
                item = item,
                fallbackPosition = index + 1,
                nowMs = nowMs
            )
            stickers.add(entity)
            totalSizeBytes += entity.sizeBytes
        }

        val packEntity = StickerPackEntity(
            packId = packId,
            name = manifestJson.optString("name", packId),
            author = manifestJson.optString("author", ""),
            license = manifestJson.optString("license", "CC0"),
            attributionUrl = manifestJson.optString("attribution_url", ""),
            category = manifestJson.optString("category", "custom"),
            sourceType = SOURCE_TYPE_BUNDLED,
            version = manifestJson.optInt("version", 1),
            coverPath = relativeCoverPath,
            isVisibleOnKeyboard = true,
            sortOrder = sortOrder,
            stickerCount = stickers.size,
            sizeBytes = totalSizeBytes,
            sha256 = null,
            installedAt = nowMs,
            updatedAt = nowMs
        )
        return SeededPackPayload(pack = packEntity, stickers = stickers)
    }

    private fun copyAndBuildSticker(
        targetPackDir: File,
        packId: String,
        item: JSONObject,
        fallbackPosition: Int,
        nowMs: Long
    ): StickerEntity {
        val assetPackDir = "$BUNDLED_ASSETS_DIR/$packId"
        val fileName = item.getString("file")
        val destFile = copyAssetFile("$assetPackDir/$fileName", targetPackDir, fileName)
        val tagsRaw = joinTags(item.optJSONArray("tags"))
        return StickerEntity(
            stickerId = item.getString("sticker_id"),
            packId = packId,
            filePath = "${StickerFileStore.PACKS_DIR_NAME}/$packId/$fileName",
            fileSha256 = fileStore.calculateSha256(destFile),
            mimeType = item.optString("mime_type", DEFAULT_MIME_TYPE),
            width = item.optInt("width", DEFAULT_STICKER_SIZE_PX),
            height = item.optInt("height", DEFAULT_STICKER_SIZE_PX),
            sizeBytes = destFile.length(),
            tagsRaw = tagsRaw,
            tagsNormalized = normalizeTags(tagsRaw),
            isFavorite = false,
            position = item.optInt("position", fallbackPosition),
            createdAt = nowMs
        )
    }

    private fun readQuickPhrasesFromAssets(nowMs: Long): List<QuickPhraseEntity> {
        val rawArray = JSONArray(readAssetText(QUICK_PHRASES_ASSET_PATH))
        val phrases = mutableListOf<QuickPhraseEntity>()
        for (index in 0 until rawArray.length()) {
            val item = rawArray.getJSONObject(index)
            phrases.add(
                QuickPhraseEntity(
                    label = item.getString("label"),
                    content = item.getString("content"),
                    sortOrder = item.optInt("sort_order", index + 1),
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
            )
        }
        return phrases
    }

    private fun copyAssetFile(assetPath: String, targetDir: File, fileName: String): File {
        val destFile = fileStore.resolveSafeSubpath(targetDir, fileName)
        destFile.parentFile?.let { parent ->
            if (!parent.exists()) {
                parent.mkdirs()
            }
        }
        context.assets.open(assetPath).use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return destFile
    }

    private fun readAssetText(assetPath: String): String {
        return context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { reader ->
            reader.readText()
        }
    }

    private fun joinTags(tagsArray: JSONArray?): String {
        if (tagsArray == null || tagsArray.length() == 0) {
            return ""
        }
        val items = ArrayList<String>(tagsArray.length())
        for (index in 0 until tagsArray.length()) {
            val tag = tagsArray.optString(index, "").trim()
            if (tag.isNotEmpty()) {
                items.add(tag)
            }
        }
        return items.joinToString(separator = ", ")
    }

    private fun normalizeTags(raw: String): String {
        val lowered = raw.lowercase(Locale.ROOT).replace('đ', 'd')
        val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        val withoutMarks = DIACRITICS_REGEX.replace(decomposed, "")
        return NON_ALNUM_REGEX.replace(withoutMarks, " ").trim()
    }

    private data class SeededPackPayload(
        val pack: StickerPackEntity,
        val stickers: List<StickerEntity>
    )

    companion object {
        const val CURRENT_BUNDLED_SEED_VERSION: Int = 1
        const val FLUENT_PACK_ID: String = "kmoji_fluent_reactions"
        const val VN_DAILY_PACK_ID: String = "kmoji_vn_daily"
        private const val BUNDLED_ASSETS_DIR: String = "bundled_packs"
        private const val MANIFEST_FILE_NAME: String = "pack.json"
        private const val DEFAULT_COVER_FILE: String = "cover.webp"
        private const val QUICK_PHRASES_ASSET_PATH: String = "quick_phrases.json"
        private const val SOURCE_TYPE_BUNDLED: String = "BUNDLED"
        private const val DEFAULT_MIME_TYPE: String = "image/webp"
        private const val DEFAULT_STICKER_SIZE_PX: Int = 512

        private val BUNDLED_PACK_IDS: List<String> = listOf(FLUENT_PACK_ID, VN_DAILY_PACK_ID)
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
        private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")
    }
}
