package com.rideos.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rideos.ui.components.BikeButton
import kotlinx.coroutines.delay

@Composable
fun SosScreen(
    onCancel: () -> Unit,
    onTriggered: () -> Unit
) {
    var countdown by remember { mutableStateOf(3) }
    
    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000)
            countdown--
        }
        onTriggered()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.error)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Text(
                text = "SENDING SOS IN",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Text(
                text = "$countdown",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White
            )
            
            BikeButton(
                icon = Icons.Filled.Close,
                label = "CANCEL",
                onClick = onCancel,
                color = Color.White,
                contentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(120.dp)
            )
        }
    }
}
