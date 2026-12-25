package com.example.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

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

/**
 * Records short voice clips. MediaRecorder calls can block for hundreds of milliseconds, so every one
 * of them runs, in order, on a single background thread and never on the UI thread.
 */
class VoiceRecorder(
    private val context: Context,
    private val onMaxDurationReached: () -> Unit = {}
) {
    private val dispatcher = Executors.newSingleThreadExecutor { task ->
        Thread(task, "voice-recorder")
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    // Only touched on the recorder thread.
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var amplitudeJob: Job? = null

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    init {
        scope.launch { sweepOrphanedTempFiles() }
    }

    /** If the caller is cancelled while this runs, it must also call [cancel] to free the microphone. */
    suspend fun start(): Boolean = withContext(dispatcher) { startOnRecorderThread() }

    /** Finishes the clip and returns it, or null if it was too short or unusable. */
    suspend fun stop(): RecordedAudio? = withContext(dispatcher) { stopOnRecorderThread() }

    /** Frees the microphone and deletes the clip. Returns immediately; safe to call at any time. */
    fun cancel() {
        scope.launch { discardOnRecorderThread() }
    }

    fun release() {
        cancel()
        dispatcher.close() // Work already queued, including the cancel above, still runs.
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

    private fun startOnRecorderThread(): Boolean {
        discardOnRecorderThread()
        return try {
            val file = File.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX, context.cacheDir)
            outputFile = file

            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder = mediaRecorder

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

            startedAtMs = SystemClock.elapsedRealtime()
            _amplitude.value = 0.08f
            _elapsedMs.value = 0L
            amplitudeJob = scope.launch { pollLoudness(mediaRecorder) }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaRecorder", e)
            discardOnRecorderThread()
            false
        }
    }

    private suspend fun pollLoudness(activeRecorder: MediaRecorder) {
        while (true) {
            val elapsed = SystemClock.elapsedRealtime() - startedAtMs
            _elapsedMs.value = elapsed
            if (elapsed >= MAX_RECORDING_MS) {
                scope.launch(Dispatchers.Main) { onMaxDurationReached() }
                return
            }
            try {
                val raw = activeRecorder.maxAmplitude
                // Smooth normalized loudness between 0f and 1f
                val normalized = (raw / 14000f).coerceIn(0f, 1f)
                _amplitude.value = normalized * 0.7f + _amplitude.value * 0.3f
            } catch (_: Exception) {
                return
            }
            delay(60L)
        }
    }

    private fun stopOnRecorderThread(): RecordedAudio? {
        amplitudeJob?.cancel()
        amplitudeJob = null
        val duration = SystemClock.elapsedRealtime() - startedAtMs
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
                return null
            } finally {
                activeRecorder.release()
            }

            if (duration < MIN_RECORDING_MS || !file.exists() || file.length() <= 1024L) {
                return null
            }
            if (file.length() > MAX_AUDIO_BYTES) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Recorded audio exceeded safe inline size: ${file.length()} bytes")
                }
                return null
            }

            RecordedAudio(bytes = file.readBytes(), mimeType = "audio/mp4", durationMs = duration)
        } catch (e: Exception) {
            Log.e(TAG, "Error finalizing recorded audio", e)
            null
        } finally {
            file.delete()
        }
    }

    private fun discardOnRecorderThread() {
        amplitudeJob?.cancel()
        amplitudeJob = null
        _amplitude.value = 0f
        _elapsedMs.value = 0L
        recorder?.let {
            try {
                it.stop()
            } catch (_: Exception) {
            }
            it.release()
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}
