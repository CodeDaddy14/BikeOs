package com.rideos.viewmodels

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rideos.utils.JioSaavnApi
import com.rideos.utils.LocalMusicPlayer
import com.rideos.utils.OnlineMusicPlayer
import com.rideos.utils.OnlineTrack
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class MusicMode { ONLINE, OFFLINE }

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    val player = LocalMusicPlayer(application.applicationContext)
    val online = OnlineMusicPlayer()

    private val _mode = MutableStateFlow(MusicMode.ONLINE)
    val mode: StateFlow<MusicMode> = _mode.asStateFlow()

    private val _hasPermission = MutableStateFlow(checkPermission())
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var searchJob: Job? = null

    init {
        if (_hasPermission.value) loadLibrary()
    }

    fun setMode(newMode: MusicMode) {
        if (_mode.value == newMode) return
        // Pause whichever side is playing to avoid overlap.
        if (newMode == MusicMode.ONLINE) {
            if (player.isPlaying.value) player.playPause()
        } else {
            if (online.isPlaying.value) online.playPause()
        }
        _mode.value = newMode
    }

    fun onQueryChange(q: String) {
        _searchQuery.value = q
    }

    fun search() {
        val q = _searchQuery.value
        if (q.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _searching.value = true
            val results: List<OnlineTrack> = JioSaavnApi.search(q, limit = 5)
            online.setQueue(results)
            _searching.value = false
        }
    }

    fun playOnlineAt(index: Int) = online.playAt(index)
    fun onlinePlayPause() = online.playPause()
    fun onlineNext() = online.next()
    fun onlinePrevious() = online.previous()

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
        online.release()
    }
}
