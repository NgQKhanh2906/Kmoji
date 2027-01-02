package com.kmoji.keyboard.ime.delivery

import android.net.Uri
import java.io.File

sealed interface StickerDeliveryResult {
    data class DeliveredDirect(val mimeType: String) : StickerDeliveryResult
    data class DeliveredAsGif(val cacheHit: Boolean) : StickerDeliveryResult
    data class CopiedToClipboard(
        val shareUri: Uri,
        val targetPackage: String?,
        val reason: String
    ) : StickerDeliveryResult
    data class SharedViaIntent(val targetPackage: String?) : StickerDeliveryResult
    data class Failed(val errorCode: String, val userMessage: String) : StickerDeliveryResult
}

sealed interface TranscodeResult {
    data class Success(val file: File, val cacheHit: Boolean) : TranscodeResult
    data class Failure(val errorCode: String, val userMessage: String) : TranscodeResult
}
