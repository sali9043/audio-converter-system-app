package com.shido.audioconverter.utils

import android.content.Context
import android.media.*
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioWaveformManager(private val context: Context) {

    /**
     * Extracts amplitude samples from an audio file.
     * Uses a professional pipeline: Decode -> Peak Detection -> Downsample -> Normalize.
     */
    suspend fun getWaveformSamples(uri: Uri, targetBars: Int = 500): List<Float> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        val rawAmplitudes = mutableListOf<Float>()
        var codec: MediaCodec? = null
        
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                extractor.setDataSource(fd.fileDescriptor)
            }

            val trackIndex = selectAudioTrack(extractor)
            if (trackIndex < 0) return@withContext emptyList()

            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext emptyList()
            
            extractor.selectTrack(trackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            var isExtractorDone = false
            var isDecoderDone = false
            
            // To prevent OOM and long processing times for large files, 
            // we skip some chunks while decoding if the file is long.
            val totalDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 1L
            val skipIntervalUs = (totalDurationUs / targetBars).coerceAtLeast(1L)

            while (!isDecoderDone) {
                if (!isExtractorDone) {
                    val inputBufferIndex = codec.dequeueInputBuffer(10000)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputBufferIndex)
                        val sampleSize = extractor.readSampleData(inputBuffer!!, 0)
                        
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inputBufferIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            isExtractorDone = true
                        } else {
                            codec.queueInputBuffer(inputBufferIndex, 0, sampleSize, extractor.sampleTime, 0)
                            
                            // Efficiently seek forward to the next point of interest
                            val nextTime = extractor.sampleTime + skipIntervalUs
                            extractor.seekTo(nextTime, MediaExtractor.SEEK_TO_NEXT_SYNC)
                        }
                    }
                }

                val outputBufferIndex = codec.dequeueOutputBuffer(info, 10000)
                if (outputBufferIndex >= 0) {
                    val outputBuffer = codec.getOutputBuffer(outputBufferIndex)
                    if (outputBuffer != null) {
                        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)
                        
                        // Extract peak from this PCM chunk
                        var maxInChunk = 0f
                        while (outputBuffer.remaining() >= 2) {
                            val sample = Math.abs(outputBuffer.short.toFloat())
                            if (sample > maxInChunk) maxInChunk = sample
                        }
                        rawAmplitudes.add(maxInChunk)
                    }
                    codec.releaseOutputBuffer(outputBufferIndex, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        isDecoderDone = true
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            codec?.stop()
            codec?.release()
            extractor.release()
        }

        if (rawAmplitudes.isEmpty()) return@withContext emptyList()

        // Downsample to targetBars
        val downsampled = downSample(rawAmplitudes, targetBars)
        
        // Normalize
        val maxAmp = downsampled.maxOrNull() ?: 1f
        return@withContext if (maxAmp > 0) {
            downsampled.map { (it / maxAmp).coerceIn(0.05f, 1f) }
        } else {
            List(targetBars) { 0.1f }
        }
    }

    private fun downSample(samples: List<Float>, target: Int): List<Float> {
        if (samples.size <= target) return samples
        val blockSize = samples.size.toFloat() / target
        return (0 until target).map { i ->
            val start = (i * blockSize).toInt()
            val end = ((i + 1) * blockSize).toInt().coerceAtMost(samples.size)
            var max = 0f
            for (j in start until end) {
                if (samples[j] > max) max = samples[j]
            }
            max
        }
    }

    private fun selectAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME)
            if (mime?.startsWith("audio/") == true) return i
        }
        return -1
    }
}
