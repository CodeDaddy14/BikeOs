package com.rideos

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.composable
import com.rideos.ui.screens.DashboardScreen
import com.rideos.ui.theme.RideOSTheme

class MainActivity : ComponentActivity() {

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        // Start the foreground service as long as we have at least the location permission.
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            startRideRecordingService()
        }
    }

    private fun requiredPermissions(): Array<String> {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        return perms.toTypedArray()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val toRequest = requiredPermissions().filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (toRequest.isEmpty()) {
            startRideRecordingService()
        } else {
            requestPermissionsLauncher.launch(toRequest.toTypedArray())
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
                                onNavClick = { navController.navigate("nav") },
                                onPhoneClick = { navController.navigate("contacts") }
                            )
                        }
                        composable("music") {
                            com.rideos.ui.screens.MusicScreen(onBack = { navController.popBackStack() })
                        }
                        composable("contacts") {
                            com.rideos.ui.screens.ContactsScreen(
                                onBack = { navController.popBackStack() },
                                onManageEmergency = { navController.navigate("emergency_contacts") }
                            )
                        }
                        composable("sos") {
                            com.rideos.ui.screens.SosScreen(
                                onCancel = { navController.popBackStack() },
                                onTriggered = {
                                    // SOS was actually fired and reported success — return to dashboard.
                                    navController.popBackStack()
                                },
                                onManageContacts = {
                                    navController.navigate("emergency_contacts") {
                                        popUpTo("dashboard")
                                    }
                                }
                            )
                        }
                        composable("emergency_contacts") {
                            com.rideos.ui.screens.EmergencyContactsScreen(
                                onBack = { navController.popBackStack() }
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

                    // Call Overlay: listen for incoming calls while the app is open.
                    val callManager = remember { com.rideos.utils.CallManager(applicationContext) }
                    DisposableEffect(callManager) {
                        callManager.startListening()
                        onDispose { callManager.stopListening() }
                    }
                    val incomingCall by callManager.incomingCall.collectAsState()

                    if (incomingCall != null) {
                        com.rideos.ui.screens.CallScreen(
                            callerName = incomingCall!!.displayName,
                            callerNumber = incomingCall!!.number,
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
