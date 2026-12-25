package com.kmoji.keyboard.security

enum class ImageFormat {
    JPEG,
    PNG,
    WEBP,
    UNKNOWN
}

object ImageMagicBytesValidator {

    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47,
        0x0D, 0x0A, 0x1A, 0x0A
    )

    fun detectFormat(headerBytes: ByteArray): ImageFormat {
        if (isJpeg(headerBytes)) return ImageFormat.JPEG
        if (isPng(headerBytes)) return ImageFormat.PNG
        if (isWebp(headerBytes)) return ImageFormat.WEBP
        return ImageFormat.UNKNOWN
    }

    fun validateImageBounds(
        width: Int,
        height: Int,
        maxDim: Int = 4096,
        maxBytes: Long = 15L * 1024 * 1024,
        actualBytes: Long
    ): Result<Unit> {
        if (width <= 0 || height <= 0) {
            return Result.failure(IllegalArgumentException("Invalid image dimensions: ${width}x$height"))
        }
        if (width > maxDim || height > maxDim) {
            return Result.failure(
                IllegalArgumentException("Image dimensions ${width}x$height exceed limit ${maxDim}px")
            )
        }
        if (actualBytes <= 0L || actualBytes > maxBytes) {
            return Result.failure(
                IllegalArgumentException("Image size $actualBytes bytes exceeds limit $maxBytes bytes")
            )
        }
        return Result.success(Unit)
    }

    private fun isJpeg(bytes: ByteArray): Boolean {
        return bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
    }

    private fun isPng(bytes: ByteArray): Boolean {
        if (bytes.size < PNG_SIGNATURE.size) return false
        for (i in PNG_SIGNATURE.indices) {
            if (bytes[i] != PNG_SIGNATURE[i]) return false
        }
        return true
    }

    private fun isWebp(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
    }
}
