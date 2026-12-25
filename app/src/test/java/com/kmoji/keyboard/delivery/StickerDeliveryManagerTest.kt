package com.kmoji.keyboard.delivery

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.local.GifCacheStore
import com.kmoji.keyboard.data.local.PngCacheStore
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import com.kmoji.keyboard.ime.delivery.ClipboardFallbackHandler
import com.kmoji.keyboard.ime.delivery.GifTranscoder
import com.kmoji.keyboard.ime.delivery.MimeNegotiator
import com.kmoji.keyboard.ime.delivery.PngTranscoder
import com.kmoji.keyboard.ime.delivery.ShareIntentFallbackHandler
import com.kmoji.keyboard.ime.delivery.StickerDeliveryManager
import com.kmoji.keyboard.ime.delivery.StickerDeliveryResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerDeliveryManagerTest {

    @Before
    @After
    fun resetFileProviderCache() {
        val field = FileProvider::class.java.getDeclaredField("sCache")
        field.isAccessible = true
        val cache = field.get(null) as? MutableMap<*, *>
        cache?.clear()
    }

    @Test
    fun tier1TelegramCommitsWebpAndPngOnlyAppCommitsPng(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val tgSticker = createStickerFixture(context, "pack_tg", "tg_01.webp", "1111aaaa2222bbbb")
        val tgCommitted = mutableListOf<Pair<String, Uri>>()
        val tgManager = createManager(
            context = context,
            contentCommitter = { _, _, uri, mime ->
                tgCommitted.add(mime to uri)
                true
            }
        )
        val tgInfo = EditorInfo().apply {
            packageName = "org.telegram.messenger"
            EditorInfoCompat.setContentMimeTypes(this, arrayOf("image/webp", "image/png"))
        }
        val tgResult = tgManager.sendSticker(tgSticker, tgInfo, BaseInputConnection(View(context), false))
        assertThat(tgResult).isEqualTo(StickerDeliveryResult.DeliveredDirect("image/webp"))
        assertThat(tgCommitted).hasSize(1)
        assertThat(tgCommitted.first().first).isEqualTo("image/webp")
        assertThat(tgCommitted.first().second.toString()).endsWith("tg_01.webp")

        val pngSticker = createStickerFixture(context, "pack_png", "png_01.webp", "2222bbbb3333cccc")
        val pngCommitted = mutableListOf<Pair<String, Uri>>()
        val pngManager = createManager(
            context = context,
            contentCommitter = { _, _, uri, mime ->
                pngCommitted.add(mime to uri)
                true
            }
        )
        val pngInfo = EditorInfo().apply {
            packageName = "com.example.pngchat"
            EditorInfoCompat.setContentMimeTypes(this, arrayOf("image/png"))
        }
        val pngResult = pngManager.sendSticker(pngSticker, pngInfo, BaseInputConnection(View(context), false))
        assertThat(pngResult).isEqualTo(StickerDeliveryResult.DeliveredDirect("image/png"))
        assertThat(pngCommitted).hasSize(1)
        assertThat(pngCommitted.first().first).isEqualTo("image/png")
        assertThat(pngCommitted.first().second.toString()).endsWith(".png")
    }

    @Test
    fun tier2MessengerTranscodesGifAndHitsCacheOnSecondCall(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val sticker = createStickerFixture(context, "pack_msg", "msg_01.webp", "3333cccc4444dddd")
        val committedMimes = mutableListOf<String>()
        val manager = createManager(
            context = context,
            contentCommitter = { _, _, _, mime ->
                committedMimes.add(mime)
                true
            }
        )
        val info = EditorInfo().apply {
            packageName = "com.facebook.orca"
            EditorInfoCompat.setContentMimeTypes(this, arrayOf("image/gif", "image/png"))
        }
        val ic = BaseInputConnection(View(context), false)

        val first = manager.sendSticker(sticker, info, ic)
        val second = manager.sendSticker(sticker, info, ic)

        assertThat(first).isEqualTo(StickerDeliveryResult.DeliveredAsGif(cacheHit = false))
        assertThat(second).isEqualTo(StickerDeliveryResult.DeliveredAsGif(cacheHit = true))
        assertThat(committedMimes).containsExactly("image/gif", "image/gif")
    }

    @Test
    fun tier2GifTimeoutFallsThroughToClipboard(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val sticker = createStickerFixture(context, "pack_to", "to_01.webp", "4444dddd5555eeee")
        val scheduler = Executors.newSingleThreadScheduledExecutor()
        val delayedDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                scheduler.schedule(block, 150L, TimeUnit.MILLISECONDS)
            }
        }
        try {
            val fileStore = StickerFileStore(context)
            val slowGif = GifTranscoder(GifCacheStore(fileStore.gifCacheDir), delayedDispatcher, timeoutMs = 20L)
            val manager = createManager(
                context = context,
                gifTranscoder = slowGif,
                contentCommitter = { _, _, _, _ -> false }
            )
            val info = EditorInfo().apply {
                packageName = "com.facebook.orca"
                EditorInfoCompat.setContentMimeTypes(this, arrayOf("image/gif"))
            }
            val result = manager.sendSticker(sticker, info, BaseInputConnection(View(context), false))

            assertThat(result).isInstanceOf(StickerDeliveryResult.CopiedToClipboard::class.java)
            val copied = result as? StickerDeliveryResult.CopiedToClipboard ?: error("Expected CopiedToClipboard")
            assertThat(copied.targetPackage).isEqualTo("com.facebook.orca")
            assertThat(copied.reason).contains("Không chuyển đổi nhanh được định dạng")
            assertThat(copied.shareUri.toString()).endsWith(".png")
        } finally {
            scheduler.shutdownNow()
        }
    }

    @Test
    fun tier3ZaloWithEmptyMimesCopiesPngUriToClipboard(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val sticker = createStickerFixture(context, "pack_zalo", "zalo_01.webp", "5555eeee6666ffff")
        var commitCalled = false
        val manager = createManager(
            context = context,
            contentCommitter = { _, _, _, _ ->
                commitCalled = true
                true
            }
        )
        val info = EditorInfo().apply {
            packageName = "com.zing.zalo"
            EditorInfoCompat.setContentMimeTypes(this, emptyArray())
        }

        val result = manager.sendSticker(sticker, info, BaseInputConnection(View(context), false))

        assertThat(commitCalled).isFalse()
        assertThat(result).isInstanceOf(StickerDeliveryResult.CopiedToClipboard::class.java)
        val copied = result as? StickerDeliveryResult.CopiedToClipboard ?: error("Expected CopiedToClipboard")
        assertThat(copied.targetPackage).isEqualTo("com.zing.zalo")
        assertThat(copied.reason).contains("Zalo chưa hỗ trợ chèn trực tiếp")

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val primaryClip = requireNotNull(clipboard?.primaryClip)
        assertThat(primaryClip.itemCount).isEqualTo(1)
        assertThat(primaryClip.getItemAt(0).uri).isEqualTo(copied.shareUri)

        val failingHandler = ClipboardFallbackHandler(context) { _, _, _ ->
            throw SecurityException("denied")
        }
        assertThat(failingHandler.copyUri(copied.shareUri).isFailure).isTrue()
    }

    @Test
    fun tier3CommitRejectedFallsThroughToClipboard(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val sticker = createStickerFixture(context, "pack_rej", "rej_01.webp", "6666ffff77770000")
        val attemptedMimes = mutableListOf<String>()
        val manager = createManager(
            context = context,
            contentCommitter = { _, _, _, mime ->
                attemptedMimes.add(mime)
                false
            }
        )
        val info = EditorInfo().apply {
            packageName = "org.telegram.messenger"
            EditorInfoCompat.setContentMimeTypes(this, arrayOf("image/webp", "image/png"))
        }

        val result = manager.sendSticker(sticker, info, BaseInputConnection(View(context), false))

        assertThat(attemptedMimes).containsExactly("image/webp", "image/png").inOrder()
        assertThat(result).isInstanceOf(StickerDeliveryResult.CopiedToClipboard::class.java)
        val copied = result as? StickerDeliveryResult.CopiedToClipboard ?: error("Expected CopiedToClipboard")
        assertThat(copied.targetPackage).isEqualTo("org.telegram.messenger")
        assertThat(copied.reason).contains("Telegram chưa hỗ trợ chèn trực tiếp")
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        assertThat(clipboard?.primaryClip?.getItemAt(0)?.uri).isEqualTo(copied.shareUri)
    }

    @Test
    fun tier4SharePreparedUriAndShareFromAppEmitSendIntent(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val sticker = createStickerFixture(context, "pack_share", "share_01.webp", "7777000088881111")
        val launched = mutableListOf<Intent>()
        val manager = createManager(context = context, intentLauncher = { launched.add(it) })

        val preparedUri = Uri.parse("content://com.kmoji.keyboard.fileprovider/transcoded_png_cache/demo.png")
        val bannerResult = manager.sharePreparedUri(preparedUri, "com.zing.zalo")
        assertThat(bannerResult).isEqualTo(StickerDeliveryResult.SharedViaIntent("com.zing.zalo"))

        val directIntent = launched.first()
        assertThat(directIntent.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(directIntent.type).isEqualTo("image/png")
        assertThat(directIntent.`package`).isEqualTo("com.zing.zalo")
        assertThat(IntentCompat.getParcelableExtra(directIntent, Intent.EXTRA_STREAM, Uri::class.java))
            .isEqualTo(preparedUri)
        assertThat(directIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(directIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isNotEqualTo(0)

        val appResult = manager.shareFromApp(sticker, targetPackage = null)
        assertThat(appResult).isEqualTo(StickerDeliveryResult.SharedViaIntent(null))
        val chooser = launched[1]
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        assertThat(chooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK).isNotEqualTo(0)
        val inner = requireNotNull(IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java))
        assertThat(inner.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(inner.type).isEqualTo("image/png")
        assertThat(IntentCompat.getParcelableExtra(inner, Intent.EXTRA_STREAM, Uri::class.java).toString())
            .endsWith(".png")

        val failingManager = createManager(
            context = context,
            intentLauncher = { throw ActivityNotFoundException("missing app") }
        )
        val failResult = failingManager.sharePreparedUri(preparedUri, "com.missing.app")
        assertThat(failResult).isInstanceOf(StickerDeliveryResult.Failed::class.java)
        val failed = failResult as? StickerDeliveryResult.Failed ?: error("Expected Failed")
        assertThat(failed.errorCode).isEqualTo(ShareIntentFallbackHandler.ERROR_COMMIT_REJECTED)
    }

    @Test
    fun missingSourceFileReturnsFileMissingError(): Unit = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val manager = createManager(context = context)
        val missing = StickerEntity(
            stickerId = "missing_01",
            packId = "pack_missing",
            filePath = "packs/pack_missing/does_not_exist.webp",
            fileSha256 = "9999aaaabbbbcccc",
            createdAt = 1L
        )

        val imeResult = manager.sendSticker(missing, null, null)
        val appResult = manager.shareFromApp(missing, "com.zing.zalo")

        assertThat(imeResult).isInstanceOf(StickerDeliveryResult.Failed::class.java)
        assertThat(appResult).isInstanceOf(StickerDeliveryResult.Failed::class.java)
        val imeFailed = imeResult as? StickerDeliveryResult.Failed ?: error("Expected Failed")
        val appFailed = appResult as? StickerDeliveryResult.Failed ?: error("Expected Failed")
        assertThat(imeFailed.errorCode).isEqualTo(StickerDeliveryManager.ERROR_FILE_MISSING)
        assertThat(appFailed.errorCode).isEqualTo(StickerDeliveryManager.ERROR_FILE_MISSING)
    }

    private fun createManager(
        context: Context,
        gifTranscoder: GifTranscoder? = null,
        contentCommitter: (InputConnection, EditorInfo, Uri, String) -> Boolean =
            { _, _, _, _ -> false },
        intentLauncher: (Intent) -> Unit = {}
    ): StickerDeliveryManager {
        val fileStore = StickerFileStore(context)
        val resolvedGif = gifTranscoder ?: GifTranscoder(GifCacheStore(fileStore.gifCacheDir), Dispatchers.Unconfined)
        val pngTranscoder = PngTranscoder(PngCacheStore(fileStore.pngCacheDir), Dispatchers.Unconfined)
        return StickerDeliveryManager(
            context = context,
            stickerFileStore = fileStore,
            mimeNegotiator = MimeNegotiator(),
            gifTranscoder = resolvedGif,
            pngTranscoder = pngTranscoder,
            clipboardFallbackHandler = ClipboardFallbackHandler(context),
            shareIntentFallbackHandler = ShareIntentFallbackHandler(context, intentLauncher = intentLauncher),
            contentCommitter = contentCommitter
        )
    }

    @Suppress("DEPRECATION")
    private fun createStickerFixture(
        context: Context,
        packId: String,
        fileName: String,
        sha256: String
    ): StickerEntity {
        val packDir = File(context.filesDir, "packs/$packId").apply { mkdirs() }
        val file = File(packDir, fileName)
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(33, 150, 243) }
        canvas.drawCircle(48f, 48f, 32f, paint)
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        try {
            FileOutputStream(file).use { stream ->
                assertThat(bitmap.compress(format, 90, stream)).isTrue()
            }
        } finally {
            bitmap.recycle()
        }
        return StickerEntity(
            stickerId = "${packId}_$fileName",
            packId = packId,
            filePath = "packs/$packId/$fileName",
            fileSha256 = sha256,
            createdAt = 1_700_000_000L
        )
    }
}
