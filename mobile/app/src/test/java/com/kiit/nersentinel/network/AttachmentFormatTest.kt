package com.kiit.nersentinel.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream

class AttachmentFormatTest {
    @Test fun recognizesActualHeadersInsteadOfFilename() {
        val jpeg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0)
        val png = byteArrayOf(0x89.toByte(), 80, 78, 71, 13, 10, 26, 10)
        assertEquals(AttachmentFormat.JPEG, AttachmentFormat.detect(jpeg.inputStream()))
        assertEquals(AttachmentFormat.PNG, AttachmentFormat.detect(png.inputStream()))
    }

    @Test(expected = InvalidAttachmentException::class)
    fun rejectsUnsupportedOrTruncatedHeader() {
        AttachmentFormat.detect(byteArrayOf(0xff.toByte(), 0xd8.toByte()).inputStream())
    }

    @Test fun preservesBytes() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        val output = ByteArrayOutputStream()
        AttachmentFormat.copy(bytes.inputStream(), output)
        assertArrayEquals(bytes, output.toByteArray())
    }

    @Test(expected = InvalidAttachmentException::class)
    fun rejectsOversizeBeforeWritingBeyondLimit() {
        val input = ByteArrayInputStream(ByteArray(AttachmentFormat.MAX_BYTES.toInt() + 1))
        val sink = object : OutputStream() {
            private var count = 0L
            override fun write(value: Int) { count++ }
            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                count += length
                check(count <= AttachmentFormat.MAX_BYTES)
            }
        }
        AttachmentFormat.copy(input, sink)
    }
}
