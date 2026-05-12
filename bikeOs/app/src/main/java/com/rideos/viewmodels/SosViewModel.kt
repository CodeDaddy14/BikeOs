package com.rideos.viewmodels

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rideos.RideOSApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SosResult { IDLE, SENDING, SENT_OK, NO_CONTACTS, NO_SMS_PERMISSION, ERROR }

class SosViewModel(application: Application) : AndroidViewModel(application) {

    private val _result = MutableStateFlow(SosResult.IDLE)
    val result: StateFlow<SosResult> = _result.asStateFlow()

    private val _recipientCount = MutableStateFlow(0)
    val recipientCount: StateFlow<Int> = _recipientCount.asStateFlow()

    private val dao = RideOSApp.database.emergencyContactDao()

    fun sendSos() {
        if (_result.value == SosResult.SENDING) return
        _result.value = SosResult.SENDING

        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext

            // 1. Check SMS permission
            if (ContextCompat.checkSelfPermission(
                    ctx, Manifest.permission.SEND_SMS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                _result.value = SosResult.NO_SMS_PERMISSION
                return@launch
            }

            // 2. Pull emergency contacts
            val phones = dao.getAllPhones()
            _recipientCount.value = phones.size
            if (phones.isEmpty()) {
                _result.value = SosResult.NO_CONTACTS
                return@launch
            }

            // 3. Get best-effort last known location
            val location = withContext(Dispatchers.IO) { lastKnownLocation(ctx) }

            // 4. Build and send the SMS
            val message = buildMessage(location)
            val ok = withContext(Dispatchers.IO) { broadcastSms(ctx, phones, message) }

            _result.value = if (ok) SosResult.SENT_OK else SosResult.ERROR
        }
    }

    private fun buildMessage(location: Location?): String {
        val base = "SOS! I need help."
        return if (location != null) {
            val link = "https://www.google.com/maps/search/?api=1&query=" +
                "${location.latitude},${location.longitude}"
            "$base My location: $link"
        } else {
            "$base (location unavailable)"
        }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnownLocation(ctx: Context): Location? {
        if (ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(
                ctx, Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) return null

        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return try {
            val gps = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null
            val net = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) else null
            // Prefer the more recent of the two fixes.
            listOfNotNull(gps, net).maxByOrNull { it.time }
        } catch (e: SecurityException) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun broadcastSms(ctx: Context, phones: List<String>, message: String): Boolean {
        return try {
            val sms: SmsManager = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                ctx.getSystemService(SmsManager::class.java)
            } else {
                SmsManager.getDefault()
            }
            phones.forEach { phone ->
                val parts = sms.divideMessage(message)
                if (parts.size > 1) {
                    sms.sendMultipartTextMessage(phone, null, parts, null, null)
                } else {
                    sms.sendTextMessage(phone, null, message, null, null)
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
