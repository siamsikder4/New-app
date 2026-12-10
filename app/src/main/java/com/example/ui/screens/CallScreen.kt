package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.VoiceCallSession
import com.example.data.repository.CallRepository
import com.example.media.VoiceCallEngine
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.UserAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ActiveCallScreen(
    callId: String,
    currentUserId: String,
    callRepository: CallRepository,
    onCallClosed: (summaryMessage: String?, conversationId: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val call by callRepository.observeCall(callId).collectAsStateWithLifecycle(initialValue = null)
    val remoteVideoFrame by callRepository.observeRemoteVideoFrame(callId, currentUserId)
        .collectAsStateWithLifecycle(initialValue = null)
    val callEngine = remember(context) { VoiceCallEngine(context.applicationContext, callRepository) }
    val audioLevel by callEngine.audioLevel.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    var isMuted by remember { mutableStateOf(false) }
    var isSpeakerOn by remember { mutableStateOf(false) }
    var isCameraEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var didStartSession by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        val active = call
        if (granted && active != null && active.callStatus == CallStatus.ACTIVE) {
            callEngine.startActiveVoiceSession(active, currentUserId, true, isSpeakerOn)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) isCameraEnabled = true
    }

    DisposableEffect(callId) {
        onDispose {
            callEngine.stopAll()
            scope.launch { callRepository.cleanupCallFrames(callId, currentUserId) }
        }
    }

    val currentCall = call
    val status = currentCall?.callStatus ?: CallStatus.RINGING
    val isVideoCall = currentCall?.type == CallType.VIDEO
    val isCaller = currentCall?.callerId == currentUserId

    LaunchedEffect(Unit) {
        if (!hasMicPermission) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(currentCall?.type) {
        if (currentCall?.type == CallType.VIDEO) {
            isSpeakerOn = true
            if (hasCameraPermission) {
                isCameraEnabled = true
            } else {
                cameraLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    LaunchedEffect(currentCall?.id, status, hasMicPermission, isCaller) {
        val active = currentCall ?: return@LaunchedEffect
        when (status) {
            CallStatus.RINGING -> {
                if (isCaller) {
                    callEngine.startOutgoingRingback()
                } else {
                    callEngine.startIncomingRingtone()
                }
            }
            CallStatus.ACTIVE -> {
                didStartSession = true
                callEngine.startActiveVoiceSession(
                    call = active,
                    currentUid = currentUserId,
                    hasMicPermission = hasMicPermission,
                    speakerEnabled = isSpeakerOn || isVideoCall
                )
            }
            CallStatus.ENDED, CallStatus.DECLINED, CallStatus.MISSED -> {
                callEngine.stopAll()
                delay(1600L)
                val summary = when (status) {
                    CallStatus.ENDED -> {
                        val kind = if (isVideoCall) "video call" else "voice call"
                        if (elapsedSec > 0) "Ended $kind (${ChatDateFormatter.formatDuration(elapsedSec * 1000L)})"
                        else "Ended $kind"
                    }
                    CallStatus.DECLINED -> "Call declined"
                    CallStatus.MISSED -> "Missed call"
                    else -> null
                }
                onCallClosed(summary, active.conversationId)
            }
        }
    }

    // Ringing timeout -> Missed call after 45s for caller
    LaunchedEffect(status, isCaller) {
        if (status == CallStatus.RINGING && isCaller) {
            delay(45_000L)
            callRepository.endCall(callId, missed = true)
        }
    }

    // Live active call timer
    LaunchedEffect(status) {
        if (status == CallStatus.ACTIVE) {
            elapsedSec = 0L
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
    }

    // Decode latest remote video frame off the main thread
    val remoteVideoBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        isVideoCall,
        status,
        remoteVideoFrame?.seq,
        remoteVideoFrame?.data
    ) {
        val b64 = remoteVideoFrame?.data
        if (!isVideoCall || status != CallStatus.ACTIVE || b64.isNullOrBlank()) {
            value = null
        } else {
            val decoded = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
            if (decoded != null) {
                value = decoded
            }
        }
    }

    // Dynamic status background colors (Ringing / Active / Ended)
    val topBg by animateColorAsState(
        targetValue = when (status) {
            CallStatus.RINGING -> Color(0xFF0B1F4B)
            CallStatus.ACTIVE -> Color(0xFF043933)
            CallStatus.ENDED, CallStatus.DECLINED, CallStatus.MISSED -> Color(0xFF28121B)
        },
        animationSpec = tween(750),
        label = "call_bg_top"
    )
    val midBg by animateColorAsState(
        targetValue = when (status) {
            CallStatus.RINGING -> Color(0xFF1D4ED8)
            CallStatus.ACTIVE -> Color(0xFF0F766E)
            CallStatus.ENDED, CallStatus.DECLINED, CallStatus.MISSED -> Color(0xFF581C2E)
        },
        animationSpec = tween(750),
        label = "call_bg_mid"
    )
    val bottomBg by animateColorAsState(
        targetValue = when (status) {
            CallStatus.RINGING -> Color(0xFF0E7490)
            CallStatus.ACTIVE -> Color(0xFF064E3B)
            CallStatus.ENDED, CallStatus.DECLINED, CallStatus.MISSED -> Color(0xFF111827)
        },
        animationSpec = tween(750),
        label = "call_bg_bottom"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "call_aurora")
    val orbPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )
    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_pulse"
    )
    val voiceAuraScale by animateFloatAsState(
        targetValue = if (status == CallStatus.ACTIVE) 1f + audioLevel * 0.34f else 1f,
        animationSpec = tween(140),
        label = "voice_aura"
    )

    val peerName = currentCall?.peerName(currentUserId)?.ifBlank { "SHONGI Member" } ?: "Connecting..."
    val peerPhoto = currentCall?.peerPhotoUrl(currentUserId)
    val statusText = when (status) {
        CallStatus.RINGING -> if (isCaller) "Ringing..." else "Incoming ${if (isVideoCall) "Video" else "Voice"} Call"
        CallStatus.ACTIVE -> ChatDateFormatter.formatDuration(elapsedSec * 1000L)
        CallStatus.ENDED -> "Call Ended"
        CallStatus.DECLINED -> "Call Declined"
        CallStatus.MISSED -> "No Answer"
    }
    val hasRemoteVideo = isVideoCall && status == CallStatus.ACTIVE && remoteVideoBitmap != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, midBg, bottomBg)))
    ) {
        // Dynamic floating aurora glow mesh
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val ox1 = w * (0.3f + 0.2f * cos(orbPhase))
            val oy1 = h * (0.28f + 0.1f * sin(orbPhase))
            val ox2 = w * (0.72f + 0.18f * sin(orbPhase + 1.4f))
            val oy2 = h * (0.65f + 0.12f * cos(orbPhase + 1.4f))

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(ox1, oy1),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(ox1, oy1)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(midBg.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(ox2, oy2),
                    radius = w * 0.6f
                ),
                radius = w * 0.6f,
                center = Offset(ox2, oy2)
            )
        }

        // Full-screen Remote Peer Video Feed when active video frames arrive
        remoteVideoBitmap?.let { bmp ->
            if (hasRemoteVideo) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Remote peer video",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.46f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.6f)
                                )
                            )
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top encrypted status pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.28f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isVideoCall) "SHONGI Video Call" else "SHONGI Voice Call",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }

            if (hasRemoteVideo) {
                // Keep center completely clear for remote video; show compact bottom label above controls
                Spacer(modifier = Modifier.weight(1f))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 14.dp)
                ) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.34f)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }
            } else {
                // Center Avatar + Voice/Ringing Halo
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(210.dp)
                    ) {
                        if (status == CallStatus.RINGING) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r1 = 56.dp.toPx() + ringPulse * 54.dp.toPx()
                                val r2 = 56.dp.toPx() + ((ringPulse + 0.5f) % 1f) * 54.dp.toPx()
                                drawCircle(
                                    color = Color.White.copy(alpha = (1f - ringPulse) * 0.35f),
                                    radius = r1
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = (1f - ((ringPulse + 0.5f) % 1f)) * 0.3f),
                                    radius = r2
                                )
                            }
                        } else if (status == CallStatus.ACTIVE) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.22f + audioLevel * 0.2f),
                                    radius = 64.dp.toPx() * voiceAuraScale
                                )
                            }
                        }

                        UserAvatar(
                            photoUrl = peerPhoto,
                            displayName = peerName,
                            size = 124.dp,
                            isOnline = status == CallStatus.ACTIVE
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Bottom Glassmorphic Controls
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color.Black.copy(alpha = 0.32f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(32.dp))
            ) {
                if (status == CallStatus.RINGING && !isCaller) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledIconButton(
                                onClick = {
                                    scope.launch { callRepository.declineCall(callId) }
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFFEF4444),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("decline_call_button")
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = "Decline call", modifier = Modifier.size(28.dp))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Decline", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledIconButton(
                                onClick = {
                                    scope.launch { callRepository.answerCall(callId) }
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("accept_call_button")
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "Accept call", modifier = Modifier.size(28.dp))
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Accept", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallControlButton(
                            icon = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (isMuted) "Unmute" else "Mute",
                            active = isMuted,
                            onClick = {
                                val next = !isMuted
                                isMuted = next
                                callEngine.setMuted(next)
                                currentCall?.let { session ->
                                    scope.launch { callRepository.setMuted(session, next) }
                                }
                            },
                            testTag = "call_mute_button"
                        )

                        CallControlButton(
                            icon = Icons.Rounded.VolumeUp,
                            label = "Speaker",
                            active = isSpeakerOn,
                            onClick = {
                                val next = !isSpeakerOn
                                isSpeakerOn = next
                                callEngine.setSpeakerphone(next)
                            },
                            testTag = "call_speaker_button"
                        )

                        if (isVideoCall) {
                            CallControlButton(
                                icon = if (isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                label = if (isCameraEnabled) "Camera" else "Cam Off",
                                active = isCameraEnabled,
                                onClick = {
                                    if (!hasCameraPermission) {
                                        cameraLauncher.launch(Manifest.permission.CAMERA)
                                    } else {
                                        isCameraEnabled = !isCameraEnabled
                                    }
                                },
                                testTag = "call_camera_button"
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FilledIconButton(
                                onClick = {
                                    scope.launch {
                                        val isMissed = status == CallStatus.RINGING
                                        callRepository.endCall(callId, missed = isMissed)
                                        if (status != CallStatus.ACTIVE && status != CallStatus.RINGING) {
                                            onCallClosed(null, currentCall?.conversationId)
                                        }
                                    }
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFFEF4444),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(60.dp)
                                    .testTag("end_call_button")
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = "End call", modifier = Modifier.size(28.dp))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("End", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        }

        // Local CameraX PiP preview + live frame uplink when video call camera is enabled
        if (isVideoCall && isCameraEnabled && hasCameraPermission) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 64.dp, end = 20.dp)
                    .size(width = 112.dp, height = 160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            ) {
                LocalCameraStreamBox(
                    useFrontCamera = useFrontCamera,
                    shouldStream = status == CallStatus.ACTIVE && currentCall != null,
                    onFrameEncoded = { seq, b64 ->
                        currentCall?.let { session ->
                            scope.launch(Dispatchers.IO) {
                                callRepository.sendVideoFrame(session, seq, b64)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .testTag("switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch camera",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CallControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) Color.White else Color.White.copy(alpha = 0.16f))
                .testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF0F172A) else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f)
        )
    }
}

@Composable
private fun LocalCameraStreamBox(
    useFrontCamera: Boolean,
    shouldStream: Boolean,
    onFrameEncoded: (seq: Int, base64: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val latestShouldStream by rememberUpdatedState(shouldStream)
    val latestOnFrameEncoded by rememberUpdatedState(onFrameEncoded)
    val frameSeq = remember { AtomicInteger(0) }
    val lastSentAtMs = remember { longArrayOf(0L) }

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        val listener = Runnable {
            runCatching {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    try {
                        val now = System.currentTimeMillis()
                        if (!latestShouldStream || now - lastSentAtMs[0] < 220L) {
                            return@setAnalyzer
                        }
                        lastSentAtMs[0] = now

                        val rawBitmap = imageProxy.toBitmap()
                        val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()
                        val rotated = if (rotation != 0f || useFrontCamera) {
                            val matrix = Matrix().apply {
                                if (rotation != 0f) postRotate(rotation)
                                if (useFrontCamera) postScale(-1f, 1f)
                            }
                            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true).also {
                                if (it != rawBitmap) rawBitmap.recycle()
                            }
                        } else {
                            rawBitmap
                        }

                        val maxEdge = maxOf(rotated.width, rotated.height)
                        val scaled = if (maxEdge > 200) {
                            val scale = 200f / maxEdge.toFloat()
                            val tw = (rotated.width * scale).toInt().coerceAtLeast(1)
                            val th = (rotated.height * scale).toInt().coerceAtLeast(1)
                            Bitmap.createScaledBitmap(rotated, tw, th, true).also {
                                if (it != rotated) rotated.recycle()
                            }
                        } else {
                            rotated
                        }

                        val baos = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 44, baos)
                        if (baos.size() >= 38_000) {
                            baos.reset()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 30, baos)
                        }
                        scaled.recycle()

                        val bytes = baos.toByteArray()
                        if (bytes.isNotEmpty() && bytes.size < 38_000) {
                            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                            latestOnFrameEncoded(frameSeq.incrementAndGet(), b64)
                        }
                    } catch (_: Exception) {
                    } finally {
                        imageProxy.close()
                    }
                }

                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
            }
        }
        providerFuture.addListener(listener, executor)

        onDispose {
            runCatching {
                if (providerFuture.isDone) {
                    providerFuture.get().unbindAll()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdownNow()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
fun IncomingCallBannerOverlay(
    incomingCall: VoiceCallSession?,
    onAccept: (VoiceCallSession) -> Unit,
    onDecline: (VoiceCallSession) -> Unit,
) {
    AnimatedVisibility(
        visible = incomingCall != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
    ) {
        incomingCall?.let { call ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.96f),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        photoUrl = call.callerPhotoUrl,
                        displayName = call.callerName,
                        size = 48.dp,
                        isOnline = true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = call.callerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (call.type == CallType.VIDEO) "Incoming video call..." else "Incoming voice call...",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF38BDF8)
                        )
                    }
                    FilledIconButton(
                        onClick = { onDecline(call) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "Decline call")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    FilledIconButton(
                        onClick = { onAccept(call) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Accept call")
                    }
                }
            }
        }
    }
}
