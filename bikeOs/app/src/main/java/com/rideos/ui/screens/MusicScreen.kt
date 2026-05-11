package com.rideos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rideos.ui.components.BikeButton

@Composable
fun MusicScreen(
    onBack: () -> Unit
) {
    // Generic Header with Back Button
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BikeButton(
                icon = Icons.Default.ArrowBack,
                label = "Back",
                onClick = onBack,
                modifier = Modifier.size(96.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "MUSIC PLAYER",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            // Balance the row
            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.size(96.dp)) 
        }

        Spacer(modifier = Modifier.weight(1f))

        // Song Info
        Text(
            text = "Song Title",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Artist Name",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BikeButton(
                icon = Icons.Default.SkipPrevious,
                label = "Prev",
                onClick = { /* TODO */ }
            )
            BikeButton(
                icon = Icons.Default.PlayArrow,
                label = "Play",
                onClick = { /* TODO */ },
                modifier = Modifier.size(120.dp) // Larger play button
            )
            BikeButton(
                icon = Icons.Default.SkipNext,
                label = "Next",
                onClick = { /* TODO */ }
            )
        }
        
        Spacer(modifier = Modifier.weight(1f))
    }
}
