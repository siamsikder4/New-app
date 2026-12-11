package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.media.VoicePlaybackState
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates deterministic, realistic WhatsApp-style waveform heights seeded from message ID.
 */
private fun generateStableWaveform(seedKey: String, barCount: Int = 28): List<Float> {
    val rng = Random(seedKey.hashCode())
    return List(barCount) { idx ->
        val envelope = sin((idx + 1) / (barCount + 1f) * PI).toFloat()
        val jitter = 0.25f + rng.nextFloat() * 0.75f
        (0.22f + envelope * jitter * 0.78f).coerceIn(0.18f, 1.0f)
    }
}

/**
 * WhatsApp-inspired interactive voice note player inside a chat bubble:
 * - Animated play/pause button with loading ring & active ripple
 * - 28-bar seekable interactive waveform with glowing playhead dot
 * - Live duration progress + tap-to-cycle playback speed pill (1x / 1.5x / 2x)
 */
@Composable
fun WhatsAppVoiceBubbleContent(
    messageId: String,
    senderName: String,
    senderPhotoUrl: String?,
    totalDurationMs: Long?,
    playbackState: VoicePlaybackState,
    isOwnMessage: Boolean,
    secondaryTextColor: Color,
    onTogglePlay: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isThisMessage = playbackState.activeMessageId == messageId
    val isPlaying = isThisMessage && playbackState.isPlaying
    val isLoading = isThisMessage && playbackState.isLoading
    val progress = if (isThisMessage) playbackState.progress else 0f

    val bars = remember(messageId) { generateStableWaveform(messageId, 28) }
    var scrubWidthPx by remember { mutableFloatStateOf(1f) }
    var activeScrubFraction by remember { mutableStateOf<Float?>(null) }
    val displayFraction = activeScrubFraction ?: progress

    val pulseTransition = rememberInfiniteTransition(label = "voice_play_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isPlaying) 1.18f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_pulse_scale"
    )
    val liveRippleAlpha by pulseTransition.animateFloat(
        initialValue = if (isPlaying) 0.28f else 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_ripple_alpha"
    )

    val activeBarColor = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary
    val inactiveBarColor = if (isOwnMessage) {
        Color.White.copy(alpha = 0.36f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
    }

    val effectiveDuration = if (isThisMessage && playbackState.durationMs > 0L) {
        playbackState.durationMs
    } else {
        totalDurationMs ?: 0L
    }
    val timeText = if (isThisMessage && (isPlaying || playbackState.positionMs > 0L)) {
        ChatDateFormatter.formatDuration(playbackState.positionMs)
    } else {
        ChatDateFormatter.formatDuration(effectiveDuration)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        // Play / Pause Control with animated pulse ring
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp)
        ) {
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                        .clip(CircleShape)
                        .background(activeBarColor.copy(alpha = liveRippleAlpha))
                )
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePlay()
                },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isOwnMessage) Color.White.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.primaryContainer
                    )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = activeBarColor
                    )
                } else {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(120))) togetherWith
                                (scaleOut(tween(100)) + fadeOut(tween(100)))
                        },
                        label = "voice_play_pause_morph"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Pause voice message" else "Play voice message",
                            tint = activeBarColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Seekable Waveform + Timestamp
        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .onSizeChanged { scrubWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(messageId, isThisMessage) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / scrubWidthPx).coerceIn(0f, 1f)
                            if (isThisMessage) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSeekFraction(frac)
                            } else {
                                onTogglePlay()
                            }
                        }
                    }
                    .pointerInput(messageId, isThisMessage) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                if (isThisMessage) {
                                    activeScrubFraction = (offset.x / scrubWidthPx).coerceIn(0f, 1f)
                                }
                            },
                            onDragEnd = {
                                val frac = activeScrubFraction
                                activeScrubFraction = null
                                if (frac != null && isThisMessage) {
                                    onSeekFraction(frac)
                                }
                            },
                            onDragCancel = {
                                activeScrubFraction = null
                            },
                            onHorizontalDrag = { change, _ ->
                                if (isThisMessage) {
                                    change.consume()
                                    activeScrubFraction = (change.position.x / scrubWidthPx).coerceIn(0f, 1f)
                                }
                            }
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                val barCount = bars.size
                val slotWidth = w / barCount
                val barWidth = (slotWidth * 0.56f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                val centerY = h / 2f
                val activeIndex = (displayFraction * barCount).toInt()

                bars.forEachIndexed { idx, norm ->
                    val isPlayed = idx <= activeIndex && (displayFraction > 0f)
                    val isCurrent = isPlaying && idx == activeIndex
                    val heightBoost = if (isCurrent) 1.18f else 1f
                    val barHeight = (h * 0.90f * norm * heightBoost).coerceIn(4.dp.toPx(), h)
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    val y = centerY - barHeight / 2f

                    drawRoundRect(
                        color = if (isPlayed) activeBarColor else inactiveBarColor,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }

                // Glowing Playhead Dot when active or scrubbing
                if (isThisMessage && (displayFraction > 0f || isPlaying)) {
                    val dotX = (w * displayFraction).coerceIn(4.dp.toPx(), w - 4.dp.toPx())
                    drawCircle(
                        color = activeBarColor.copy(alpha = 0.25f),
                        radius = 7.dp.toPx(),
                        center = Offset(dotX, centerY)
                    )
                    drawCircle(
                        color = activeBarColor,
                        radius = 4.2.dp.toPx(),
                        center = Offset(dotX, centerY)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = secondaryTextColor
                )

                if (isThisMessage) {
                    val speedText = when {
                        playbackState.speed >= 1.9f -> "2x"
                        playbackState.speed >= 1.4f -> "1.5x"
                        else -> "1x"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isOwnMessage) {
                            Color.White.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCycleSpeed()
                            }
                    ) {
                        Text(
                            text = speedText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = activeBarColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (!isThisMessage) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(contentAlignment = Alignment.BottomEnd) {
                UserAvatar(
                    photoUrl = senderPhotoUrl,
                    displayName = senderName,
                    size = 34.dp
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(9.dp)
                    )
                }
            }
        }
    }
}

/**
 * Animated WhatsApp-style Jumping Trash Can with a hinged lid that hops during recording,
 * opens smoothly as you slide left to cancel, and leaps up + snaps shut when discarding.
 */
@Composable
fun AnimatedJumpingTrashIcon(
    tint: Color,
    isActive: Boolean,
    isDiscarding: Boolean,
    cancelFraction: Float,
    modifier: Modifier = Modifier,
) {
    val jumpY = remember { Animatable(0f) }
    val lidAngle = remember { Animatable(0f) }
    val bodyTilt = remember { Animatable(0f) }

    LaunchedEffect(isDiscarding) {
        if (isDiscarding) {
            // Jump up & hinge lid wide open
            jumpY.animateTo(-18f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
            lidAngle.animateTo(-58f, tween(130, easing = FastOutSlowInEasing))
            delay(110L)
            // Land back down & snap lid shut
            jumpY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
            lidAngle.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
        } else {
            jumpY.snapTo(0f)
            lidAngle.snapTo(0f)
        }
    }

    LaunchedEffect(isActive, isDiscarding) {
        if (isActive && !isDiscarding) {
            while (true) {
                jumpY.animateTo(-5.5f, tween(220, easing = FastOutSlowInEasing))
                lidAngle.animateTo(-14f, tween(160, easing = FastOutSlowInEasing))
                bodyTilt.animateTo(-5f, tween(140))
                jumpY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                lidAngle.animateTo(0f, tween(150))
                bodyTilt.animateTo(4f, tween(130))
                bodyTilt.animateTo(0f, tween(140))
                delay(780L)
            }
        } else if (!isDiscarding) {
            bodyTilt.snapTo(0f)
        }
    }

    val clampedCancel = cancelFraction.coerceIn(0f, 1f)
    val effectiveLidAngle = (lidAngle.value - clampedCancel * 46f).coerceIn(-68f, 0f)
    val effectiveJumpPx = jumpY.value - clampedCancel * 8f

    Canvas(
        modifier = modifier
            .size(24.dp)
            .semantics { contentDescription = "Discard recording" }
            .graphicsLayer {
                translationY = effectiveJumpPx.dp.toPx()
                rotationZ = bodyTilt.value - clampedCancel * 8f
            }
    ) {
        val w = size.width
        val h = size.height
        val strokePx = 1.9.dp.toPx()

        // Trash can body (tapered trapezoid)
        val bodyTop = h * 0.34f
        val bodyBottom = h * 0.88f
        val bodyPath = Path().apply {
            moveTo(w * 0.24f, bodyTop)
            lineTo(w * 0.76f, bodyTop)
            lineTo(w * 0.70f, bodyBottom)
            lineTo(w * 0.30f, bodyBottom)
            close()
        }
        drawPath(
            path = bodyPath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Vertical ribs inside bin
        drawLine(
            color = tint.copy(alpha = 0.82f),
            start = Offset(w * 0.42f, h * 0.45f),
            end = Offset(w * 0.44f, h * 0.77f),
            strokeWidth = strokePx * 0.78f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint.copy(alpha = 0.82f),
            start = Offset(w * 0.58f, h * 0.45f),
            end = Offset(w * 0.56f, h * 0.77f),
            strokeWidth = strokePx * 0.78f,
            cap = StrokeCap.Round
        )

        // Hinged lid pivoting from left edge
        withTransform({
            rotate(degrees = effectiveLidAngle, pivot = Offset(w * 0.18f, h * 0.27f))
        }) {
            // Lid bar
            drawLine(
                color = tint,
                start = Offset(w * 0.18f, h * 0.27f),
                end = Offset(w * 0.82f, h * 0.27f),
                strokeWidth = strokePx * 1.05f,
                cap = StrokeCap.Round
            )
            // Lid top handle
            val handlePath = Path().apply {
                moveTo(w * 0.39f, h * 0.27f)
                lineTo(w * 0.39f, h * 0.16f)
                lineTo(w * 0.61f, h * 0.16f)
                lineTo(w * 0.61f, h * 0.27f)
            }
            drawPath(
                path = handlePath,
                color = tint,
                style = Stroke(width = strokePx * 0.92f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * WhatsApp-style animated Voice Recording composer bar with:
 * - Animated jumping trash icon (hinged lid + jump physics)
 * - Pulsing red glowing mic reacting to live voice amplitude
 * - Shimmering "Slide" cancel prompt + Telegram vaporize discard effect
 * - Smooth spring morphing Send button
 */
@Composable
fun WhatsAppVoiceRecorderBar(
    recordingMs: Long,
    amplitudes: List<Float>,
    isDiscarding: Boolean,
    isLocked: Boolean,
    isPaused: Boolean = false,
    slideCancelFraction: Float = 0f,
    lockUpFraction: Float = 0f,
    onRequestDiscard: () -> Unit,
    onDiscardComplete: () -> Unit,
    onLockClick: () -> Unit,
    onTogglePauseResume: () -> Unit = {},
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val errorColor = MaterialTheme.colorScheme.error
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant

    val pulseTransition = rememberInfiniteTransition(label = "whatsapp_mic_pulse")
    val micPulse by pulseTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = if (isPaused) 1f else 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_dot_pulse"
    )
    val shimmerX by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slide_cancel_shimmer"
    )

    val cancelScale by animateFloatAsState(
        targetValue = 1f + slideCancelFraction.coerceIn(0f, 1f) * 0.36f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cancel_trash_scale"
    )
    val lockScale by animateFloatAsState(
        targetValue = 1f + lockUpFraction.coerceIn(0f, 1f) * 0.3f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "lock_indicator_scale"
    )
    val liveMicBoost = 1f + (amplitudes.lastOrNull() ?: 0f) * 0.22f

    VaporizeContainer(
        isVaporizing = isDiscarding,
        particleColors = listOf(errorColor, primaryColor, secondaryColor),
        durationMs = 620,
        onVaporizeComplete = onDiscardComplete,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Animated Jumping Trash / Cancel button
            IconButton(
                enabled = !isDiscarding,
                onClick = onRequestDiscard,
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = cancelScale
                        scaleY = cancelScale
                    }
                    .clip(CircleShape)
                    .background(errorColor.copy(alpha = 0.14f + slideCancelFraction.coerceIn(0f, 1f) * 0.18f))
                    .testTag("discard_recording_button")
            ) {
                AnimatedJumpingTrashIcon(
                    tint = errorColor,
                    isActive = !isPaused,
                    isDiscarding = isDiscarding,
                    cancelFraction = slideCancelFraction
                )
            }

            // Pulsing red recording mic (or paused indicator) + duration
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp)) {
                    if (!isPaused) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    val s = micPulse * liveMicBoost
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(CircleShape)
                                .background(errorColor.copy(alpha = 0.24f))
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = if (isPaused) "Recording paused" else "Recording audio",
                        tint = if (isPaused) Color(0xFFD97706) else errorColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = ChatDateFormatter.formatDuration(recordingMs),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (isPaused) {
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD97706),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Live scrolling amplitude equalizer bars (WhatsApp voice recording wave)
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .padding(horizontal = 2.dp)
            ) {
                val w = size.width
                val h = size.height
                val barCount = 22
                val slotW = w / barCount
                val barW = (slotW * 0.56f).coerceIn(2.dp.toPx(), 4.dp.toPx())
                val centerY = h / 2f
                val recent = amplitudes.takeLast(barCount)
                val offsetStart = barCount - recent.size

                for (i in 0 until barCount) {
                    val amp = if (i >= offsetStart) recent[i - offsetStart] else 0.12f
                    val barH = (h * 0.88f * amp).coerceIn(3.5.dp.toPx(), h)
                    val x = i * slotW + (slotW - barW) / 2f
                    val y = centerY - barH / 2f
                    val barTint = when {
                        isPaused && i >= offsetStart -> Color(0xFFD97706).copy(alpha = 0.78f)
                        i >= offsetStart -> primaryColor
                        else -> primaryColor.copy(alpha = 0.25f)
                    }
                    drawRoundRect(
                        color = barTint,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            if (!isLocked) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .alpha((1f - slideCancelFraction * 0.85f).coerceIn(0.18f, 1f))
                        .graphicsLayer { translationX = -slideCancelFraction * 26f }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = if (slideCancelFraction > 0.35f) errorColor else secondaryColor.copy(alpha = 0.45f + shimmerX * 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (slideCancelFraction > 0.55f) "Release" else "Slide",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (slideCancelFraction > 0.55f) FontWeight.Bold else FontWeight.Medium,
                        color = if (slideCancelFraction > 0.55f) {
                            errorColor
                        } else {
                            secondaryColor.copy(alpha = 0.6f + 0.35f * sin(shimmerX * PI).toFloat())
                        }
                    )
                }
            }

            if (isLocked) {
                // Pause / Resume button in locked mode
                IconButton(
                    enabled = !isDiscarding,
                    onClick = onTogglePauseResume,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isPaused) Color(0xFFF59E0B).copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("pause_resume_recording_button")
                ) {
                    AnimatedContent(
                        targetState = isPaused,
                        transitionSpec = {
                            (scaleIn(spring()) + fadeIn(tween(120))) togetherWith
                                (scaleOut(tween(100)) + fadeOut(tween(100)))
                        },
                        label = "record_pause_resume_morph"
                    ) { paused ->
                        Icon(
                            imageVector = if (paused) Icons.Rounded.Mic else Icons.Rounded.Pause,
                            contentDescription = if (paused) "Resume recording" else "Pause recording",
                            tint = if (paused) Color(0xFFD97706) else primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                IconButton(
                    onClick = onLockClick,
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer {
                            scaleX = lockScale
                            scaleY = lockScale
                            translationY = -lockUpFraction.coerceIn(0f, 1f) * 10f
                        }
                        .clip(CircleShape)
                        .background(
                            if (lockUpFraction > 0.4f) primaryColor.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("lock_recording_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Lock recording",
                        tint = primaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Send Voice Note Button
            val sendBtnSize by animateDpAsState(
                targetValue = if (isLocked) 48.dp else 44.dp,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "voice_send_size"
            )
            IconButton(
                enabled = !isDiscarding,
                onClick = onSendClick,
                modifier = Modifier
                    .size(sendBtnSize)
                    .clip(CircleShape)
                    .background(primaryColor)
                    .testTag("send_voice_note_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send voice note",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
