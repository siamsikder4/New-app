package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import com.example.data.repository.StorageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ln

data class RecordedAudioResult(
    val uri: Uri,
    val durationMs: Long,
)

data class VoicePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var segmentStartedAtMs: Long = 0L
    private var accumulatedDurationMs: Long = 0L
    var isPaused: Boolean = false
        private set

    fun startRecording(): Result<Unit> {
        return try {
            stopRecordingQuietly()
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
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
                setAudioSamplingRate(32000)
                setAudioEncodingBitRate(48000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            accumulatedDurationMs = 0L
            isPaused = false
            segmentStartedAtMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            stopRecordingQuietly()
            Result.failure(e)
        }
    }

    fun pauseRecording(): Result<Unit> {
        val activeRecorder = recorder ?: return Result.failure(IllegalStateException("Recorder is not active."))
        if (isPaused) return Result.success(Unit)
        return try {
            accumulatedDurationMs += (System.currentTimeMillis() - segmentStartedAtMs).coerceAtLeast(0L)
            activeRecorder.pause()
            isPaused = true
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun resumeRecording(): Result<Unit> {
        val activeRecorder = recorder ?: return Result.failure(IllegalStateException("Recorder is not active."))
        if (!isPaused) return Result.success(Unit)
        return try {
            activeRecorder.resume()
            segmentStartedAtMs = System.currentTimeMillis()
            isPaused = false
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun currentElapsedMs(): Long {
        if (recorder == null) return 0L
        return if (isPaused) {
            accumulatedDurationMs
        } else {
            accumulatedDurationMs + (System.currentTimeMillis() - segmentStartedAtMs).coerceAtLeast(0L)
        }
    }

    /**
     * Reads normalized mic amplitude in [0.08f, 1.0f] using logarithmic compression for smooth waveform visuals.
     */
    fun readNormalizedAmplitude(): Float {
        if (isPaused) return 0.08f
        val raw = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        if (raw <= 100) return 0.08f
        val norm = (ln(1.0 + raw.toDouble()) / ln(32768.0)).toFloat()
        return norm.coerceIn(0.10f, 1.0f)
    }

    fun stopAndFinalize(): Result<RecordedAudioResult> {
        return try {
            val activeRecorder = recorder
                ?: return Result.failure(IllegalStateException("Recorder is not active."))
            val file = outputFile
                ?: return Result.failure(IllegalStateException("Missing audio output file."))
            val durationMs = currentElapsedMs().coerceAtLeast(500L)
            activeRecorder.stop()
            activeRecorder.release()
            recorder = null
            isPaused = false
            accumulatedDurationMs = 0L
            Result.success(RecordedAudioResult(uri = Uri.fromFile(file), durationMs = durationMs))
        } catch (e: Exception) {
            stopRecordingQuietly()
            Result.failure(e)
        }
    }

    fun cancelRecording() {
        stopRecordingQuietly()
        outputFile?.delete()
        outputFile = null
    }

    private fun stopRecordingQuietly() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        isPaused = false
        accumulatedDurationMs = 0L
    }
}

class VoiceNotePlayer(
    private val storageRepository: StorageRepository = StorageRepository(),
) {
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var activeMessageId: String? = null
    private var loadJob: Job? = null
    private var progressJob: Job? = null
    private var currentSpeed: Float = 1.0f

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    fun playOrToggle(
        context: Context,
        messageId: String,
        url: String,
        fallbackDurationMs: Long = 0L,
        onStateChanged: (playingMessageId: String?) -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        val existingPlayer = mediaPlayer
        if (activeMessageId == messageId && existingPlayer != null) {
            if (existingPlayer.isPlaying) {
                runCatching { existingPlayer.pause() }
                progressJob?.cancel()
                _playbackState.value = _playbackState.value.copy(
                    isPlaying = false,
                    positionMs = runCatching { existingPlayer.currentPosition.toLong() }.getOrDefault(0L)
                )
                onStateChanged(null)
            } else {
                applySpeedToPlayer(existingPlayer, currentSpeed)
                runCatching { existingPlayer.start() }
                startProgressTicker()
                _playbackState.value = _playbackState.value.copy(isPlaying = true)
                onStateChanged(messageId)
            }
            return
        }

        stop()
        activeMessageId = messageId
        _playbackState.value = VoicePlaybackState(
            activeMessageId = messageId,
            isPlaying = false,
            isLoading = true,
            positionMs = 0L,
            durationMs = fallbackDurationMs,
            speed = currentSpeed
        )

        loadJob = playerScope.launch {
            try {
                val dataSource: String = if (url.startsWith("data:") || url.startsWith(StorageRepository.MEDIA_SCHEME_PREFIX)) {
                    val file = storageRepository.resolveMediaToCacheFile(
                        context = context,
                        mediaUrl = url,
                        suggestedName = "voice_$messageId.m4a",
                    ).getOrThrow()
                    file.absolutePath
                } else {
                    url
                }

                withContext(Dispatchers.Main.immediate) {
                    val player = MediaPlayer().apply {
                        setDataSource(dataSource)
                        setOnPreparedListener { mp ->
                            applySpeedToPlayer(mp, currentSpeed)
                            val dur = mp.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs
                            mp.start()
                            activeMessageId = messageId
                            _playbackState.value = VoicePlaybackState(
                                activeMessageId = messageId,
                                isPlaying = true,
                                isLoading = false,
                                positionMs = 0L,
                                durationMs = dur,
                                speed = currentSpeed
                            )
                            startProgressTicker()
                            onStateChanged(messageId)
                        }
                        setOnCompletionListener {
                            stop()
                            onStateChanged(null)
                        }
                        setOnErrorListener { _, _, _ ->
                            stop()
                            onStateChanged(null)
                            onError("Unable to play voice message.")
                            true
                        }
                        prepareAsync()
                    }
                    mediaPlayer = player
                }
            } catch (e: Exception) {
                stop()
                onStateChanged(null)
                onError(e.localizedMessage ?: "Unable to play audio.")
            }
        }
    }

    fun seekToFraction(messageId: String, fraction: Float) {
        val player = mediaPlayer ?: return
        if (activeMessageId != messageId) return
        val dur = runCatching { player.duration }.getOrDefault(0)
        if (dur <= 0) return
        val targetMs = (dur * fraction.coerceIn(0f, 1f)).toInt()
        runCatching {
            player.seekTo(targetMs)
            _playbackState.value = _playbackState.value.copy(
                positionMs = targetMs.toLong(),
                durationMs = dur.toLong()
            )
        }
    }

    fun cycleSpeed(): Float {
        currentSpeed = when {
            currentSpeed < 1.25f -> 1.5f
            currentSpeed < 1.75f -> 2.0f
            else -> 1.0f
        }
        mediaPlayer?.let { player ->
            if (_playbackState.value.isPlaying) {
                applySpeedToPlayer(player, currentSpeed)
            }
        }
        _playbackState.value = _playbackState.value.copy(speed = currentSpeed)
        return currentSpeed
    }

    private fun applySpeedToPlayer(player: MediaPlayer, speed: Float) {
        runCatching {
            val params = PlaybackParams().setSpeed(speed)
            player.playbackParams = params
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = playerScope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && runCatching { player.isPlaying }.getOrDefault(false)) {
                    val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                    val dur = runCatching { player.duration.toLong() }.getOrDefault(_playbackState.value.durationMs)
                    _playbackState.value = _playbackState.value.copy(
                        positionMs = pos,
                        durationMs = dur.coerceAtLeast(_playbackState.value.durationMs),
                        isPlaying = true
                    )
                }
                delay(48L)
            }
        }
    }

    fun stop() {
        loadJob?.cancel()
        loadJob = null
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        activeMessageId = null
        _playbackState.value = VoicePlaybackState(speed = currentSpeed)
    }
}
