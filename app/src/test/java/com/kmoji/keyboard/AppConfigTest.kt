package com.kmoji.keyboard

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppConfigTest {

    @Test
    fun applicationIdIsKmojiKeyboard() {
        assertThat(BuildConfig.APPLICATION_ID).isEqualTo("com.kmoji.keyboard")
    }

    @Test
    fun catalogBaseUrlUsesHttpsAndV1Suffix() {
        assertThat(BuildConfig.CATALOG_BASE_URL).startsWith("https://")
        assertThat(BuildConfig.CATALOG_BASE_URL).endsWith("/v1/")
    }

    @Test
    fun expectedReleaseCertSha256FieldExists() {
        assertThat(BuildConfig.EXPECTED_RELEASE_CERT_SHA256).isNotNull()
    }
}
