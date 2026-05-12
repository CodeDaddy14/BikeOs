package com.rideos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rideos.ui.components.BikeButton
import com.rideos.viewmodels.SosResult
import com.rideos.viewmodels.SosViewModel
import kotlinx.coroutines.delay

@Composable
fun SosScreen(
    onCancel: () -> Unit,
    onTriggered: () -> Unit,
    onManageContacts: () -> Unit = {},
    viewModel: SosViewModel = viewModel()
) {
    var countdown by remember { mutableStateOf(3) }
    var fired by remember { mutableStateOf(false) }
    val result by viewModel.result.collectAsState()
    val recipientCount by viewModel.recipientCount.collectAsState()

    // Countdown -> trigger SMS once
    LaunchedEffect(Unit) {
        while (countdown > 0) {
            delay(1000)
            countdown--
        }
        fired = true
        viewModel.sendSos()
    }

    // Auto-dismiss after a successful send
    LaunchedEffect(result) {
        if (result == SosResult.SENT_OK) {
            delay(2500)
            onTriggered()
        }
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
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            if (!fired) {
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
            } else {
                when (result) {
                    SosResult.SENDING, SosResult.IDLE -> {
                        Text(
                            text = "Sending SOS…",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    SosResult.SENT_OK -> {
                        Text(
                            text = "SOS SENT",
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Your location was sent to $recipientCount contact${if (recipientCount == 1) "" else "s"}.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                    SosResult.NO_CONTACTS -> {
                        Text(
                            text = "No SOS contacts",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Add an emergency contact first.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            BikeButton(
                                icon = Icons.Default.ContactPhone,
                                label = "Manage",
                                onClick = onManageContacts,
                                color = Color.White,
                                contentColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(120.dp)
                            )
                            BikeButton(
                                icon = Icons.Filled.Close,
                                label = "Close",
                                onClick = onCancel,
                                color = Color.White,
                                contentColor = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(120.dp)
                            )
                        }
                    }
                    SosResult.NO_SMS_PERMISSION -> {
                        Text(
                            text = "SMS permission denied",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Grant SEND_SMS in system settings.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        BikeButton(
                            icon = Icons.Filled.Close,
                            label = "Close",
                            onClick = onCancel,
                            color = Color.White,
                            contentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(120.dp)
                        )
                    }
                    SosResult.ERROR -> {
                        Text(
                            text = "SOS failed",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Could not send SMS. Try again.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        BikeButton(
                            icon = Icons.Filled.Close,
                            label = "Close",
                            onClick = onCancel,
                            color = Color.White,
                            contentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(120.dp)
                        )
                    }
                }
            }
        }
    }
}

