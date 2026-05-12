package com.rideos.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideos.ui.components.BikeButton
import com.rideos.ui.components.RideOSEmptyState
import com.rideos.ui.components.RideOSScreenHeader
import com.rideos.viewmodels.MusicMode
import com.rideos.viewmodels.MusicViewModel

@Composable
fun MusicScreen(
    onBack: () -> Unit,
    viewModel: MusicViewModel = viewModel()
) {
    val mode by viewModel.mode.collectAsState()

    val audioPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_AUDIO
        else
            Manifest.permission.READ_EXTERNAL_STORAGE

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.onPermissionResult() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
    ) {
        RideOSScreenHeader(title = "MUSIC PLAYER", onBack = onBack)

        ModeTabs(
            current = mode,
            onSelect = { viewModel.setMode(it) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        when (mode) {
            MusicMode.ONLINE -> OnlinePane(viewModel)
            MusicMode.OFFLINE -> OfflinePane(
                viewModel = viewModel,
                onRequestPermission = { permissionLauncher.launch(audioPermission) }
            )
        }
    }
}

/* ------------------------------- Mode Tabs ------------------------------- */

@Composable
private fun ModeTabs(
    current: MusicMode,
    onSelect: (MusicMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ModeChip(
            label = "ONLINE",
            selected = current == MusicMode.ONLINE,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(MusicMode.ONLINE) }
        )
        ModeChip(
            label = "OFFLINE",
            selected = current == MusicMode.OFFLINE,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(MusicMode.OFFLINE) }
        )
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        color = bg,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.height(64.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = fg
            )
        }
    }
}

/* ------------------------------ Online Pane ------------------------------ */

@Composable
private fun OnlinePane(viewModel: MusicViewModel) {
    val query by viewModel.searchQuery.collectAsState()
    val searching by viewModel.searching.collectAsState()
    val results by viewModel.online.tracks.collectAsState()
    val currentIndex by viewModel.online.currentIndex.collectAsState()
    val isPlaying by viewModel.online.isPlaying.collectAsState()
    val buffering by viewModel.online.isBuffering.collectAsState()
    val current = results.getOrNull(currentIndex)

    Column(modifier = Modifier.fillMaxSize()) {
        // Search row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.onQueryChange(it) },
                singleLine = true,
                placeholder = { Text("Search songs…") },
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.search() })
            )
            BikeButton(
                icon = Icons.Default.Search,
                label = "Search",
                onClick = { viewModel.search() },
                modifier = Modifier.size(64.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Results + now-playing area
        when {
            searching -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            results.isEmpty() -> RideOSEmptyState(
                icon = Icons.Default.CloudOff,
                title = "Search to stream",
                subtitle = "Type a song or artist and hit Search",
                modifier = Modifier.fillMaxWidth().weight(1f)
            )

            else -> Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                // Result tiles (max 5 — no long scroll, matches PRD "no scrolling lists")
                results.forEachIndexed { index, track ->
                    ResultTile(
                        title = track.title,
                        artist = track.artist,
                        active = index == currentIndex,
                        onClick = { viewModel.playOnlineAt(index) }
                    )
                    if (index != results.lastIndex) Spacer(modifier = Modifier.height(4.dp))
                }

                Spacer(modifier = Modifier.weight(1f))

                // Now-playing + transport
                Text(
                    text = current?.title ?: "—",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (buffering) "Buffering…" else (current?.artist ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )

                TransportRow(
                    isPlaying = isPlaying,
                    onPrev = { viewModel.onlinePrevious() },
                    onPlayPause = { viewModel.onlinePlayPause() },
                    onNext = { viewModel.onlineNext() }
                )
            }
        }
    }
}

@Composable
private fun ResultTile(
    title: String,
    artist: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        color = bg,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().height(56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) fg else MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/* ------------------------------ Offline Pane ----------------------------- */

@Composable
private fun OfflinePane(
    viewModel: MusicViewModel,
    onRequestPermission: () -> Unit
) {
    val hasPermission by viewModel.hasPermission.collectAsState()
    val tracks by viewModel.player.tracks.collectAsState()
    val currentIndex by viewModel.player.currentIndex.collectAsState()
    val isPlaying by viewModel.player.isPlaying.collectAsState()
    val current = tracks.getOrNull(currentIndex)

    LaunchedEffect(hasPermission) {
        if (!hasPermission) onRequestPermission()
    }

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
                modifier = Modifier.padding(bottom = 24.dp)
            )

            TransportRow(
                isPlaying = isPlaying,
                onPrev = { viewModel.previous() },
                onPlayPause = { viewModel.playPause() },
                onNext = { viewModel.next() }
            )

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/* ------------------------------- Transport ------------------------------- */

@Composable
private fun TransportRow(
    isPlaying: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BikeButton(
            icon = Icons.Default.SkipPrevious,
            label = "Prev",
            onClick = onPrev,
            modifier = Modifier.size(96.dp)
        )
        BikeButton(
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            label = if (isPlaying) "Pause" else "Play",
            onClick = onPlayPause,
            modifier = Modifier.size(120.dp)
        )
        BikeButton(
            icon = Icons.Default.SkipNext,
            label = "Next",
            onClick = onNext,
            modifier = Modifier.size(96.dp)
        )
    }
}

