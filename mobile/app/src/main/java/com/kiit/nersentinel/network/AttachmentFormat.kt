package com.kiit.nersentinel.network

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class InvalidAttachmentException(message: String) : IOException(message)

internal enum class AttachmentFormat(val mime: String, val extension: String) {
    JPEG("image/jpeg", "jpg"), PNG("image/png", "png");

    companion object {
        const val MAX_BYTES = 10L * 1024 * 1024

        fun detect(input: InputStream): AttachmentFormat {
            val header = ByteArray(8)
            var size = 0
            while (size < header.size) {
                val count = input.read(header, size, header.size - size)
                if (count <= 0) break
                size += count
            }
            val png = byteArrayOf(0x89.toByte(), 80, 78, 71, 13, 10, 26, 10)
            return when {
                size >= 8 && header.contentEquals(png) -> PNG
                size >= 3 && header[0] == 0xff.toByte() && header[1] == 0xd8.toByte()
                    && header[2] == 0xff.toByte() -> JPEG
                else -> throw InvalidAttachmentException("Use a JPEG or PNG photo")
            }
        }

        fun copy(input: InputStream, output: OutputStream) {
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val size = input.read(buffer)
                if (size < 0) break
                if (size == 0) continue
                total += size
                if (total > MAX_BYTES) throw InvalidAttachmentException("Photo exceeds 10 MB")
                output.write(buffer, 0, size)
            }
        }
    }
}
