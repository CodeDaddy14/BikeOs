package com.rideos.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingCallInfo(val number: String, val displayName: String)

class CallManager(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

    private val telecomManager =
        context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager

    private val _incomingCall = MutableStateFlow<IncomingCallInfo?>(null)
    val incomingCall = _incomingCall.asStateFlow()

    private var telephonyCallback: Any? = null

    @SuppressLint("MissingPermission")
    fun startListening() {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = @RequiresApi(Build.VERSION_CODES.S)
            object : TelephonyCallback(),
                TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    // Modern callback does not deliver the phone number for privacy reasons.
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
            telephonyManager.listen(
                listener,
                android.telephony.PhoneStateListener.LISTEN_CALL_STATE
            )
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
                val number = phoneNumber?.takeIf { it.isNotBlank() }
                    ?: latestRingingNumberFromCallLog()
                    ?: "Unknown"
                _incomingCall.value = IncomingCallInfo(
                    number = number,
                    displayName = resolveContactName(number) ?: number
                )
            }
            else -> {
                _incomingCall.value = null
            }
        }
    }

    /**
     * Android 12+ no longer delivers the incoming number through PhoneStateListener.
     * As a best-effort fallback, peek at the most recent INCOMING call log entry.
     * Requires READ_CALL_LOG.
     */
    @SuppressLint("MissingPermission")
    private fun latestRingingNumberFromCallLog(): String? {
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CALL_LOG
            ) != PackageManager.PERMISSION_GRANTED
        ) return null

        return try {
            context.contentResolver.query(
                android.provider.CallLog.Calls.CONTENT_URI,
                arrayOf(android.provider.CallLog.Calls.NUMBER),
                "${android.provider.CallLog.Calls.TYPE} = ?",
                arrayOf(android.provider.CallLog.Calls.INCOMING_TYPE.toString()),
                "${android.provider.CallLog.Calls.DATE} DESC LIMIT 1"
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveContactName(number: String): String? {
        if (number.isBlank() || number == "Unknown") return null
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CONTACTS
            ) != PackageManager.PERMISSION_GRANTED
        ) return null

        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    fun acceptCall() {
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.ANSWER_PHONE_CALLS
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                telecomManager.acceptRingingCall()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun rejectCall() {
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.ANSWER_PHONE_CALLS
            ) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                @Suppress("DEPRECATION")
                telecomManager.endCall()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
