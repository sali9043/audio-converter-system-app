package com.shido.audioconverter.viewmodels

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shido.audioconverter.data.repository.AudioRepository
import com.shido.audioconverter.models.AudioProcessState
import com.shido.audioconverter.models.ConversionProfile
import com.shido.audioconverter.utils.AudioWaveformManager
import com.shido.audioconverter.utils.StorageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: AudioRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val waveformManager = AudioWaveformManager(context)
    private val storageManager = StorageManager(context)

    private val _selectedUri = MutableStateFlow<Uri?>(null)
    val selectedUri: StateFlow<Uri?> = _selectedUri.asStateFlow()

    private val _uiState = MutableStateFlow<AudioProcessState>(AudioProcessState.Idle)
    val uiState: StateFlow<AudioProcessState> = _uiState.asStateFlow()

    private val _selectedProfile = MutableStateFlow<ConversionProfile>(ConversionProfile.Custom())
    val selectedProfile: StateFlow<ConversionProfile> = _selectedProfile.asStateFlow()

    private val _waveformSamples = MutableStateFlow<List<Float>>(emptyList())
    val waveformSamples: StateFlow<List<Float>> = _waveformSamples.asStateFlow()

    private val _totalDurationMs = MutableStateFlow<Long>(0L)
    val totalDurationMs: StateFlow<Long> = _totalDurationMs.asStateFlow()

    fun onFileSelected(uri: Uri) {
        _selectedUri.value = uri
        _uiState.value = AudioProcessState.Idle
        _waveformSamples.value = emptyList()
        _totalDurationMs.value = getDurationFromUri(uri)
        loadWaveform(uri)
    }

    fun updateDuration(durationMs: Long) {
        android.util.Log.d("TRIMMER_DEBUG", "updateDuration called: $durationMs ms")
        if (_totalDurationMs.value == 0L) {
            _totalDurationMs.value = durationMs
            android.util.Log.d("TRIMMER_DEBUG", "State updated with new duration: $durationMs")
        }
    }

    private fun getDurationFromUri(uri: Uri): Long {
        android.util.Log.d("TRIMMER_DEBUG", "Extracting duration for: $uri")
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = time?.toLong() ?: 0L
            android.util.Log.d("TRIMMER_DEBUG", "Metadata duration result: $duration")
            duration
        } catch (e: Exception) {
            android.util.Log.e("TRIMMER_DEBUG", "Metadata extraction FAILED", e)
            0L
        } finally {
            retriever.release()
        }
    }

    private fun loadWaveform(uri: Uri) {
        viewModelScope.launch {
            _waveformSamples.value = waveformManager.getWaveformSamples(uri, 400)
        }
    }

    fun onProfileSelected(profile: ConversionProfile) {
        _selectedProfile.value = profile
    }

    fun updateVocalRemoverProfile(
        strength: Float? = null,
        cutoffLow: Int? = null,
        cutoffHigh: Int? = null,
        preservation: Float? = null
    ) {
        val current = _selectedProfile.value
        if (current is ConversionProfile.VocalRemover) {
            _selectedProfile.value = current.copy(
                strength = strength ?: current.strength,
                cutoffLow = cutoffLow ?: current.cutoffLow,
                cutoffHigh = cutoffHigh ?: current.cutoffHigh,
                preservation = preservation ?: current.preservation
            )
        } else {
            _selectedProfile.value = ConversionProfile.VocalRemover(
                strength = strength ?: 1.0f,
                cutoffLow = cutoffLow ?: 100,
                cutoffHigh = cutoffHigh ?: 8000,
                preservation = preservation ?: 0.5f
            )
        }
    }

    fun updateCustomProfile(
        format: String? = null,
        bitrate: Int? = null,
        fileName: String? = null,
        folderUri: Uri? = null
    ) {
        val current = _selectedProfile.value
        if (current is ConversionProfile.Custom) {
            _selectedProfile.value = current.copy(
                format = format ?: current.format,
                bitrate = bitrate ?: current.bitrate,
                fileName = fileName ?: current.fileName,
                folderUri = folderUri ?: current.folderUri
            )
        } else {
            _selectedProfile.value = ConversionProfile.Custom(
                format = format ?: "mp3",
                bitrate = bitrate ?: 192,
                fileName = fileName ?: "",
                folderUri = folderUri
            )
        }
    }

    fun processAudio() {
        val uri = _selectedUri.value ?: return
        val originalName = getFileNameFromUri(uri)
        
        viewModelScope.launch {
            repository.convertAudio(uri, _selectedProfile.value).collect { state ->
                handleResult(state, originalName)
            }
        }
    }

    fun trimAudio(startTime: Double, endTime: Double, fadeIn: Double, fadeOut: Double) {
        val uri = _selectedUri.value ?: return
        val profile = _selectedProfile.value
        val originalName = getFileNameFromUri(uri)
        
        viewModelScope.launch {
            repository.trimAudio(uri, startTime, endTime, fadeIn, fadeOut, profile).collect { state ->
                handleResult(state, originalName)
            }
        }
    }

    private fun handleResult(state: AudioProcessState, originalName: String?) {
        if (state is AudioProcessState.Success) {
            val profile = _selectedProfile.value
            val extension = (state.outputUri.path ?: "").substringAfterLast(".", "mp3")
            
            val customFileName = if (profile is ConversionProfile.Custom && profile.fileName.isNotEmpty()) {
                "${profile.fileName}.$extension"
            } else if (originalName != null) {
                val baseName = originalName.substringBeforeLast(".")
                "processed_$baseName.$extension"
            } else {
                "processed_${System.currentTimeMillis()}.$extension"
            }
            
            val targetFolder = (profile as? ConversionProfile.Custom)?.folderUri
            
            val publicUri = if (targetFolder != null) {
                storageManager.saveToSelectedFolder(state.outputUri, customFileName, targetFolder)
            } else {
                storageManager.saveToPublicStorage(state.outputUri, customFileName)
            }
            
            _uiState.value = if (publicUri != null) {
                AudioProcessState.Success(publicUri)
            } else {
                state
            }
        } else {
            _uiState.value = state
        }
    }

    private fun getFileNameFromUri(uri: Uri): String? {
        var name: String? = null
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    name = it.getString(nameIndex)
                }
            }
        }
        return name ?: uri.path?.split("/")?.lastOrNull()
    }
    
    private val _isPreviewingVocalRemoval = MutableStateFlow(false)
    val isPreviewingVocalRemoval: StateFlow<Boolean> = _isPreviewingVocalRemoval.asStateFlow()

    private val _previewUri = MutableStateFlow<Uri?>(null)
    val previewUri: StateFlow<Uri?> = _previewUri.asStateFlow()

    fun analyzeAndPreviewVocalRemoval() {
        val uri = _selectedUri.value ?: return
        val profile = _selectedProfile.value as? ConversionProfile.VocalRemover ?: return
        
        viewModelScope.launch {
            _isPreviewingVocalRemoval.value = true
            // For preview, we process only a 30s segment to make it fast
            repository.convertAudio(uri, profile, startTimeMs = 0, endTimeMs = 30000).collect { state ->
                if (state is AudioProcessState.Success) {
                    _previewUri.value = state.outputUri
                    _isPreviewingVocalRemoval.value = false
                } else if (state is AudioProcessState.Error) {
                    _isPreviewingVocalRemoval.value = false
                    _uiState.value = state
                }
            }
        }
    }

    fun stopPreview() {
        _previewUri.value = null
    }

    fun resetState() {
        _uiState.value = AudioProcessState.Idle
    }
}
