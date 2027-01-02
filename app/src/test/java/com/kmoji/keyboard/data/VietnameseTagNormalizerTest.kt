package com.kmoji.keyboard.data

import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.data.repository.VietnameseTagNormalizer
import org.junit.Test

class VietnameseTagNormalizerTest {

    @Test
    fun normalizeStripsVietnameseDiacriticsAndConvertsDStroke() {
        val result = VietnameseTagNormalizer.normalize("hết cứu, đi đâu, đùa")
        assertThat(result).isEqualTo("het cuu di dau dua")

        assertThat(VietnameseTagNormalizer.normalize("ĐẠI HỌC, NGỦ GẬT, XỈU!"))
            .isEqualTo("dai hoc ngu gat xiu")
        assertThat(VietnameseTagNormalizer.normalize("   ")).isEmpty()
    }

    @Test
    fun cleanRawTagsTrimsDeduplicatesAndPreservesFirstReadableForm() {
        val cleaned = VietnameseTagNormalizer.cleanRawTags("  hết cứu ,  het cuu, toang , , CHỊU ")
        assertThat(cleaned).isEqualTo("hết cứu, toang, CHỊU")
        assertThat(VietnameseTagNormalizer.cleanRawTags(" , , ")).isEmpty()
    }

    @Test
    fun buildFtsPrefixQuerySanitizesInjectionAndAppendsWildcards() {
        assertThat(VietnameseTagNormalizer.buildFtsPrefixQuery("hết cứu")).isEqualTo("het* cuu*")
        assertThat(VietnameseTagNormalizer.buildFtsPrefixQuery("đùa")).isEqualTo("dua*")

        val malicious = VietnameseTagNormalizer.buildFtsPrefixQuery("\"*) OR 1=1--")
        assertThat(malicious).isEqualTo("or* 1* 1*")
        assertThat(malicious).doesNotContain("\"")
        assertThat(malicious).doesNotContain("(")
        assertThat(malicious).doesNotContain(")")
        assertThat(malicious).doesNotContain("--")
        assertThat(malicious).doesNotContain("OR")

        assertThat(VietnameseTagNormalizer.buildFtsPrefixQuery("\"*:()^--")).isNull()
        assertThat(VietnameseTagNormalizer.buildFtsPrefixQuery("   ")).isNull()
    }
}
