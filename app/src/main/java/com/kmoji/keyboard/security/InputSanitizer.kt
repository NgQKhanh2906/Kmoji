package com.kmoji.keyboard.security

import java.net.URI
import java.util.Locale

object InputSanitizer {

    private val PACK_ID_REGEX = Regex("^[a-z0-9_]{3,64}$")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private const val MAX_CLIPBOARD_LENGTH = 4000
    private const val MAX_URL_LENGTH = 2048

    fun sanitizeFtsToken(raw: String): String {
        if (raw.isBlank()) return ""
        val stripped = NON_ALNUM_REGEX.replace(raw, " ")
        return MULTI_SPACE_REGEX.replace(stripped, " ").trim()
    }

    fun validatePackId(packId: String): Boolean {
        return PACK_ID_REGEX.matches(packId)
    }

    fun validateHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_URL_LENGTH) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host
            scheme == "https" && !host.isNullOrBlank() && uri.userInfo == null
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun sanitizeClipboardText(text: String): String? {
        if (text.isBlank()) return null
        return if (text.length > MAX_CLIPBOARD_LENGTH) {
            text.take(MAX_CLIPBOARD_LENGTH)
        } else {
            text
        }
    }
}
