package com.kmoji.keyboard.di

import android.content.Context
import com.kmoji.keyboard.data.local.BundledPackSeeder
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore

class AppContainer(context: Context) {

    val applicationContext: Context = context.applicationContext

    val preferences: KmojiPreferences by lazy {
        KmojiPreferences.create(applicationContext)
    }

    val stickerFileStore: StickerFileStore by lazy {
        StickerFileStore(applicationContext)
    }

    val gifCacheStore: GifCacheStore by lazy {
        GifCacheStore.create(applicationContext)
    }

    val pngCacheStore: PngCacheStore by lazy {
        PngCacheStore.create(applicationContext)
    }

    val database: KmojiDatabase by lazy {
        KmojiDatabase.create(applicationContext)
    }

    val bundledPackSeeder: BundledPackSeeder by lazy {
        BundledPackSeeder(applicationContext, database, stickerFileStore, preferences)
    }
}
