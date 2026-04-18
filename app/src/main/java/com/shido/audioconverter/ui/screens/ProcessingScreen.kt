package com.shido.audioconverter.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shido.audioconverter.models.AudioProcessState
import com.shido.audioconverter.viewmodels.MainViewModel

@Composable
fun ProcessingScreen(
    viewModel: MainViewModel = hiltViewModel(),
    onComplete: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (uiState) {
                is AudioProcessState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Initializing...", style = MaterialTheme.typography.titleMedium)
                }
                is AudioProcessState.Progress -> {
                    val state = uiState as AudioProcessState.Progress
                    val progress = state.progress.coerceIn(0, 100)
                    val elapsedSec = state.elapsedTimeMs / 1000
                    
                    Text(
                        text = "Processing Audio",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Please be patient...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                    
                    Spacer(modifier = Modifier.height(48.dp))

                    // Circular Animation in center
                    Box(
                        modifier = Modifier.size(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.fillMaxSize(),
                            strokeWidth = 8.dp,
                            strokeCap = StrokeCap.Round,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(48.dp))
                    
                    // Stats with no background (transparent)
                    Row(
                        modifier = Modifier.fillMaxWidth(0.8f),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Elapsed Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text("${elapsedSec}s", style = MaterialTheme.typography.displayMedium)
                        }
                    }
                }
                is AudioProcessState.Success -> {
                    val successState = uiState as AudioProcessState.Success
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Success!", style = MaterialTheme.typography.titleLarge)
                    Text("File saved and ready to use.", style = MaterialTheme.typography.bodyMedium)
                    
                    Spacer(modifier = Modifier.height(32.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(onClick = { 
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "audio/*"
                                putcharExtra(Intent.EXTRA_STREAM, successState.outputUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Audio"))
                        }) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Share")
                        }

                        OutlinedButton(onClick = onComplete) {
                            Text("Done")
                        }
                    }
                }
                is AudioProcessState.Error -> {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = "Error",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Error", style = MaterialTheme.typography.titleLarge)
                    Text((uiState as AudioProcessState.Error).message, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = { 
                        viewModel.resetState()
                        onComplete()
                    }) {
                        Text("Try Again")
                    }
                }
                else -> {
                    Text("Initialising...")
                }
            }
        }
    }
}

// Extension to fix Intent.putExtra for URIs more safely in some contexts if needed
fun Intent.putcharExtra(name: String, value: Uri?) {
    this.putExtra(name, value)
}
