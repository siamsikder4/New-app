package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.CallType
import com.example.data.model.UiState
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.SocialRepository
import com.example.data.repository.StorageRepository
import com.example.data.repository.StoryRepository
import com.example.media.VoiceCallEngine
import com.example.notifications.MessageNotificationTracker
import com.example.notifications.ShongiRealtimeCoordinator
import com.example.notifications.SiamChatMessagingService
import com.example.ui.components.ErrorScreenState
import com.example.ui.components.LoadingScreenState
import com.example.ui.navigation.ChatDetailRoute
import com.example.ui.navigation.ChatsHomeRoute
import com.example.ui.navigation.CreateGroupRoute
import com.example.ui.navigation.EditProfileRoute
import com.example.ui.navigation.FeedTabRoute
import com.example.ui.navigation.GroupInfoRoute
import com.example.ui.navigation.LikesTabRoute
import com.example.ui.navigation.PeopleDiscoverRoute
import com.example.ui.navigation.ProfileTabRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.UserProfileViewRoute
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.CreateGroupScreen
import com.example.ui.screens.EditProfileTabbedScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.IncomingCallBannerOverlay
import com.example.ui.screens.LikesScreen
import com.example.ui.screens.PeopleDiscoverScreen
import com.example.ui.screens.ProfileDashboardScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShongiSplashScreen
import com.example.ui.screens.UserProfileViewScreen
import com.example.ui.theme.SiamChatTheme
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var deepLinkConversationId by mutableStateOf<String?>(null)
    private var deepLinkCallId by mutableStateOf<String?>(null)
    private var isInPipModeState by mutableStateOf(false)
    private var hasActiveCallForPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureMaxRefreshRate()
        MessageNotificationTracker.cancelLegacySyncNotification(applicationContext)
        runCatching { SiamChatMessagingService.createNotificationChannels(applicationContext) }
        deepLinkConversationId = intent?.getStringExtra(SiamChatMessagingService.EXTRA_CONVERSATION_ID)
        deepLinkCallId = intent?.getStringExtra(SiamChatMessagingService.EXTRA_CALL_ID)

        setContent {
            val context = LocalContext.current
            val themeRepo = remember { ThemePreferencesRepository(applicationContext) }
            val appPrefs by themeRepo.preferences.collectAsStateWithLifecycle(initialValue = AppPreferences())
            var showSplash by remember { mutableStateOf(true) }

            SiamChatTheme(themeMode = appPrefs.themeMode) {
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 420),
                    label = "shongi_splash_crossfade"
                ) { displayingSplash ->
                    if (displayingSplash) {
                        ShongiSplashScreen(
                            onFinished = { showSplash = false }
                        )
                    } else {
                        val firebaseReady = remember { ensureFirebaseInitialized(context) }
                        if (!firebaseReady) {
                            FirebaseConfigMissingScreen()
                        } else {
                            AppNavigation(
                                appPrefs = appPrefs,
                                preferencesRepository = themeRepo,
                                pendingConversationId = deepLinkConversationId,
                                onConsumedPendingConversation = { deepLinkConversationId = null },
                                pendingCallId = deepLinkCallId,
                                onConsumedPendingCall = { deepLinkCallId = null },
                                isInPipMode = isInPipModeState,
                                onEnterPip = { enterCallPipMode() },
                                onActiveCallStateChanged = { active -> hasActiveCallForPip = active }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (hasActiveCallForPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterCallPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun enterCallPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPipModeState) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(9, 16))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val convId = intent.getStringExtra(SiamChatMessagingService.EXTRA_CONVERSATION_ID)
        if (!convId.isNullOrBlank()) {
            deepLinkConversationId = convId
        }
        val callId = intent.getStringExtra(SiamChatMessagingService.EXTRA_CALL_ID)
        if (!callId.isNullOrBlank()) {
            deepLinkCallId = callId
        }
    }

    @Suppress("DEPRECATION")
    private fun configureMaxRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: windowManager.defaultDisplay
            } else {
                windowManager.defaultDisplay
            } ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: activeDisplay.supportedModes.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }
}

private fun ensureFirebaseInitialized(context: Context): Boolean {
    if (FirebaseApp.getApps(context).isNotEmpty()) return true
    return runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
}

