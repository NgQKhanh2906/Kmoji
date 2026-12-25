package com.kmoji.keyboard.ime.delivery

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Builds and dispatches Tier 4 ACTION_SEND share intents for sticker URIs.
 */
class ShareIntentFallbackHandler(
    private val context: Context,
    private val chooserTitle: String = DEFAULT_CHOOSER_TITLE,
    private val intentLauncher: (Intent) -> Unit = { intent -> context.startActivity(intent) }
) {

    fun buildShareIntent(
        uri: Uri,
        mimeType: String = DEFAULT_MIME_TYPE,
        targetPackage: String? = null
    ): Intent {
        val normalizedTarget = targetPackage?.trim()?.takeIf { it.isNotEmpty() }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (normalizedTarget != null) {
                setPackage(normalizedTarget)
            }
        }
        return if (normalizedTarget == null) {
            Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            shareIntent
        }
    }

    fun shareSticker(
        uri: Uri,
        mimeType: String = DEFAULT_MIME_TYPE,
        targetPackage: String? = null
    ): StickerDeliveryResult {
        val normalizedTarget = targetPackage?.trim()?.takeIf { it.isNotEmpty() }
        val intent = buildShareIntent(uri, mimeType, normalizedTarget)
        return try {
            intentLauncher(intent)
            StickerDeliveryResult.SharedViaIntent(normalizedTarget)
        } catch (_: ActivityNotFoundException) {
            StickerDeliveryResult.Failed(ERROR_COMMIT_REJECTED, MSG_COMMIT_REJECTED)
        } catch (_: SecurityException) {
            StickerDeliveryResult.Failed(ERROR_COMMIT_REJECTED, MSG_COMMIT_REJECTED)
        } catch (_: IllegalArgumentException) {
            StickerDeliveryResult.Failed(ERROR_COMMIT_REJECTED, MSG_COMMIT_REJECTED)
        }
    }

    companion object {
        const val DEFAULT_MIME_TYPE = "image/png"
        const val DEFAULT_CHOOSER_TITLE = "Gửi sticker bằng"
        const val ERROR_COMMIT_REJECTED = "KMOJI_ERR_COMMIT_REJECTED"
        private const val MSG_COMMIT_REJECTED =
            "App này chưa hỗ trợ chèn trực tiếp — Đã sao chép để bạn dán."
    }
}
