package com.kmoji.keyboard.ime.delivery

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri

/**
 * Copies a sticker content [Uri] to the system clipboard as Tier 3 delivery fallback.
 */
class ClipboardFallbackHandler(
    private val context: Context,
    private val clipboardWriter: ((Uri, String, String) -> Unit)? = null
) {

    fun copyUri(
        uri: Uri,
        mimeType: String = DEFAULT_MIME_TYPE,
        label: String = DEFAULT_LABEL
    ): Result<Unit> {
        return try {
            val writer = clipboardWriter
            if (writer != null) {
                writer(uri, mimeType, label)
            } else {
                writeToSystemClipboard(uri, label)
            }
            Result.success(Unit)
        } catch (error: SecurityException) {
            Result.failure(error)
        } catch (error: IllegalArgumentException) {
            Result.failure(error)
        } catch (error: IllegalStateException) {
            Result.failure(error)
        }
    }

    private fun writeToSystemClipboard(uri: Uri, label: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: throw IllegalStateException("ClipboardManager unavailable")
        val clip = ClipData.newUri(context.contentResolver, label, uri)
        clipboard.setPrimaryClip(clip)
    }

    companion object {
        const val DEFAULT_MIME_TYPE = "image/png"
        const val DEFAULT_LABEL = "Kmoji Sticker"
    }
}
