package com.shido.audioconverter.ui.screens

import androidx.compose.ui.graphics.Color
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shido.audioconverter.models.AudioProcessState
import com.shido.audioconverter.models.ConversionProfile
import com.shido.audioconverter.viewmodels.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel = hiltViewModel(),
    onNavigateToTrimmer: (Uri) -> Unit,
    onNavigateToProcessing: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedUri by viewModel.selectedUri.collectAsState()
    val selectedProfile by viewModel.selectedProfile.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.onFileSelected(uri)
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = { Text("Audio Converter") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (selectedUri == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No audio selected", style = MaterialTheme.typography.bodyLarge)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { filePickerLauncher.launch(arrayOf("audio/*", "video/*")) }) {
                            Text("Select Audio/Video")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Selected File:", style = MaterialTheme.typography.labelLarge)
                        Text(
                            selectedUri?.path?.split("/")?.lastOrNull() ?: "Unknown file",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1
                        )
                    }
                    TextButton(onClick = { filePickerLauncher.launch(arrayOf("audio/*", "video/*")) }) {
                        Text("Change")
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text("Choose Profile:", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                
                val availableProfiles = listOf(
                    ConversionProfile.HiFi,
                    ConversionProfile.Lossless,
                    ConversionProfile.Voice,
                    ConversionProfile.SmallSize,
                    ConversionProfile.BassBoost,
                    ConversionProfile.Spatial8D,
                    ConversionProfile.SlowedReverb,
                    ConversionProfile.VocalRemover(),
                    ConversionProfile.Normalize,
                    ConversionProfile.VintageRadio,
                    ConversionProfile.McuCompress,
                    ConversionProfile.Ringtone,
                    ConversionProfile.Custom()
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableProfiles.size) { index ->
                        val profile = availableProfiles[index]
                        ProfileCard(
                            title = profile.name,
                            description = profile.description,
                            selected = when (profile) {
                                is ConversionProfile.Custom -> selectedProfile is ConversionProfile.Custom
                                is ConversionProfile.VocalRemover -> selectedProfile is ConversionProfile.VocalRemover
                                else -> selectedProfile == profile
                            },
                            onClick = { viewModel.onProfileSelected(profile) }
                        )
                    }

                    if (selectedProfile is ConversionProfile.Custom) {
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            CustomProfileSettings(
                                viewModel = viewModel,
                                profile = selectedProfile as ConversionProfile.Custom
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    if (selectedProfile is ConversionProfile.VocalRemover) {
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            VocalRemoverSettings(
                                viewModel = viewModel,
                                profile = selectedProfile as ConversionProfile.VocalRemover
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))

                if (uiState is AudioProcessState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else {
                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        onClick = { 
                            if (selectedProfile is ConversionProfile.Ringtone) {
                                onNavigateToTrimmer(selectedUri!!)
                            } else {
                                viewModel.processAudio()
                                onNavigateToProcessing()
                            }
                        }
                    ) {
                        Text(if (selectedProfile is ConversionProfile.Ringtone) "Next: Trim" else "Process Audio")
                    }
                }
            }
        }
    }
}

@Composable
fun VocalRemoverSettings(
    viewModel: MainViewModel,
    profile: ConversionProfile.VocalRemover
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Vocal Removal Tweaker", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            
            Text("Strength: ${"%.1f".format(profile.strength)}", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = profile.strength,
                onValueChange = { viewModel.updateVocalRemoverProfile(strength = it) },
                valueRange = 0f..2f
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Low Cut: ${profile.cutoffLow}Hz", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = profile.cutoffLow.toFloat(),
                        onValueChange = { viewModel.updateVocalRemoverProfile(cutoffLow = it.toInt()) },
                        valueRange = 20f..500f
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("High Cut: ${profile.cutoffHigh}Hz", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = profile.cutoffHigh.toFloat(),
                        onValueChange = { viewModel.updateVocalRemoverProfile(cutoffHigh = it.toInt()) },
                        valueRange = 3000f..15000f
                    )
                }
            }

            Text("Bass Preservation: ${"%.1f".format(profile.preservation)}", style = MaterialTheme.typography.labelSmall)
            Slider(
                value = profile.preservation,
                onValueChange = { viewModel.updateVocalRemoverProfile(preservation = it) },
                valueRange = 0f..1f
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            val isPreviewing by viewModel.isPreviewingVocalRemoval.collectAsState()
            val previewUri by viewModel.previewUri.collectAsState()
            
            if (previewUri != null) {
                Text("Preview ready!", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { 
                            // In a real app, you'd trigger a playback overlay or navigate to a previewer
                            // For now, we'll assume the user can play it
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Play Preview")
                    }
                    OutlinedButton(
                        onClick = { viewModel.stopPreview() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Clear")
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.analyzeAndPreviewVocalRemoval() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPreviewing,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    if (isPreviewing) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text("Analyze & Preview (30s)")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomProfileSettings(
    viewModel: MainViewModel,
    profile: ConversionProfile.Custom
) {
    val context = LocalContext.current
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Manual Configuration", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = profile.fileName,
                onValueChange = { viewModel.updateCustomProfile(fileName = it) },
                label = { Text("Output Filename (Optional)") },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("e.g. processed_audio") },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Format Selection
                var formatExpanded by remember { mutableStateOf(false) }
                val formats = listOf("mp3", "wav", "aac", "ogg", "flac", "m4a")
                
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { formatExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Format: ${profile.format.uppercase()}")
                    }
                    DropdownMenu(expanded = formatExpanded, onDismissRequest = { formatExpanded = false }) {
                        formats.forEach { format ->
                            DropdownMenuItem(
                                text = { Text(format.uppercase()) },
                                onClick = {
                                    viewModel.updateCustomProfile(format = format)
                                    formatExpanded = false
                                }
                            )
                        }
                    }
                }

                // Bitrate Selection
                var bitrateExpanded by remember { mutableStateOf(false) }
                val bitrates = listOf(64, 128, 192, 256, 320)
                
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { bitrateExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("${profile.bitrate} kbps")
                    }
                    DropdownMenu(expanded = bitrateExpanded, onDismissRequest = { bitrateExpanded = false }) {
                        bitrates.forEach { bitrate ->
                            DropdownMenuItem(
                                text = { Text("$bitrate kbps") },
                                onClick = {
                                    viewModel.updateCustomProfile(bitrate = bitrate)
                                    bitrateExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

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

            OutlinedButton(
                onClick = { folderLauncher.launch(null) },
                modifier = Modifier.fillMaxWidth(),
                colors = if (profile.folderUri != null) 
                    ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                else ButtonDefaults.outlinedButtonColors()
            ) {
                Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (profile.folderUri != null) "Target: Selected Folder" else "Select Save Location")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}