@Composable
private fun FirebaseConfigMissingScreen() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = "Firebase setup required",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Firebase Config Missing",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "This APK was built without app/google-services.json, so Firebase Auth and Firestore cannot start yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "To fix: add your app/google-services.json file (or set the GOOGLE_SERVICES_JSON secret in GitHub repository settings) and rebuild the APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    appPrefs: AppPreferences,
    preferencesRepository: ThemePreferencesRepository,
    pendingConversationId: String?,
    onConsumedPendingConversation: () -> Unit,
    pendingCallId: String?,
    onConsumedPendingCall: () -> Unit,
    isInPipMode: Boolean = false,
    onEnterPip: () -> Unit = {},
    onActiveCallStateChanged: (Boolean) -> Unit = {},
) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    Crossfade(
        targetState = user?.uid,
        animationSpec = tween(durationMillis = 320),
        label = "auth_root_crossfade"
    ) { uid ->
        if (uid == null) {
            AuthScreen(
                onAuthSuccess = { currentUser = auth.currentUser }
            )
        } else {
            key(uid) {
                AuthenticatedShongiApp(
                    currentUserId = uid,
                    appPrefs = appPrefs,
                    preferencesRepository = preferencesRepository,
                    pendingConversationId = pendingConversationId,
                    onConsumedPendingConversation = onConsumedPendingConversation,
                    pendingCallId = pendingCallId,
                    onConsumedPendingCall = onConsumedPendingCall,
                    isInPipMode = isInPipMode,
                    onEnterPip = onEnterPip,
                    onActiveCallStateChanged = onActiveCallStateChanged,
                    onSignedOut = { currentUser = auth.currentUser }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedShongiApp(
    currentUserId: String,
    appPrefs: AppPreferences,
    preferencesRepository: ThemePreferencesRepository,
    pendingConversationId: String?,
    onConsumedPendingConversation: () -> Unit,
    pendingCallId: String?,
    onConsumedPendingCall: () -> Unit,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
    onActiveCallStateChanged: (Boolean) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val callRepository = remember(currentUserId) { CallRepository(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    authRepository = AuthRepository(db),
                    chatRepository = ChatRepository(db),
                    storageRepository = StorageRepository(),
                    currentUserId = currentUserId,
                    appContext = app.applicationContext,
                    preferencesRepository = ThemePreferencesRepository(app.applicationContext),
                    storyRepository = StoryRepository(db),
                    callRepository = CallRepository(db),
                    socialRepository = SocialRepository(db),
                )
            }
        }
    )

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        MessageNotificationTracker.cancelLegacySyncNotification(context)
    }

    LaunchedEffect(currentUserId, appPrefs.hasPromptedNotificationPermission) {
        MessageNotificationTracker.cancelLegacySyncNotification(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !MessageNotificationTracker.hasPostNotificationPermission(context) &&
            !appPrefs.hasPromptedNotificationPermission
        ) {
            preferencesRepository.markNotificationPermissionPrompted()
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    ShongiRealtimeCoordinator.stopRinging()
                    MessageNotificationTracker.setAppForeground(true)
                    mainViewModel.setOnline(true)
                }
                Lifecycle.Event.ON_STOP -> {
                    MessageNotificationTracker.setAppForeground(false)
                    mainViewModel.setOnline(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            MessageNotificationTracker.setAppForeground(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Periodic foreground presence heartbeat (every 30s) so online indicator stays real
    LaunchedEffect(currentUserId, appPrefs.showOnlineStatus) {
        while (isActive) {
            delay(30_000L)
            if (MessageNotificationTracker.isAppForeground()) {
                mainViewModel.refreshOnlineHeartbeat()
            }
        }
    }

    val performSignOut: () -> Unit = {
        MessageNotificationTracker.setActiveConversationId(null)
        ShongiRealtimeCoordinator.stopRinging()
        AuthRepository.signOut(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = {
                AuthRepository(context).setOnlinePresence(false)
            },
            onSignOutComplete = onSignedOut
        )
    }

    val profileState by mainViewModel.currentUserProfile.collectAsStateWithLifecycle()
    val peerProfiles by mainViewModel.peerProfiles.collectAsStateWithLifecycle()
    val incomingCalls by mainViewModel.incomingCalls.collectAsStateWithLifecycle()
    val userLikes by mainViewModel.userLikes.collectAsStateWithLifecycle()
    val likesReceivedCount = remember(userLikes, currentUserId) {
        userLikes.count { it.toUid == currentUserId }
    }
    var activeCallId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(activeCallId) {
        onActiveCallStateChanged(activeCallId != null)
    }

    LaunchedEffect(pendingCallId) {
        if (!pendingCallId.isNullOrBlank()) {
            ShongiRealtimeCoordinator.stopRinging()
            MessageNotificationTracker.cancelIncomingCallNotification(context, pendingCallId)
            activeCallId = pendingCallId
            onConsumedPendingCall()
        }
    }

    when (val state = profileState) {
        is UiState.Loading -> LoadingScreenState("Loading SHONGI profile...")
        is UiState.Error -> ErrorScreenState(state.message)
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                ProfileSetupScreen(
                    viewModel = mainViewModel,
                    existingProfile = null,
                    isOnboarding = true,
                    onSaved = {},
                    onSignOutClick = performSignOut
                )
            } else {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = backStackEntry?.destination

                LaunchedEffect(backStackEntry) {
                    val activeChatId = if (currentDestination?.hasRoute<ChatDetailRoute>() == true) {
                        runCatching { backStackEntry?.toRoute<ChatDetailRoute>()?.conversationId }.getOrNull()
                    } else {
                        null
                    }
                    MessageNotificationTracker.setActiveConversationId(activeChatId)
                }

                LaunchedEffect(pendingConversationId) {
                    if (!pendingConversationId.isNullOrBlank()) {
                        navController.navigate(ChatDetailRoute(pendingConversationId)) {
                            launchSingleTop = true
                        }
                        onConsumedPendingConversation()
                    }
                }

                val isTopLevelTab = currentDestination?.let { dest ->
                    dest.hasRoute<FeedTabRoute>() ||
                        dest.hasRoute<LikesTabRoute>() ||
                        dest.hasRoute<ChatsHomeRoute>() ||
                        dest.hasRoute<ProfileTabRoute>()
                } ?: true

                val haptic = LocalHapticFeedback.current
                val navigateTopTab: (Any) -> Unit = { targetRoute ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    navController.navigate(targetRoute) {
                        popUpTo(ChatsHomeRoute) { inclusive = false }
                        launchSingleTop = true
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        bottomBar = {
                            if (isTopLevelTab && !useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    val navColors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                    val isFeed = currentDestination?.hasRoute<FeedTabRoute>() == true
                                    val isLikes = currentDestination?.hasRoute<LikesTabRoute>() == true
                                    val isChats = currentDestination?.hasRoute<ChatsHomeRoute>() == true
                                    val isProfile = currentDestination?.hasRoute<ProfileTabRoute>() == true

                                    NavigationBarItem(
                                        selected = isFeed,
                                        onClick = { navigateTopTab(FeedTabRoute) },
                                        colors = navColors,
                                        icon = {
                                            BouncyNavIcon(
                                                selected = isFeed,
                                                icon = if (isFeed) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                                                contentDescription = "Feed"
                                            )
                                        },
                                        label = { Text("Feed") }
                                    )
                                    NavigationBarItem(
                                        selected = isLikes,
                                        onClick = { navigateTopTab(LikesTabRoute) },
                                        colors = navColors,
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (likesReceivedCount > 0) {
                                                        Badge { Text(likesReceivedCount.toString()) }
                                                    }
                                                }
                                            ) {
                                                BouncyNavIcon(
                                                    selected = isLikes,
                                                    icon = if (isLikes) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                                    contentDescription = "Likes"
                                                )
                                            }
                                        },
                                        label = { Text("Likes") }
                                    )
                                    NavigationBarItem(
                                        selected = isChats,
                                        onClick = { navigateTopTab(ChatsHomeRoute) },
                                        colors = navColors,
                                        icon = {
                                            BouncyNavIcon(
                                                selected = isChats,
                                                icon = if (isChats) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                                contentDescription = "Chats"
                                            )
                                        },
                                        label = { Text("Chats") }
                                    )
                                    NavigationBarItem(
                                        selected = isProfile,
                                        onClick = { navigateTopTab(ProfileTabRoute) },
                                        colors = navColors,
                                        icon = {
                                            BouncyNavIcon(
                                                selected = isProfile,
                                                icon = if (isProfile) Icons.Rounded.Person else Icons.Outlined.Person,
                                                contentDescription = "Profile"
                                            )
                                        },
                                        label = { Text("Profile") }
                                    )
                                }
                            }
                        },
                        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                        ) {
                            if (isTopLevelTab && useNavRail) {
                                val isFeed = currentDestination?.hasRoute<FeedTabRoute>() == true
                                val isLikes = currentDestination?.hasRoute<LikesTabRoute>() == true
                                val isChats = currentDestination?.hasRoute<ChatsHomeRoute>() == true
                                val isProfile = currentDestination?.hasRoute<ProfileTabRoute>() == true
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    NavigationRailItem(
                                        selected = isFeed,
                                        onClick = { navigateTopTab(FeedTabRoute) },
                                        icon = { BouncyNavIcon(isFeed, Icons.Rounded.AutoAwesome, "Feed") },
                                        label = { Text("Feed") }
                                    )
                                    NavigationRailItem(
                                        selected = isLikes,
                                        onClick = { navigateTopTab(LikesTabRoute) },
                                        icon = { BouncyNavIcon(isLikes, Icons.Rounded.Favorite, "Likes") },
                                        label = { Text("Likes") }
                                    )
                                    NavigationRailItem(
                                        selected = isChats,
                                        onClick = { navigateTopTab(ChatsHomeRoute) },
                                        icon = { BouncyNavIcon(isChats, Icons.Rounded.ChatBubble, "Chats") },
                                        label = { Text("Chats") }
                                    )
                                    NavigationRailItem(
                                        selected = isProfile,
                                        onClick = { navigateTopTab(ProfileTabRoute) },
                                        icon = { BouncyNavIcon(isProfile, Icons.Rounded.Person, "Profile") },
                                        label = { Text("Profile") }
                                    )
                                }
                            }

                            val pushEnter = slideInHorizontally(
                                initialOffsetX = { it / 4 },
                                animationSpec = tween(280, easing = FastOutSlowInEasing)
                            ) + fadeIn(tween(240))
                            val pushExit = fadeOut(tween(180)) + scaleOut(
                                targetScale = 0.97f,
                                animationSpec = tween(180)
                            )
                            val popEnter = fadeIn(tween(220)) + scaleIn(
                                initialScale = 0.97f,
                                animationSpec = tween(220)
                            )
                            val popExit = slideOutHorizontally(
                                targetOffsetX = { it / 4 },
                                animationSpec = tween(240, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(180))

                            NavHost(
                                navController = navController,
                                startDestination = ChatsHomeRoute,
                                enterTransition = {
                                    fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                        scaleIn(initialScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing))
                                },
                                exitTransition = { fadeOut(tween(150)) },
                                popEnterTransition = {
                                    fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                        scaleIn(initialScale = 0.97f, animationSpec = tween(220, easing = FastOutSlowInEasing))
                                },
                                popExitTransition = { fadeOut(tween(150)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                composable<PeopleDiscoverRoute> {
                                    PeopleDiscoverScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onOpenUserProfile = { targetUid ->
                                            navController.navigate(UserProfileViewRoute(targetUid))
                                        },
                                        onStartCall = { peer, callType ->
                                            mainViewModel.startCallFromProfile(peer, callType) { newCallId ->
                                                activeCallId = newCallId
                                            }
                                        },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) }
                                    )
                                }

                                composable<FeedTabRoute> {
                                    FeedScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        onOpenUserProfile = { uid ->
                                            navController.navigate(UserProfileViewRoute(uid))
                                        },
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onStartCall = { peer, callType ->
                                            mainViewModel.startCallFromProfile(peer, callType) { newCallId ->
                                                activeCallId = newCallId
                                            }
                                        },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) }
                                    )
                                }

                                composable<LikesTabRoute> {
                                    LikesScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onOpenUserProfile = { uid ->
                                            navController.navigate(UserProfileViewRoute(uid))
                                        },
                                        onStartCall = { peer, callType ->
                                            mainViewModel.startCallFromProfile(peer, callType) { newCallId ->
                                                activeCallId = newCallId
                                            }
                                        },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) }
                                    )
                                }

                                composable<ChatsHomeRoute> {
                                    ChatsListScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onOpenDiscover = { navigateTopTab(FeedTabRoute) },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) },
                                        onOpenProfile = { navigateTopTab(ProfileTabRoute) }
                                    )
                                }

                                composable<ProfileTabRoute> {
                                    ProfileDashboardScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        onOpenEditProfile = { initialTab ->
                                            navController.navigate(EditProfileRoute(initialTab))
                                        },
                                        onOpenSettings = {
                                            navController.navigate(SettingsRoute)
                                        },
                                        onOpenUserProfile = { uid ->
                                            navController.navigate(UserProfileViewRoute(uid))
                                        }
                                    )
                                }

                                composable<EditProfileRoute>(
                                    enterTransition = { pushEnter },
                                    exitTransition = { pushExit },
                                    popEnterTransition = { popEnter },
                                    popExitTransition = { popExit }
                                ) { entry ->
                                    val route = entry.toRoute<EditProfileRoute>()
                                    EditProfileTabbedScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        initialTab = route.initialTab,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<SettingsRoute>(
                                    enterTransition = { pushEnter },
                                    exitTransition = { pushExit },
                                    popEnterTransition = { popEnter },
                                    popExitTransition = { popExit }
                                ) {
                                    SettingsScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        appPreferences = appPrefs,
                                        preferencesRepository = preferencesRepository,
                                        onEditProfile = {
                                            navController.navigate(EditProfileRoute(0))
                                        },
                                        onSignOut = performSignOut,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable<ChatDetailRoute>(
                                    enterTransition = { pushEnter },
                                    exitTransition = { pushExit },
                                    popEnterTransition = { popEnter },
                                    popExitTransition = { popExit }
                                ) { entry ->
                                    val route = entry.toRoute<ChatDetailRoute>()
                                    val detailViewModel: ChatDetailViewModel = viewModel(
                                        key = "${currentUserId}_${route.conversationId}",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val databaseId = app.getString(R.string.firestore_database_id)
                                                val db = FirebaseFirestore.getInstance(databaseId)
                                                ChatDetailViewModel(
                                                    chatRepository = ChatRepository(db),
                                                    authRepository = AuthRepository(db),
                                                    storageRepository = StorageRepository(),
                                                    conversationId = route.conversationId,
                                                    currentUserId = currentUserId,
                                                    preferencesRepository = ThemePreferencesRepository(app.applicationContext),
                                                    appContext = app.applicationContext
                                                )
                                            }
                                        }
                                    )
                                    ChatDetailScreen(
                                        viewModel = detailViewModel,
                                        currentUser = profile,
                                        conversationId = route.conversationId,
                                        appPreferences = appPrefs,
                                        peerProfiles = peerProfiles,
                                        onSelectChatTheme = { theme ->
                                            scope.launch {
                                                preferencesRepository.setConversationChatTheme(route.conversationId, theme)
                                            }
                                        },
                                        onBack = { navController.popBackStack() },
                                        onOpenGroupInfo = { cid -> navController.navigate(GroupInfoRoute(cid)) },
                                        onOpenUserProfile = { uid -> navController.navigate(UserProfileViewRoute(uid)) },
                                        onStartCall = { peer, callType ->
                                            mainViewModel.startCallWithPeer(
                                                conversationId = route.conversationId,
                                                peer = peer,
                                                callType = callType
                                            ) { newCallId ->
                                                activeCallId = newCallId
                                            }
                                        },
                                        onStartGroupCall = { conversation, callType ->
                                            mainViewModel.startGroupCall(
                                                conversation = conversation,
                                                callType = callType
                                            ) { newCallId ->
                                                activeCallId = newCallId
                                            }
                                        }
                                    )
                                }

                                composable<CreateGroupRoute>(
                                    enterTransition = { pushEnter },
                                    exitTransition = { pushExit },
                                    popEnterTransition = { popEnter },
                                    popExitTransition = { popExit }
                                ) {
                                    CreateGroupScreen(
                                        viewModel = mainViewModel,
                                        onBack = { navController.popBackStack() },
                                        onGroupCreated = { cid ->
                                            navController.popBackStack()
                                            navController.navigate(ChatDetailRoute(cid))
                                        }
                                    )
                                }

                                composable<GroupInfoRoute>(
                                    enterTransition = { pushEnter },
                                    exitTransition = { pushExit },
                                    popEnterTransition = { popEnter },
                                    popExitTransition = { popExit }
                                ) { entry ->
                                    val route = entry.toRoute<GroupInfoRoute>()
                                    val detailViewModel: ChatDetailViewModel = viewModel(
                                        key = "${currentUserId}_${route.conversationId}_info",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val databaseId = app.getString(R.string.firestore_database_id)
                                                val db = FirebaseFirestore.getInstance(databaseId)
                                                ChatDetailViewModel(
                                                    chatRepository = ChatRepository(db),
                                                    authRepository = AuthRepository(db),
                                                    storageRepository = StorageRepository(),
                                                    conversationId = route.conversationId,
                                                    currentUserId = currentUserId,
                                                    preferencesRepository = ThemePreferencesRepository(app.applicationContext)
                                                )
                                            }
                                        }
                                    )
                                    GroupInfoScreen(
                                        detailViewModel = detailViewModel,
                                        mainViewModel = mainViewModel,
                                        onBack = { navController.popBackStack() },
                                        onLeftGroup = {
                                            navController.popBackStack(ChatsHomeRoute, inclusive = false)
                                        }
                                    )
                                }

                                composable<UserProfileViewRoute>(
                                    enterTransition = { pushEnter },
                                    exitTransition = { pushExit },
                                    popEnterTransition = { popEnter },
                                    popExitTransition = { popExit }
                                ) { entry ->
                                    val route = entry.toRoute<UserProfileViewRoute>()
                                    val chatRepository = remember { ChatRepository(context) }
                                    UserProfileViewScreen(
                                        userId = route.userId,
                                        chatRepository = chatRepository,
                                        mainViewModel = mainViewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onStartVoiceCall = { peer ->
                                            mainViewModel.startCallFromProfile(peer, CallType.VOICE) { newCallId ->
                                                activeCallId = newCallId
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Incoming Call Ringing Banner Overlay
                    val ringingIncoming = if (activeCallId == null) incomingCalls.firstOrNull() else null
                    val ringEngine = remember(context) { VoiceCallEngine(context.applicationContext, callRepository) }
                    DisposableEffect(ringingIncoming?.id) {
                        if (ringingIncoming != null) {
                            ringEngine.startIncomingRingtone()
                        } else {
                            ringEngine.stopTones()
                        }
                        onDispose {
                            ringEngine.stopTones()
                        }
                    }

                    Box(modifier = Modifier.align(Alignment.TopCenter)) {
                        IncomingCallBannerOverlay(
                            incomingCall = ringingIncoming,
                            onAccept = { call ->
                                ringEngine.stopTones()
                                mainViewModel.acceptIncomingCall(call.id) {
                                    activeCallId = call.id
                                }
                            },
                            onDecline = { call ->
                                ringEngine.stopAll()
                                mainViewModel.declineIncomingCall(call.id)
                            }
                        )
                    }

                    // Full-Screen Dynamic Voice / Video Call Overlay
                    val currentCallId = activeCallId
                    if (currentCallId != null) {
                        BackHandler {
                            scope.launch { callRepository.endCall(currentCallId) }
                        }
                        ActiveCallScreen(
                            callId = currentCallId,
                            currentUserId = currentUserId,
                            callRepository = callRepository,
                            memberProfiles = peerProfiles,
                            isInPipMode = isInPipMode,
                            onEnterPip = onEnterPip,
                            onCallClosed = { summary, conversationId ->
                                activeCallId = null
                                if (!summary.isNullOrBlank() && !conversationId.isNullOrBlank()) {
                                    mainViewModel.logCallSummary(conversationId, summary)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BouncyNavIcon(
    selected: Boolean,
    icon: ImageVector,
    contentDescription: String,
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_icon_scale"
    )
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    )
}

