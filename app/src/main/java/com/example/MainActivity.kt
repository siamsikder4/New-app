package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.repository.StorageRepository
import com.example.data.repository.StoryRepository
import com.example.media.VoiceCallEngine
import com.example.notifications.MessageNotificationTracker
import com.example.notifications.MessageSyncService
import com.example.notifications.SiamChatMessagingService
import com.example.ui.components.ErrorScreenState
import com.example.ui.components.LoadingScreenState
import com.example.ui.navigation.ChatDetailRoute
import com.example.ui.navigation.ChatsHomeRoute
import com.example.ui.navigation.CreateGroupRoute
import com.example.ui.navigation.GroupInfoRoute
import com.example.ui.navigation.PeopleDiscoverRoute
import com.example.ui.navigation.ProfileSettingsRoute
import com.example.ui.navigation.UserProfileViewRoute
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.CreateGroupScreen
import com.example.ui.screens.GroupInfoScreen
import com.example.ui.screens.IncomingCallBannerOverlay
import com.example.ui.screens.PeopleDiscoverScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UserProfileViewScreen
import com.example.ui.theme.SiamChatTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var deepLinkConversationId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching { SiamChatMessagingService.createNotificationChannels(applicationContext) }
        deepLinkConversationId = intent?.getStringExtra(SiamChatMessagingService.EXTRA_CONVERSATION_ID)

        setContent {
            val context = LocalContext.current
            val themeRepo = remember { ThemePreferencesRepository(applicationContext) }
            val appPrefs by themeRepo.preferences.collectAsStateWithLifecycle(initialValue = AppPreferences())

            SiamChatTheme(themeMode = appPrefs.themeMode) {
                val firebaseReady = remember { ensureFirebaseInitialized(context) }
                if (!firebaseReady) {
                    FirebaseConfigMissingScreen()
                } else {
                    AppNavigation(
                        appPrefs = appPrefs,
                        preferencesRepository = themeRepo,
                        pendingConversationId = deepLinkConversationId,
                        onConsumedPendingConversation = { deepLinkConversationId = null }
                    )
                }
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
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedSiamChatApp(
                currentUserId = uid,
                appPrefs = appPrefs,
                preferencesRepository = preferencesRepository,
                pendingConversationId = pendingConversationId,
                onConsumedPendingConversation = onConsumedPendingConversation,
                onSignedOut = { currentUser = auth.currentUser }
            )
        }
    }
}

