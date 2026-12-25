package com.kmoji.keyboard.studio

import android.graphics.Bitmap
import com.google.common.truth.Truth.assertThat
import com.google.mlkit.common.MlKitException
import com.kmoji.keyboard.features.studio.SegmentationResult
import com.kmoji.keyboard.features.studio.SegmenterBackend
import com.kmoji.keyboard.features.studio.SegmenterOutput
import com.kmoji.keyboard.features.studio.SubjectSegmenterHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SubjectSegmenterHelperTest {

    private lateinit var inputBitmap: Bitmap
    private lateinit var foregroundBitmap: Bitmap

    @Before
    fun setUp() {
        inputBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        foregroundBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
    }

    @After
    fun tearDown() {
        if (!inputBitmap.isRecycled) inputBitmap.recycle()
        if (!foregroundBitmap.isRecycled) foregroundBitmap.recycle()
    }

    @Test
    fun returnsSuccessWithForegroundBitmapAndConfidenceMask() = runBlocking {
        val mask = FloatArray(32 * 32) { 0.9f }
        val helper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend { SegmenterOutput(foregroundBitmap, mask) }
        )

        val result = helper.segment(inputBitmap)

        assertThat(result).isInstanceOf(SegmentationResult.Success::class.java)
        check(result is SegmentationResult.Success)
        assertThat(result.foregroundBitmap).isSameInstanceAs(foregroundBitmap)
        assertThat(result.confidenceMask).isEqualTo(mask)
        helper.close()
    }

    @Test
    fun returnsNoGmsFallbackWhenMlKitUnavailableWithoutDownloadHint() = runBlocking {
        val helper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend {
                throw MlKitException("Google Play Services unavailable", MlKitException.UNAVAILABLE)
            }
        )

        val result = helper.segment(inputBitmap)

        assertThat(result).isInstanceOf(SegmentationResult.FallbackToManual::class.java)
        check(result is SegmentationResult.FallbackToManual)
        assertThat(result.errorCode).isEqualTo(SubjectSegmenterHelper.ERROR_CODE_NO_GMS)
        helper.close()
    }

    @Test
    fun returnsModelPendingFallbackWhenOptionalModuleDownloading() = runBlocking {
        val helper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend {
                throw MlKitException(
                    "Waiting for the subject segmentation optional module to be downloaded. Please wait.",
                    MlKitException.UNAVAILABLE
                )
            }
        )

        val result = helper.segment(inputBitmap)

        assertThat(result).isInstanceOf(SegmentationResult.FallbackToManual::class.java)
        check(result is SegmentationResult.FallbackToManual)
        assertThat(result.errorCode).isEqualTo(SubjectSegmenterHelper.ERROR_CODE_MODEL_PENDING)
        helper.close()
    }

    @Test
    fun returnsNoGmsFallbackOnIllegalStateSecurityOrNullOutput() = runBlocking {
        val illegalStateHelper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend { throw IllegalStateException("Play Services missing") }
        )
        val securityHelper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend { throw SecurityException("Permission denied") }
        )
        val nullOutputHelper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend { SegmenterOutput(foregroundBitmap = null) }
        )

        val stateResult = illegalStateHelper.segment(inputBitmap)
        val secResult = securityHelper.segment(inputBitmap)
        val nullResult = nullOutputHelper.segment(inputBitmap)

        check(stateResult is SegmentationResult.FallbackToManual)
        check(secResult is SegmentationResult.FallbackToManual)
        check(nullResult is SegmentationResult.FallbackToManual)
        assertThat(stateResult.errorCode).isEqualTo(SubjectSegmenterHelper.ERROR_CODE_NO_GMS)
        assertThat(secResult.errorCode).isEqualTo(SubjectSegmenterHelper.ERROR_CODE_NO_GMS)
        assertThat(nullResult.errorCode).isEqualTo(SubjectSegmenterHelper.ERROR_CODE_NO_GMS)
    }

    @Test
    fun propagatesCancellationExceptionAndDelegatesClose() = runBlocking {
        var closed = false
        val helper = SubjectSegmenterHelper(
            backend = FakeSegmenterBackend(
                onClose = { closed = true },
                handler = { throw CancellationException("Cancelled by caller") }
            )
        )

        var caughtCancellation = false
        try {
            helper.segment(inputBitmap)
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertThat(caughtCancellation).isTrue()

        helper.close()
        assertThat(closed).isTrue()
    }

    private class FakeSegmenterBackend(
        private val onClose: () -> Unit = {},
        private val handler: suspend (Bitmap) -> SegmenterOutput
    ) : SegmenterBackend {
        override suspend fun process(bitmap: Bitmap): SegmenterOutput = handler(bitmap)

        override fun close() {
            onClose()
        }
    }
}
