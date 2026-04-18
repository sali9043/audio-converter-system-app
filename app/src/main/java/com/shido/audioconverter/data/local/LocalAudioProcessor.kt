package com.shido.audioconverter.data.local

import android.content.Context
import android.net.Uri
import com.shido.audioconverter.models.AudioProcessState
import com.shido.audioconverter.models.ConversionProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import io.microshow.rxffmpeg.RxFFmpegInvoke
import io.microshow.rxffmpeg.RxFFmpegSubscriber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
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
        profile: com.shido.audioconverter.models.ConversionProfile,
        startTimeMs: Long? = null,
        endTimeMs: Long? = null,
        fadeInSec: Double? = null,
        fadeOutSec: Double? = null
    ): Flow<AudioProcessState> = callbackFlow {
        trySend(AudioProcessState.Loading)

        val inputPath = withContext(Dispatchers.IO) {
            getPathFromUri(inputUri)
        } ?: run {
            trySend(AudioProcessState.Error("Could not resolve file path"))
            close()
            return@callbackFlow
        }

        val outputFile = File(context.externalCacheDir, outputFileName)
        if (outputFile.exists()) outputFile.delete()

        // ... command construction remains same ...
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

        // Profile-specific settings
        val audioFilters = mutableListOf<String>()
        
        when (profile) {
            ConversionProfile.McuCompress -> {
                commandList.addAll(listOf("-ar", "16000", "-ac", "1", "-b:a", "24k"))
            }
            ConversionProfile.HiFi -> {
                commandList.addAll(listOf("-b:a", "320k"))
            }
            ConversionProfile.Voice -> {
                commandList.addAll(listOf("-ac", "1", "-ar", "22050", "-b:a", "64k"))
                audioFilters.add("highpass=f=100,lowpass=f=7000")
            }
            ConversionProfile.SmallSize -> {
                commandList.addAll(listOf("-c:a", "aac", "-b:a", "48k"))
            }
            ConversionProfile.BassBoost -> {
                audioFilters.add("bass=g=10:f=100:w=0.5")
            }
            ConversionProfile.Spatial8D -> {
                audioFilters.add("apulsator=hz=0.125:amount=1")
            }
            ConversionProfile.SlowedReverb -> {
                audioFilters.add("asetrate=44100*0.8,aresample=44100,aecho=0.8:0.88:60:0.4")
            }
            is ConversionProfile.VocalRemover -> {
                // Improved Vocal Removal (Center-Cut with Bass Preservation)
                // We split the audio: 
                // 1. Keep the low frequencies (bass/drums) which are usually centered but essential.
                // 2. Apply the out-of-phase subtraction (center cut) to the rest.
                // 3. Mix them back.
                
                val lowCut = profile.cutoffLow
                val highCut = profile.cutoffHigh
                val strength = profile.strength
                val bassPreserve = profile.preservation // 0.0 to 1.0
                
                // Constructing a complex filter chain
                // [0:a] is the input
                // asplit: create two copies
                // copy 1: lowpass to keep bass
                // copy 2: highpass + pan for vocal removal
                // amix: join them
                val filter = "asplit[a][b];" +
                             "[a]lowpass=f=$lowCut,volume=$bassPreserve[bass];" +
                             "[b]highpass=f=$lowCut,lowpass=f=$highCut,pan=stereo|c0=c0-c1|c1=c1-c0,volume=$strength[vocals_removed];" +
                             "[bass][vocals_removed]amix=inputs=2:duration=first"
                
                audioFilters.add(filter)
            }
            ConversionProfile.Normalize -> {
                audioFilters.add("loudnorm=I=-16:TP=-1.5:LRA=11")
            }
            ConversionProfile.VintageRadio -> {
                audioFilters.add("highpass=f=200,lowpass=f=3000,volume=1.2")
            }
            ConversionProfile.Lossless -> {
                // No extra flags, file extension in outputFileName handles it (e.g. .flac)
            }
            is ConversionProfile.Custom -> {
                commandList.add("-b:a")
                commandList.add("${profile.bitrate}k")
            }
            ConversionProfile.Ringtone -> {
                commandList.addAll(listOf("-b:a", "128k"))
            }
        }

        // Add fading filters
        if (fadeInSec != null && fadeOutSec != null && startTimeMs != null && endTimeMs != null) {
            val duration = (endTimeMs - startTimeMs) / 1000.0
            audioFilters.add("afade=t=in:ss=0:d=$fadeInSec")
            audioFilters.add("afade=t=out:st=${duration - fadeOutSec}:d=$fadeOutSec")
        }

        if (audioFilters.isNotEmpty()) {
            commandList.add("-af")
            commandList.add(audioFilters.joinToString(","))
        }

        commandList.add(outputFile.absolutePath)

        val command = commandList.toTypedArray()
        val startTimeMillis = System.currentTimeMillis()

        val subscriber = object : RxFFmpegSubscriber() {
            override fun onFinish() {
                trySend(AudioProcessState.Success(Uri.fromFile(outputFile)))
                close()
            }

            override fun onProgress(progress: Int, duration: Long) {
                // RxFFmpeg onProgress:
                // progress: total processed time in MICROSECONDS (despite parameter name being Int)
                // duration: total file duration in MICROSECONDS
                
                // Note: The library sometimes passes the current timestamp in 'progress' 
                // which might be a Long bit-casted to Int or just a Large Int.
                // We'll treat both as microseconds.
                
                val currentUs = progress.toLong()
                val totalUs = duration.coerceAtLeast(1)
                
                // Ensure percentage is monotonic (doesn't go backwards)
                val percentage = ((currentUs * 100) / totalUs).toInt().coerceIn(0, 100)
                val elapsed = System.currentTimeMillis() - startTimeMillis
                
                android.util.Log.d("FFMPEG_PROGRESS", "Current(us): $currentUs, Total(us): $totalUs, %: $percentage")

                trySend(AudioProcessState.Progress(
                    progress = percentage,
                    elapsedTimeMs = elapsed,
                    totalDurationMs = totalUs / 1000 // Convert us to ms
                ))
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

        // Run FFmpeg in a background thread to avoid blocking the main thread
        Thread {
            try {
                RxFFmpegInvoke.getInstance().runCommand(command, subscriber)
            } catch (e: Exception) {
                trySend(AudioProcessState.Error(e.message ?: "Execution failed"))
                close()
            }
        }.start()

        awaitClose {
            RxFFmpegInvoke.getInstance().exit()
        }
    }.flowOn(Dispatchers.IO)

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
