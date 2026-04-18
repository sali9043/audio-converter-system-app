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

    fun convertAudio(
        uri: Uri,
        profile: com.shido.audioconverter.models.ConversionProfile,
        startTimeMs: Long? = null,
        endTimeMs: Long? = null,
        fadeInSec: Double? = null,
        fadeOutSec: Double? = null,
        originalName: String? = null
    ): Flow<AudioProcessState> {
        val extension = when (profile) {
            com.shido.audioconverter.models.ConversionProfile.Lossless -> "flac"
            com.shido.audioconverter.models.ConversionProfile.SmallSize -> "m4a"
            is com.shido.audioconverter.models.ConversionProfile.Custom -> profile.format
            else -> "mp3"
        }
        
        val outputName = if (originalName != null) {
            val baseName = originalName.substringBeforeLast(".")
            "temp_processed_$baseName.$extension"
        } else {
            "temp_converted_${System.currentTimeMillis()}.$extension"
        }
        
        return localProcessor.processAudio(
            inputUri = uri,
            outputFileName = outputName,
            profile = profile,
            startTimeMs = startTimeMs,
            endTimeMs = endTimeMs,
            fadeInSec = fadeInSec,
            fadeOutSec = fadeOutSec
        )
    }

    fun trimAudio(
        uri: Uri,
        startTime: Double,
        endTime: Double,
        fadeIn: Double,
        fadeOut: Double,
        profile: com.shido.audioconverter.models.ConversionProfile,
        originalName: String? = null
    ): Flow<AudioProcessState> {
        return convertAudio(
            uri = uri,
            profile = profile,
            startTimeMs = (startTime * 1000).toLong(),
            endTimeMs = (endTime * 1000).toLong(),
            fadeInSec = fadeIn,
            fadeOutSec = fadeOut,
            originalName = originalName
        )
    }
}
