package com.rideos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.composable
import com.rideos.ui.screens.DashboardScreen
import com.rideos.ui.theme.RideOSTheme

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            startRideRecordingService()
        } else {
            // Handle permission denial
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> {
                startRideRecordingService()
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        setContent {
            RideOSTheme {
                val navController = androidx.navigation.compose.rememberNavController()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    androidx.navigation.compose.NavHost(
                        navController = navController,
                        startDestination = "dashboard"
                    ) {
                        composable("dashboard") {
                            DashboardScreen(
                                onMusicClick = { navController.navigate("music") },
                                onSosClick = { navController.navigate("sos") },
                                onHistoryClick = { navController.navigate("history") },
                                onNavClick = { navController.navigate("nav") }
                            )
                        }
                        composable("music") {
                            com.rideos.ui.screens.MusicScreen(onBack = { navController.popBackStack() })
                        }
                        composable("sos") {
                            com.rideos.ui.screens.SosScreen(
                                onCancel = { navController.popBackStack() },
                                onTriggered = {
                                    // Trigger SOS logic here or inside SosScreen
                                    navController.popBackStack()
                                }
                            )
                        }
                        composable("history") {
                            com.rideos.ui.screens.RideHistoryScreen(onBack = { navController.popBackStack() })
                        }
                        composable("nav") {
                            val viewModel: com.rideos.viewmodels.DashboardViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
                            val state by viewModel.state.collectAsState()
                            
                            com.rideos.ui.screens.NavigationScreen(
                                onBack = { navController.popBackStack() },
                                currentLatitude = state.latitude,
                                currentLongitude = state.longitude
                            )
                        }
                    }

                    // Call Overlay Check
                    val callManager = remember { com.rideos.utils.CallManager(applicationContext) }
                    val incomingCall by callManager.incomingCall.collectAsState()

                    if (incomingCall != null) {
                        com.rideos.ui.screens.CallScreen(
                            callerName = incomingCall!!,
                            onAccept = { callManager.acceptCall() },
                            onReject = { callManager.rejectCall() }
                        )
                    }
                }
            }
        }
    }

    private fun startRideRecordingService() {
        val serviceIntent = Intent(this, com.rideos.services.RideRecordingService::class.java)
        serviceIntent.action = com.rideos.services.RideRecordingService.ACTION_START
        startForegroundService(serviceIntent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemUI()
        }
    }

    private fun hideSystemUI() {
        // Immersive Sticky Mode
        window.insetsController?.apply {
            hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
