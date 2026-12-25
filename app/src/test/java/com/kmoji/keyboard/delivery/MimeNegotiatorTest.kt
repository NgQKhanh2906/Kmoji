package com.kmoji.keyboard.delivery

import android.view.inputmethod.EditorInfo
import androidx.core.view.inputmethod.EditorInfoCompat
import com.google.common.truth.Truth.assertThat
import com.kmoji.keyboard.ime.delivery.DeliveryTier
import com.kmoji.keyboard.ime.delivery.MimeNegotiator
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MimeNegotiatorTest {

    private val negotiator = MimeNegotiator()

    @Test
    fun telegramPrefersWebpThenPngForBothPackages() {
        val packages = listOf("org.telegram.messenger", "org.telegram.messenger.web")
        for (pkg in packages) {
            val result = negotiator.inspect(
                editorInfo(pkg, arrayOf("image/png", "image/webp", "image/gif"))
            )
            assertThat(result.targetPackage).isEqualTo(pkg)
            assertThat(result.appDisplayName).isEqualTo("Telegram")
            assertThat(result.supportedMimeTypes).containsExactly("image/webp", "image/png").inOrder()
            assertThat(result.preferredTier).isEqualTo(DeliveryTier.DIRECT_COMMIT)
        }
    }

    @Test
    fun messengerPrefersGifThenPngThenWebpForBothPackages() {
        val packages = listOf("com.facebook.orca", "com.facebook.mlite")
        for (pkg in packages) {
            val dmResult = negotiator.inspect(
                editorInfo(pkg, arrayOf("image/webp", "image/gif", "image/png"))
            )
            assertThat(dmResult.targetPackage).isEqualTo(pkg)
            assertThat(dmResult.appDisplayName).isEqualTo("Messenger")
            assertThat(dmResult.supportedMimeTypes)
                .containsExactly("image/gif", "image/png", "image/webp")
                .inOrder()
            assertThat(dmResult.preferredTier).isEqualTo(DeliveryTier.GIF_TRANSCODE)
        }

        val webpOnly = negotiator.negotiate("com.facebook.orca", arrayOf("image/webp"))
        assertThat(webpOnly.supportedMimeTypes).containsExactly("image/webp")
        assertThat(webpOnly.preferredTier).isEqualTo(DeliveryTier.DIRECT_COMMIT)
    }

    @Test
    fun instagramPrefersGifThenPngInDmAndFallsBackWhenEmpty() {
        val dmResult = negotiator.inspect(
            editorInfo("com.instagram.android", arrayOf("image/png", "image/gif", "image/webp"))
        )
        assertThat(dmResult.appDisplayName).isEqualTo("Instagram")
        assertThat(dmResult.supportedMimeTypes).containsExactly("image/gif", "image/png").inOrder()
        assertThat(dmResult.preferredTier).isEqualTo(DeliveryTier.GIF_TRANSCODE)

        val commentResult = negotiator.inspect(
            editorInfo("com.instagram.android", emptyArray())
        )
        assertThat(commentResult.appDisplayName).isEqualTo("Instagram")
        assertThat(commentResult.supportedMimeTypes).isEmpty()
        assertThat(commentResult.preferredTier).isEqualTo(DeliveryTier.CLIPBOARD_FALLBACK)
    }

    @Test
    fun zaloChecksContentMimeTypesAndFallsBackWhenEmpty() {
        val emptyResult = negotiator.inspect(editorInfo("com.zing.zalo", emptyArray()))
        assertThat(emptyResult.targetPackage).isEqualTo("com.zing.zalo")
        assertThat(emptyResult.appDisplayName).isEqualTo("Zalo")
        assertThat(emptyResult.supportedMimeTypes).isEmpty()
        assertThat(emptyResult.preferredTier).isEqualTo(DeliveryTier.CLIPBOARD_FALLBACK)

        val pngResult = negotiator.negotiate("com.zing.zalo", arrayOf("image/png"))
        assertThat(pngResult.supportedMimeTypes).containsExactly("image/png")
        assertThat(pngResult.preferredTier).isEqualTo(DeliveryTier.DIRECT_COMMIT)
    }

    @Test
    fun whatsappChecksContentMimeTypesAndPrioritizesPngOverWebp() {
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packages) {
            val emptyResult = negotiator.inspect(editorInfo(pkg, emptyArray()))
            assertThat(emptyResult.appDisplayName).isEqualTo("WhatsApp")
            assertThat(emptyResult.supportedMimeTypes).isEmpty()
            assertThat(emptyResult.preferredTier).isEqualTo(DeliveryTier.CLIPBOARD_FALLBACK)

            val multiResult = negotiator.negotiate(pkg, arrayOf("image/webp", "image/png", "image/gif"))
            assertThat(multiResult.supportedMimeTypes)
                .containsExactly("image/png", "image/gif", "image/webp")
                .inOrder()
            assertThat(multiResult.preferredTier).isEqualTo(DeliveryTier.DIRECT_COMMIT)
        }
    }

    @Test
    fun tiktokChecksContentMimeTypesForBothPackages() {
        val packages = listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically")
        for (pkg in packages) {
            val emptyResult = negotiator.inspect(editorInfo(pkg, emptyArray()))
            assertThat(emptyResult.appDisplayName).isEqualTo("TikTok")
            assertThat(emptyResult.supportedMimeTypes).isEmpty()
            assertThat(emptyResult.preferredTier).isEqualTo(DeliveryTier.CLIPBOARD_FALLBACK)

            val gifResult = negotiator.negotiate(pkg, arrayOf("image/gif"))
            assertThat(gifResult.supportedMimeTypes).containsExactly("image/gif")
            assertThat(gifResult.preferredTier).isEqualTo(DeliveryTier.GIF_TRANSCODE)
        }
    }

    @Test
    fun unknownAppUsesDefaultPriorityAndSupportsWildcardsAndCaseInsensitivity() {
        val unknown = negotiator.inspect(
            editorInfo("com.example.chat", arrayOf("IMAGE/GIF", "IMAGE/WEBP"))
        )
        assertThat(unknown.targetPackage).isEqualTo("com.example.chat")
        assertThat(unknown.appDisplayName).isNull()
        assertThat(unknown.supportedMimeTypes).containsExactly("image/webp", "image/gif").inOrder()
        assertThat(unknown.preferredTier).isEqualTo(DeliveryTier.DIRECT_COMMIT)

        val wildcard = negotiator.negotiate("com.example.chat", arrayOf("image/*"))
        assertThat(wildcard.supportedMimeTypes)
            .containsExactly("image/webp", "image/png", "image/gif")
            .inOrder()
        assertThat(wildcard.preferredTier).isEqualTo(DeliveryTier.DIRECT_COMMIT)
    }

    @Test
    fun nullEditorInfoAndEmptyMimeTypesFallBackToClipboard() {
        val nullResult = negotiator.inspect(null)
        assertThat(nullResult.supportedMimeTypes).isEmpty()
        assertThat(nullResult.preferredTier).isEqualTo(DeliveryTier.CLIPBOARD_FALLBACK)
        assertThat(nullResult.targetPackage).isNull()
        assertThat(nullResult.appDisplayName).isNull()

        val emptyUnknown = negotiator.negotiate("com.example.empty", emptyArray())
        assertThat(emptyUnknown.supportedMimeTypes).isEmpty()
        assertThat(emptyUnknown.preferredTier).isEqualTo(DeliveryTier.CLIPBOARD_FALLBACK)
        assertThat(emptyUnknown.targetPackage).isEqualTo("com.example.empty")
        assertThat(emptyUnknown.appDisplayName).isNull()
    }

    private fun editorInfo(packageName: String, mimeTypes: Array<String>): EditorInfo {
        return EditorInfo().apply {
            this.packageName = packageName
            EditorInfoCompat.setContentMimeTypes(this, mimeTypes)
        }
    }
}