@Composable
private fun AuthenticatedSiamChatApp(
    currentUserId: String,
    appPrefs: AppPreferences,
    preferencesRepository: ThemePreferencesRepository,
    pendingConversationId: String?,
    onConsumedPendingConversation: () -> Unit,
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
                )
            }
        }
    )

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && appPrefs.backgroundAlertsEnabled) {
            MessageSyncService.start(context)
        }
    }

    LaunchedEffect(currentUserId, appPrefs.hasPromptedNotificationPermission) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !MessageNotificationTracker.hasPostNotificationPermission(context) &&
            !appPrefs.hasPromptedNotificationPermission
        ) {
            preferencesRepository.markNotificationPermissionPrompted()
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(currentUserId, appPrefs.backgroundAlertsEnabled) {
        if (appPrefs.backgroundAlertsEnabled && MessageNotificationTracker.hasPostNotificationPermission(context)) {
            MessageSyncService.start(context)
        } else {
            MessageSyncService.stop(context)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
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

    val performSignOut: () -> Unit = {
        MessageNotificationTracker.setActiveConversationId(null)
        MessageSyncService.stop(context)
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
    val incomingCalls by mainViewModel.incomingCalls.collectAsStateWithLifecycle()
    var activeCallId by remember { mutableStateOf<String?>(null) }
    var showEditProfile by remember { mutableStateOf(false) }

    when (val state = profileState) {
        is UiState.Loading -> LoadingScreenState("Loading SiamChat profile...")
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
            } else if (showEditProfile) {
                ProfileSetupScreen(
                    viewModel = mainViewModel,
                    existingProfile = profile,
                    isOnboarding = false,
                    onSaved = { showEditProfile = false },
                    onBack = { showEditProfile = false }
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
                    dest.hasRoute<ChatsHomeRoute>() ||
                        dest.hasRoute<PeopleDiscoverRoute>() ||
                        dest.hasRoute<ProfileSettingsRoute>()
                } ?: true

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        bottomBar = {
                            if (isTopLevelTab && !useNavRail) {
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = currentDestination?.hasRoute<ChatsHomeRoute>() == true,
                                        onClick = {
                                            navController.navigate(ChatsHomeRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                if (currentDestination?.hasRoute<ChatsHomeRoute>() == true) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                                contentDescription = "Chats"
                                            )
                                        },
                                        label = { Text("Chats") }
                                    )
                                    NavigationBarItem(
                                        selected = currentDestination?.hasRoute<PeopleDiscoverRoute>() == true,
                                        onClick = {
                                            navController.navigate(PeopleDiscoverRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                if (currentDestination?.hasRoute<PeopleDiscoverRoute>() == true) Icons.Rounded.People else Icons.Outlined.PeopleOutline,
                                                contentDescription = "Discover"
                                            )
                                        },
                                        label = { Text("Discover") }
                                    )
                                    NavigationBarItem(
                                        selected = currentDestination?.hasRoute<ProfileSettingsRoute>() == true,
                                        onClick = {
                                            navController.navigate(ProfileSettingsRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                if (currentDestination?.hasRoute<ProfileSettingsRoute>() == true) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                                contentDescription = "Settings"
                                            )
                                        },
                                        label = { Text("Settings") }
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
                                NavigationRail {
                                    NavigationRailItem(
                                        selected = currentDestination?.hasRoute<ChatsHomeRoute>() == true,
                                        onClick = {
                                            navController.navigate(ChatsHomeRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Rounded.ChatBubble, contentDescription = "Chats") },
                                        label = { Text("Chats") }
                                    )
                                    NavigationRailItem(
                                        selected = currentDestination?.hasRoute<PeopleDiscoverRoute>() == true,
                                        onClick = {
                                            navController.navigate(PeopleDiscoverRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Rounded.People, contentDescription = "Discover") },
                                        label = { Text("Discover") }
                                    )
                                    NavigationRailItem(
                                        selected = currentDestination?.hasRoute<ProfileSettingsRoute>() == true,
                                        onClick = {
                                            navController.navigate(ProfileSettingsRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                                        label = { Text("Settings") }
                                    )
                                }
                            }

                            NavHost(
                                navController = navController,
                                startDestination = ChatsHomeRoute,
                                modifier = Modifier.weight(1f)
                            ) {
                                composable<ChatsHomeRoute> {
                                    ChatsListScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onOpenDiscover = {
                                            navController.navigate(PeopleDiscoverRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) },
                                        onOpenSettings = {
                                            navController.navigate(ProfileSettingsRoute) {
                                                popUpTo(ChatsHomeRoute) { inclusive = false }
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                composable<PeopleDiscoverRoute> {
                                    PeopleDiscoverScreen(
                                        viewModel = mainViewModel,
                                        onOpenConversation = { cid ->
                                            navController.navigate(ChatDetailRoute(cid))
                                        },
                                        onOpenUserProfile = { targetUid ->
                                            navController.navigate(UserProfileViewRoute(targetUid))
                                        },
                                        onCreateGroup = { navController.navigate(CreateGroupRoute) }
                                    )
                                }

                                composable<ProfileSettingsRoute> {
                                    SettingsScreen(
                                        viewModel = mainViewModel,
                                        currentUser = profile,
                                        appPreferences = appPrefs,
                                        preferencesRepository = preferencesRepository,
                                        onEditProfile = { showEditProfile = true },
                                        onSignOut = performSignOut
                                    )
                                }

                                composable<ChatDetailRoute> { entry ->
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
                                                    preferencesRepository = ThemePreferencesRepository(app.applicationContext)
                                                )
                                            }
                                        }
                                    )
                                    ChatDetailScreen(
                                        viewModel = detailViewModel,
                                        currentUser = profile,
                                        appPreferences = appPrefs,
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
                                        }
                                    )
                                }

                                composable<CreateGroupRoute> {
                                    CreateGroupScreen(
                                        viewModel = mainViewModel,
                                        onBack = { navController.popBackStack() },
                                        onGroupCreated = { cid ->
                                            navController.popBackStack()
                                            navController.navigate(ChatDetailRoute(cid))
                                        }
                                    )
                                }

                                composable<GroupInfoRoute> { entry ->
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

                                composable<UserProfileViewRoute> { entry ->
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
                            ringEngine.stopAll()
                        }
                        onDispose {
                            ringEngine.stopAll()
                        }
                    }

                    Box(modifier = Modifier.align(Alignment.TopCenter)) {
                        IncomingCallBannerOverlay(
                            incomingCall = ringingIncoming,
                            onAccept = { call ->
                                ringEngine.stopAll()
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
