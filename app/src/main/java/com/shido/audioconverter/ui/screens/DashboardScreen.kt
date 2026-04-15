package com.shido.audioconverter.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.onFileSelected(it) }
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
                        Button(onClick = { filePickerLauncher.launch("audio/*") }) {
                            Text("Select Audio File")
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
                    TextButton(onClick = { filePickerLauncher.launch("audio/*") }) {
                        Text("Change")
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text("Choose Profile:", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                
                ProfileCard(
                    title = "MCU Compression",
                    description = "16kHz, Mono, 24kbps (1MB Limit)",
                    selected = selectedProfile is ConversionProfile.McuCompress,
                    onClick = { viewModel.onProfileSelected(ConversionProfile.McuCompress) }
                )
                
                Spacer(modifier = Modifier.height(8.dp))

                ProfileCard(
                    title = "Ringtone",
                    description = "Trim and Fade for Android Ringtone",
                    selected = selectedProfile is ConversionProfile.Ringtone,
                    onClick = { viewModel.onProfileSelected(ConversionProfile.Ringtone) }
                )

                Spacer(modifier = Modifier.weight(1f))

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
