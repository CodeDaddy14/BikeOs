package com.rideos.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rideos.RideOSApp
import com.rideos.data.EmergencyContact
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EmergencyContactsViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = RideOSApp.database.emergencyContactDao()

    val contacts: StateFlow<List<EmergencyContact>> =
        dao.getAll().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    fun add(name: String, phone: String) {
        val trimmedName = name.trim()
        val trimmedPhone = phone.trim()
        if (trimmedName.isEmpty() || trimmedPhone.isEmpty()) return
        viewModelScope.launch {
            dao.insert(EmergencyContact(name = trimmedName, phone = trimmedPhone))
        }
    }

    fun remove(contact: EmergencyContact) {
        viewModelScope.launch { dao.delete(contact) }
    }
}
