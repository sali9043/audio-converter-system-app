package com.shido.audioconverter.models

import android.net.Uri

sealed class AudioProcessState {
    object Idle : AudioProcessState()
    object Loading : AudioProcessState()
    data class Progress(
        val progress: Int,
        val elapsedTimeMs: Long = 0,
        val totalDurationMs: Long = 0
    ) : AudioProcessState()
    data class Success(val outputUri: Uri) : AudioProcessState()
    data class Error(val message: String) : AudioProcessState()
}

sealed class ConversionProfile(val name: String, val description: String) {
    object Ringtone : ConversionProfile("Ringtone", "Trim and Fade for Android Ringtone")
    object McuCompress : ConversionProfile("MCU Compression", "16kHz, Mono, 24kbps (1MB Limit)")
    object HiFi : ConversionProfile("Hi-Fi Quality", "320kbps MP3 for best compatibility and quality")
    object Lossless : ConversionProfile("Lossless (FLAC)", "Perfect quality preservation")
    object Voice : ConversionProfile("Voice/Podcast", "Optimized for speech clarity")
    object SmallSize : ConversionProfile("Small Share", "Optimized for WhatsApp/Discord (AAC)")
    object Spatial8D : ConversionProfile("8D Audio", "Immersive spinning spatial effect")
    object SlowedReverb : ConversionProfile("Slowed + Reverb", "Atmospheric Lo-Fi aesthetic")
    data class VocalRemover(
        var strength: Float = 1.0f,
        var cutoffLow: Int = 100,
        var cutoffHigh: Int = 8000,
        var preservation: Float = 0.5f // Bass preservation
    ) : ConversionProfile("Vocal Remover", "Reduces vocals for karaoke")
    object Normalize : ConversionProfile("Leveler", "Normalizes loudness (EBU R128)")
    object VintageRadio : ConversionProfile("Vintage Radio", "80s transistor radio simulation")
    object BassBoost : ConversionProfile("Bass Boost", "Enhanced low-frequency response")
    
    data class Custom(
        var format: String = "mp3",
        var bitrate: Int = 192,
        var fileName: String = "",
        var folderUri: Uri? = null
    ) : ConversionProfile("Custom", "Manual format and bitrate selection")
}
