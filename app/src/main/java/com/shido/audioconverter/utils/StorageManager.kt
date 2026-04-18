package com.shido.audioconverter.utils

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.InputStream

class StorageManager(private val context: Context) {

    /**
     * Saves an audio file from the app's internal cache to the public Music or Downloads folder.
     */
    fun saveToPublicStorage(tempUri: Uri, fileName: String): Uri? {
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, getMimeTypeFromFileName(fileName))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/AudioConverter")
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val destinationUri = resolver.insert(collection, contentValues) ?: return null

        try {
            resolver.openOutputStream(destinationUri)?.use { output ->
                context.contentResolver.openInputStream(tempUri)?.use { input ->
                    input.copyTo(output)
                }
            }
            return destinationUri
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    /**
     * Saves audio to a user-selected folder via SAF.
     */
    fun saveToSelectedFolder(tempUri: Uri, fileName: String, folderUri: Uri): Uri? {
        try {
            val rootFolder = DocumentFile.fromTreeUri(context, folderUri) ?: return null
            val newFile = rootFolder.createFile(getMimeTypeFromFileName(fileName), fileName) ?: return null
            
            context.contentResolver.openOutputStream(newFile.uri)?.use { output ->
                context.contentResolver.openInputStream(tempUri)?.use { input ->
                    input.copyTo(output)
                }
            }
            return newFile.uri
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    private fun getMimeTypeFromFileName(fileName: String): String {
        return when {
            fileName.endsWith(".wav", true) -> "audio/wav"
            fileName.endsWith(".ogg", true) -> "audio/ogg"
            fileName.endsWith(".aac", true) -> "audio/aac"
            else -> "audio/mpeg"
        }
    }
}
