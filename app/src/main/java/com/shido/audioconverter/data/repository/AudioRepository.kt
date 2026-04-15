package com.shido.audioconverter.data.repository

import android.content.Context
import android.net.Uri
import com.shido.audioconverter.data.local.LocalAudioProcessor
import com.shido.audioconverter.models.AudioProcessState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioRepository @Inject constructor(
    private val localProcessor: LocalAudioProcessor,
    @ApplicationContext private val context: Context
) {

    fun convertAudio(uri: Uri, targetFormat: String, bitrate: Int?): Flow<AudioProcessState> {
        return localProcessor.processAudio(
            inputUri = uri,
            outputFileName = "converted_${System.currentTimeMillis()}.$targetFormat"
        )
    }

    fun compressMcu(uri: Uri): Flow<AudioProcessState> {
        return localProcessor.processAudio(
            inputUri = uri,
            outputFileName = "mcu_${System.currentTimeMillis()}.mp3",
            isMcuProfile = true
        )
    }

    fun trimAudio(
        uri: Uri,
        startTime: Double,
        endTime: Double,
        fadeIn: Double,
        fadeOut: Double,
        format: String = "mp3",
        bitrate: Int = 192
    ): Flow<AudioProcessState> {
        return localProcessor.processAudio(
            inputUri = uri,
            outputFileName = "trimmed_${System.currentTimeMillis()}.$format",
            startTimeMs = (startTime * 1000).toLong(),
            endTimeMs = (endTime * 1000).toLong(),
            bitrate = bitrate
        )
    }
}
