package com.kmoji.keyboard.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kmoji.keyboard.data.local.entity.CatalogCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogCacheDao {

    @Query("SELECT * FROM catalog_cache WHERE cache_key = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): CatalogCacheEntity?

    @Query("SELECT * FROM catalog_cache WHERE cache_key = :cacheKey LIMIT 1")
    fun observeByKey(cacheKey: String): Flow<CatalogCacheEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: CatalogCacheEntity)

    @Query("UPDATE catalog_cache SET fetched_at = :fetchedAt WHERE cache_key = :cacheKey")
    suspend fun updateFetchedAt(cacheKey: String, fetchedAt: Long)

    @Query("DELETE FROM catalog_cache WHERE cache_key = :cacheKey")
    suspend fun deleteByKey(cacheKey: String)

    @Query("DELETE FROM catalog_cache")
    suspend fun clearAll()
}
