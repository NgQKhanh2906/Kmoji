package com.kmoji.keyboard.security

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ImageMagicBytesValidatorTest {

    @Test
    fun detectFormatIdentifiesJpegPngWebpAndSpoofedFiles() {
        val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val pngHeader = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47,
            0x0D, 0x0A, 0x1A, 0x0A, 0x00
        )
        val webpHeader = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII)
        val spoofedExe = "MZ\u0090\u0000fakewebp".toByteArray(Charsets.US_ASCII)

        assertThat(ImageMagicBytesValidator.detectFormat(jpegHeader)).isEqualTo(ImageFormat.JPEG)
        assertThat(ImageMagicBytesValidator.detectFormat(pngHeader)).isEqualTo(ImageFormat.PNG)
        assertThat(ImageMagicBytesValidator.detectFormat(webpHeader)).isEqualTo(ImageFormat.WEBP)
        assertThat(ImageMagicBytesValidator.detectFormat(spoofedExe)).isEqualTo(ImageFormat.UNKNOWN)
        assertThat(ImageMagicBytesValidator.detectFormat(byteArrayOf(1, 2))).isEqualTo(ImageFormat.UNKNOWN)
    }

    @Test
    fun validateImageBoundsRejectsImageBombsAndOversizedFiles() {
        assertThat(
            ImageMagicBytesValidator.validateImageBounds(
                width = 1024,
                height = 1024,
                actualBytes = 512_000L
            ).isSuccess
        ).isTrue()

        assertThat(
            ImageMagicBytesValidator.validateImageBounds(
                width = 12000,
                height = 12000,
                actualBytes = 100_000L
            ).isFailure
        ).isTrue()

        assertThat(
            ImageMagicBytesValidator.validateImageBounds(
                width = 512,
                height = 512,
                actualBytes = 20L * 1024 * 1024
            ).isFailure
        ).isTrue()

        assertThat(
            ImageMagicBytesValidator.validateImageBounds(
                width = 0,
                height = 512,
                actualBytes = 1024L
            ).isFailure
        ).isTrue()
    }
}
