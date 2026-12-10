package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import com.example.data.model.VoiceCallSession
import com.example.data.repository.CallRepository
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
import kotlin.math.abs

class VoiceCallEngine(
    private val context: Context,
    private val callRepository: CallRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var toneGenerator: ToneGenerator? = null
    private var ringtone: Ringtone? = null
    private var ringbackJob: Job? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var activeCallId: String? = null
    private var lastPlayedSeq = -1

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    @Volatile
    private var isMicMuted = false

    fun setMuted(muted: Boolean) {
        isMicMuted = muted
        if (muted) _audioLevel.value = 0f
    }

    fun setSpeakerphone(enabled: Boolean) {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = enabled
        }
    }

    private fun requestCallAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (audioFocusRequest == null) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                    audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(attrs)
                        .setOnAudioFocusChangeListener {}
                        .build()
                }
                audioFocusRequest?.let { audioManager.requestAudioFocus(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        }
    }

    private fun abandonCallAudioFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        }
    }

    fun startOutgoingRingback() {
        stopTones()
        ringbackJob = scope.launch {
            runCatching {
                toneGenerator = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70)
                while (isActive) {
                    toneGenerator?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1400)
                    delay(3400L)
                }
            }
        }
    }

    fun startIncomingRingtone() {
        stopTones()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }
        ringbackJob = scope.launch {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            while (isActive) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(400L)
                    }
                }
                delay(1800L)
            }
        }
    }

    fun stopTones() {
        ringbackJob?.cancel()
        ringbackJob = null
        runCatching {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        }
        toneGenerator = null
        runCatching {
            ringtone?.stop()
        }
        ringtone = null
    }

    @SuppressLint("MissingPermission")
    fun startActiveVoiceSession(
        call: VoiceCallSession,
        currentUid: String,
        hasMicPermission: Boolean,
        speakerEnabled: Boolean,
    ) {
        val isSameCall = activeCallId == call.id
        if (isSameCall && captureJob?.isActive == true) {
            setSpeakerphone(speakerEnabled)
            return
        }
        stopTones()
        activeCallId = call.id
        if (!isSameCall) {
            lastPlayedSeq = -1
        }
        requestCallAudioFocus()
        setSpeakerphone(speakerEnabled)

        if (!isSameCall || playbackJob?.isActive != true) {
            startPlaybackListener(call.id, currentUid)
        }
        if (!hasMicPermission) return

        captureJob?.cancel()
        captureJob = scope.launch {
            val probeConfigs = listOf(
                16000 to MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                16000 to MediaRecorder.AudioSource.MIC,
                8000 to MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                8000 to MediaRecorder.AudioSource.MIC,
            )

            var selectedRate = SAMPLE_RATE
            var recorder: AudioRecord? = null
            for ((rate, source) in probeConfigs) {
                val samplesForProbe = if (rate == 16000) CHUNK_SAMPLES * 2 else CHUNK_SAMPLES
                val minBuf = AudioRecord.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) continue
                val bufBytes = minBuf.coerceAtLeast(samplesForProbe * 2) * 2
                val candidate = runCatching {
                    AudioRecord(
                        source,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufBytes
                    )
                }.getOrNull()
                if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                    recorder = candidate
                    selectedRate = rate
                    break
                } else {
                    runCatching { candidate?.release() }
                }
            }
            val activeRecorder = recorder ?: return@launch

            val is16k = selectedRate == 16000
            val readSamplesTarget = if (is16k) CHUNK_SAMPLES * 2 else CHUNK_SAMPLES
            val rawBuffer = ShortArray(readSamplesTarget)
            val pcm8k = ShortArray(CHUNK_SAMPLES)
            var seq = 0

            try {
                activeRecorder.startRecording()
                while (isActive) {
                    var offset = 0
                    while (offset < readSamplesTarget && isActive) {
                        val read = activeRecorder.read(rawBuffer, offset, readSamplesTarget - offset)
                        if (read <= 0) {
                            delay(25L)
                            break
                        }
                        offset += read
                    }
                    if (offset <= 0) continue

                    if (isMicMuted) {
                        _audioLevel.value = 0f
                        continue
                    }

                    val outCount: Int
                    val outPcm: ShortArray
                    if (is16k) {
                        outCount = (offset / 2).coerceAtMost(CHUNK_SAMPLES)
                        for (i in 0 until outCount) {
                            pcm8k[i] = rawBuffer[i * 2]
                        }
                        outPcm = pcm8k
                    } else {
                        outCount = offset.coerceAtMost(CHUNK_SAMPLES)
                        outPcm = rawBuffer
                    }
                    if (outCount <= 0) continue

                    var peak = 0
                    for (i in 0 until outCount) {
                        val a = abs(outPcm[i].toInt())
                        if (a > peak) peak = a
                    }
                    val normLevel = (peak / 14000f).coerceIn(0f, 1f)
                    _audioLevel.value = normLevel

                    if (peak > 35 || seq % 4 == 0) {
                        val encoded = ImaAdpcmCodec.encode(outPcm, outCount)
                        val b64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
                        callRepository.sendAudioFrame(call, seq++, b64)
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching {
                    activeRecorder.stop()
                    activeRecorder.release()
                }
                _audioLevel.value = 0f
            }
        }
    }

    private fun startPlaybackListener(callId: String, currentUid: String) {
        playbackJob?.cancel()
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null

        val minOutBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minOutBuf * 3)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()

        audioTrack = track
        runCatching { track?.play() }

        playbackJob = scope.launch {
            callRepository.observeRemoteAudioFrames(callId, currentUid).collect { frames ->
                val newFrames = frames.filter { it.seq > lastPlayedSeq }
                newFrames.forEach { frame ->
                    lastPlayedSeq = frame.seq
                    val bytes = runCatching { Base64.decode(frame.data, Base64.DEFAULT) }.getOrNull()
                        ?: return@forEach
                    val pcm = ImaAdpcmCodec.decode(bytes)
                    if (pcm.isNotEmpty()) {
                        var peak = 0
                        for (s in pcm) {
                            val a = abs(s.toInt())
                            if (a > peak) peak = a
                        }
                        _audioLevel.value = maxOf(_audioLevel.value, (peak / 14000f).coerceIn(0f, 1f))
                        runCatching { track?.write(pcm, 0, pcm.size) }
                    }
                }
            }
        }
    }

    fun stopAll() {
        stopTones()
        captureJob?.cancel()
        captureJob = null
        playbackJob?.cancel()
        playbackJob = null
        activeCallId = null
        _audioLevel.value = 0f
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        abandonCallAudioFocus()
        runCatching {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    companion object {
        private const val SAMPLE_RATE = 8000
        private const val CHUNK_SAMPLES = 3200 // 400ms chunks
    }
}

private object ImaAdpcmCodec {
    private val indexTable = intArrayOf(-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8)
    private val stepTable = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
        50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253,
        279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166,
        1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428,
        4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289,
        16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
    )

    fun encode(pcm: ShortArray, count: Int): ByteArray {
        val nibbles = (count + 1) / 2
        val out = ByteArray(4 + nibbles)
        var predictor = pcm[0].toInt()
        var stepIndex = 0
        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor shr 8) and 0xFF).toByte()
        out[2] = stepIndex.toByte()
        out[3] = (count and 0xFF).toByte()

        var outPos = 4
        var highNibble = false
        var currentByte = 0

        for (i in 0 until count) {
            val sample = pcm[i].toInt()
            var diff = sample - predictor
            var code = 0
            if (diff < 0) {
                code = 8
                diff = -diff
            }
            val step = stepTable[stepIndex]
            var delta = step shr 3
            if (diff >= step) {
                code = code or 4
                diff -= step
                delta += step
            }
            if (diff >= (step shr 1)) {
                code = code or 2
                diff -= (step shr 1)
                delta += (step shr 1)
            }
            if (diff >= (step shr 2)) {
                code = code or 1
                delta += (step shr 2)
            }
            predictor = if ((code and 8) != 0) predictor - delta else predictor + delta
            predictor = predictor.coerceIn(-32768, 32767)
            stepIndex = (stepIndex + indexTable[code]).coerceIn(0, 88)

            if (!highNibble) {
                currentByte = code and 0x0F
                highNibble = true
            } else {
                currentByte = currentByte or ((code and 0x0F) shl 4)
                out[outPos++] = currentByte.toByte()
                highNibble = false
            }
        }
        if (highNibble && outPos < out.size) {
            out[outPos] = currentByte.toByte()
        }
        return out
    }

    fun decode(encoded: ByteArray): ShortArray {
        if (encoded.size <= 4) return ShortArray(0)
        var predictor = ((encoded[1].toInt() shl 8) or (encoded[0].toInt() and 0xFF)).toShort().toInt()
        var stepIndex = (encoded[2].toInt() and 0xFF).coerceIn(0, 88)
        val totalNibbles = (encoded.size - 4) * 2
        val out = ShortArray(totalNibbles)
        var outIdx = 0

        for (i in 4 until encoded.size) {
            val byteVal = encoded[i].toInt() and 0xFF
            for (shift in intArrayOf(0, 4)) {
                val code = (byteVal shr shift) and 0x0F
                val step = stepTable[stepIndex]
                var delta = step shr 3
                if ((code and 4) != 0) delta += step
                if ((code and 2) != 0) delta += step shr 1
                if ((code and 1) != 0) delta += step shr 2
                predictor = if ((code and 8) != 0) predictor - delta else predictor + delta
                predictor = predictor.coerceIn(-32768, 32767)
                stepIndex = (stepIndex + indexTable[code]).coerceIn(0, 88)
                out[outIdx++] = predictor.toShort()
            }
        }
        return out
    }
}
