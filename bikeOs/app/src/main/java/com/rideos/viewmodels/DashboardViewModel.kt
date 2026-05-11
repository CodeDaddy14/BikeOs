package com.rideos.viewmodels

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rideos.utils.LocationClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.delay

data class DashboardState(
    val speedKmph: Int = 0,
    val distanceKm: Double = 0.0,
    val currentTime: String = "00:00",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    private val locationClient = LocationClient(application)
    private var lastLocation: Location? = null

    init {
        startLocationUpdates()
        startTimeUpdates()
    }

    private fun startLocationUpdates() {
        viewModelScope.launch {
            locationClient.getLocationUpdates(1000L).collect { location ->
                val speed = (location.speed * 3.6).toInt() // m/s to km/h
                
                // Calculate distance
                var addedDist = 0.0
                if (lastLocation != null) {
                    addedDist = lastLocation!!.distanceTo(location).toDouble() / 1000.0
                }
                lastLocation = location

                _state.value = _state.value.copy(
                    speedKmph = speed,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    distanceKm = _state.value.distanceKm + addedDist
                )
            }
        }
    }

    private fun startTimeUpdates() {
        viewModelScope.launch {
            while(true) {
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                _state.value = _state.value.copy(
                    currentTime = timeFormat.format(Date())
                )
                delay(1000 * 60) // Update every minute
            }
        }
    }
}
