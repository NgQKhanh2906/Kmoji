package com.kmoji.keyboard.data.repository

import com.kmoji.keyboard.security.InputSanitizer
import java.text.Normalizer
import java.util.Locale

/**
 * Normalizes Vietnamese sticker tags and search queries so accented and unaccented queries
 * match reliably against Room's `stickers_fts` FTS4 virtual table.
 */
object VietnameseTagNormalizer {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun cleanRawTags(raw: String): String {
        if (raw.isBlank()) {
            return ""
        }
        val seen = LinkedHashSet<String>()
        val cleaned = ArrayList<String>()
        for (segment in raw.split(',')) {
            val trimmed = MULTI_SPACE_REGEX.replace(segment.trim(), " ")
            if (trimmed.isEmpty()) {
                continue
            }
            val key = normalize(trimmed)
            if (key.isNotEmpty() && seen.add(key)) {
                cleaned.add(trimmed)
            }
        }
        return cleaned.joinToString(separator = ", ")
    }

    fun normalize(raw: String): String {
        if (raw.isBlank()) {
            return ""
        }
        val lowered = raw
            .lowercase(Locale.ROOT)
            .replace('đ', 'd')
        val decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD)
        val withoutMarks = DIACRITICS_REGEX.replace(decomposed, "")
        val alnumOnly = NON_ALNUM_REGEX.replace(withoutMarks, " ")
        return MULTI_SPACE_REGEX.replace(alnumOnly, " ").trim()
    }

    fun buildFtsPrefixQuery(rawQuery: String): String? {
        val sanitized = InputSanitizer.sanitizeFtsToken(rawQuery)
        val normalized = normalize(sanitized)
        if (normalized.isEmpty()) {
            return null
        }
        val tokens = normalized.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            return null
        }
        return tokens.joinToString(separator = " ") { token -> "$token*" }
    }
}
