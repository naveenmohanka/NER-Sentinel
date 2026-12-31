package com.kiit.nersentinel.network

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

object LocalImageStorage {
    /** Keep one private, bounded copy so the picker grant is not needed during retries. */
    fun copyToAppStorage(context: Context, sourceUri: Uri): Uri {
        val directory = File(context.filesDir, "incident_images")
        check(directory.isDirectory || directory.mkdirs()) { "Cannot create photo directory" }
        val stream = context.contentResolver.openInputStream(sourceUri)
            ?: throw InvalidAttachmentException("Photo unavailable")
        return stream.buffered().use { input ->
            input.mark(8)
            val format = AttachmentFormat.detect(input)
            input.reset()
            val file = File(directory, "incident_${UUID.randomUUID()}.${format.extension}")
            try {
                file.outputStream().use { AttachmentFormat.copy(input, it) }
                Uri.fromFile(file)
            } catch (error: Exception) {
                file.delete()
                throw error
            }
        }
    }
}
