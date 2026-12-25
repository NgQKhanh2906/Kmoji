package com.kmoji.keyboard.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kmoji.keyboard.data.local.dao.CatalogCacheDao
import com.kmoji.keyboard.data.local.dao.ClipboardDao
import com.kmoji.keyboard.data.local.dao.KaomojiRecentDao
import com.kmoji.keyboard.data.local.dao.QuickPhraseDao
import com.kmoji.keyboard.data.local.dao.StickerDao
import com.kmoji.keyboard.data.local.entity.CatalogCacheEntity
import com.kmoji.keyboard.data.local.entity.ClipboardItemEntity
import com.kmoji.keyboard.data.local.entity.KaomojiRecentEntity
import com.kmoji.keyboard.data.local.entity.QuickPhraseEntity
import com.kmoji.keyboard.data.local.entity.RecentStickerEntity
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.data.local.entity.StickerFtsEntity
import com.kmoji.keyboard.data.local.entity.StickerPackEntity

@Database(
    entities = [
        StickerPackEntity::class,
        StickerEntity::class,
        StickerFtsEntity::class,
        RecentStickerEntity::class,
        ClipboardItemEntity::class,
        QuickPhraseEntity::class,
        KaomojiRecentEntity::class,
        CatalogCacheEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class KmojiDatabase : RoomDatabase() {

    abstract fun stickerDao(): StickerDao

    abstract fun catalogCacheDao(): CatalogCacheDao

    abstract fun clipboardDao(): ClipboardDao

    abstract fun kaomojiRecentDao(): KaomojiRecentDao

    abstract fun quickPhraseDao(): QuickPhraseDao

    companion object {
        const val DATABASE_NAME = "kmoji_database.db"

        fun create(context: Context): KmojiDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                KmojiDatabase::class.java,
                DATABASE_NAME
            )
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(foreignKeysCallback())
                .build()
        }

        fun createInMemory(context: Context): KmojiDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                KmojiDatabase::class.java
            )
                .allowMainThreadQueries()
                .addCallback(foreignKeysCallback())
                .build()
        }

        private fun foreignKeysCallback(): Callback {
            return object : Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    db.execSQL("PRAGMA foreign_keys = ON")
                }
            }
        }
    }
}
