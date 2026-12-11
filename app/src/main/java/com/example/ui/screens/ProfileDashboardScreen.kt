package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FeedPost
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.data.repository.UploadState
import com.example.ui.components.AnimatedChatImage
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.OliveAccentDeep
import com.example.ui.theme.OliveHeaderGreen
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.WarmButterGold
import com.example.ui.theme.WarmSandCard
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private val SUGGESTED_INTERESTS = listOf(
    "Photography", "Travel", "Music", "Coffee", "Tech", "Books",
    "Fitness", "Cooking", "Art", "Movies", "Nature", "Gaming"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDashboardScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenEditProfile: (initialTab: Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val userLikes by viewModel.userLikes.collectAsStateWithLifecycle()
    val mutualMatchUids by viewModel.mutualMatchUids.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var zoomedImageUrl by remember { mutableStateOf<String?>(null) }
    var commentsPost by remember { mutableStateOf<FeedPost?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    val completion = remember(currentUser) { currentUser.completionPercent() }
    val animatedProgress by animateFloatAsState(
        targetValue = completion / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "profile_completion_ring"
    )
    val myPosts = remember(feedPosts, currentUser.uid) {
        feedPosts.filter { it.authorUid == currentUser.uid }
    }
    val likesReceivedCount = remember(userLikes, currentUser.uid) {
        userLikes.count { it.toUid == currentUser.uid }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Editorial Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Profile",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Your SHONGI identity & moments",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = WarmSandCard,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Open Settings",
                                    tint = OliveAccentDeep
                                )
                            }
                        }
                    }
                }

                // Editorial Olive-Cream Hero Identity Card
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Top Olive Banner + Floating Avatar Ring
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    OliveHeaderGreen,
                                                    Color(0xFF5D7246),
                                                    OliveAccentDeep
                                                )
                                            )
                                        )
                                ) {
                                    if (viewModel.isCurrentUserSuperAdmin) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = "Admin • Verified",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1D9BF0),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .padding(top = 24.dp)
                                        .size(122.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val ringTrackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    val ringActiveColor = OliveHeaderGreen
                                    Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                                        val stroke = 4.dp.toPx()
                                        drawArc(
                                            color = ringTrackColor,
                                            startAngle = 0f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            color = ringActiveColor,
                                            startAngle = -90f,
                                            sweepAngle = 360f * animatedProgress,
                                            useCenter = false,
                                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                                        )
                                    }
                                    UserAvatar(
                                        photoUrl = currentUser.photoUrl,
                                        displayName = currentUser.displayName,
                                        size = 102.dp,
                                        isOnline = currentUser.isEffectivelyOnline(),
                                        animateOnlinePulse = true
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = WarmButterGold,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    ) {
                                        Text(
                                            text = "$completion%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = OliveAccentDeep,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp)
                                    .padding(top = 10.dp, bottom = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    val titleLine = buildString {
                                        append(currentUser.displayName.ifBlank { "SHONGI Member" })
                                        if (currentUser.age != null && currentUser.age in 18..120) {
                                            append(", ${currentUser.age}")
                                        }
                                    }
                                    Text(
                                        text = titleLine,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (currentUser.verified) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        VerifiedBadge(size = 20.dp)
                                    }
                                }

                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = buildString {
                                        append("@${currentUser.username}")
                                        if (currentUser.city.isNotBlank()) append(" • ${currentUser.city}")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = OliveHeaderGreen,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onOpenEditProfile(0) }
                                            .testTag("profile_edit_pill_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Edit Profile",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = WarmSandCard,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onOpenEditProfile(1) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PhotoLibrary,
                                                contentDescription = null,
                                                tint = OliveAccentDeep,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Media (${currentUser.galleryPhotos.size}/6)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = OliveAccentDeep
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Completion Banner (if < 100%)
                if (completion < 100) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = WarmSandCard,
                            border = BorderStroke(1.dp, WarmButterGold.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenEditProfile(0) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$completion%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = OliveAccentDeep
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Complete your profile to stand out",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OliveAccentDeep
                                    )
                                    Text(
                                        text = "Add your bio, city, interests, and gallery photos",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OliveAccentDeep.copy(alpha = 0.8f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = OliveAccentDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Bento 3-Column Metrics Card (100% Real Firestore Metrics)
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = OliveHeaderGreen,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SHONGI Activity",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = WarmButterGold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onOpenEditProfile(2) }
                                ) {
                                    Text(
                                        text = "Manage Posts",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OliveAccentDeep,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    ProfileActivityMetric(count = mutualMatchUids.size, label = "Matches")
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(30.dp)
                                        .background(Color.White.copy(alpha = 0.22f))
                                )
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    ProfileActivityMetric(count = likesReceivedCount, label = "Likes")
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(30.dp)
                                        .background(Color.White.copy(alpha = 0.22f))
                                )
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    ProfileActivityMetric(count = myPosts.size, label = "Posts")
                                }
                            }
                        }
                    }
                }

                // Bio & Interests
                if (currentUser.bio.isNotBlank() || currentUser.interests.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (currentUser.bio.isNotBlank()) {
                                    Text(
                                        text = "About Me",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = currentUser.bio,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (currentUser.interests.isNotEmpty()) {
                                    Text(
                                        text = "Interests",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        currentUser.interests.forEach { tag ->
                                            Surface(
                                                shape = CircleShape,
                                                color = WarmSandCard
                                            ) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = OliveAccentDeep,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Gallery Preview Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your Photos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenEditProfile(1) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(currentUser.galleryPhotos, key = { it.hashCode() }) { photoUrl ->
                                AnimatedChatImage(
                                    imageUrl = photoUrl,
                                    contentDescription = "Gallery photo",
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { zoomedImageUrl = photoUrl }
                                )
                            }
                            if (currentUser.galleryPhotos.size < 6) {
                                item(key = "add_gallery_slot") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = OliveHeaderGreen,
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onOpenEditProfile(1) }
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(WarmButterGold),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Add photo",
                                                    tint = OliveAccentDeep,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Add Photo",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Own Posts Header + Items
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Posts (${myPosts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Open Feed Tabs",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenEditProfile(2) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (myPosts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenEditProfile(2) }
                        ) {
                            Text(
                                text = "You haven't published any posts yet. Tap here to share your first post!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(myPosts, key = { "my_post_${it.id}" }) { post ->
                        FeedPostCard(
                            post = post,
                            currentUserId = currentUser.uid,
                            onAuthorClick = { onOpenUserProfile(post.authorUid) },
                            onToggleLike = { viewModel.togglePostLike(post) },
                            onOpenComments = { commentsPost = post },
                            onPhotoClick = { url -> zoomedImageUrl = url },
                            onDeletePost = { viewModel.deleteFeedPost(post.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    val openCommentsPost = commentsPost
    if (openCommentsPost != null) {
        val latestPost = feedPosts.firstOrNull { it.id == openCommentsPost.id } ?: openCommentsPost
        PostCommentsBottomSheet(
            post = latestPost,
            currentUser = currentUser,
            viewModel = viewModel,
            onAuthorClick = { uid ->
                commentsPost = null
                onOpenUserProfile(uid)
            },
            onDismiss = { commentsPost = null }
        )
    }

    val zoomUrl = zoomedImageUrl
    if (zoomUrl != null) {
        FullScreenImageDialog(
            imageUrl = zoomUrl,
            title = currentUser.displayName,
            onDismiss = { zoomedImageUrl = null },
            onDownload = {
                viewModel.downloadImage(context, zoomUrl, "shongi_profile_${System.currentTimeMillis()}.jpg")
            }
        )
    }
}

@Composable
private fun ProfileActivityMetric(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileTabbedScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    initialTab: Int = 0,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val avatarUploadState by viewModel.avatarUploadState.collectAsStateWithLifecycle()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val isPublishingPost by viewModel.isPublishingPost.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val userKey = currentUser.uid
    var displayName by remember(userKey) { mutableStateOf(currentUser.displayName) }
    var username by remember(userKey) { mutableStateOf(currentUser.username) }
    var bio by remember(userKey) { mutableStateOf(currentUser.bio) }
    var city by remember(userKey) { mutableStateOf(currentUser.city) }
    var ageText by remember(userKey) { mutableStateOf(currentUser.age?.toString().orEmpty()) }
    var photoUrl by remember(userKey) { mutableStateOf(currentUser.photoUrl) }
    var selectedInterests by remember(userKey) { mutableStateOf(currentUser.interests) }
    var galleryPhotos by remember(userKey) { mutableStateOf(currentUser.galleryPhotos) }
    var isSaving by remember { mutableStateOf(false) }
    var usernameStatus by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showCreatePostDialog by remember { mutableStateOf(false) }
    var commentsPost by remember { mutableStateOf<FeedPost?>(null) }
    var zoomedImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    LaunchedEffect(username) {
        val clean = AuthRepository.normalizeUsername(username)
        if (clean.length >= 3 && AuthRepository.USERNAME_REGEX.matches(clean)) {
            if (clean == currentUser.usernameLower) {
                usernameStatus = "Current handle"
            } else {
                viewModel.checkUsernameAvailability(clean)
                    .onSuccess { available ->
                        usernameStatus = if (available) "Available" else "Already taken"
                    }
            }
        } else {
            usernameStatus = if (username.isEmpty()) null else "3-24 chars: a-z, 0-9, _"
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadAvatar(context, uri) { uploadedUrl ->
                photoUrl = uploadedUrl
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadGalleryPhoto(context, uri) { uploadedUrl ->
                val updated = (galleryPhotos + uploadedUrl).distinct().take(6)
                galleryPhotos = updated
                scope.launch {
                    viewModel.saveProfile(
                        username = username,
                        displayName = displayName,
                        bio = bio,
                        photoUrl = photoUrl,
                        city = city,
                        age = ageText.toIntOrNull(),
                        interests = selectedInterests,
                        galleryPhotos = updated
                    )
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("edit_profile_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                val tabs = listOf("BASIC", "MEDIA", "POSTS")
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    indicator = { tabPositions ->
                        if (selectedTab < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = {
                                Text(
                                    text = title,
                                    fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("edit_profile_tab_${title.lowercase()}")
                        )
                    }
                }

                val upload = avatarUploadState
                if (upload is UploadState.Progress) {
                    LinearProgressIndicator(
                        progress = { upload.fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "edit_profile_tabs_content",
                    modifier = Modifier.weight(1f)
                ) { tabIdx ->
                    when (tabIdx) {
                        // TAB 0: BASIC
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clickable {
                                                avatarPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                    ) {
                                        UserAvatar(
                                            photoUrl = photoUrl,
                                            displayName = displayName.ifBlank { username },
                                            size = 86.dp
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CameraAlt,
                                                contentDescription = "Change photo",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column {
                                        Text("Profile Photo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Tap avatar to change or manage gallery in the MEDIA tab",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { if (it.length <= 60) displayName = it },
                                    label = { Text("Display name") },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { raw ->
                                        val cleaned = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
                                        if (cleaned.length <= 24) username = cleaned
                                    },
                                    label = { Text("Unique username") },
                                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null) },
                                    supportingText = {
                                        usernameStatus?.let {
                                            Text(
                                                text = it,
                                                color = if (it == "Already taken") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = ageText,
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(3)
                                            ageText = digits
                                        },
                                        label = { Text("Age (optional)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(0.4f)
                                    )
                                    OutlinedTextField(
                                        value = city,
                                        onValueChange = { if (it.length <= 60) city = it },
                                        label = { Text("City / Location") },
                                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(0.6f)
                                    )
                                }

                                OutlinedTextField(
                                    value = bio,
                                    onValueChange = { if (it.length <= 200) bio = it },
                                    label = { Text("About You") },
                                    supportingText = { Text("${bio.length}/200") },
                                    maxLines = 3,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "Interests (${selectedInterests.size}/12)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SUGGESTED_INTERESTS.forEach { tag ->
                                        val selected = selectedInterests.contains(tag)
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                selectedInterests = if (selected) {
                                                    selectedInterests - tag
                                                } else if (selectedInterests.size < 12) {
                                                    selectedInterests + tag
                                                } else {
                                                    selectedInterests
                                                }
                                            },
                                            label = { Text(tag) },
                                            shape = RoundedCornerShape(20.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }

                                if (errorMessage != null) {
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        isSaving = true
                                        val parsedAge = ageText.toIntOrNull()?.takeIf { it in 18..120 }
                                        scope.launch {
                                            viewModel.saveProfile(
                                                username = username,
                                                displayName = displayName,
                                                bio = bio,
                                                photoUrl = photoUrl,
                                                city = city,
                                                age = parsedAge,
                                                interests = selectedInterests,
                                                galleryPhotos = galleryPhotos
                                            ).onSuccess {
                                                isSaving = false
                                                viewModel.showActionMessage("Profile saved!")
                                                onBack()
                                            }.onFailure { err ->
                                                isSaving = false
                                                errorMessage = err.localizedMessage ?: "Failed to save profile."
                                            }
                                        }
                                    },
                                    enabled = !isSaving && avatarUploadState !is UploadState.Progress,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("save_basic_profile_button")
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        Text("Save Profile", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // TAB 1: MEDIA
                        1 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                item {
                                    Column {
                                        Text(
                                            text = "Your Photos (${galleryPhotos.size}/6)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Add up to 6 gallery photos to personalize your SHONGI profile.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                val slots: List<String?> = galleryPhotos + if (galleryPhotos.size < 6) listOf(null) else emptyList()
                                items(slots.chunked(2)) { rowSlots ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowSlots.forEach { slotUrl ->
                                            if (slotUrl == null) {
                                                Surface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    color = OliveHeaderGreen,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(0.92f)
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .clickable {
                                                            galleryPicker.launch(
                                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                            )
                                                        }
                                                        .testTag("add_gallery_photo_tile")
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxSize(),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(44.dp)
                                                                .clip(CircleShape)
                                                                .background(WarmButterGold),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Add,
                                                                contentDescription = "Add photo",
                                                                tint = OliveAccentDeep
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(8.dp))
                                                        Text(
                                                            text = "Add Photo",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = Color.White,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(0.92f)
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .clickable { zoomedImageUrl = slotUrl }
                                                ) {
                                                    AnimatedChatImage(
                                                        imageUrl = slotUrl,
                                                        contentDescription = "Gallery photo",
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            val updated = galleryPhotos - slotUrl
                                                            galleryPhotos = updated
                                                            scope.launch {
                                                                viewModel.saveProfile(
                                                                    username = username,
                                                                    displayName = displayName,
                                                                    bio = bio,
                                                                    photoUrl = photoUrl,
                                                                    city = city,
                                                                    age = ageText.toIntOrNull(),
                                                                    interests = selectedInterests,
                                                                    galleryPhotos = updated
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(6.dp)
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.Black.copy(alpha = 0.6f))
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Remove photo",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (rowSlots.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // TAB 2: POSTS
                        else -> {
                            val myPosts = feedPosts.filter { it.authorUid == currentUser.uid }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item {
                                    Button(
                                        onClick = { showCreatePostDialog = true },
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Publish New Post", fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (myPosts.isEmpty()) {
                                    item {
                                        Text(
                                            text = "No posts yet. Share a photo or moment above!",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 32.dp)
                                        )
                                    }
                                } else {
                                    items(myPosts, key = { "edit_post_${it.id}" }) { post ->
                                        FeedPostCard(
                                            post = post,
                                            currentUserId = currentUser.uid,
                                            onAuthorClick = {},
                                            onToggleLike = { viewModel.togglePostLike(post) },
                                            onOpenComments = { commentsPost = post },
                                            onPhotoClick = { url -> zoomedImageUrl = url },
                                            onDeletePost = { viewModel.deleteFeedPost(post.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePostDialog) {
        CreatePostDialog(
            isSubmitting = isPublishingPost,
            onDismiss = { showCreatePostDialog = false },
            onPublish = { category, text, uris ->
                viewModel.createFeedPost(context, category, text, uris) {
                    showCreatePostDialog = false
                }
            }
        )
    }

    val openCommentsPost = commentsPost
    if (openCommentsPost != null) {
        val latestPost = feedPosts.firstOrNull { it.id == openCommentsPost.id } ?: openCommentsPost
        PostCommentsBottomSheet(
            post = latestPost,
            currentUser = currentUser,
            viewModel = viewModel,
            onAuthorClick = { commentsPost = null },
            onDismiss = { commentsPost = null }
        )
    }

    val zoomUrl = zoomedImageUrl
    if (zoomUrl != null) {
        FullScreenImageDialog(
            imageUrl = zoomUrl,
            title = currentUser.displayName,
            onDismiss = { zoomedImageUrl = null },
            onDownload = {
                viewModel.downloadImage(context, zoomUrl, "shongi_gallery_${System.currentTimeMillis()}.jpg")
            }
        )
    }
}
