package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class SleepSoundId {
    RAIN,
    WAVES,
    FOREST,
    CAMPFIRE,
    WIND,
    FAN,
    DRONE
}

data class ActiveYouTubeTrack(
    val videoId: String,
    val title: String,
    val channelTitle: String
)

data class SoundPlaybackState(
    val activeSound: SleepSoundId? = null,
    val activeLocalAudioId: Long? = null,
    val activeLocalAudioTitle: String? = null,
    val activeYouTube: ActiveYouTubeTrack? = null,
    val isYouTubePlaying: Boolean = false,
    val isPlaying: Boolean = false,
    val volume: Float = 0.7f,
    val timerMinutes: Int? = 30,
    val remainingSeconds: Int? = null,
    val stopAllNonce: Int = 0,
    val timerExpiredNonce: Int = 0
) {
    val isAnySourcePlaying: Boolean
        get() = isPlaying || isYouTubePlaying
}

class AmbientSoundEngine(
    private val context: Context? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioJob: Job? = null
    private var timerJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var mediaPlayer: MediaPlayer? = null

    private val _state = MutableStateFlow(SoundPlaybackState())
    val state: StateFlow<SoundPlaybackState> = _state.asStateFlow()

    @Volatile
    private var currentVolume: Float = 0.7f

    fun toggleSound(soundId: SleepSoundId) {
        val current = _state.value
        if (current.activeSound == soundId && current.isPlaying) {
            pause()
        } else {
            play(soundId)
        }
    }

    fun play(soundId: SleepSoundId) {
        stopAudioTrackOnly()
        stopMediaPlayerOnly()
        val wasYouTubeActive = _state.value.isYouTubePlaying || _state.value.activeYouTube != null
        _state.update {
            val mins = it.timerMinutes
            it.copy(
                activeSound = soundId,
                activeLocalAudioId = null,
                activeLocalAudioTitle = null,
                isYouTubePlaying = false,
                isPlaying = true,
                remainingSeconds = mins?.times(60),
                stopAllNonce = if (wasYouTubeActive) it.stopAllNonce + 1 else it.stopAllNonce
            )
        }
        startAudioLoop(soundId)
        startTimerCountdown()
    }

    fun toggleLocalAudio(
        trackId: Long,
        title: String,
        uriString: String,
        onError: () -> Unit = {}
    ) {
        val current = _state.value
        if (current.activeLocalAudioId == trackId && current.isPlaying) {
            pause()
        } else {
            playLocalAudio(trackId, title, uriString, onError)
        }
    }

    fun playLocalAudio(
        trackId: Long,
        title: String,
        uriString: String,
        onError: () -> Unit = {}
    ) {
        val appContext = context ?: run {
            onError()
            return
        }
        stopAudioTrackOnly()
        stopMediaPlayerOnly()

        val player = try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(appContext, Uri.parse(uriString))
                isLooping = true
                setVolume(currentVolume, currentVolume)
                prepare()
                start()
            }
        } catch (_: Exception) {
            onError()
            return
        }

        mediaPlayer = player
        val wasYouTubeActive = _state.value.isYouTubePlaying || _state.value.activeYouTube != null
        _state.update {
            val mins = it.timerMinutes
            it.copy(
                activeSound = null,
                activeLocalAudioId = trackId,
                activeLocalAudioTitle = title,
                isYouTubePlaying = false,
                isPlaying = true,
                remainingSeconds = mins?.times(60),
                stopAllNonce = if (wasYouTubeActive) it.stopAllNonce + 1 else it.stopAllNonce
            )
        }
        startTimerCountdown()
    }

    fun selectYouTubeVideo(track: ActiveYouTubeTrack) {
        stopAudioTrackOnly()
        stopMediaPlayerOnly()
        _state.update {
            val mins = it.timerMinutes
            it.copy(
                activeSound = null,
                activeLocalAudioId = null,
                activeLocalAudioTitle = null,
                activeYouTube = track,
                isYouTubePlaying = true,
                isPlaying = false,
                remainingSeconds = mins?.times(60)
            )
        }
        startTimerCountdown()
    }

    fun onYouTubePlaybackChanged(playing: Boolean) {
        if (playing) {
            stopAudioTrackOnly()
            stopMediaPlayerOnly()
            val needsCountdown = timerJob?.isActive != true || _state.value.remainingSeconds == null
            _state.update {
                val mins = it.timerMinutes
                it.copy(
                    activeSound = null,
                    activeLocalAudioId = null,
                    activeLocalAudioTitle = null,
                    isYouTubePlaying = true,
                    isPlaying = false,
                    remainingSeconds = it.remainingSeconds ?: mins?.times(60)
                )
            }
            if (needsCountdown) {
                startTimerCountdown()
            }
        } else {
            _state.update { it.copy(isYouTubePlaying = false) }
            if (!_state.value.isPlaying) {
                timerJob?.cancel()
                timerJob = null
            }
        }
    }

    fun closeYouTubePlayer() {
        _state.update {
            it.copy(
                activeYouTube = null,
                isYouTubePlaying = false,
                stopAllNonce = it.stopAllNonce + 1,
                remainingSeconds = if (it.isPlaying) it.remainingSeconds else null
            )
        }
        if (!_state.value.isPlaying) {
            timerJob?.cancel()
            timerJob = null
        }
    }

    fun pause() {
        stopAudioTrackOnly()
        stopMediaPlayerOnly()
        timerJob?.cancel()
        timerJob = null
        _state.update {
            it.copy(
                isPlaying = false,
                isYouTubePlaying = false,
                stopAllNonce = if (it.isYouTubePlaying) it.stopAllNonce + 1 else it.stopAllNonce
            )
        }
    }

    fun stop(expiredByTimer: Boolean = false) {
        stopAudioTrackOnly()
        stopMediaPlayerOnly()
        timerJob?.cancel()
        timerJob = null
        _state.update {
            it.copy(
                activeSound = null,
                activeLocalAudioId = null,
                activeLocalAudioTitle = null,
                isPlaying = false,
                isYouTubePlaying = false,
                remainingSeconds = null,
                stopAllNonce = it.stopAllNonce + 1,
                timerExpiredNonce = if (expiredByTimer) it.timerExpiredNonce + 1 else it.timerExpiredNonce
            )
        }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        currentVolume = clamped
        try {
            mediaPlayer?.setVolume(clamped, clamped)
        } catch (_: Exception) {
        }
        _state.update { it.copy(volume = clamped) }
    }

    fun setTimerMinutes(minutes: Int?) {
        _state.update {
            it.copy(
                timerMinutes = minutes,
                remainingSeconds = if (it.isAnySourcePlaying) minutes?.times(60) else null
            )
        }
        if (_state.value.isAnySourcePlaying) {
            startTimerCountdown()
        } else {
            timerJob?.cancel()
            timerJob = null
        }
    }

    private fun startTimerCountdown() {
        timerJob?.cancel()
        val initialSeconds = _state.value.remainingSeconds ?: return
        if (initialSeconds <= 0) return

        timerJob = scope.launch {
            var left = initialSeconds
            while (isActive && left > 0) {
                delay(1000L)
                left -= 1
                _state.update { it.copy(remainingSeconds = left) }
            }
            if (isActive && left <= 0) {
                val originalVol = currentVolume
                for (step in 5 downTo 1) {
                    val faded = originalVol * (step / 5f)
                    currentVolume = faded
                    try {
                        mediaPlayer?.setVolume(faded, faded)
                    } catch (_: Exception) {
                    }
                    delay(300L)
                }
                currentVolume = originalVol
                stop(expiredByTimer = true)
            }
        }
    }

    private fun startAudioLoop(soundId: SleepSoundId) {
        audioJob = scope.launch {
            val sampleRate = 22050
            val minBufferBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                _state.update { it.copy(isPlaying = false) }
                return@launch
            }

            audioTrack = track
            try {
                track.play()
            } catch (_: Exception) {
                stopAudioTrackOnly()
                return@launch
            }

            val chunkSize = 1024
            val buffer = ShortArray(chunkSize)
            val rng = Random(System.currentTimeMillis())

            var b0 = 0.0
            var b1 = 0.0
            var b2 = 0.0
            var brown = 0.0
            var lp = 0.0
            var phase = 0.0
            var lfoPhase = 0.0
            var dropletAmp = 0.0
            var chirpAmp = 0.0
            var chirpPhase = 0.0
            var crackleAmp = 0.0
            var crackleDecay = 0.992
            var fadeIn = 0.0

            while (isActive) {
                val vol = currentVolume.toDouble()
                for (i in 0 until chunkSize) {
                    if (fadeIn < 1.0) {
                        fadeIn = (fadeIn + 0.0002).coerceAtMost(1.0)
                    }
                    val white = rng.nextDouble() * 2.0 - 1.0

                    // Voss-McCartney pink noise approximation
                    b0 = 0.99765 * b0 + white * 0.0990460
                    b1 = 0.96300 * b1 + white * 0.2965164
                    b2 = 0.57000 * b2 + white * 1.0526913
                    val pink = (b0 + b1 + b2 + white * 0.1848) * 0.14

                    brown = (brown + white * 0.03) * 0.992

                    lfoPhase += 2.0 * PI / sampleRate
                    val sample: Double = when (soundId) {
                        SleepSoundId.RAIN -> {
                            lp = lp * 0.72 + pink * 0.28
                            if (rng.nextInt(1400) == 0) {
                                dropletAmp = 0.25 + rng.nextDouble() * 0.25
                            }
                            dropletAmp *= 0.995
                            (lp * 1.35 + white * dropletAmp * 0.25)
                        }

                        SleepSoundId.WAVES -> {
                            val surf = 0.30 + 0.70 * (0.5 + 0.5 * sin(lfoPhase * 0.12))
                            lp = lp * 0.85 + pink * 0.15
                            lp * 1.5 * surf
                        }

                        SleepSoundId.FOREST -> {
                            lp = lp * 0.90 + pink * 0.10
                            if (rng.nextInt(32000) == 0) {
                                chirpAmp = 0.10
                            }
                            chirpAmp *= 0.9985
                            chirpPhase += 2.0 * PI * 3400.0 / sampleRate
                            val pulse = 0.5 + 0.5 * sin(lfoPhase * 22.0)
                            lp * 0.9 + sin(chirpPhase) * chirpAmp * pulse
                        }

                        SleepSoundId.CAMPFIRE -> {
                            // Warm low ember rumble + organic soft wood crackles
                            lp = lp * 0.93 + brown * 0.07
                            if (rng.nextInt(2600) == 0) {
                                crackleAmp = 0.18 + rng.nextDouble() * 0.32
                                crackleDecay = 0.985 + rng.nextDouble() * 0.011
                            }
                            crackleAmp *= crackleDecay
                            val flicker = 0.80 + 0.20 * sin(lfoPhase * 0.45)
                            lp * 1.65 * flicker + white * crackleAmp * 0.45
                        }

                        SleepSoundId.WIND -> {
                            val swell = 0.55 + 0.45 * sin(lfoPhase * 0.14)
                            lp = lp * 0.92 + brown * 0.08
                            lp * 1.6 * swell
                        }

                        SleepSoundId.FAN -> {
                            phase += 2.0 * PI * 98.0 / sampleRate
                            lp = lp * 0.94 + brown * 0.06
                            lp * 1.2 + 0.04 * sin(phase)
                        }

                        SleepSoundId.DRONE -> {
                            val breath = 0.75 + 0.25 * sin(lfoPhase * 0.15)
                            val p1 = sin(lfoPhase * 130.81) * 0.28
                            val p2 = sin(lfoPhase * 196.00) * 0.18
                            val p3 = sin(lfoPhase * 261.63) * 0.10
                            (p1 + p2 + p3 + brown * 0.12) * breath
                        }
                    }

                    val scaled = (sample * vol * fadeIn * 24000.0)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    buffer[i] = scaled.toShort()
                }

                try {
                    val written = track.write(buffer, 0, chunkSize)
                    if (written < 0) break
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun stopAudioTrackOnly() {
        audioJob?.cancel()
        audioJob = null
        try {
            audioTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    it.stop()
                }
                it.release()
            }
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }

    private fun stopMediaPlayerOnly() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    it.stop()
                }
                it.release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
    }
}
