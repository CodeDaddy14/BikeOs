package com.rideos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rideos.ui.components.BikeButton
import com.rideos.ui.components.MapplsMapView
import com.rideos.viewmodels.DashboardViewModel

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onMusicClick: () -> Unit,
    onSosClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onNavClick: () -> Unit,
    onPhoneClick: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {

        // ── FULL-SCREEN MAP (background) ──────────────────────────────────
        MapplsMapView(
            modifier = Modifier.fillMaxSize(),
            latitude = state.latitude,
            longitude = state.longitude
        )

        // ── LEFT OVERLAY: Speed / Time / Distance ─────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .width(130.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OverlayCard(label = "SPEED", value = "${state.speedKmph}", unit = "km/h")
            OverlayCard(label = "TIME",  value = state.currentTime)
            OverlayCard(label = "DIST",  value = String.format("%.1f", state.distanceKm), unit = "km")
        }

        // ── RIGHT OVERLAY: Control Buttons ─────────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .padding(12.dp)
                .width(220.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                BikeButton(
                    icon = Icons.Default.MusicNote,
                    label = "Music",
                    onClick = onMusicClick,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                BikeButton(
                    icon = Icons.Default.Call,
                    label = "Phone",
                    onClick = onPhoneClick,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                BikeButton(
                    icon = Icons.Default.Map,
                    label = "Nav",
                    onClick = onNavClick,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                BikeButton(
                    icon = Icons.Default.History,
                    label = "History",
                    onClick = onHistoryClick,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
            BikeButton(
                icon = Icons.Default.Warning,
                label = "SOS",
                onClick = onSosClick,
                isDanger = true,
                modifier = Modifier.fillMaxWidth().weight(0.6f)
            )
        }
    }
}

/** Semi-transparent pill card for overlay info */
@Composable
private fun OverlayCard(label: String, value: String, unit: String = "") {
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.7f),
                letterSpacing = 1.5.sp
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = value,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (unit.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = unit,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
        }
    }
}
