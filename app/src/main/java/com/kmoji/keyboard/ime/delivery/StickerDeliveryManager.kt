package com.kmoji.keyboard.ime.delivery

import android.content.ClipDescription
import android.content.Context
import android.net.Uri
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.kmoji.keyboard.data.local.KmojiFileProvider
import com.kmoji.keyboard.data.local.StickerFileStore
import com.kmoji.keyboard.data.local.entity.StickerEntity
import java.io.File

/**
 * Coordinates Kmoji's 4-tier sticker delivery pipeline across IME and companion app surfaces.
 */
@Suppress("LongParameterList")
class StickerDeliveryManager(
    private val context: Context,
    private val stickerFileStore: StickerFileStore,
    private val mimeNegotiator: MimeNegotiator,
    private val gifTranscoder: GifTranscoder,
    private val pngTranscoder: PngTranscoder,
    private val clipboardFallbackHandler: ClipboardFallbackHandler,
    private val shareIntentFallbackHandler: ShareIntentFallbackHandler,
    private val uriProvider: (File) -> Uri = { file -> KmojiFileProvider.getUriForFile(context, file) },
    private val contentCommitter: (InputConnection, EditorInfo, Uri, String) -> Boolean = { ic, info, uri, mime ->
        defaultCommitContent(ic, info, uri, mime)
    }
) {

    suspend fun sendSticker(
        sticker: StickerEntity,
        editorInfo: EditorInfo?,
        inputConnection: InputConnection?
    ): StickerDeliveryResult {
        val sourceFile = resolveSourceFile(sticker.filePath)
            ?: return StickerDeliveryResult.Failed(ERROR_FILE_MISSING, MSG_FILE_MISSING)

        val negotiation = mimeNegotiator.inspect(editorInfo)
        val attempt = if (editorInfo != null && inputConnection != null) {
            trySupportedMimeTypes(
                sourceFile = sourceFile,
                sha256 = sticker.fileSha256,
                supportedMimeTypes = negotiation.supportedMimeTypes,
                editorInfo = editorInfo,
                inputConnection = inputConnection
            )
        } else {
            DirectAttempt(result = null, gifFailed = false, cachedPngFile = null)
        }

        return attempt.result ?: fallbackToClipboard(
            sourceFile = sourceFile,
            sha256 = sticker.fileSha256,
            cachedPngFile = attempt.cachedPngFile,
            negotiation = negotiation,
            gifFailed = attempt.gifFailed
        )
    }

    suspend fun shareFromApp(
        sticker: StickerEntity,
        targetPackage: String? = null
    ): StickerDeliveryResult {
        val sourceFile = resolveSourceFile(sticker.filePath)
            ?: return StickerDeliveryResult.Failed(ERROR_FILE_MISSING, MSG_FILE_MISSING)

        val pngResult = pngTranscoder.transcode(sourceFile, sticker.fileSha256)
        val pngFile = when (pngResult) {
            is TranscodeResult.Success -> pngResult.file
            is TranscodeResult.Failure -> {
                return StickerDeliveryResult.Failed(pngResult.errorCode, pngResult.userMessage)
            }
        }
        val uri = resolveUri(pngFile)
            ?: return StickerDeliveryResult.Failed(ERROR_DISK_IO, MSG_DISK_IO)
        return shareIntentFallbackHandler.shareSticker(uri, MimeNegotiator.MIME_PNG, targetPackage)
    }

    fun sharePreparedUri(uri: Uri, targetPackage: String? = null): StickerDeliveryResult {
        return shareIntentFallbackHandler.shareSticker(uri, MimeNegotiator.MIME_PNG, targetPackage)
    }

    private suspend fun trySupportedMimeTypes(
        sourceFile: File,
        sha256: String,
        supportedMimeTypes: List<String>,
        editorInfo: EditorInfo,
        inputConnection: InputConnection
    ): DirectAttempt {
        var gifFailed = false
        var cachedPngFile: File? = null
        for (mimeType in supportedMimeTypes) {
            val outcome = attemptMimeDelivery(
                sourceFile = sourceFile,
                sha256 = sha256,
                mimeType = mimeType,
                editorInfo = editorInfo,
                inputConnection = inputConnection
            )
            if (outcome.gifFailed) {
                gifFailed = true
            }
            if (outcome.pngFile != null) {
                cachedPngFile = outcome.pngFile
            }
            if (outcome.result != null) {
                return DirectAttempt(outcome.result, gifFailed, cachedPngFile)
            }
        }
        return DirectAttempt(result = null, gifFailed = gifFailed, cachedPngFile = cachedPngFile)
    }

    private suspend fun attemptMimeDelivery(
        sourceFile: File,
        sha256: String,
        mimeType: String,
        editorInfo: EditorInfo,
        inputConnection: InputConnection
    ): MimeAttemptOutcome {
        return when (mimeType) {
            MimeNegotiator.MIME_WEBP -> {
                val uri = resolveUri(sourceFile)
                val committed = uri != null && contentCommitter(inputConnection, editorInfo, uri, mimeType)
                val result = if (committed) StickerDeliveryResult.DeliveredDirect(mimeType) else null
                MimeAttemptOutcome(result = result)
            }
            MimeNegotiator.MIME_PNG -> {
                val transcode = pngTranscoder.transcode(sourceFile, sha256)
                val pngFile = (transcode as? TranscodeResult.Success)?.file
                val uri = pngFile?.let(::resolveUri)
                val committed = uri != null && contentCommitter(inputConnection, editorInfo, uri, mimeType)
                val result = if (committed) StickerDeliveryResult.DeliveredDirect(mimeType) else null
                MimeAttemptOutcome(result = result, pngFile = pngFile)
            }
            MimeNegotiator.MIME_GIF -> {
                val transcode = gifTranscoder.transcode(sourceFile, sha256)
                if (transcode !is TranscodeResult.Success) {
                    MimeAttemptOutcome(result = null, gifFailed = true)
                } else {
                    val uri = resolveUri(transcode.file)
                    val committed = uri != null && contentCommitter(inputConnection, editorInfo, uri, mimeType)
                    val result = if (committed) StickerDeliveryResult.DeliveredAsGif(transcode.cacheHit) else null
                    MimeAttemptOutcome(result = result)
                }
            }
            else -> MimeAttemptOutcome(result = null)
        }
    }

    private suspend fun fallbackToClipboard(
        sourceFile: File,
        sha256: String,
        cachedPngFile: File?,
        negotiation: MimeNegotiationResult,
        gifFailed: Boolean
    ): StickerDeliveryResult {
        val pngFile = cachedPngFile ?: when (val transcode = pngTranscoder.transcode(sourceFile, sha256)) {
            is TranscodeResult.Success -> transcode.file
            is TranscodeResult.Failure -> {
                return StickerDeliveryResult.Failed(transcode.errorCode, transcode.userMessage)
            }
        }
        val uri = resolveUri(pngFile)
            ?: return StickerDeliveryResult.Failed(ERROR_DISK_IO, MSG_DISK_IO)
        val copyResult = clipboardFallbackHandler.copyUri(uri, MimeNegotiator.MIME_PNG)
        if (copyResult.isFailure) {
            return StickerDeliveryResult.Failed(ERROR_DISK_IO, MSG_DISK_IO)
        }
        val reason = buildClipboardReason(negotiation.appDisplayName, gifFailed)
        return StickerDeliveryResult.CopiedToClipboard(
            shareUri = uri,
            targetPackage = negotiation.targetPackage,
            reason = reason
        )
    }

    private fun resolveSourceFile(relativePath: String): File? {
        return try {
            val file = stickerFileStore.resolveRelativeFile(relativePath)
            if (file.isFile) file else null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun resolveUri(file: File): Uri? {
        return try {
            uriProvider(file)
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun buildClipboardReason(appDisplayName: String?, gifFailed: Boolean): String {
        return when {
            gifFailed -> MSG_GIF_FALLBACK_CLIPBOARD
            !appDisplayName.isNullOrBlank() ->
                "$appDisplayName chưa hỗ trợ chèn trực tiếp — Đã sao chép để bạn dán."
            else -> MSG_APP_FALLBACK_CLIPBOARD
        }
    }

    private data class DirectAttempt(
        val result: StickerDeliveryResult?,
        val gifFailed: Boolean,
        val cachedPngFile: File?
    )

    private data class MimeAttemptOutcome(
        val result: StickerDeliveryResult?,
        val gifFailed: Boolean = false,
        val pngFile: File? = null
    )

    companion object {
        const val ERROR_FILE_MISSING = "KMOJI_ERR_FILE_MISSING"
        const val ERROR_DISK_IO = "KMOJI_ERR_DISK_IO"

        private const val CLIP_LABEL = "Kmoji Sticker"
        private const val MSG_FILE_MISSING =
            "Không tìm thấy tệp sticker này. Vui lòng tải lại bộ sticker."
        private const val MSG_DISK_IO = "Không thể ghi dữ liệu sticker vào bộ nhớ máy."
        private const val MSG_GIF_FALLBACK_CLIPBOARD =
            "Không chuyển đổi nhanh được định dạng — Đã sao chép để bạn dán."
        private const val MSG_APP_FALLBACK_CLIPBOARD =
            "App này chưa hỗ trợ chèn trực tiếp — Đã sao chép để bạn dán."

        private fun defaultCommitContent(
            inputConnection: InputConnection,
            editorInfo: EditorInfo,
            uri: Uri,
            mimeType: String
        ): Boolean {
            val contentInfo = InputContentInfoCompat(
                uri,
                ClipDescription(CLIP_LABEL, arrayOf(mimeType)),
                null
            )
            return try {
                InputConnectionCompat.commitContent(
                    inputConnection,
                    editorInfo,
                    contentInfo,
                    InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
                    null
                )
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            } catch (_: IllegalStateException) {
                false
            }
        }
    }
}
