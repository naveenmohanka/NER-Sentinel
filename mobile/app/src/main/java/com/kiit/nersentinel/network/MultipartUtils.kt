package com.kiit.nersentinel.network

import android.content.Context
import android.net.Uri
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okio.BufferedSink
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream

object MultipartUtils {
    fun createImagePart(context: Context, imageUri: String): MultipartBody.Part {
        val uri = Uri.parse(imageUri)
        val file = if (uri.scheme == "file") uri.path?.let(::File) else null
        if (file != null && (!file.isFile || file.length() > AttachmentFormat.MAX_BYTES)) {
            throw InvalidAttachmentException("Photo unavailable or too large")
        }
        fun open(): InputStream = try {
            context.contentResolver.openInputStream(uri)
                ?: throw InvalidAttachmentException("Photo unavailable")
        } catch (_: FileNotFoundException) {
            throw InvalidAttachmentException("Photo unavailable")
        } catch (_: SecurityException) {
            throw InvalidAttachmentException("Photo access expired")
        }
        val format = open().use { AttachmentFormat.detect(it) }
        val body = file?.asRequestBody(format.mime.toMediaType()) ?: object : RequestBody() {
            // Existing content-URI reports can still upload without making another cache copy.
            override fun contentType(): MediaType = format.mime.toMediaType()
            override fun writeTo(sink: BufferedSink) {
                open().use { AttachmentFormat.copy(it, sink.outputStream()) }
            }
        }
        return MultipartBody.Part.createFormData("image", "incident.${format.extension}", body)
    }
}
