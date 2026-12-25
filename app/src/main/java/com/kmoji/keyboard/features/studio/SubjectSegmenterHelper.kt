package com.kmoji.keyboard.features.studio

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.Closeable
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface SegmentationResult {
    class Success(
        val foregroundBitmap: Bitmap,
        val confidenceMask: FloatArray? = null
    ) : SegmentationResult

    data class FallbackToManual(
        val errorCode: String,
        val userMessage: String
    ) : SegmentationResult
}

class SegmenterOutput(
    val foregroundBitmap: Bitmap?,
    val confidenceMask: FloatArray? = null
)

interface SegmenterBackend : Closeable {
    suspend fun process(bitmap: Bitmap): SegmenterOutput

    override fun close() {
        // No-op by default for lightweight backends and tests.
    }
}

class MlKitSubjectSegmenterBackend : SegmenterBackend {

    private var client: SubjectSegmenter? = null

    override suspend fun process(bitmap: Bitmap): SegmenterOutput {
        val segmenter = client ?: SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .enableForegroundConfidenceMask()
                .build()
        ).also { created ->
            client = created
        }

        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val result = segmenter.process(inputImage).awaitTask()
        val maskBuffer = result.foregroundConfidenceMask
        val maskArray = maskBuffer?.let { buffer ->
            val copy = buffer.duplicate()
            copy.rewind()
            FloatArray(copy.remaining()).also { target -> copy.get(target) }
        }
        return SegmenterOutput(
            foregroundBitmap = result.foregroundBitmap,
            confidenceMask = maskArray
        )
    }

    override fun close() {
        client?.close()
        client = null
    }
}

class SubjectSegmenterHelper(
    private val backend: SegmenterBackend = MlKitSubjectSegmenterBackend()
) : Closeable {

    suspend fun segment(bitmap: Bitmap): SegmentationResult {
        return try {
            val output = backend.process(bitmap)
            val foreground = output.foregroundBitmap
            if (foreground != null) {
                SegmentationResult.Success(
                    foregroundBitmap = foreground,
                    confidenceMask = output.confidenceMask
                )
            } else {
                NO_GMS_FALLBACK
            }
        } catch (expectedCancel: CancellationException) {
            throw expectedCancel
        } catch (mlKitException: MlKitException) {
            if (isModelPendingMessage(mlKitException.message)) MODEL_PENDING_FALLBACK else NO_GMS_FALLBACK
        } catch (_: IllegalStateException) {
            NO_GMS_FALLBACK
        } catch (_: SecurityException) {
            NO_GMS_FALLBACK
        } catch (_: UnsupportedOperationException) {
            NO_GMS_FALLBACK
        } catch (_: NoClassDefFoundError) {
            NO_GMS_FALLBACK
        }
    }

    override fun close() {
        backend.close()
    }

    private fun isModelPendingMessage(rawMessage: String?): Boolean {
        val msg = rawMessage.orEmpty().lowercase(Locale.ROOT)
        return msg.contains("optional module") ||
            msg.contains("waiting") ||
            msg.contains("download")
    }

    companion object {
        const val ERROR_CODE_NO_GMS = "KMOJI_ERR_MLKIT_NO_GMS"
        const val ERROR_MESSAGE_NO_GMS =
            "Tính năng tách nền AI cần Google Play Services. Bạn có thể cắt thủ công bằng cọ."
        const val ERROR_CODE_MODEL_PENDING = "KMOJI_ERR_MLKIT_MODEL_PENDING"
        const val ERROR_MESSAGE_MODEL_PENDING =
            "Đang chuẩn bị công cụ tách nền AI lần đầu (cần mạng 1 lần)."

        private val NO_GMS_FALLBACK = SegmentationResult.FallbackToManual(
            errorCode = ERROR_CODE_NO_GMS,
            userMessage = ERROR_MESSAGE_NO_GMS
        )

        private val MODEL_PENDING_FALLBACK = SegmentationResult.FallbackToManual(
            errorCode = ERROR_CODE_MODEL_PENDING,
            userMessage = ERROR_MESSAGE_MODEL_PENDING
        )
    }
}

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value ->
        if (continuation.isActive) {
            continuation.resume(value)
        }
    }
    addOnFailureListener { exception ->
        if (continuation.isActive) {
            continuation.resumeWithException(exception)
        }
    }
    addOnCanceledListener {
        if (continuation.isActive) {
            continuation.cancel()
        }
    }
}
