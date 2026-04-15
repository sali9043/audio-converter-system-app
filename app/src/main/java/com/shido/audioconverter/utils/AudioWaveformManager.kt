package com.shido.audioconverter.utils

import android.content.Context
import android.media.*
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

class AudioWaveformManager(private val context: Context) {

    /**
     * Extracts amplitude samples from an audio file.
     * @param uri The URI of the audio file.
     * @param samplesCount How many sample points to return (width of the waveform view).
     */
    suspend fun getWaveformSamples(uri: Uri, samplesCount: Int): List<Float> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        val samples = mutableListOf<Float>()
        
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                extractor.setDataSource(fd.fileDescriptor)
            }

            val trackIndex = selectAudioTrack(extractor)
            if (trackIndex < 0) return@withContext emptyList()

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val durationUs = format.getLong(MediaFormat.KEY_DURATION)
            val intervalUs = durationUs / samplesCount

            // Improved sampling: Read larger chunks to get a better representation of peaks
            val buffer = ByteBuffer.allocate(8192) 
            for (i in 0 until samplesCount) {
                val timeUs = i * intervalUs
                extractor.seekTo(timeUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                
                val sampleSize = extractor.readSampleData(buffer, 0)
                
                if (sampleSize > 0) {
                    // Calculate a more representative amplitude from the larger chunk
                    val amplitude = calculatePeakAmplitude(buffer, sampleSize)
                    samples.add(amplitude)
                } else {
                    samples.add(0f)
                }
                buffer.clear()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            extractor.release()
        }
        
        normalizeSamples(samples)
    }

    private fun selectAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME)
            if (mime?.startsWith("audio/") == true) return i
        }
        return -1
    }

    private fun calculatePeakAmplitude(buffer: ByteBuffer, size: Int): Float {
        // Utilizing a 'Max' strategy: return raw max to preserve extreme highs and lows
        var max = 0
        for (i in 0 until size step 2) {
            if (i + 1 >= size) break
            val sample = buffer.getShort(i).toInt()
            val abs = Math.abs(sample)
            if (abs > max) max = abs
        }
        return max.toFloat()
    }

    private fun normalizeSamples(samples: List<Float>): List<Float> {
        if (samples.isEmpty()) return samples
        val maxAmplitude = samples.maxOrNull() ?: 1f
        if (maxAmplitude == 0f) return samples.map { 0f }
        return samples.map { it / maxAmplitude }
    }
}
