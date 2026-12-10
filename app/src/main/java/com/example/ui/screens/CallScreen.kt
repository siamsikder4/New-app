package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.UserProfile
import com.example.data.model.VoiceCallSession
import com.example.data.repository.CallRepository
import com.example.media.VoiceCallEngine
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.TypingDotsWave
import com.example.ui.components.UserAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ActiveCallScreen(
    callId: String,
    currentUserId: String,
    callRepository: CallRepository,
    memberProfiles: Map<String, UserProfile> = emptyMap(),
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    onCallClosed: (summaryMessage: String?, conversationId: String?) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val call by callRepository.observeCall(callId).collectAsStateWithLifecycle(initialValue = null)
    val remoteVideoFrame by callRepository.observeRemoteVideoFrame(callId, currentUserId)
        .collectAsStateWithLifecycle(initialValue = null)
    val remoteVideoFramesMap by callRepository.observeRemoteVideoFramesMap(callId, currentUserId)
        .collectAsStateWithLifecycle(initialValue = emptyMap())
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
    val isGroupCall = currentCall?.groupCall == true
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
                callEngine.startActiveVoiceSession(
                    call = active,
                    currentUid = currentUserId,
                    hasMicPermission = hasMicPermission,
                    speakerEnabled = isSpeakerOn || isVideoCall
                )
            }
            CallStatus.ENDED, CallStatus.DECLINED, CallStatus.MISSED -> {
                callEngine.stopAll()
                delay(1500L)
                val summary = when (status) {
                    CallStatus.ENDED -> {
                        val kind = when {
                            isGroupCall && isVideoCall -> "group video call"
                            isGroupCall -> "group voice call"
                            isVideoCall -> "video call"
                            else -> "voice call"
                        }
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

    // Decode latest remote video frame off the main thread for 1-on-1 call
    val remoteVideoBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        isVideoCall,
        isGroupCall,
        status,
        remoteVideoFrame?.seq,
        remoteVideoFrame?.data
    ) {
        val b64 = remoteVideoFrame?.data
        if (!isVideoCall || isGroupCall || status != CallStatus.ACTIVE || b64.isNullOrBlank()) {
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

    // Decode per-participant remote video frames for group video call grid
    val remoteGroupBitmaps by produceState<Map<String, ImageBitmap>>(
        initialValue = emptyMap(),
        isVideoCall,
        isGroupCall,
        status,
        remoteVideoFramesMap
    ) {
        if (!isVideoCall || !isGroupCall || status != CallStatus.ACTIVE || remoteVideoFramesMap.isEmpty()) {
            value = emptyMap()
        } else {
            val decoded = withContext(Dispatchers.Default) {
                buildMap {
                    remoteVideoFramesMap.forEach { (uid, frame) ->
                        val bmp = runCatching {
                            val bytes = Base64.decode(frame.data, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                        if (bmp != null) put(uid, bmp)
                    }
                }
            }
            value = decoded
        }
    }

    // Dynamic status background colors (Connecting / Ringing / Active / Ended)
    val isConnecting = currentCall == null
    val topBg by animateColorAsState(
        targetValue = when {
            isConnecting -> Color(0xFF0F172A)
            status == CallStatus.RINGING -> Color(0xFF0B1F4B)
            status == CallStatus.ACTIVE -> Color(0xFF043933)
            else -> Color(0xFF28121B)
        },
        animationSpec = tween(750),
        label = "call_bg_top"
    )
    val midBg by animateColorAsState(
        targetValue = when {
            isConnecting -> Color(0xFF334155)
            status == CallStatus.RINGING -> Color(0xFF1D4ED8)
            status == CallStatus.ACTIVE -> Color(0xFF0F766E)
            else -> Color(0xFF581C2E)
        },
        animationSpec = tween(750),
        label = "call_bg_mid"
    )
    val bottomBg by animateColorAsState(
        targetValue = when {
            isConnecting -> Color(0xFF020617)
            status == CallStatus.RINGING -> Color(0xFF0E7490)
            status == CallStatus.ACTIVE -> Color(0xFF064E3B)
            else -> Color(0xFF111827)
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
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "call_wave_phase"
    )
    val voiceAuraScale by animateFloatAsState(
        targetValue = if (status == CallStatus.ACTIVE) 1f + audioLevel * 0.36f else 1f,
        animationSpec = tween(130),
        label = "voice_aura"
    )

    val peerName = currentCall?.peerName(currentUserId)?.ifBlank { "SHONGI Member" } ?: "Connecting..."
    val peerPhoto = currentCall?.peerPhotoUrl(currentUserId)
    val remotePeerUid = currentCall?.peerUid(currentUserId)
    val isPeerMuted = !isGroupCall && remotePeerUid != null && (currentCall.isMutedFor(remotePeerUid))

    val statusText = when {
        currentCall == null -> "Connecting..."
        status == CallStatus.RINGING -> if (isCaller) "Ringing..." else "Incoming ${if (isVideoCall) "Video" else "Voice"} Call"
        status == CallStatus.ACTIVE -> ChatDateFormatter.formatDuration(elapsedSec * 1000L)
        status == CallStatus.ENDED -> "Call Ended"
        status == CallStatus.DECLINED -> "Call Declined"
        else -> "No Answer"
    }
    val hasRemoteVideo = isVideoCall && !isGroupCall && status == CallStatus.ACTIVE && remoteVideoBitmap != null

    // Compact Android System Picture-in-Picture rendering
    if (isInPipMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topBg, midBg, bottomBg))),
            contentAlignment = Alignment.Center
        ) {
            if (hasRemoteVideo && remoteVideoBitmap != null) {
                Image(
                    bitmap = remoteVideoBitmap!!,
                    contentDescription = "Call video preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    UserAvatar(
                        photoUrl = peerPhoto,
                        displayName = peerName,
                        size = 56.dp,
                        isOnline = status == CallStatus.ACTIVE
                    )
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (status == CallStatus.ACTIVE) {
                        CallAudioWaveform(
                            audioLevel = audioLevel,
                            wavePhase = wavePhase,
                            barCount = 9,
                            modifier = Modifier
                                .width(84.dp)
                                .height(22.dp)
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topBg, midBg, bottomBg)))
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }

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

        // Full-screen Remote Peer Video Feed for 1-on-1 video call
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Encrypted Status Pill + Picture-in-Picture trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    IconButton(
                        onClick = onEnterPip,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.28f))
                            .testTag("enter_pip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Minimize to Picture-in-Picture",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(40.dp))
                }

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
                            text = when {
                                isGroupCall && isVideoCall -> "Group Video Call"
                                isGroupCall -> "Group Voice Call"
                                isVideoCall -> "SHONGI Video Call"
                                else -> "SHONGI Voice Call"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }

                Spacer(modifier = Modifier.size(40.dp))
            }

            if (isConnecting) {
                // Animated Call Connecting Screen
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(180.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = Color.White.copy(alpha = (1f - ringPulse) * 0.35f),
                                radius = 44.dp.toPx() + ringPulse * 46.dp.toPx()
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.size(96.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Connecting",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Connecting call...",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    TypingDotsWave(color = Color.White.copy(alpha = 0.9f), dotSize = 8.dp)
                }
            } else if (isGroupCall && status == CallStatus.ACTIVE && currentCall != null) {
                // Adaptive Group Call Grid
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.32f)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val participantUids = remember(currentCall.participantUids, currentUserId) {
                        currentCall.participantUids.distinct()
                    }
                    val columnCount = if (participantUids.size <= 2) 1 else 2
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(participantUids, key = { it }) { uid ->
                            val isSelf = uid == currentUserId
                            val pProfile = memberProfiles[uid]
                            val tileName = if (isSelf) {
                                "You"
                            } else {
                                pProfile?.displayName?.ifBlank { "@${pProfile.username}" } ?: "Member"
                            }
                            val tilePhoto = pProfile?.photoUrl
                            val tileMuted = if (isSelf) isMuted else currentCall.isMutedFor(uid)
                            val joined = currentCall.activeParticipantUids.contains(uid) || isSelf
                            val tileBitmap = remoteGroupBitmaps[uid]

                            GroupCallParticipantTile(
                                name = tileName,
                                photoUrl = tilePhoto,
                                isSelf = isSelf,
                                isJoined = joined,
                                isMuted = tileMuted,
                                videoBitmap = tileBitmap,
                                showLocalCamera = isSelf && isVideoCall && isCameraEnabled && hasCameraPermission,
                                useFrontCamera = useFrontCamera,
                                shouldStreamLocal = isSelf && isVideoCall && status == CallStatus.ACTIVE,
                                audioLevel = if (isSelf || remoteGroupBitmaps.containsKey(uid)) audioLevel else 0f,
                                onFrameEncoded = { seq, b64 ->
                                    scope.launch(Dispatchers.IO) {
                                        callRepository.sendVideoFrame(currentCall, seq, b64)
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    CallAudioWaveform(
                        audioLevel = audioLevel,
                        wavePhase = wavePhase,
                        barCount = 18,
                        modifier = Modifier
                            .width(180.dp)
                            .height(26.dp)
                    )
                }
            } else if (hasRemoteVideo) {
                // Keep center clear for 1-on-1 remote video; compact bottom label above controls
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
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                        if (isPeerMuted) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.45f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MicOff,
                                    contentDescription = "Peer muted",
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Center Avatar + Multi-Ring Pulse / Voice Audio Waveform
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val avatarBreath by animateFloatAsState(
                        targetValue = if (status == CallStatus.RINGING) 1f + sin(ringPulse * PI).toFloat() * 0.05f else 1f,
                        animationSpec = tween(180),
                        label = "ring_avatar_breath"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(220.dp)
                    ) {
                        if (status == CallStatus.RINGING) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r1 = 56.dp.toPx() + ringPulse * 56.dp.toPx()
                                val r2 = 56.dp.toPx() + ((ringPulse + 0.33f) % 1f) * 56.dp.toPx()
                                val r3 = 56.dp.toPx() + ((ringPulse + 0.66f) % 1f) * 56.dp.toPx()
                                drawCircle(
                                    color = Color.White.copy(alpha = (1f - ringPulse) * 0.36f),
                                    radius = r1
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = (1f - ((ringPulse + 0.33f) % 1f)) * 0.3f),
                                    radius = r2
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = (1f - ((ringPulse + 0.66f) % 1f)) * 0.24f),
                                    radius = r3
                                )
                            }
                        } else if (status == CallStatus.ACTIVE) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.22f + audioLevel * 0.22f),
                                    radius = 64.dp.toPx() * voiceAuraScale
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = avatarBreath
                                scaleY = avatarBreath
                            }
                        ) {
                            UserAvatar(
                                photoUrl = peerPhoto,
                                displayName = peerName,
                                size = 124.dp,
                                isOnline = status == CallStatus.ACTIVE
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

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
                        color = Color.Black.copy(alpha = 0.24f)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    if (status == CallStatus.ACTIVE) {
                        Spacer(modifier = Modifier.height(16.dp))
                        CallAudioWaveform(
                            audioLevel = audioLevel,
                            wavePhase = wavePhase,
                            barCount = 19,
                            modifier = Modifier
                                .width(204.dp)
                                .height(34.dp)
                                .testTag("call_audio_waveform")
                        )
                    }

                    AnimatedVisibility(
                        visible = isMuted || isPeerMuted,
                        enter = fadeIn() + expandOrScaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFEF4444).copy(alpha = 0.26f),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MicOff,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isMuted) "Your mic is muted" else "$peerName muted their mic",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Glassmorphic Controls with smooth mute/unmute transitions
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color.Black.copy(alpha = 0.34f),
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

        // Draggable 3D-Flipping Local Camera PiP preview (for 1-on-1 video call; group video renders self in grid!)
        if (isVideoCall && !isGroupCall && isCameraEnabled && hasCameraPermission) {
            val pipWidthPx = with(density) { 114.dp.toPx() }
            val pipHeightPx = with(density) { 162.dp.toPx() }
            val marginPx = with(density) { 16.dp.toPx() }
            var pipX by remember(containerWidthPx) {
                mutableFloatStateOf((containerWidthPx - pipWidthPx - marginPx).coerceAtLeast(marginPx))
            }
            var pipY by remember { mutableFloatStateOf(with(density) { 82.dp.toPx() }) }
            val animatedPipX by animateFloatAsState(
                targetValue = pipX,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                label = "pip_x"
            )
            val animatedPipY by animateFloatAsState(
                targetValue = pipY,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                label = "pip_y"
            )
            val flipRotationY by animateFloatAsState(
                targetValue = if (useFrontCamera) 0f else 180f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "camera_flip_rotation"
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(animatedPipX.roundToInt(), animatedPipY.roundToInt()) }
                    .size(width = 114.dp, height = 162.dp)
                    .graphicsLayer {
                        rotationY = flipRotationY
                        cameraDistance = 12f * density.density
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .pointerInput(containerWidthPx, containerHeightPx) {
                        detectDragGestures(
                            onDragEnd = {
                                val snapLeft = pipX + pipWidthPx / 2f < containerWidthPx / 2f
                                pipX = if (snapLeft) marginPx else (containerWidthPx - pipWidthPx - marginPx).coerceAtLeast(marginPx)
                                pipY = pipY.coerceIn(marginPx, (containerHeightPx - pipHeightPx - marginPx * 6).coerceAtLeast(marginPx))
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                pipX = (pipX + dragAmount.x).coerceIn(0f, (containerWidthPx - pipWidthPx).coerceAtLeast(0f))
                                pipY = (pipY + dragAmount.y).coerceIn(0f, (containerHeightPx - pipHeightPx).coerceAtLeast(0f))
                            }
                        )
                    }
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
                        .graphicsLayer {
                            // Counter-rotate icon so button stays upright during 3D flip
                            rotationY = if (flipRotationY > 90f) 180f else 0f
                        }
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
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

private fun expandOrScaleIn() = scaleIn(
    initialScale = 0.85f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
)

@Composable
private fun CallAudioWaveform(
    audioLevel: Float,
    wavePhase: Float,
    barCount: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val slotW = w / barCount
        val barW = (slotW * 0.54f).coerceIn(2.5.dp.toPx(), 4.5.dp.toPx())
        val midY = h / 2f
        val midIdx = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val distNorm = 1f - (kotlin.math.abs(i - midIdx) / midIdx.coerceAtLeast(1f)) * 0.55f
            val wave = ((sin(wavePhase + i * 0.65f) + 1f) * 0.5f)
            val amp = (0.16f + (audioLevel * 0.72f + 0.14f) * wave * distNorm).coerceIn(0.14f, 1f)
            val barH = h * amp
            val x = i * slotW + (slotW - barW) / 2f
            val y = midY - barH / 2f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.62f + amp * 0.35f),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun GroupCallParticipantTile(
    name: String,
    photoUrl: String?,
    isSelf: Boolean,
    isJoined: Boolean,
    isMuted: Boolean,
    videoBitmap: ImageBitmap?,
    showLocalCamera: Boolean,
    useFrontCamera: Boolean,
    shouldStreamLocal: Boolean,
    audioLevel: Float,
    onFrameEncoded: (seq: Int, base64: String) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Black.copy(alpha = 0.32f),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.86f)
            .border(
                width = if (audioLevel > 0.25f && !isMuted) 2.dp else 1.dp,
                color = if (audioLevel > 0.25f && !isMuted) Color(0xFF34D399) else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                showLocalCamera -> {
                    LocalCameraStreamBox(
                        useFrontCamera = useFrontCamera,
                        shouldStream = shouldStreamLocal,
                        onFrameEncoded = onFrameEncoded,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                videoBitmap != null -> {
                    Image(
                        bitmap = videoBitmap,
                        contentDescription = "$name video",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAvatar(
                            photoUrl = photoUrl,
                            displayName = name,
                            size = 64.dp,
                            isOnline = isJoined
                        )
                        if (!isJoined) {
                            Text(
                                text = "Ringing...",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isSelf) "You" else name,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isMuted) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = "Muted",
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(14.dp)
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
    val bgColor by animateColorAsState(
        targetValue = if (active) Color.White else Color.White.copy(alpha = 0.16f),
        animationSpec = tween(220),
        label = "call_ctrl_bg"
    )
    val iconColor by animateColorAsState(
        targetValue = if (active) Color(0xFF0F172A) else Color.White,
        animationSpec = tween(220),
        label = "call_ctrl_fg"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(bgColor)
                .testTag(testTag)
        ) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (scaleIn(spring()) + fadeIn(tween(150))) togetherWith
                        (scaleOut(tween(110)) + fadeOut(tween(110)))
                },
                label = "call_ctrl_icon_morph"
            ) { currentIcon ->
                Icon(
                    imageVector = currentIcon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp)
                )
            }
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
                            text = if (call.groupCall) "${call.callerName} • ${call.groupTitle ?: "Group"}" else call.callerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                call.groupCall && call.type == CallType.VIDEO -> "Incoming group video call..."
                                call.groupCall -> "Incoming group voice call..."
                                call.type == CallType.VIDEO -> "Incoming video call..."
                                else -> "Incoming voice call..."
                            },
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
