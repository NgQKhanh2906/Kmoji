package com.kmoji.keyboard.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kmoji.keyboard.data.local.entity.RecentStickerEntity
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO gom nhóm các truy vấn cho sticker_packs, stickers, stickers_fts và recent_stickers
 * theo đúng thiết kế trong docs/database.md nhằm giữ tính nhất quán khi thực thi @Transaction.
 */
@Suppress("TooManyFunctions")
@Dao
interface StickerDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPack(pack: StickerPackEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPackIfAbsent(pack: StickerPackEntity): Long

    @Query("SELECT * FROM sticker_packs WHERE pack_id = :packId LIMIT 1")
    suspend fun getPackById(packId: String): StickerPackEntity?

    @Query(
        "SELECT * FROM sticker_packs " +
            "WHERE is_visible_on_keyboard = 1 " +
            "ORDER BY CASE WHEN source_type = 'CUSTOM' THEN 0 ELSE 1 END, " +
            "sort_order ASC, installed_at DESC"
    )
    fun observeVisiblePacks(): Flow<List<StickerPackEntity>>

    @Query(
        "SELECT * FROM sticker_packs " +
            "ORDER BY CASE WHEN source_type = 'CUSTOM' THEN 0 ELSE 1 END, " +
            "sort_order ASC, installed_at DESC"
    )
    fun observeAllPacks(): Flow<List<StickerPackEntity>>

    @Query("UPDATE sticker_packs SET name = :name, updated_at = :updatedAt WHERE pack_id = :packId")
    suspend fun renamePack(packId: String, name: String, updatedAt: Long)

    @Query(
        "UPDATE sticker_packs SET sort_order = :sortOrder, updated_at = :updatedAt " +
            "WHERE pack_id = :packId"
    )
    suspend fun updatePackSortOrder(packId: String, sortOrder: Int, updatedAt: Long)

    @Query(
        "UPDATE sticker_packs SET is_visible_on_keyboard = :visible, updated_at = :updatedAt " +
            "WHERE pack_id = :packId"
    )
    suspend fun setPackVisibility(packId: String, visible: Boolean, updatedAt: Long)

    @Query(
        "UPDATE sticker_packs SET sticker_count = :stickerCount, size_bytes = :sizeBytes, " +
            "cover_path = :coverPath, updated_at = :updatedAt WHERE pack_id = :packId"
    )
    suspend fun updatePackStats(
        packId: String,
        stickerCount: Int,
        sizeBytes: Long,
        coverPath: String,
        updatedAt: Long
    )

    @Query("DELETE FROM sticker_packs WHERE pack_id = :packId")
    suspend fun deletePackById(packId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSticker(sticker: StickerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStickers(stickers: List<StickerEntity>)

    @Query("SELECT * FROM stickers WHERE sticker_id = :stickerId LIMIT 1")
    suspend fun getStickerById(stickerId: String): StickerEntity?

    @Query(
        "SELECT * FROM stickers WHERE pack_id = :packId " +
            "ORDER BY position ASC, created_at DESC"
    )
    fun observeStickersInPack(packId: String): Flow<List<StickerEntity>>

    @Query("SELECT * FROM stickers WHERE is_favorite = 1 ORDER BY created_at DESC")
    fun observeFavoriteStickers(): Flow<List<StickerEntity>>

    @Query(
        "SELECT s.* FROM stickers s " +
            "INNER JOIN recent_stickers r ON s.sticker_id = r.sticker_id " +
            "ORDER BY r.last_used_at DESC LIMIT :limit"
    )
    fun observeRecentStickers(limit: Int = 48): Flow<List<StickerEntity>>

    @Query(
        "SELECT s.* FROM stickers s " +
            "JOIN stickers_fts fts ON s.rowid = fts.rowid " +
            "LEFT JOIN recent_stickers r ON s.sticker_id = r.sticker_id " +
            "WHERE stickers_fts MATCH :ftsPrefixQuery " +
            "ORDER BY s.is_favorite DESC, COALESCE(r.use_count, 0) DESC, s.created_at DESC " +
            "LIMIT :limit"
    )
    suspend fun searchStickersFts(ftsPrefixQuery: String, limit: Int = 40): List<StickerEntity>

    @Query("UPDATE stickers SET is_favorite = :isFavorite WHERE sticker_id = :stickerId")
    suspend fun setStickerFavorite(stickerId: String, isFavorite: Boolean)

    @Query(
        "UPDATE stickers SET tags_raw = :tagsRaw, tags_normalized = :tagsNormalized " +
            "WHERE sticker_id = :stickerId"
    )
    suspend fun updateStickerTags(stickerId: String, tagsRaw: String, tagsNormalized: String)

    @Query("UPDATE stickers SET pack_id = :targetPackId WHERE sticker_id = :stickerId")
    suspend fun moveStickerToPack(stickerId: String, targetPackId: String)

    @Query(
        "UPDATE stickers SET pack_id = :targetPackId, file_path = :filePath " +
            "WHERE sticker_id = :stickerId"
    )
    suspend fun moveStickerToPackWithPath(stickerId: String, targetPackId: String, filePath: String)

    @Query(
        "SELECT file_path FROM stickers WHERE pack_id = :packId " +
            "ORDER BY position ASC, created_at DESC LIMIT 1"
    )
    suspend fun getFirstStickerFilePath(packId: String): String?

    @Query("DELETE FROM stickers WHERE sticker_id = :stickerId")
    suspend fun deleteStickerById(stickerId: String)

    @Query("SELECT file_sha256 FROM stickers WHERE pack_id = :packId")
    suspend fun getFileSha256sByPack(packId: String): List<String>

    @Query("SELECT COUNT(*) FROM stickers WHERE pack_id = :packId")
    suspend fun countStickersInPack(packId: String): Int

    @Query("SELECT COALESCE(SUM(size_bytes), 0) FROM stickers WHERE pack_id = :packId")
    suspend fun sumStickerSizeBytesInPack(packId: String): Long

    @Query(
        "INSERT INTO recent_stickers (sticker_id, last_used_at, use_count) " +
            "VALUES (:stickerId, :nowMs, 1) " +
            "ON CONFLICT(sticker_id) DO UPDATE SET " +
            "last_used_at = excluded.last_used_at, use_count = use_count + 1"
    )
    suspend fun upsertRecentSticker(stickerId: String, nowMs: Long)

    @Query("SELECT * FROM recent_stickers WHERE sticker_id = :stickerId LIMIT 1")
    suspend fun getRecentSticker(stickerId: String): RecentStickerEntity?

    @Query("DELETE FROM recent_stickers WHERE sticker_id = :stickerId")
    suspend fun deleteRecentSticker(stickerId: String)
}
