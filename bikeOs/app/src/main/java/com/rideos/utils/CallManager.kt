package com.rideos.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class CallManager(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

    private val _incomingCall = MutableStateFlow<String?>(null)
    val incomingCall = _incomingCall.asStateFlow()

    private var telephonyCallback: Any? = null

    @SuppressLint("MissingPermission")
    fun startListening() {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            // In a real app, you should request the permission here.
            // For now, we'll just log an error or return.
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = @RequiresApi(Build.VERSION_CODES.S)
            object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleCallStateChange(state, null)
                }
            }
            telephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
            telephonyCallback = callback
        } else {
            @Suppress("DEPRECATION")
            val listener = object : android.telephony.PhoneStateListener() {
                @Deprecated("Deprecated in API 31")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleCallStateChange(state, phoneNumber)
                }
            }
            @Suppress("DEPRECATION")
            telephonyManager.listen(listener, android.telephony.PhoneStateListener.LISTEN_CALL_STATE)
            telephonyCallback = listener
        }
    }

    fun stopListening() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (telephonyCallback as? TelephonyCallback)?.let {
                telephonyManager.unregisterTelephonyCallback(it)
            }
        } else {
            @Suppress("DEPRECATION")
            (telephonyCallback as? android.telephony.PhoneStateListener)?.let {
                telephonyManager.listen(it, android.telephony.PhoneStateListener.LISTEN_NONE)
            }
        }
        telephonyCallback = null
    }

    private fun handleCallStateChange(state: Int, phoneNumber: String?) {
        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                _incomingCall.value = phoneNumber ?: "Unknown"
            }
            else -> {
                _incomingCall.value = null
            }
        }
    }

    fun acceptCall() {
        // Requires ANSWER_PHONE_CALLS permission and API 26+
        // telephonyManager.acceptRingingCall() // Deprecated/Hidden API handling needed usually
    }

    fun rejectCall() {
        // Requires MODIFY_PHONE_STATE (System only) or TelecomManager usage
    }
}