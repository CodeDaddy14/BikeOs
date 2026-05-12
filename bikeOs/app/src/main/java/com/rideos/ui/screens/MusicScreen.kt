package com.rideos.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideos.ui.components.BikeButton
import com.rideos.ui.components.RideOSEmptyState
import com.rideos.ui.components.RideOSScreenHeader
import com.rideos.viewmodels.MusicViewModel

@Composable
fun MusicScreen(
    onBack: () -> Unit,
    viewModel: MusicViewModel = viewModel()
) {
    val hasPermission by viewModel.hasPermission.collectAsState()
    val tracks by viewModel.player.tracks.collectAsState()
    val currentIndex by viewModel.player.currentIndex.collectAsState()
    val isPlaying by viewModel.player.isPlaying.collectAsState()
    val current = tracks.getOrNull(currentIndex)

    val audioPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_AUDIO
        else
            Manifest.permission.READ_EXTERNAL_STORAGE

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.onPermissionResult() }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) permissionLauncher.launch(audioPermission)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
    ) {
        RideOSScreenHeader(title = "MUSIC PLAYER", onBack = onBack)

        when {
            !hasPermission -> RideOSEmptyState(
                icon = Icons.Default.MusicOff,
                title = "Audio permission required",
                subtitle = "Grant access to play local music",
                modifier = Modifier.fillMaxSize()
            )
            tracks.isEmpty() -> RideOSEmptyState(
                icon = Icons.Default.LibraryMusic,
                title = "No music found on device",
                modifier = Modifier.fillMaxSize()
            )
            else -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = current?.title ?: "—",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = current?.artist ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 32.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BikeButton(
                        icon = Icons.Default.SkipPrevious,
                        label = "Prev",
                        onClick = { viewModel.previous() },
                        modifier = Modifier.size(96.dp)
                    )
                    BikeButton(
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        label = if (isPlaying) "Pause" else "Play",
                        onClick = { viewModel.playPause() },
                        modifier = Modifier.size(120.dp)
                    )
                    BikeButton(
                        icon = Icons.Default.SkipNext,
                        label = "Next",
                        onClick = { viewModel.next() },
                        modifier = Modifier.size(96.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}


