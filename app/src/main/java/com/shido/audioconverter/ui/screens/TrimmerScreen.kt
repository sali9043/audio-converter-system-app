package com.shido.audioconverter.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.shido.audioconverter.viewmodels.MainViewModel
import kotlinx.coroutines.delay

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
    
    android.util.Log.d("TRIMMER_DEBUG", "TrimmerScreen Composing - URI: ${uri.hashCode()}, Duration: $totalDurationMs")

    var startProgress by remember { mutableStateOf(0.1f) }
    var endProgress by remember { mutableStateOf(0.9f) }

    // ExoPlayer initialization (stable across recompositions)
    val exoPlayer = remember { 
        android.util.Log.d("TRIMMER_DEBUG", "ExoPlayer Instance CREATED")
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPlaybackPosition by remember { mutableStateOf(0L) }

    // Load media once
    LaunchedEffect(uri) {
        android.util.Log.d("TRIMMER_DEBUG", "LaunchedEffect(uri) triggered: $uri")
        uri?.let {
            viewModel.onFileSelected(it) // Ensure ViewModel has the URI
            val mediaItem = MediaItem.fromUri(it)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            android.util.Log.d("TRIMMER_DEBUG", "ExoPlayer setMediaItem & Prepare called")
        }
    }

    // Robust Duration Fallback
    LaunchedEffect(totalDurationMs) {
        if (totalDurationMs <= 0L) {
            android.util.Log.d("TRIMMER_DEBUG", "Duration is 0, starting polling worker...")
            while (totalDurationMs <= 0L) {
                val d = exoPlayer.duration
                if (d > 0L) {
                    android.util.Log.d("TRIMMER_DEBUG", "Polling worker FOUND duration: $d")
                    viewModel.updateDuration(d)
                    break
                }
                delay(500)
            }
        }
    }

    DisposableEffect(Unit) {
        android.util.Log.d("TRIMMER_DEBUG", "TrimmerScreen DisposableEffect ENTER")
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                val stateName = when(state) {
                    Player.STATE_IDLE -> "IDLE"
                    Player.STATE_BUFFERING -> "BUFFERING"
                    Player.STATE_READY -> "READY"
                    Player.STATE_ENDED -> "ENDED"
                    else -> "UNKNOWN"
                }
                android.util.Log.d("TRIMMER_DEBUG", "Player State Change: $stateName, Duration: ${exoPlayer.duration}")
                if (state == Player.STATE_READY) {
                    val d = exoPlayer.duration
                    if (d > 0L) viewModel.updateDuration(d)
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            android.util.Log.d("TRIMMER_DEBUG", "TrimmerScreen DisposableEffect DISPOSE (Releasing Player)")
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Monitor Playback Position and Handle Looping
    LaunchedEffect(isPlaying, totalDurationMs) {
        if (totalDurationMs <= 0L) return@LaunchedEffect // GUARD: Don't loop if duration is 0
        
        while (isPlaying) {
            val currentPos = exoPlayer.currentPosition
            val endPos = (endProgress * totalDurationMs).toLong()
            
            // Only trigger seek if we reached the end AND the player isn't already seeking
            if (currentPos >= endPos && endPos > 0 && !exoPlayer.playbackState.let { it == Player.STATE_BUFFERING }) {
                exoPlayer.seekTo((startProgress * totalDurationMs).toLong())
            }
            
            currentPlaybackPosition = currentPos
            delay(10)
        }
    }

    // Handle Play/Pause
    val togglePlayback = {
        if (isPlaying) {
            exoPlayer.pause()
        } else {
            // If beginning to play, seek to start handle if currently outside range
            val currentPos = exoPlayer.currentPosition
            val startPos = (startProgress * totalDurationMs).toLong()
            val endPos = (endProgress * totalDurationMs).toLong()
            if (currentPos < startPos || currentPos > endPos) {
                exoPlayer.seekTo(startPos)
            }
            exoPlayer.play()
        }
        isPlaying = !isPlaying
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trim for Ringtone") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Select Range", style = MaterialTheme.typography.titleLarge)
            Text("Preview by tapping the play button below.", style = MaterialTheme.typography.bodySmall)

            Spacer(modifier = Modifier.height(16.dp))

            // Zoom Control
            var zoomScale by remember { mutableStateOf(1f) }
            val scrollState = rememberScrollState()

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = zoomScale,
                    onValueChange = { zoomScale = it },
                    valueRange = 1f..10f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text("Zoom: ${"%.1f".format(zoomScale)}x", style = MaterialTheme.typography.labelMedium)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Waveform and Trimmer Range Selector (Container for Scroll)
            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val screenWidth = configuration.screenWidthDp.dp
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .horizontalScroll(scrollState)
            ) {
                val canvasWidth = screenWidth * zoomScale

                // Interaction Layer (Combined Drawing and Gestures)
                Canvas(
                    modifier = Modifier
                        .height(200.dp)
                        .width(canvasWidth)
                        .pointerInput(zoomScale) { // Re-init gestures on zoom change
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                // Coordinate is now relative to the canvasWidth (zoomed width)
                                val delta = dragAmount.x / size.width
                                val touchX = change.position.x / size.width
                                
                                if (Math.abs(touchX - startProgress) < Math.abs(touchX - endProgress)) {
                                    startProgress = (startProgress + delta).coerceIn(0f, endProgress - 0.01f / zoomScale)
                                } else {
                                    endProgress = (endProgress + delta).coerceIn(startProgress + 0.01f / zoomScale, 1f)
                                }
                            }
                        }
                ) {
                    val drawWidth = size.width
                    val barWidth = drawWidth / waveformSamples.size.coerceAtLeast(1)
                    val centerY = size.height / 2f
                    val activeColor = primaryColor
                    val inactiveColor = Color.Gray.copy(alpha = 0.3f)
                    
                    val maxAmplitude = waveformSamples.maxOrNull() ?: 1f

                    // 1. Draw Symmetric Waveform
                    waveformSamples.forEachIndexed { index, amplitude ->
                        val x = index * barWidth
                        val heightPercentage = if (maxAmplitude > 0) amplitude / maxAmplitude else 0f
                        val barHeight = (heightPercentage * size.height * 0.8f).coerceAtLeast(4f)
                        val progress = index.toFloat() / waveformSamples.size
                        
                        val isWithinRange = progress in startProgress..endProgress
                        val color = if (isWithinRange) activeColor else inactiveColor

                        drawRect(
                            color = color,
                            topLeft = Offset(x, centerY - barHeight / 2),
                            size = Size(barWidth * 0.8f, barHeight)
                        )
                    }

                    // 2. Range Overlays and Handles
                    val startX = startProgress * drawWidth
                    val endX = endProgress * drawWidth

                    // Dimmed overlays for out-of-range
                    drawRect(
                        color = Color.Black.copy(alpha = 0.3f),
                        topLeft = Offset(0f, 0f),
                        size = Size(startX, size.height)
                    )
                    drawRect(
                        color = Color.Black.copy(alpha = 0.3f),
                        topLeft = Offset(endX, 0f),
                        size = Size(drawWidth - endX, size.height)
                    )

                    // Active range lines
                    drawLine(
                        color = activeColor,
                        start = Offset(startX, 0f),
                        end = Offset(startX, size.height),
                        strokeWidth = 4.dp.toPx()
                    )
                    drawLine(
                        color = activeColor,
                        start = Offset(endX, 0f),
                        end = Offset(endX, size.height),
                        strokeWidth = 4.dp.toPx()
                    )

                    // Playhead
                    val playheadProgress = (currentPlaybackPosition.toFloat() / totalDurationMs.coerceAtLeast(1))
                    val playheadX = playheadProgress.coerceIn(0f, 1f) * drawWidth
                    drawLine(
                        color = Color.White,
                        start = Offset(playheadX, 0f),
                        end = Offset(playheadX, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Playback and Stats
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

                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Start Time Input
                        Column(modifier = Modifier.weight(1f)) {
                            var startText by remember(startProgress) { mutableStateOf("%.2f".format(startProgress * totalSeconds)) }
                            OutlinedTextField(
                                value = startText,
                                onValueChange = { 
                                    startText = it
                                    val newSeconds = it.toDoubleOrNull() ?: 0.0
                                    val newProgress = (newSeconds / totalSeconds).toFloat().coerceIn(0f, endProgress - 0.05f)
                                    if (it.endsWith(".") || it.isEmpty()) return@OutlinedTextField
                                    startProgress = newProgress
                                },
                                label = { Text("Start (s)", style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodySmall,
                                singleLine = true
                            )
                        }

                        // End Time Input
                        Column(modifier = Modifier.weight(1f)) {
                            var endText by remember(endProgress) { mutableStateOf("%.2f".format(endProgress * totalSeconds)) }
                            OutlinedTextField(
                                value = endText,
                                onValueChange = { 
                                    endText = it
                                    val newSeconds = it.toDoubleOrNull() ?: totalSeconds
                                    val newProgress = (newSeconds / totalSeconds).toFloat().coerceIn(startProgress + 0.05f, 1f)
                                    if (it.endsWith(".") || it.isEmpty()) return@OutlinedTextField
                                    endProgress = newProgress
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

            Spacer(modifier = Modifier.height(24.dp))

            // Export Settings Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Export Settings", style = MaterialTheme.typography.titleMedium)
                    
                    Spacer(modifier = Modifier.height(12.dp))

                    // Filename Input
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
                        // Format Selection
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

                        // Folder Picker
                        val folderLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
                        ) { uri ->
                            uri?.let {
                                // Persist permission
                                context.contentResolver.takePersistableUriPermission(
                                    it,
                                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or 
                                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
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
                            Icon(androidx.compose.material.icons.Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedFolderUri != null) "Folder Set" else "Select Dir")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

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
                modifier = Modifier.fillMaxWidth().height(56.dp),
                enabled = totalDurationMs > 0
            ) {
                Text(if (totalDurationMs > 0) "Trim & Process" else "Waiting for audio...")
            }
        }
    }
}
