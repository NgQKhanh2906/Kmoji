package com.kmoji.keyboard.security

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InputSanitizerTest {

    @Test
    fun sanitizeFtsTokenStripsOperatorsAndPreservesVietnamese() {
        val dirty = "\"ngủ*:(test)-^OR"
        assertThat(InputSanitizer.sanitizeFtsToken(dirty)).isEqualTo("ngủ test OR")
        assertThat(InputSanitizer.sanitizeFtsToken("   ")).isEmpty()
    }

    @Test
    fun validatePackIdAcceptsValidIdsAndRejectsTraversal() {
        assertThat(InputSanitizer.validatePackId("pack_kmoji_student_pack")).isTrue()
        assertThat(InputSanitizer.validatePackId("a1_")).isTrue()
        assertThat(InputSanitizer.validatePackId("ab")).isFalse()
        assertThat(InputSanitizer.validatePackId("../etc/passwd")).isFalse()
        assertThat(InputSanitizer.validatePackId("Pack-Upper")).isFalse()
    }

    @Test
    fun validateHttpsUrlRejectsHttpUserInfoAndMalformedUrls() {
        assertThat(InputSanitizer.validateHttpsUrl("https://cdn.example.com/v1/catalog.json")).isTrue()
        assertThat(InputSanitizer.validateHttpsUrl("http://evil.com/catalog.json")).isFalse()
        assertThat(InputSanitizer.validateHttpsUrl("https://user:pass@evil.com/a")).isFalse()
        assertThat(InputSanitizer.validateHttpsUrl("javascript:alert(1)")).isFalse()
        assertThat(InputSanitizer.validateHttpsUrl("")).isFalse()
    }

    @Test
    fun sanitizeClipboardTextDropsBlankAndTruncatesOver4000Chars() {
        assertThat(InputSanitizer.sanitizeClipboardText("   \n\t ")).isNull()
        assertThat(InputSanitizer.sanitizeClipboardText("hello")).isEqualTo("hello")
        val longText = "a".repeat(4500)
        assertThat(InputSanitizer.sanitizeClipboardText(longText)?.length).isEqualTo(4000)
    }
}
