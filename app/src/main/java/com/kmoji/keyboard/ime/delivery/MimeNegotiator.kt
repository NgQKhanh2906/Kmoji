package com.kmoji.keyboard.ime.delivery

import android.view.inputmethod.EditorInfo
import androidx.core.view.inputmethod.EditorInfoCompat
import java.util.Locale

enum class DeliveryTier {
    DIRECT_COMMIT,
    GIF_TRANSCODE,
    CLIPBOARD_FALLBACK
}

data class MimeNegotiationResult(
    val supportedMimeTypes: List<String>,
    val preferredTier: DeliveryTier,
    val targetPackage: String?,
    val appDisplayName: String?
)

private data class AppMimeProfile(
    val displayName: String?,
    val preferredMimeTypes: List<String>
)

/**
 * Inspects the active [EditorInfo] and resolves ordered supported MIME types plus the preferred
 * delivery tier according to the Kmoji 6-app compatibility matrix.
 */
class MimeNegotiator {

    fun inspect(editorInfo: EditorInfo?): MimeNegotiationResult {
        if (editorInfo == null) {
            return MimeNegotiationResult(
                supportedMimeTypes = emptyList(),
                preferredTier = DeliveryTier.CLIPBOARD_FALLBACK,
                targetPackage = null,
                appDisplayName = null
            )
        }
        val acceptedMimeTypes = EditorInfoCompat.getContentMimeTypes(editorInfo)
        return negotiate(editorInfo.packageName, acceptedMimeTypes)
    }

    fun negotiate(packageName: String?, acceptedMimeTypes: Array<String>): MimeNegotiationResult {
        val normalizedPackage = packageName?.trim()?.takeIf { it.isNotEmpty() }
        val profile = resolveProfile(normalizedPackage)
        val acceptedSet = acceptedMimeTypes
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        val supported = profile.preferredMimeTypes.filter { candidate ->
            isAccepted(candidate, acceptedSet)
        }

        return MimeNegotiationResult(
            supportedMimeTypes = supported,
            preferredTier = resolvePreferredTier(supported),
            targetPackage = normalizedPackage,
            appDisplayName = profile.displayName
        )
    }

    private fun resolveProfile(packageName: String?): AppMimeProfile {
        val key = packageName?.lowercase(Locale.ROOT) ?: return DEFAULT_PROFILE
        return APP_PROFILES[key] ?: DEFAULT_PROFILE
    }

    private fun isAccepted(candidate: String, acceptedSet: Set<String>): Boolean {
        if (candidate in acceptedSet || MIME_ANY in acceptedSet) {
            return true
        }
        val typePrefix = candidate.substringBefore('/', missingDelimiterValue = "")
        return typePrefix.isNotEmpty() && "$typePrefix/*" in acceptedSet
    }

    private fun resolvePreferredTier(supported: List<String>): DeliveryTier {
        return when {
            supported.isEmpty() -> DeliveryTier.CLIPBOARD_FALLBACK
            supported.first() == MIME_GIF -> DeliveryTier.GIF_TRANSCODE
            else -> DeliveryTier.DIRECT_COMMIT
        }
    }

    companion object {
        const val MIME_WEBP = "image/webp"
        const val MIME_PNG = "image/png"
        const val MIME_GIF = "image/gif"
        private const val MIME_ANY = "*/*"

        private val TELEGRAM_PROFILE = AppMimeProfile(
            displayName = "Telegram",
            preferredMimeTypes = listOf(MIME_WEBP, MIME_PNG)
        )
        private val MESSENGER_PROFILE = AppMimeProfile(
            displayName = "Messenger",
            preferredMimeTypes = listOf(MIME_GIF, MIME_PNG, MIME_WEBP)
        )
        private val INSTAGRAM_PROFILE = AppMimeProfile(
            displayName = "Instagram",
            preferredMimeTypes = listOf(MIME_GIF, MIME_PNG)
        )
        private val ZALO_PROFILE = AppMimeProfile(
            displayName = "Zalo",
            preferredMimeTypes = listOf(MIME_WEBP, MIME_PNG, MIME_GIF)
        )
        private val WHATSAPP_PROFILE = AppMimeProfile(
            displayName = "WhatsApp",
            preferredMimeTypes = listOf(MIME_PNG, MIME_GIF, MIME_WEBP)
        )
        private val TIKTOK_PROFILE = AppMimeProfile(
            displayName = "TikTok",
            preferredMimeTypes = listOf(MIME_GIF, MIME_PNG, MIME_WEBP)
        )
        private val DEFAULT_PROFILE = AppMimeProfile(
            displayName = null,
            preferredMimeTypes = listOf(MIME_WEBP, MIME_PNG, MIME_GIF)
        )

        private val APP_PROFILES: Map<String, AppMimeProfile> = mapOf(
            "org.telegram.messenger" to TELEGRAM_PROFILE,
            "org.telegram.messenger.web" to TELEGRAM_PROFILE,
            "com.facebook.orca" to MESSENGER_PROFILE,
            "com.facebook.mlite" to MESSENGER_PROFILE,
            "com.instagram.android" to INSTAGRAM_PROFILE,
            "com.zing.zalo" to ZALO_PROFILE,
            "com.whatsapp" to WHATSAPP_PROFILE,
            "com.whatsapp.w4b" to WHATSAPP_PROFILE,
            "com.ss.android.ugc.trill" to TIKTOK_PROFILE,
            "com.zhiliaoapp.musically" to TIKTOK_PROFILE
        )
    }
}
