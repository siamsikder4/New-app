package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.example.data.repository.StorageRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class RecordedAudioResult(
    val uri: Uri,
    val durationMs: Long,
)

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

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
            startedAtMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            stopRecordingQuietly()
            Result.failure(e)
        }
    }

    fun stopAndFinalize(): Result<RecordedAudioResult> {
        return try {
            val activeRecorder = recorder
                ?: return Result.failure(IllegalStateException("Recorder is not active."))
            val file = outputFile
                ?: return Result.failure(IllegalStateException("Missing audio output file."))
            activeRecorder.stop()
            activeRecorder.release()
            recorder = null
            val durationMs = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(500L)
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
    }
}

class VoiceNotePlayer(
    private val storageRepository: StorageRepository = StorageRepository(),
) {
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var activeMessageId: String? = null
    private var loadJob: Job? = null

    fun playOrToggle(
        context: Context,
        messageId: String,
        url: String,
        onStateChanged: (playingMessageId: String?) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (activeMessageId == messageId && mediaPlayer?.isPlaying == true) {
            stop()
            onStateChanged(null)
            return
        }
        stop()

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
                        setOnPreparedListener {
                            it.start()
                            activeMessageId = messageId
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

    fun stop() {
        loadJob?.cancel()
        loadJob = null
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
    }
}
