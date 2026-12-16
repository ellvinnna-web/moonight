package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.example.data.local.SnoreRecordingEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class SnoreClipPlayer {
    private var mediaPlayer: MediaPlayer? = null

    private val _playingClipId = MutableStateFlow<Long?>(null)
    val playingClipId: StateFlow<Long?> = _playingClipId.asStateFlow()

    fun togglePlay(clip: SnoreRecordingEntity, onError: () -> Unit) {
        if (_playingClipId.value == clip.id) {
            stop()
            return
        }
        stop()

        val file = File(clip.filePath)
        if (!file.exists()) {
            onError()
            return
        }

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _playingClipId.value = clip.id
        } catch (e: Exception) {
            Log.e("SnoreClipPlayer", "Failed to play snore clip ${clip.id}", e)
            stop()
            onError()
        }
    }

    fun stopIfPlaying(clipId: Long) {
        if (_playingClipId.value == clipId) {
            stop()
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playingClipId.value = null
    }
}
