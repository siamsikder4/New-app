package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import android.util.LruCache
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.repository.StorageRepository
import com.example.ui.theme.OnlineEmerald
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private object InlineDataUriCache {
    private val cache = object : LruCache<String, ByteArray>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size
    }

    fun get(url: String): ByteArray? = cache.get(url)

    fun put(url: String, bytes: ByteArray) {
        if (bytes.size <= 4 * 1024 * 1024) {
            cache.put(url, bytes)
        }
    }
}

@Composable
fun rememberCoilImageModel(
    url: String?,
    maxSizePx: Int = 960,
): Any? {
    val context = LocalContext.current
    val isDataUri = url != null && url.startsWith("data:")
    val cachedBytes = remember(url) {
        if (isDataUri) InlineDataUriCache.get(url) else null
    }

    if (!isDataUri) {
        return remember(url, maxSizePx) {
            url?.takeIf { it.isNotBlank() }?.let { safeUrl ->
                ImageRequest.Builder(context)
                    .data(safeUrl)
                    .size(maxSizePx)
                    .allowRgb565(true)
                    .crossfade(false)
                    .build()
            }
        }
    }

    val decodedBytes by androidx.compose.runtime.produceState<ByteArray?>(
        initialValue = cachedBytes,
        key1 = url
    ) {
        value = InlineDataUriCache.get(url)
            ?: withContext(Dispatchers.Default) {
                StorageRepository.decodeInlineDataUri(url)?.also { bytes ->
                    InlineDataUriCache.put(url, bytes)
                }
            }
    }

    return remember(url, decodedBytes, maxSizePx) {
        decodedBytes?.let { bytes ->
            val key = "inline_${url.length}_${url.hashCode()}_${url.takeLast(16)}_$maxSizePx"
            ImageRequest.Builder(context)
                .data(bytes)
                .memoryCacheKey(key)
                .size(maxSizePx)
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
    }
}

@Composable
fun UserAvatar(
    photoUrl: String?,
    displayName: String,
    size: Dp = 52.dp,
    isOnline: Boolean = false,
    isGroup: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val initials = remember(displayName) {
        val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        when {
            parts.isEmpty() -> "SC"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }

    val imageModel = rememberCoilImageModel(photoUrl, maxSizePx = 220)

    Box(modifier = modifier.size(size)) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageModel,
                contentDescription = "$displayName avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isGroup) {
                    Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = "$displayName group avatar",
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.5f)
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        if (isOnline && !isGroup) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size((size.value * 0.28f).dp.coerceIn(10.dp, 16.dp))
                    .clip(CircleShape)
                    .background(OnlineEmerald)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun LoadingScreenState(message: String = "Loading...") {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.size(40.dp),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ErrorScreenState(
    message: String,
    onRetry: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error icon",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onRetry, modifier = Modifier.testTag("retry_button")) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
fun AnimatedChatImage(
    imageUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxSizePx: Int = 1080,
) {
    val imageModel = rememberCoilImageModel(imageUrl, maxSizePx = maxSizePx)

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        AsyncImage(
            model = imageModel,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale
        )
    }
}

@Composable
fun FullScreenImageDialog(
    imageUrl: String,
    title: String,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val imageModel = rememberCoilImageModel(imageUrl, maxSizePx = 1920)
    val enterScale = remember { Animatable(0.84f) }
    val enterAlpha = remember { Animatable(0f) }
    var zoomScale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var showChrome by remember { mutableStateOf(true) }

    val animatedZoom by animateFloatAsState(
        targetValue = zoomScale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "full_image_zoom"
    )

    LaunchedEffect(imageUrl) {
        enterScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    LaunchedEffect(imageUrl) {
        enterAlpha.animateTo(1f, animationSpec = tween(240))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black.copy(alpha = enterAlpha.value)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (zoomScale * zoom).coerceIn(1f, 4f)
                            zoomScale = newScale
                            offset = if (newScale > 1.02f) {
                                Offset(
                                    x = (offset.x + pan.x).coerceIn(-600f, 600f),
                                    y = (offset.y + pan.y).coerceIn(-600f, 600f)
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { showChrome = !showChrome },
                            onDoubleTap = {
                                if (zoomScale > 1.2f) {
                                    zoomScale = 1f
                                    offset = Offset.Zero
                                } else {
                                    zoomScale = 2.5f
                                }
                            }
                        )
                    }
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .graphicsLayer {
                            val totalScale = enterScale.value * animatedZoom
                            scaleX = totalScale
                            scaleY = totalScale
                            translationX = offset.x
                            translationY = offset.y
                            alpha = enterAlpha.value
                        },
                    contentScale = ContentScale.Fit
                )

                AnimatedVisibility(
                    visible = showChrome,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 28.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close preview",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        )
                        IconButton(
                            onClick = onDownload,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download image",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerDialog(
    mediaUrl: String,
    title: String,
    storageRepository: StorageRepository,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
) {
    val context = LocalContext.current
    var localFile by remember(mediaUrl) { mutableStateOf<File?>(null) }
    var loadError by remember(mediaUrl) { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(mediaUrl) {
        loadError = null
        localFile = null
        if (mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://")) {
            return@LaunchedEffect
        }
        storageRepository.resolveMediaToCacheFile(context, mediaUrl, title.ifBlank { "video.mp4" })
            .onSuccess { localFile = it }
            .onFailure { loadError = it.localizedMessage ?: "Failed to load video." }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val isRemoteHttp = mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://")
                val readyPath = if (isRemoteHttp) mediaUrl else localFile?.absolutePath

                when {
                    loadError != null -> {
                        Text(
                            text = loadError.orEmpty(),
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    readyPath == null -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = Color.White)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Loading video...", color = Color.White)
                        }
                    }
                    else -> {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val controller = MediaController(ctx)
                                    controller.setAnchorView(this)
                                    setMediaController(controller)
                                    setVideoPath(readyPath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = false
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 64.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close video",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )
                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Save video",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReportUserDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit,
) {
    val reasons = listOf("Spam", "Harassment", "Impersonation", "Inappropriate Media", "Other")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report $targetName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Select a reason to flag this account or message for review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    reasons.chunked(2).forEach { rowReasons ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowReasons.forEach { reason ->
                                FilterChip(
                                    selected = selectedReason == reason,
                                    onClick = { selectedReason = reason },
                                    label = { Text(reason) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { if (it.length <= 1000) details = it },
                    label = { Text("Additional details (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, details) },
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

object ChatDateFormatter {
    private val timeFormat = ThreadLocal.withInitial { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    private val weekdayFormat = ThreadLocal.withInitial { SimpleDateFormat("EEE", Locale.getDefault()) }
    private val shortDateFormat = ThreadLocal.withInitial { SimpleDateFormat("MMM d", Locale.getDefault()) }
    private val fullDateFormat = ThreadLocal.withInitial { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    private val sharedCal = ThreadLocal.withInitial { Calendar.getInstance() }

    private fun startOfTodayMs(): Long {
        val cal = sharedCal.get()!!
        cal.timeInMillis = System.currentTimeMillis()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun formatConversationTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val timeMs = date.time
        val todayStart = startOfTodayMs()
        val yesterdayStart = todayStart - DAY_MILLIS
        return when {
            timeMs >= todayStart -> timeFormat.get()!!.format(date)
            timeMs >= yesterdayStart -> "Yesterday"
            todayStart - timeMs < 6L * DAY_MILLIS -> weekdayFormat.get()!!.format(date)
            else -> shortDateFormat.get()!!.format(date)
        }
    }

    fun formatMessageTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        return timeFormat.get()!!.format(date)
    }

    fun formatDayHeader(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        val timeMs = date.time
        val todayStart = startOfTodayMs()
        val yesterdayStart = todayStart - DAY_MILLIS
        return when {
            timeMs >= todayStart -> "Today"
            timeMs >= yesterdayStart -> "Yesterday"
            else -> shortDateFormat.get()!!.format(date)
        }
    }

    fun formatPostDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        return fullDateFormat.get()!!.format(date)
    }

    fun formatLastSeen(online: Boolean, lastSeen: Timestamp?): String {
        if (online) return "Online"
        val date = lastSeen?.toDate() ?: return "Offline"
        val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
        val mins = diffMs / 60_000L
        return when {
            mins < 1 -> "Last seen just now"
            mins < 60 -> "Last seen ${mins}m ago"
            mins < 24 * 60 -> "Last seen at ${timeFormat.get()!!.format(date)}"
            else -> "Last seen ${shortDateFormat.get()!!.format(date)}"
        }
    }

    fun formatFileSize(bytes: Long?): String {
        if (bytes == null || bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) String.format(Locale.getDefault(), "%.1f MB", mb)
        else String.format(Locale.getDefault(), "%.0f KB", kb.coerceAtLeast(1.0))
    }

    fun formatDuration(ms: Long?): String {
        val totalSec = ((ms ?: 0L) / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.getDefault(), "%d:%02d", mins, secs)
    }

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
}

@Composable
fun VerifiedBadge(
    size: androidx.compose.ui.unit.Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = Icons.Rounded.Verified,
        contentDescription = "Verified account",
        tint = Color(0xFF1D9BF0),
        modifier = modifier.size(size)
    )
}
