package com.shido.audioconverter.data.local

import android.content.Context
import android.net.Uri
import com.shido.audioconverter.models.AudioProcessState
import dagger.hilt.android.qualifiers.ApplicationContext
import io.microshow.rxffmpeg.RxFFmpegInvoke
import io.microshow.rxffmpeg.RxFFmpegSubscriber
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalAudioProcessor @Inject constructor(
    @ApplicationContext private val context: Context
) {

    /**
     * Processes audio locally using RxFFmpeg.
     */
    fun processAudio(
        inputUri: Uri,
        outputFileName: String,
        startTimeMs: Long? = null,
        endTimeMs: Long? = null,
        isMcuProfile: Boolean = false,
        bitrate: Int = 128
    ): Flow<AudioProcessState> = callbackFlow {
        trySend(AudioProcessState.Loading)

        val inputPath = getPathFromUri(inputUri) ?: run {
            trySend(AudioProcessState.Error("Could not resolve file path"))
            close()
            return@callbackFlow
        }

        val outputFile = File(context.externalCacheDir, outputFileName)
        if (outputFile.exists()) outputFile.delete()

        // Construct FFmpeg command
        val commandList = mutableListOf<String>()
        commandList.add("ffmpeg")
        commandList.add("-y") // Overwrite output

        if (startTimeMs != null) {
            commandList.add("-ss")
            commandList.add("${startTimeMs / 1000.0}")
        }
        if (endTimeMs != null) {
            commandList.add("-to")
            commandList.add("${endTimeMs / 1000.0}")
        }

        commandList.add("-i")
        commandList.add(inputPath)

        if (isMcuProfile) {
            commandList.add("-ar")
            commandList.add("16000")
            commandList.add("-ac")
            commandList.add("1")
            commandList.add("-b:a")
            commandList.add("24k")
        } else {
            commandList.add("-b:a")
            commandList.add("${bitrate}k")
        }

        // Add fading if it's a trim/ringtone (optional logic can be improved)
        if (startTimeMs != null && endTimeMs != null) {
            val duration = (endTimeMs - startTimeMs) / 1000.0
            commandList.add("-af")
            commandList.add("afade=t=in:ss=0:d=2,afade=t=out:st=${duration - 2}:d=2")
        }

        commandList.add(outputFile.absolutePath)

        val command = commandList.toTypedArray()

        val subscriber = object : RxFFmpegSubscriber() {
            override fun onFinish() {
                trySend(AudioProcessState.Success(Uri.fromFile(outputFile)))
                close()
            }

            override fun onProgress(progress: Int, duration: Long) {
                // UI could show percentage if needed
            }

            override fun onError(message: String?) {
                trySend(AudioProcessState.Error(message ?: "FFmpeg Error"))
                close()
            }

            override fun onCancel() {
                trySend(AudioProcessState.Error("Cancelled"))
                close()
            }
        }

        RxFFmpegInvoke.getInstance().runCommand(command, subscriber)

        awaitClose {
            RxFFmpegInvoke.getInstance().exit()
        }
    }

    private fun getPathFromUri(uri: Uri): String? {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val tempFile = File(context.cacheDir, "input_ffmpeg_${System.currentTimeMillis()}")
        tempFile.outputStream().use { output ->
            inputStream.use { input ->
                input.copyTo(output)
            }
        }
        return tempFile.absolutePath
    }
}
