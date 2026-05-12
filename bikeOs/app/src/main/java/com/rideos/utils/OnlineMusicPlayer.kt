package com.rideos.utils

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Streaming counterpart to [LocalMusicPlayer]. Plays a queue of [OnlineTrack]s
 * by feeding their HTTPS stream URLs into a single [MediaPlayer].
 *
 * Auto-advances on completion. Mirrors LocalMusicPlayer's public API so the UI
 * layer can treat both interchangeably.
 */
class OnlineMusicPlayer {

    private val _tracks = MutableStateFlow<List<OnlineTrack>>(emptyList())
    val tracks: StateFlow<List<OnlineTrack>> = _tracks.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null

    val currentTrack: OnlineTrack?
        get() = _tracks.value.getOrNull(_currentIndex.value)

    /** Replace the queue. Does NOT auto-play; caller decides when to start. */
    fun setQueue(newTracks: List<OnlineTrack>) {
        stop()
        _tracks.value = newTracks
        _currentIndex.value = if (newTracks.isNotEmpty()) 0 else -1
    }

    fun playPause() {
        val list = _tracks.value
        if (list.isEmpty()) return
        val idx = _currentIndex.value.coerceAtLeast(0)
        if (mediaPlayer == null) {
            startTrack(idx)
        } else {
            val mp = mediaPlayer!!
            if (mp.isPlaying) {
                mp.pause()
                _isPlaying.value = false
            } else {
                mp.start()
                _isPlaying.value = true
            }
        }
    }

    fun next() {
        val size = _tracks.value.size
        if (size == 0) return
        startTrack((_currentIndex.value + 1).mod(size))
    }

    fun previous() {
        val size = _tracks.value.size
        if (size == 0) return
        startTrack((_currentIndex.value - 1 + size).mod(size))
    }

    fun playAt(index: Int) {
        val size = _tracks.value.size
        if (size == 0 || index !in 0 until size) return
        startTrack(index)
    }

    private fun startTrack(index: Int) {
        val track = _tracks.value.getOrNull(index) ?: return
        _currentIndex.value = index

        mediaPlayer?.release()
        _isBuffering.value = true
        _isPlaying.value = false

        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            try {
                setDataSource(track.streamUrl)
                setOnPreparedListener { player ->
                    _isBuffering.value = false
                    player.start()
                    _isPlaying.value = true
                }
                setOnCompletionListener { next() }
                setOnErrorListener { _, _, _ ->
                    _isBuffering.value = false
                    _isPlaying.value = false
                    true
                }
                prepareAsync()
            } catch (e: Exception) {
                e.printStackTrace()
                _isBuffering.value = false
                _isPlaying.value = false
            }
        }
    }

    fun stop() {
        mediaPlayer?.release()
        mediaPlayer = null
        _isPlaying.value = false
        _isBuffering.value = false
    }

    fun release() = stop()
}
