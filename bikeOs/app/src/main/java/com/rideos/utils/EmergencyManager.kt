package com.rideos.utils

import android.content.Context
import android.telephony.SmsManager

class EmergencyManager(private val context: Context) {

    fun sendSos(latitude: Double, longitude: Double, contacts: List<String>) {
        val smsManager = SmsManager.getDefault()
        val message = "SOS! I need help. My location: https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"

        contacts.forEach { phone ->
            try {
                smsManager.sendTextMessage(phone, null, message, null, null)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
