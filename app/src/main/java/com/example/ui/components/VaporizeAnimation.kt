package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class VaporizeParticle(
    val normX: Float,
    val normY: Float,
    val triggerAt: Float,
    val driftX: Float,
    val driftY: Float,
    val radiusDp: Float,
    val colorIndex: Int,
    val phase: Float,
)

/**
 * Telegram-inspired "Thanos Snap" vaporize disintegration container.
 * When [isVaporizing] becomes true, the child sweeps away into glowing dust particles
 * and invokes [onVaporizeComplete] once the dissolve finishes.
 */
@Composable
fun VaporizeContainer(
    isVaporizing: Boolean,
    particleColors: List<Color>,
    onVaporizeComplete: () -> Unit,
    modifier: Modifier = Modifier,
    durationMs: Int = 720,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }

    val particles = remember {
        val rng = Random(42_1337)
        List(140) { idx ->
            val nx = rng.nextFloat()
            val ny = rng.nextFloat()
            val angle = -PI.toFloat() * 0.25f + (rng.nextFloat() - 0.5f) * 1.6f
            val speed = 0.28f + rng.nextFloat() * 0.75f
            VaporizeParticle(
                normX = nx,
                normY = ny,
                triggerAt = (nx * 0.55f + rng.nextFloat() * 0.25f).coerceIn(0f, 0.72f),
                driftX = cos(angle) * speed,
                driftY = -kotlin.math.abs(sin(angle)) * speed - 0.2f - rng.nextFloat() * 0.45f,
                radiusDp = 1.4f + rng.nextFloat() * 2.8f,
                colorIndex = idx,
                phase = rng.nextFloat() * 6.28f,
            )
        }
    }

    LaunchedEffect(isVaporizing) {
        if (isVaporizing) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
            )
            onVaporizeComplete()
        } else {
            progress.snapTo(0f)
        }
    }

    Box(modifier = modifier) {
        val p = progress.value
        Box(
            modifier = Modifier
                .graphicsLayer {
                    if (isVaporizing || p > 0f) {
                        alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                        scaleX = 1f - p * 0.05f
                        scaleY = 1f - p * 0.05f
                        translationY = -p * 10f
                    }
                }
                .drawWithContent {
                    if (!isVaporizing && p <= 0f) {
                        drawContent()
                    } else {
                        val wipeX = size.width * (p * 1.18f).coerceIn(0f, 1f)
                        clipRect(
                            left = wipeX,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            clipOp = ClipOp.Intersect
                        ) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
        ) {
            content()
        }

        if (isVaporizing || p > 0f) {
            val palette = particleColors.ifEmpty { listOf(Color(0xFF155EEF), Color(0xFF06AED4), Color.White) }
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val maxSpread = maxOf(w * 0.45f, 80f)
                particles.forEach { pt ->
                    val localT = ((p - pt.triggerAt) / (1f - pt.triggerAt)).coerceIn(0f, 1f)
                    if (localT > 0f && localT < 1f) {
                        val alpha = (1f - localT) * (1f - localT * 0.4f)
                        val wobble = sin(localT * 9f + pt.phase) * 6.dp.toPx()
                        val px = pt.normX * w + pt.driftX * maxSpread * localT + wobble
                        val py = pt.normY * h + pt.driftY * maxSpread * localT
                        val r = (pt.radiusDp.dp.toPx() * (1f - localT * 0.55f)).coerceAtLeast(0.8f)
                        val baseColor = palette[pt.colorIndex % palette.size]

                        drawCircle(
                            color = baseColor.copy(alpha = (alpha * 0.35f).coerceIn(0f, 1f)),
                            radius = r * 1.9f,
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = baseColor.copy(alpha = alpha.coerceIn(0f, 1f)),
                            radius = r,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }
    }
}
