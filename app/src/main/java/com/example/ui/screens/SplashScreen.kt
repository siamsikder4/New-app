package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.OliveAccentDeep
import com.example.ui.theme.OliveHeaderGreen
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.WarmButterGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ShongiSplashScreen(
    onFinished: () -> Unit,
) {
    val logoScale = remember { Animatable(0.62f) }
    val logoAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(38f) }
    val titleAlpha = remember { Animatable(0f) }
    val ringExpand = remember { Animatable(0.45f) }
    val shimmerProgress = remember { Animatable(-0.4f) }
    val loaderFraction = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(360, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            ringExpand.animateTo(
                targetValue = 1.28f,
                animationSpec = tween(920, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(130L)
            launch {
                titleAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
            }
            launch {
                titleOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }
        launch {
            delay(220L)
            shimmerProgress.animateTo(1.5f, animationSpec = tween(680, easing = LinearEasing))
        }
        launch {
            loaderFraction.animateTo(1f, animationSpec = tween(1050, easing = FastOutSlowInEasing))
        }
        delay(1150L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF141A0F),
                        Color(0xFF1F2817),
                        Color(0xFF13170E)
                    )
                )
                val topOrb = Brush.radialGradient(
                    colors = listOf(
                        OliveHeaderGreen.copy(alpha = 0.42f),
                        OliveHeaderGreen.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.2f, size.height * 0.22f),
                    radius = size.width * 0.78f
                )
                val bottomOrb = Brush.radialGradient(
                    colors = listOf(
                        WarmButterGold.copy(alpha = 0.22f),
                        WarmButterGold.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.78f),
                    radius = size.width * 0.72f
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawRect(brush = topOrb)
                    drawRect(brush = bottomOrb)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Concentric animated aura rings
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.43f)
            val expand = ringExpand.value
            val fadeOutRing = (1f - ((expand - 0.85f) / 0.55f)).coerceIn(0.18f, 0.7f)
            drawCircle(
                color = OliveHeaderGreen.copy(alpha = 0.34f * fadeOutRing),
                radius = 96.dp.toPx() * expand,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = WarmButterGold.copy(alpha = 0.36f * fadeOutRing),
                radius = 136.dp.toPx() * expand,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f * fadeOutRing),
                radius = 178.dp.toPx() * expand,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            // Emblem Card with spring pop & diagonal sheen
            Surface(
                shape = RoundedCornerShape(34.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, WarmButterGold.copy(alpha = 0.52f)),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .size(106.dp)
                    .graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF8AA16B),
                                    OliveHeaderGreen,
                                    OliveAccentDeep
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Glossy diagonal shimmer sweep
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val s = shimmerProgress.value
                        if (s in -0.35f..1.45f) {
                            val startX = size.width * s
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    start = Offset(startX - 50f, 0f),
                                    end = Offset(startX + 90f, size.height)
                                )
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChatBubble,
                        contentDescription = "SHONGI emblem",
                        tint = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.size(64.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "SHONGI logo",
                        tint = WarmButterGold,
                        modifier = Modifier.size(44.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value
                }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "SHONGI",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        letterSpacing = 4.sp,
                        color = Color(0xFFFAF8F2)
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(WarmButterGold)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, WarmButterGold.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = "Connect · Share · Converse",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 0.8.sp,
                        color = WarmButterGold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
                    )
                }

                Spacer(modifier = Modifier.height(34.dp))

                // Sleek capsule loading indicator
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(loaderFraction.value.coerceIn(0.06f, 1f))
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(OliveHeaderGreen, WarmButterGold)
                                )
                            )
                    )
                }
            }
        }
    }
}
