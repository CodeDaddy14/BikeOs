package com.rideos.utils

import android.content.ContentUris
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class LocalTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val uri: Uri
)

/**
 * Lightweight local-file music player backed by MediaStore + MediaPlayer.
 *
 * - Scans the device for audio files exposed through MediaStore.Audio.
 * - Plays them sequentially (designed for glove-friendly Prev / Play / Next only).
 * - Auto-advances to the next track when one finishes.
 *
 * Call [release] when done. On Android 13+ the app needs READ_MEDIA_AUDIO;
 * on Android 12 and below it needs READ_EXTERNAL_STORAGE.
 */
class LocalMusicPlayer(private val context: Context) {

    private val _tracks = MutableStateFlow<List<LocalTrack>>(emptyList())
    val tracks: StateFlow<List<LocalTrack>> = _tracks.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null

    val currentTrack: LocalTrack?
        get() = _tracks.value.getOrNull(_currentIndex.value)

    /** Scans MediaStore for music files. Safe to call multiple times. */
    suspend fun loadTracks(): List<LocalTrack> = withContext(Dispatchers.IO) {
        val list = mutableListOf<LocalTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION
        )
        // Only real music files, ignore very short clips (< 20s — likely ringtones / notifications).
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
                "${MediaStore.Audio.Media.DURATION} >= 20000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(collection, projection, selection, null, sortOrder)
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    list.add(
                        LocalTrack(
                            id = id,
                            title = cursor.getString(titleCol) ?: "Unknown",
                            artist = cursor.getString(artistCol) ?: "Unknown artist",
                            durationMs = cursor.getLong(durationCol),
                            uri = ContentUris.withAppendedId(collection, id)
                        )
                    )
                }
            }

        _tracks.value = list
        if (list.isNotEmpty() && _currentIndex.value == -1) {
            _currentIndex.value = 0
        }
        list
    }

    /** Toggles between play and pause for the current track. */
    fun playPause() {
        val tracks = _tracks.value
        if (tracks.isEmpty()) return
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

    /** Plays the next track (wraps to start). */
    fun next() {
        val size = _tracks.value.size
        if (size == 0) return
        val nextIdx = (_currentIndex.value + 1).mod(size)
        startTrack(nextIdx)
    }

    /** Plays the previous track (wraps to end). */
    fun previous() {
        val size = _tracks.value.size
        if (size == 0) return
        val prevIdx = (_currentIndex.value - 1 + size).mod(size)
        startTrack(prevIdx)
    }

    /** Jumps to a specific track by index. */
    fun playAt(index: Int) {
        val size = _tracks.value.size
        if (size == 0 || index !in 0 until size) return
        startTrack(index)
    }

    private fun startTrack(index: Int) {
        val track = _tracks.value.getOrNull(index) ?: return
        _currentIndex.value = index

        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            try {
                setDataSource(context, track.uri)
                setOnPreparedListener { player ->
                    player.start()
                    _isPlaying.value = true
                }
                setOnCompletionListener { next() }
                setOnErrorListener { _, _, _ ->
                    _isPlaying.value = false
                    true
                }
                prepareAsync()
            } catch (e: Exception) {
                e.printStackTrace()
                _isPlaying.value = false
            }
        }
    }

    fun release() {
        mediaPlayer?.release()
        mediaPlayer = null
        _isPlaying.value = false
    }
}
