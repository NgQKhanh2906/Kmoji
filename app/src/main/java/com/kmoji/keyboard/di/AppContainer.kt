package com.kmoji.keyboard.di

import android.content.Context
import android.graphics.Bitmap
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
import com.kmoji.keyboard.features.studio.ImageImportHelper
import com.kmoji.keyboard.features.studio.MaskBrushEngine
import com.kmoji.keyboard.features.studio.StickerOutlineRenderer
import com.kmoji.keyboard.features.studio.SubjectSegmenterHelper
import com.kmoji.keyboard.features.studio.WebpStickerExporter
import com.kmoji.keyboard.ime.clipboard.ClipboardMonitor
import com.kmoji.keyboard.ime.delivery.ClipboardFallbackHandler
import com.kmoji.keyboard.ime.delivery.GifTranscoder
import com.kmoji.keyboard.ime.delivery.MimeNegotiator
import com.kmoji.keyboard.ime.delivery.PngTranscoder
import com.kmoji.keyboard.ime.delivery.ShareIntentFallbackHandler
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager
import kotlinx.coroutines.CoroutineScope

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

    fun createImageImportHelper(): ImageImportHelper = ImageImportHelper()

    fun createSubjectSegmenterHelper(): SubjectSegmenterHelper = SubjectSegmenterHelper()

    fun createMaskBrushEngine(
        originalBitmap: Bitmap,
        initialMaskedBitmap: Bitmap = originalBitmap
    ): MaskBrushEngine = MaskBrushEngine(
        originalBitmap = originalBitmap,
        initialMaskedBitmap = initialMaskedBitmap
    )

    fun createStickerOutlineRenderer(): StickerOutlineRenderer = StickerOutlineRenderer

    fun createWebpStickerExporter(): WebpStickerExporter = WebpStickerExporter()

    fun createClipboardMonitor(scope: CoroutineScope): ClipboardMonitor = ClipboardMonitor(
        context = applicationContext,
        utilityRepository = utilityRepository,
        scope = scope
    )
}
