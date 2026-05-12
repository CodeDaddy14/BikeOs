package com.rideos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rideos.ui.components.BikeButton

@Composable
fun CallScreen(
    callerName: String,
    callerNumber: String? = null,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(48.dp)
        ) {
            Text(
                text = "INCOMING CALL",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = callerName.uppercase(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!callerNumber.isNullOrBlank() && callerNumber != callerName) {
                Text(
                    text = callerNumber,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(64.dp)
            ) {
                BikeButton(
                    icon = Icons.Default.CallEnd,
                    label = "Reject",
                    onClick = onReject,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(120.dp)
                )
                BikeButton(
                    icon = Icons.Default.Call,
                    label = "Accept",
                    onClick = onAccept,
                    color = Color(0xFF4CAF50), // Green
                    modifier = Modifier.size(120.dp)
                )
            }
        }
    }
}
