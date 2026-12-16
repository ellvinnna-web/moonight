package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.local.SnoreRecordingEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class NoiseMonitorState(
    val isMonitoring: Boolean = false,
    val currentDb: Int = 0,
    val peakDb: Int = 0,
    val noiseEventsCount: Int = 0,
    val recordedClipsCount: Int = 0
)

object SnoreWavWriter {
    const val SAMPLE_RATE = 16000
    const val FRAME_SAMPLES = 1600 // 100ms per frame at 16kHz
    const val PRE_ROLL_FRAMES = 10 // 1.0s pre-roll
    const val QUIET_TAIL_FRAMES = 18 // 1.8s hangover tail
    const val MAX_CLIP_FRAMES = 120 // 12s max per clip
    const val MIN_LOUD_FRAMES = 3 // >= 300ms loud audio to ignore tiny clicks
    const val LOUD_TRIGGER_DB = 58
    const val LOUD_CONTINUE_DB = 52

    fun computeFrameDecibel(samples: ShortArray, count: Int): Int {
        if (count <= 0) return 20
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        val rms = sqrt(sumSq / count)
        return if (rms > 1.0) (20.0 * log10(rms)).toInt().coerceIn(20, 100) else 20
    }

    fun writePcm16MonoWav(
        output: OutputStream,
        frames: List<ShortArray>,
        sampleRate: Int = SAMPLE_RATE
    ) {
        val totalSamples = frames.sumOf { it.size }
        val pcmBytes = totalSamples * 2
        val header = buildWavHeader(pcmDataBytes = pcmBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
        output.write(header)

        val chunkBuffer = ByteArray(FRAME_SAMPLES * 2)
        for (frame in frames) {
            var pos = 0
            for (sample in frame) {
                val s = sample.toInt()
                chunkBuffer[pos++] = (s and 0xFF).toByte()
                chunkBuffer[pos++] = ((s ushr 8) and 0xFF).toByte()
                if (pos == chunkBuffer.size) {
                    output.write(chunkBuffer, 0, pos)
                    pos = 0
                }
            }
            if (pos > 0) {
                output.write(chunkBuffer, 0, pos)
            }
        }
        output.flush()
    }

    fun buildWavHeader(
        pcmDataBytes: Int,
        sampleRate: Int = SAMPLE_RATE,
        channels: Int = 1,
        bitsPerSample: Int = 16
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val chunkSize = 36 + pcmDataBytes
        val h = ByteArray(44)

        // RIFF
        h[0] = 'R'.code.toByte(); h[1] = 'I'.code.toByte(); h[2] = 'F'.code.toByte(); h[3] = 'F'.code.toByte()
        writeIntLE(h, 4, chunkSize)
        // WAVE
        h[8] = 'W'.code.toByte(); h[9] = 'A'.code.toByte(); h[10] = 'V'.code.toByte(); h[11] = 'E'.code.toByte()
        // fmt
        h[12] = 'f'.code.toByte(); h[13] = 'm'.code.toByte(); h[14] = 't'.code.toByte(); h[15] = ' '.code.toByte()
        writeIntLE(h, 16, 16) // PCM subchunk size
        writeShortLE(h, 20, 1) // AudioFormat = 1 (PCM)
        writeShortLE(h, 22, channels)
        writeIntLE(h, 24, sampleRate)
        writeIntLE(h, 28, byteRate)
        writeShortLE(h, 32, blockAlign)
        writeShortLE(h, 34, bitsPerSample)
        // data
        h[36] = 'd'.code.toByte(); h[37] = 'a'.code.toByte(); h[38] = 't'.code.toByte(); h[39] = 'a'.code.toByte()
        writeIntLE(h, 40, pcmDataBytes)
        return h
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}

class SleepNoiseMonitor(
    private val context: Context,
    private val onSnoreClipRecorded: suspend (SnoreRecordingEntity) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private val isCapturing = AtomicBoolean(false)

    private val _state = MutableStateFlow(NoiseMonitorState())
    val state: StateFlow<NoiseMonitorState> = _state.asStateFlow()

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startMonitoring(
        recordSnoreClips: Boolean = true,
        sessionStartMillis: Long = System.currentTimeMillis()
    ) {
        if (!hasMicPermission()) return
        if (monitorJob?.isActive == true) return

        isCapturing.set(true)
        _state.value = NoiseMonitorState(isMonitoring = true)

        monitorJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SnoreWavWriter.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val frameByteSize = SnoreWavWriter.FRAME_SAMPLES * 2
            val bufferSize = maxOf(minBuf, frameByteSize * 4)

            var audioRecord: AudioRecord? = null
            val preRoll = ArrayDeque<ShortArray>(SnoreWavWriter.PRE_ROLL_FRAMES + 1)
            val activeClipFrames = mutableListOf<ShortArray>()
            var activeLoudFrames = 0
            var quietStreak = 0
            var clipPeakDb = 0
            var clipStartedAtMillis = 0L
            var inActiveClip = false

            suspend fun flushActiveClipIfValid() {
                if (!inActiveClip) return
                val capturedFrames = activeClipFrames.toList()
                val loudFrames = activeLoudFrames
                val peak = clipPeakDb
                val startedAt = clipStartedAtMillis

                inActiveClip = false
                activeClipFrames.clear()
                activeLoudFrames = 0
                quietStreak = 0
                clipPeakDb = 0

                if (recordSnoreClips && loudFrames >= SnoreWavWriter.MIN_LOUD_FRAMES && capturedFrames.isNotEmpty()) {
                    // Trim excessive trailing quiet frames past 0.6s (6 frames) so clips sound crisp
                    val trimKeep = (capturedFrames.size - maxOf(0, quietStreak - 6))
                        .coerceAtLeast(SnoreWavWriter.MIN_LOUD_FRAMES)
                    val trimmed = capturedFrames.take(trimKeep)
                    val totalSamples = trimmed.sumOf { it.size }
                    val durationSec = (totalSamples.toFloat() / SnoreWavWriter.SAMPLE_RATE)
                        .roundToInt()
                        .coerceAtLeast(1)

                    val savedFile = writeClipFile(sessionStartMillis, startedAt, trimmed)
                    if (savedFile != null) {
                        val entity = SnoreRecordingEntity(
                            sessionStartMillis = sessionStartMillis,
                            recordedAtMillis = startedAt,
                            durationSeconds = durationSec,
                            peakDecibel = peak,
                            filePath = savedFile.absolutePath
                        )
                        withContext(NonCancellable) {
                            onSnoreClipRecorded(entity)
                        }
                        _state.update { it.copy(recordedClipsCount = it.recordedClipsCount + 1) }
                    }
                }
            }

            try {
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SnoreWavWriter.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    audioRecord.release()
                    _state.update { it.copy(isMonitoring = false) }
                    return@launch
                }

                audioRecord.startRecording()
                val readBuf = ShortArray(SnoreWavWriter.FRAME_SAMPLES)
                var lastEventAt = 0L

                while (isActive && isCapturing.get()) {
                    val read = audioRecord.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        val frameCopy = readBuf.copyOf(read)
                        val db = SnoreWavWriter.computeFrameDecibel(frameCopy, read)
                        val now = System.currentTimeMillis()
                        val isLoudEvent = db >= SnoreWavWriter.LOUD_TRIGGER_DB && (now - lastEventAt) > 4000L
                        if (isLoudEvent) {
                            lastEventAt = now
                        }
                        _state.update { prev ->
                            prev.copy(
                                currentDb = db,
                                peakDb = maxOf(prev.peakDb, db),
                                noiseEventsCount = prev.noiseEventsCount + if (isLoudEvent) 1 else 0
                            )
                        }

                        if (recordSnoreClips) {
                            if (!inActiveClip) {
                                if (db >= SnoreWavWriter.LOUD_TRIGGER_DB) {
                                    inActiveClip = true
                                    clipStartedAtMillis = now - (preRoll.size * 100L)
                                    activeClipFrames.addAll(preRoll)
                                    preRoll.clear()
                                    activeClipFrames.add(frameCopy)
                                    activeLoudFrames = 1
                                    quietStreak = 0
                                    clipPeakDb = db
                                } else {
                                    if (preRoll.size >= SnoreWavWriter.PRE_ROLL_FRAMES) {
                                        preRoll.removeFirst()
                                    }
                                    preRoll.addLast(frameCopy)
                                }
                            } else {
                                activeClipFrames.add(frameCopy)
                                clipPeakDb = maxOf(clipPeakDb, db)
                                if (db >= SnoreWavWriter.LOUD_CONTINUE_DB) {
                                    activeLoudFrames++
                                    quietStreak = 0
                                } else {
                                    quietStreak++
                                }

                                if (quietStreak >= SnoreWavWriter.QUIET_TAIL_FRAMES ||
                                    activeClipFrames.size >= SnoreWavWriter.MAX_CLIP_FRAMES
                                ) {
                                    flushActiveClipIfValid()
                                }
                            }
                        }
                    }
                }
            } catch (e: SecurityException) {
                Log.e(TAG, "Microphone permission denied during monitoring", e)
            } catch (e: Exception) {
                Log.e(TAG, "Error during sleep noise monitoring", e)
            } finally {
                try {
                    flushActiveClipIfValid()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to flush snore clip on stop", e)
                }
                try {
                    audioRecord?.stop()
                } catch (_: Exception) {
                }
                try {
                    audioRecord?.release()
                } catch (_: Exception) {
                }
                isCapturing.set(false)
                _state.update { it.copy(isMonitoring = false, currentDb = 0) }
            }
        }
    }

    private fun writeClipFile(
        sessionStartMillis: Long,
        clipStartMillis: Long,
        frames: List<ShortArray>
    ): File? {
        return try {
            val dir = File(context.filesDir, "snore_clips")
            if (!dir.exists()) {
                dir.mkdirs()
            }
            val file = File(dir, "snore_${sessionStartMillis}_${clipStartMillis}.wav")
            FileOutputStream(file).use { out ->
                SnoreWavWriter.writePcm16MonoWav(out, frames, SnoreWavWriter.SAMPLE_RATE)
            }
            file
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write snore WAV file", e)
            null
        }
    }

    fun stopMonitoring(): NoiseMonitorState {
        isCapturing.set(false)
        val snapshot = _state.value
        _state.update { it.copy(isMonitoring = false, currentDb = 0) }
        return snapshot
    }

    companion object {
        private const val TAG = "SleepNoiseMonitor"
    }
}
