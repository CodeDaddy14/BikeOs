package com.rideos.viewmodels

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rideos.utils.LocalMusicPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    val player = LocalMusicPlayer(application.applicationContext)

    private val _hasPermission = MutableStateFlow(checkPermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    init {
        if (_hasPermission.value) loadLibrary()
    }

    private fun checkPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_AUDIO
        else
            Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(
            getApplication(), perm
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** Re-checks the runtime permission and (re)loads the library if it just became available. */
    fun onPermissionResult() {
        val granted = checkPermission()
        _hasPermission.value = granted
        if (granted) loadLibrary()
    }

    private fun loadLibrary() {
        viewModelScope.launch { player.loadTracks() }
    }

    fun playPause() = player.playPause()
    fun next() = player.next()
    fun previous() = player.previous()

    override fun onCleared() {
        super.onCleared()
        player.release()
    }
}
