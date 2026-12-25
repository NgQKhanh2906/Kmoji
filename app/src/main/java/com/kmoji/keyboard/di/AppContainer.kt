package com.kmoji.keyboard.di

import android.content.Context
import com.kmoji.keyboard.BuildConfig
import com.kmoji.keyboard.data.local.BundledPackSeeder
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.KmojiDatabase
import com.kmoji.keyboard.data.local.KmojiPreferences
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.remote.CatalogApiService
import com.kmoji.keyboard.data.repository.CatalogRepository
import com.kmoji.keyboard.data.repository.StickerRepository
import com.kmoji.keyboard.data.repository.UtilityRepository
import com.kmoji.keyboard.ime.delivery.ClipboardFallbackHandler
import com.kmoji.keyboard.ime.delivery.GifTranscoder
import com.kmoji.keyboard.ime.delivery.MimeNegotiator
import com.kmoji.keyboard.ime.delivery.PngTranscoder
import com.kmoji.keyboard.ime.delivery.ShareIntentFallbackHandler
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager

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

    val stickerRepository: StickerRepository by lazy {
        StickerRepository(
            database = database,
            stickerFileStore = stickerFileStore,
            gifCacheStore = gifCacheStore,
            pngCacheStore = pngCacheStore
        )
    }

    val utilityRepository: UtilityRepository by lazy {
        UtilityRepository(
            context = applicationContext,
            database = database,
            stickerFileStore = stickerFileStore
        )
    }

    val catalogApiService: CatalogApiService by lazy {
        CatalogApiService(baseUrl = BuildConfig.CATALOG_BASE_URL)
    }

    val catalogRepository: CatalogRepository by lazy {
        CatalogRepository(
            database = database,
            apiService = catalogApiService
        )
    }

    val mimeNegotiator: MimeNegotiator by lazy {
        MimeNegotiator()
    }

    val gifTranscoder: GifTranscoder by lazy {
        GifTranscoder(gifCacheStore)
    }

    val pngTranscoder: PngTranscoder by lazy {
        PngTranscoder(pngCacheStore)
    }

    val clipboardFallbackHandler: ClipboardFallbackHandler by lazy {
        ClipboardFallbackHandler(applicationContext)
    }

    val shareIntentFallbackHandler: ShareIntentFallbackHandler by lazy {
        ShareIntentFallbackHandler(applicationContext)
    }

    val stickerDeliveryManager: StickerDeliveryManager by lazy {
        StickerDeliveryManager(
            context = applicationContext,
            stickerFileStore = stickerFileStore,
            mimeNegotiator = mimeNegotiator,
            gifTranscoder = gifTranscoder,
            pngTranscoder = pngTranscoder,
            clipboardFallbackHandler = clipboardFallbackHandler,
            shareIntentFallbackHandler = shareIntentFallbackHandler
        )
    }
}
