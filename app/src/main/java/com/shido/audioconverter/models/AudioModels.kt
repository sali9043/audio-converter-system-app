package com.shido.audioconverter.models

import android.net.Uri

sealed class AudioProcessState {
    object Idle : AudioProcessState()
    object Loading : AudioProcessState()
    data class Success(val outputUri: Uri) : AudioProcessState()
    data class Error(val message: String) : AudioProcessState()
}

sealed class ConversionProfile(val name: String) {
    object Ringtone : ConversionProfile("Ringtone")
    object McuCompress : ConversionProfile("MCU Compression")
    data class Custom(
        var format: String = "mp3",
        var bitrate: Int = 192,
        var fileName: String = "",
        var folderUri: Uri? = null
    ) : ConversionProfile("Custom")
}
