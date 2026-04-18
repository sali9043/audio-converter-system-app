package com.shido.audioconverter.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.shido.audioconverter.viewmodels.MainViewModel
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrimmerScreen(
    uri: Uri?,
    viewModel: MainViewModel = hiltViewModel(),
    onNavigateToProcessing: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val waveformSamples by viewModel.waveformSamples.collectAsState()
    val totalDurationMs by viewModel.totalDurationMs.collectAsState()
    val totalSeconds = totalDurationMs / 1000.0
    val primaryColor = MaterialTheme.colorScheme.primary
    
    var startProgress by remember { mutableFloatStateOf(0.1f) }
    var endProgress by remember { mutableFloatStateOf(0.9f) }

    val exoPlayer = remember { 
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPlaybackPosition by remember { mutableLongStateOf(0L) }

    LaunchedEffect(uri) {
        uri?.let {
            viewModel.onFileSelected(it)
            val mediaItem = MediaItem.fromUri(it)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
        }
    }

    LaunchedEffect(totalDurationMs) {
        if (totalDurationMs <= 0L) {
            while (true) {
                val d = exoPlayer.duration
                if (d > 0L) {
                    viewModel.updateDuration(d)
                    break
                }
                delay(500)
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    val d = exoPlayer.duration
                    if (d > 0L) viewModel.updateDuration(d)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying, totalDurationMs) {
        if (totalDurationMs <= 0L) return@LaunchedEffect
        
        while (isPlaying) {
            val currentPos = exoPlayer.currentPosition
            val endPos = (endProgress * totalDurationMs).toLong()
            
            if (currentPos >= endPos && endPos > 0 && exoPlayer.playbackState != Player.STATE_BUFFERING) {
                exoPlayer.seekTo((startProgress * totalDurationMs).toLong())
            }
            
            currentPlaybackPosition = currentPos
            delay(10)
        }
    }

    val togglePlayback = {
        if (isPlaying) {
            exoPlayer.pause()
        } else {
            val currentPos = exoPlayer.currentPosition
            val startPos = (startProgress * totalDurationMs).toLong()
            val endPos = (endProgress * totalDurationMs).toLong()
            if (currentPos !in startPos..endPos) {
                exoPlayer.seekTo(startPos)
            }
            exoPlayer.play()
        }
        isPlaying = !isPlaying
    }

    val mainScrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trim for Ringtone") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                tonalElevation = 8.dp,
                shadowElevation = 8.dp
            ) {
                Button(
                    onClick = { 
                        viewModel.trimAudio(
                            startTime = startProgress * totalSeconds,
                            endTime = endProgress * totalSeconds,
                            fadeIn = 2.0,
                            fadeOut = 2.0
                        )
                        onNavigateToProcessing()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp),
                    enabled = totalDurationMs > 0
                ) {
                    Text(if (totalDurationMs > 0) "Trim & Process" else "Waiting for audio...")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(mainScrollState)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Select Range", style = MaterialTheme.typography.titleMedium)
            Text("Preview by tapping the play button.", style = MaterialTheme.typography.bodySmall)

            Spacer(modifier = Modifier.height(12.dp))

            var zoomScale by remember { mutableFloatStateOf(1f) }
            val waveformScrollState = rememberScrollState()

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = zoomScale,
                    onValueChange = { zoomScale = it },
                    valueRange = 1f..10f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text("${"%.1f".format(zoomScale)}x", style = MaterialTheme.typography.labelMedium)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { context ->
                        com.shido.audioconverter.ui.components.ProfessionalWaveformView(context).apply {
                            setSamples(waveformSamples)
                            setDuration(totalDurationMs)
                            setSelection(startProgress, endProgress)
                            onSelectionChanged = { start, end ->
                                startProgress = start
                                endProgress = end
                            }
                        }
                    },
                    update = { view ->
                        view.setSamples(waveformSamples)
                        view.setDuration(totalDurationMs)
                        view.setSelection(startProgress, endProgress)
                        view.setPlayheadPosition(currentPlaybackPosition.toFloat() / totalDurationMs.coerceAtLeast(1))
                        view.setZoomLevel(zoomScale)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }


            // Horizontal Audio Scroller (Seek Bar)
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Slider(
                    value = currentPlaybackPosition.toFloat(),
                    onValueChange = { 
                        exoPlayer.seekTo(it.toLong())
                        currentPlaybackPosition = it.toLong()
                    },
                    valueRange = 0f..totalDurationMs.toFloat().coerceAtLeast(1f),
                    modifier = Modifier.fillMaxWidth().height(32.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = primaryColor,
                        inactiveTrackColor = primaryColor.copy(alpha = 0.2f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val currentFormatted = "%.1f".format(currentPlaybackPosition / 1000.0)
                    val totalFormatted = "%.1f".format(totalDurationMs / 1000.0)
                    Text("${currentFormatted}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Text("${totalFormatted}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = togglePlayback,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Toggle Playback",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            var startText by remember(startProgress) { mutableStateOf("%.2f".format(startProgress * totalSeconds)) }
                            OutlinedTextField(
                                value = startText,
                                onValueChange = { 
                                    startText = it
                                    val newSeconds = it.toDoubleOrNull() ?: 0.0
                                    val newProgress = (newSeconds / totalSeconds).toFloat().coerceIn(0f, 1f)
                                    if (!it.endsWith(".") && it.isNotEmpty()) {
                                        startProgress = newProgress.coerceIn(0f, endProgress - 0.01f)
                                    }
                                },
                                label = { Text("Start (s)", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = true
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            var endText by remember(endProgress) { mutableStateOf("%.2f".format(endProgress * totalSeconds)) }
                            OutlinedTextField(
                                value = endText,
                                onValueChange = { 
                                    endText = it
                                    val newSeconds = it.toDoubleOrNull() ?: totalSeconds
                                    val newProgress = (newSeconds / totalSeconds).toFloat().coerceIn(0f, 1f)
                                    if (!it.endsWith(".") && it.isNotEmpty()) {
                                        endProgress = newProgress.coerceIn(startProgress + 0.01f, 1f)
                                    }
                                },
                                label = { Text("End (s)", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = true
                            )
                        }
                    }
                    if (totalDurationMs > 0) {
                        Text(
                            "Selected: %.2fs".format((endProgress - startProgress) * totalSeconds),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Export Settings", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))

                    var fileName by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { 
                            fileName = it
                            viewModel.updateCustomProfile(fileName = it)
                        },
                        label = { Text("Filename (Optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("e.g. MyRingtone") }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        var expanded by remember { mutableStateOf(false) }
                        val formats = listOf("mp3", "wav", "aac", "ogg")
                        val selectedProfile by viewModel.selectedProfile.collectAsState()
                        val currentFormat = (selectedProfile as? com.shido.audioconverter.models.ConversionProfile.Custom)?.format ?: "mp3"

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { expanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Format: ${currentFormat.uppercase()}")
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                formats.forEach { format ->
                                    DropdownMenuItem(
                                        text = { Text(format.uppercase()) },
                                        onClick = {
                                            viewModel.updateCustomProfile(format = format)
                                            expanded = false
                                        }
                                    )
                                }
                            }
                        }

                        val folderLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.OpenDocumentTree()
                        ) { uri ->
                            uri?.let {
                                context.contentResolver.takePersistableUriPermission(
                                    it,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                )
                                viewModel.updateCustomProfile(folderUri = it)
                            }
                        }

                        val selectedFolderUri = (selectedProfile as? com.shido.audioconverter.models.ConversionProfile.Custom)?.folderUri
                        
                        OutlinedButton(
                            onClick = { folderLauncher.launch(null) },
                            modifier = Modifier.weight(1f),
                            colors = if (selectedFolderUri != null) 
                                ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            else ButtonDefaults.outlinedButtonColors()
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedFolderUri != null) "Folder Set" else "Select Dir")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(80.dp)) // Extra space for the bottom bar
        }
    }
}
