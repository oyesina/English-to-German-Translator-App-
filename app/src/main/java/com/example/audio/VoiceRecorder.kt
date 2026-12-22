package com.example.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "VoiceRecorder"
private const val TEMP_FILE_PREFIX = "brucke_speech_"
private const val TEMP_FILE_SUFFIX = ".m4a"
private const val MIN_RECORDING_MS = 450L
private const val MAX_RECORDING_MS = 60_000L
private const val MAX_AUDIO_BYTES = 18 * 1024 * 1024 // Stay comfortably below 20MB inline limit

data class RecordedAudio(
    val bytes: ByteArray,
    val mimeType: String,
    val durationMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RecordedAudio) return false
        return bytes.contentEquals(other.bytes) &&
            mimeType == other.mimeType &&
            durationMs == other.durationMs
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + durationMs.hashCode()
        return result
    }
}

class VoiceRecorder(
    private val context: Context,
    private val onMaxDurationReached: () -> Unit = {}
) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var amplitudeJob: Job? = null

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    init {
        sweepOrphanedTempFiles()
    }

    private fun sweepOrphanedTempFiles() {
        try {
            val staleFiles = context.cacheDir.listFiles { file ->
                file.isFile &&
                    file.name.startsWith(TEMP_FILE_PREFIX) &&
                    file.name.endsWith(TEMP_FILE_SUFFIX)
            }
            staleFiles?.forEach { file ->
                file.delete()
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to sweep orphaned temp audio files", e)
            }
        }
    }

    fun start(scope: CoroutineScope): Boolean {
        cancel()
        return try {
            val file = File.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX, context.cacheDir)
            outputFile = file

            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioChannels(1)
                setAudioEncodingBitRate(32000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            startedAtMs = System.currentTimeMillis()
            _amplitude.value = 0.08f
            _elapsedMs.value = 0L

            amplitudeJob = scope.launch(Dispatchers.Default) {
                while (isActive) {
                    val activeRecorder = recorder ?: break
                    val elapsed = System.currentTimeMillis() - startedAtMs
                    _elapsedMs.value = elapsed
                    if (elapsed >= MAX_RECORDING_MS) {
                        launch(Dispatchers.Main) {
                            onMaxDurationReached()
                        }
                        break
                    }
                    try {
                        val raw = activeRecorder.maxAmplitude
                        // Smooth normalized loudness between 0f and 1f
                        val normalized = (raw / 14000f).coerceIn(0f, 1f)
                        _amplitude.value = normalized * 0.7f + _amplitude.value * 0.3f
                    } catch (_: Exception) {
                        break
                    }
                    delay(60L)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaRecorder", e)
            cancel()
            false
        }
    }

    fun stop(): RecordedAudio? {
        amplitudeJob?.cancel()
        amplitudeJob = null
        val duration = System.currentTimeMillis() - startedAtMs
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        _amplitude.value = 0f
        _elapsedMs.value = 0L

        if (activeRecorder == null || file == null) {
            file?.delete()
            return null
        }

        return try {
            try {
                activeRecorder.stop()
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "MediaRecorder.stop failed (likely very short tap)", e)
                }
                file.delete()
                return null
            } finally {
                activeRecorder.release()
            }

            if (duration < MIN_RECORDING_MS || !file.exists() || file.length() <= 1024L) {
                file.delete()
                return null
            }
            if (file.length() > MAX_AUDIO_BYTES) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Recorded audio exceeded safe inline size: ${file.length()} bytes")
                }
                file.delete()
                return null
            }

            val bytes = file.readBytes()
            file.delete()
            RecordedAudio(bytes = bytes, mimeType = "audio/mp4", durationMs = duration)
        } catch (e: Exception) {
            Log.e(TAG, "Error finalizing recorded audio", e)
            file.delete()
            null
        }
    }

    fun cancel() {
        amplitudeJob?.cancel()
        amplitudeJob = null
        _amplitude.value = 0f
        _elapsedMs.value = 0L
        try {
            recorder?.let {
                try {
                    it.stop()
                } catch (_: Exception) {
                }
                it.release()
            }
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}
