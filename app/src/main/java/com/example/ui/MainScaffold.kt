package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import com.example.R
import com.example.core.AppUpdateChecker
import com.example.core.AppUpdateInfo
import com.example.core.LoopinNotificationManager
import com.example.core.NotificationPreferences
import com.example.core.NotificationSettings
import com.example.core.UiState
import com.example.core.signOutUser
import com.example.data.CircleMember
import com.example.data.CircleRepository
import com.example.data.InstagramReelClient
import com.example.data.MemberStatus
import com.example.ui.components.LiquidGlassNavBar
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.IgOrange
import com.example.ui.theme.IgPink
import com.example.ui.theme.IgPurple
import com.example.ui.theme.IgYellow
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    SNAPS("Snaps", Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_tab_snaps"),
    REELS("Reels", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, "nav_tab_reels"),
    CHAT("Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_tab_chat"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profile"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppHost(
    currentUserId: String,
    displayName: String,
    currentTheme: AppThemeOption,
    onSelectTheme: (AppThemeOption) -> Unit,
    sharedText: String? = null,
    onConsumeSharedText: () -> Unit = {},
    openTabTarget: String? = null,
    onConsumeOpenTabTarget: () -> Unit = {},
    onReelsActiveChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: MainAppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainAppViewModel(
                    repository = CircleRepository(db),
                    currentUserId = currentUserId,
                    currentUserDisplayName = displayName,
                )
            }
        }
    )

    val circlesState by vm.circlesState.collectAsStateWithLifecycle()
    val memberships by vm.membershipsState.collectAsStateWithLifecycle()
    val activeCircle by vm.activeCircle.collectAsStateWithLifecycle()
    val activeGroupKey by vm.activeGroupKey.collectAsStateWithLifecycle()
    val deviceFingerprint by vm.deviceFingerprint.collectAsStateWithLifecycle()
    val membersState by vm.membersState.collectAsStateWithLifecycle()
    val inviteCodeDoc by vm.inviteCodeDoc.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val postsState by vm.postsState.collectAsStateWithLifecycle()
    val commentsState by vm.commentsState.collectAsStateWithLifecycle()
    val selectedPostForComments by vm.selectedPostForComments.collectAsStateWithLifecycle()
    val reelsState by vm.reelsState.collectAsStateWithLifecycle()
    val reelCommentsState by vm.reelCommentsState.collectAsStateWithLifecycle()
    val selectedReelForComments by vm.selectedReelForComments.collectAsStateWithLifecycle()
    val activeReelForPlayer by vm.activeReelForPlayer.collectAsStateWithLifecycle()
    val activeSnaps by vm.activeSnapsList.collectAsStateWithLifecycle()
    val snapsLoadedForCircleId by vm.snapsLoadedForCircleId.collectAsStateWithLifecycle()
    val snapGroups by vm.snapGroupsState.collectAsStateWithLifecycle()
    val activeSnapAuthorId by vm.activeSnapGroupAuthorId.collectAsStateWithLifecycle()
    val showCircleSwitcher by vm.showCircleSwitcher.collectAsStateWithLifecycle()
    val effectiveDisplayName by vm.effectiveDisplayName.collectAsStateWithLifecycle()
    val effectiveAvatarBase64 by vm.effectiveAvatarBase64.collectAsStateWithLifecycle()
    val effectiveBio by vm.effectiveBio.collectAsStateWithLifecycle()
    val appUpdateConfig by vm.appUpdateConfig.collectAsStateWithLifecycle()
    val availableUpdate by vm.availableUpdate.collectAsStateWithLifecycle()
    val showUpdateDialog by vm.showUpdateDialog.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val membersById = remember(membersState) {
        (membersState as? UiState.Success)?.data?.associateBy { it.userId }.orEmpty()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.SNAPS) }
    var showShareReelDialog by remember { mutableStateOf(false) }
    var prefilledReelUrl by remember { mutableStateOf("") }
    var showCreateSnapDialog by rememberSaveable { mutableStateOf(false) }
    var showThemePickerSheet by remember { mutableStateOf(false) }
    var showNotificationSettingsSheet by remember { mutableStateOf(false) }
    var showAdminPanelSheet by remember { mutableStateOf(false) }
    var viewedMemberProfile by remember { mutableStateOf<CircleMember?>(null) }

    val notificationSettings by NotificationPreferences.observeSettings(context)
        .collectAsStateWithLifecycle(initialValue = NotificationSettings())

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !LoopinNotificationManager.hasPostNotificationPermission(context)
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(notificationSettings.soundVersion) {
        LoopinNotificationManager.ensureChannel(context, notificationSettings)
    }

    LaunchedEffect(appUpdateConfig) {
        vm.checkForAppUpdates(userInitiated = false)
    }

    LaunchedEffect(openTabTarget) {
        val target = openTabTarget ?: return@LaunchedEffect
        when (target) {
            LoopinNotificationManager.TAB_SNAPS -> currentTab = AppTab.SNAPS
            LoopinNotificationManager.TAB_REELS -> currentTab = AppTab.REELS
            LoopinNotificationManager.TAB_CHAT -> currentTab = AppTab.CHAT
        }
        onConsumeOpenTabTarget()
    }

    // Baseline-tracked real-time notifications showing only sender name + avatar photo
    var snapBaselineCircleId by remember { mutableStateOf<String?>(null) }
    val seenSnapIds = remember { mutableSetOf<String>() }
    LaunchedEffect(activeCircle?.id, snapsLoadedForCircleId, activeSnaps) {
        val circleId = activeCircle?.id ?: return@LaunchedEffect
        if (snapsLoadedForCircleId != circleId) return@LaunchedEffect
        if (snapBaselineCircleId != circleId) {
            snapBaselineCircleId = circleId
            seenSnapIds.clear()
            activeSnaps.forEach { seenSnapIds.add(it.id) }
            return@LaunchedEffect
        }
        val newSnaps = activeSnaps.filter { it.id !in seenSnapIds }
        activeSnaps.forEach { seenSnapIds.add(it.id) }
        newSnaps
            .filter { it.authorId != currentUserId }
            .forEach { snap ->
                val sender = membersById[snap.authorId]
                LoopinNotificationManager.showSnapNotification(
                    context = context,
                    settings = notificationSettings,
                    senderName = sender?.displayName?.takeIf { it.isNotBlank() } ?: snap.authorName,
                    senderAvatarBase64 = sender?.avatarBase64,
                    snapId = snap.id,
                )
            }
    }

    var reelBaselineCircleId by remember { mutableStateOf<String?>(null) }
    val seenReelIds = remember { mutableSetOf<String>() }
    LaunchedEffect(activeCircle?.id, reelsState) {
        val circleId = activeCircle?.id ?: return@LaunchedEffect
        val list = (reelsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (reelBaselineCircleId != circleId) {
            reelBaselineCircleId = circleId
            seenReelIds.clear()
            list.forEach { seenReelIds.add(it.id) }
            return@LaunchedEffect
        }
        val newReels = list.filter { it.id !in seenReelIds }
        list.forEach { seenReelIds.add(it.id) }
        newReels
            .filter { it.sharedByUid != currentUserId }
            .forEach { reel ->
                val sender = membersById[reel.sharedByUid]
                LoopinNotificationManager.showReelNotification(
                    context = context,
                    settings = notificationSettings,
                    senderName = sender?.displayName?.takeIf { it.isNotBlank() } ?: reel.sharedByName,
                    senderAvatarBase64 = sender?.avatarBase64,
                    reelId = reel.id,
                )
            }
    }

    var chatBaselineCircleId by remember { mutableStateOf<String?>(null) }
    val seenChatIds = remember { mutableSetOf<String>() }
    LaunchedEffect(activeCircle?.id, messagesState) {
        val circleId = activeCircle?.id ?: return@LaunchedEffect
        val list = (messagesState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (chatBaselineCircleId != circleId) {
            chatBaselineCircleId = circleId
            seenChatIds.clear()
            list.forEach { seenChatIds.add(it.id) }
            return@LaunchedEffect
        }
        val newMsgs = list.filter { it.id !in seenChatIds }
        list.forEach { seenChatIds.add(it.id) }
        newMsgs
            .filter { it.senderId != currentUserId && !it.isDeleted }
            .forEach { msg ->
                val sender = membersById[msg.senderId]
                LoopinNotificationManager.showChatNotification(
                    context = context,
                    settings = notificationSettings,
                    senderName = sender?.displayName?.takeIf { it.isNotBlank() } ?: msg.senderName,
                    senderAvatarBase64 = sender?.avatarBase64,
                    messageId = msg.id,
                )
            }
    }

    LaunchedEffect(currentTab, activeReelForPlayer) {
        onReelsActiveChanged(currentTab == AppTab.REELS || activeReelForPlayer != null)
    }

    LaunchedEffect(sharedText, activeCircle?.id) {
        val incoming = sharedText ?: return@LaunchedEffect
        if (activeCircle == null) return@LaunchedEffect
        val parsed = InstagramReelClient.extractReelUrlFromSharedText(incoming)
        onConsumeSharedText()
        if (parsed != null) {
            vm.openCircleSwitcher(false)
            currentTab = AppTab.REELS
            prefilledReelUrl = parsed.canonicalUrl
            showShareReelDialog = true
        } else {
            snackbarHostState.showSnackbar("Share an Instagram Reel link to post it in the Reels tab.")
        }
    }

    val handleSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onCleanup = { vm.clearSessionKeys() },
        )
    }

    BackHandler(enabled = showCircleSwitcher || currentTab != AppTab.SNAPS) {
        if (showCircleSwitcher) {
            vm.openCircleSwitcher(false)
        } else {
            currentTab = AppTab.SNAPS
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    when {
        circlesState is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        activeCircle == null || showCircleSwitcher -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    CircleGateScreen(
                        displayName = effectiveDisplayName,
                        canCreateCircles = vm.isAppCreator,
                        existingCircles = (circlesState as? UiState.Success)?.data.orEmpty(),
                        memberships = memberships,
                        deviceFingerprint = deviceFingerprint,
                        isBusy = isBusy,
                        onCreateCircle = { name, desc -> vm.createCircle(name, desc) },
                        onJoinWithCode = { code -> vm.joinWithInviteCode(code) },
                        onSelectCircle = { id -> vm.selectCircle(id) },
                        onDismiss = if (activeCircle != null) {
                            { vm.openCircleSwitcher(false) }
                        } else null,
                        onSignOut = handleSignOut,
                    )
                }
            }
        }

        else -> {
            val circle = activeCircle!!
            val pendingCount = remember(membersState, circle.adminUid, currentUserId) {
                if (circle.adminUid != currentUserId) 0
                else (membersState as? UiState.Success)?.data?.count { it.parsedStatus == MemberStatus.PENDING } ?: 0
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                var isImmersiveReelsActive by remember { mutableStateOf(false) }
                val hideNavChrome = currentTab == AppTab.REELS && isImmersiveReelsActive

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail && !hideNavChrome) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        TabIconWithBadge(
                                            tab = tab,
                                            selected = selected,
                                            pendingCount = pendingCount,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            if (currentTab != AppTab.PROFILE && currentTab != AppTab.REELS) {
                                TopAppBar(
                                    title = {
                                        Column {
                                            if (currentTab == AppTab.SNAPS) {
                                                Text(
                                                    text = "Loopin",
                                                    style = MaterialTheme.typography.headlineSmall.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                        brush = Brush.linearGradient(
                                                            colors = listOf(
                                                                MaterialTheme.colorScheme.primary,
                                                                MaterialTheme.colorScheme.tertiary,
                                                                MaterialTheme.colorScheme.secondary,
                                                            )
                                                        ),
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            } else {
                                                Text(
                                                    text = when (currentTab) {
                                                        AppTab.REELS -> "Reels"
                                                        else -> circle.name
                                                    },
                                                    style = MaterialTheme.typography.titleLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = "${circle.name} · ${circle.memberUids.size} members",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    },
                                    actions = {
                                        if (currentTab == AppTab.REELS) {
                                            IconButton(
                                                onClick = { openPersonalInstagram(context) },
                                                modifier = Modifier.testTag("top_bar_open_instagram_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                    contentDescription = "Open my Instagram",
                                                )
                                            }
                                        }
                                        if (vm.isAppCreator) {
                                            IconButton(
                                                onClick = { showAdminPanelSheet = true },
                                                modifier = Modifier.testTag("top_bar_admin_panel_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AdminPanelSettings,
                                                    contentDescription = "Open Admin Panel",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { showCreateSnapDialog = true },
                                            modifier = Modifier.testTag("top_bar_add_snap_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CameraAlt,
                                                contentDescription = "Send a 24h Snap",
                                            )
                                        }
                                        IconButton(
                                            onClick = { showNotificationSettingsSheet = true },
                                            modifier = Modifier.testTag("top_bar_notifications_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.NotificationsActive,
                                                contentDescription = "Notification sound settings",
                                            )
                                        }
                                        IconButton(
                                            onClick = { showThemePickerSheet = true },
                                            modifier = Modifier.testTag("top_bar_theme_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Palette,
                                                contentDescription = "Change theme",
                                            )
                                        }
                                        IconButton(
                                            onClick = { vm.openCircleSwitcher(true) },
                                            modifier = Modifier.testTag("open_circle_switcher_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SwapHoriz,
                                                contentDescription = "Switch circle",
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background,
                                    ),
                                )
                            }
                        },
                        floatingActionButton = {
                            when (currentTab) {
                                AppTab.SNAPS -> {
                                    ExtendedFloatingActionButton(
                                        onClick = { showCreateSnapDialog = true },
                                        icon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
                                        text = { Text("Snap") },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("fab_new_snap"),
                                    )
                                }
                                AppTab.REELS -> {
                                    val hasReels = (reelsState as? UiState.Success)?.data?.isNotEmpty() == true
                                    if (!hasReels && !hideNavChrome) {
                                        ExtendedFloatingActionButton(
                                            onClick = { showShareReelDialog = true },
                                            icon = { Icon(Icons.Filled.AddLink, contentDescription = null) },
                                            text = { Text("Share Reel") },
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.testTag("fab_share_reel"),
                                        )
                                    }
                                }
                                else -> {}
                            }
                        },
                        bottomBar = {
                            if (!useNavRail && !hideNavChrome) {
                                LiquidGlassNavBar(
                                    currentTab = currentTab,
                                    pendingCount = pendingCount,
                                    onSelectTab = { currentTab = it },
                                )
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .then(
                                    if (currentTab == AppTab.PROFILE) {
                                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                                    } else Modifier
                                )
                        ) {
                            when (currentTab) {
                                AppTab.SNAPS -> SnapsScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    currentUserDisplayName = effectiveDisplayName,
                                    currentUserAvatarBase64 = effectiveAvatarBase64,
                                    membersById = membersById,
                                    snapGroups = snapGroups,
                                    activeSnaps = activeSnaps,
                                    onAddSnap = { showCreateSnapDialog = true },
                                    onOpenSnapGroup = { vm.openSnapGroup(it.authorId) },
                                    onDeleteSnap = { vm.deleteSnap(it) },
                                )
                                AppTab.REELS -> ReelsScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    isAppCreator = vm.isAppCreator,
                                    canWatchReels = membersById[currentUserId]?.canWatchReels ?: true,
                                    membersById = membersById,
                                    reelsState = reelsState,
                                    commentsState = reelCommentsState,
                                    selectedReelForComments = selectedReelForComments,
                                    showShareDialog = showShareReelDialog,
                                    initialShareUrl = prefilledReelUrl,
                                    isBusy = isBusy,
                                    onOpenShareDialog = {
                                        prefilledReelUrl = ""
                                        showShareReelDialog = true
                                    },
                                    onOpenShareDialogWithUrl = { detectedUrl ->
                                        prefilledReelUrl = detectedUrl
                                        showShareReelDialog = true
                                    },
                                    onDismissShareDialog = {
                                        showShareReelDialog = false
                                        prefilledReelUrl = ""
                                    },
                                    onShareReel = { url, note, toChat, broadcastLive ->
                                        vm.shareInstagramReel(url, note, toChat, broadcastLive)
                                    },
                                    onToggleLike = { vm.toggleReelLike(it) },
                                    onDeleteReel = { vm.deleteReel(it) },
                                    onOpenComments = { vm.openReelComments(it) },
                                    onAddComment = { reelId, text -> vm.addReelComment(reelId, text) },
                                    onDeleteComment = { reelId, commentId -> vm.deleteReelComment(reelId, commentId) },
                                    onBroadcastReel = { vm.broadcastReelToAll(it) },
                                    onStopBroadcast = { vm.stopBroadcastReel() },
                                    onOpenMemberProfile = { viewedMemberProfile = it },
                                    onImmersiveChanged = { isImmersiveReelsActive = it },
                                    onBackToFeed = { currentTab = AppTab.SNAPS },
                                )
                                AppTab.CHAT -> ChatScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    currentUserDisplayName = effectiveDisplayName,
                                    currentUserAvatarBase64 = effectiveAvatarBase64,
                                    membersById = membersById,
                                    isKeyUnlocked = activeGroupKey != null,
                                    messagesState = messagesState,
                                    onSendMessage = { vm.sendMessage(it) },
                                    onDeleteMessage = { vm.deleteMessage(it) },
                                    onOpenReelUrl = { vm.openReelByUrl(it) },
                                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                )
                                AppTab.PROFILE -> ProfileScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    isAppCreator = vm.isAppCreator,
                                    displayName = effectiveDisplayName,
                                    bio = effectiveBio,
                                    avatarBase64 = effectiveAvatarBase64,
                                    currentTheme = currentTheme,
                                    deviceFingerprint = deviceFingerprint,
                                    inviteCodeDoc = inviteCodeDoc,
                                    membersState = membersState,
                                    postsState = postsState,
                                    activeSnaps = activeSnaps,
                                    isBusy = isBusy,
                                    onUpdateProfile = { name, bio, avatar, clear ->
                                        vm.updateMyProfile(name, bio, avatar, clear)
                                    },
                                    onDeletePost = { vm.deletePost(it) },
                                    onOpenPostComments = { vm.openComments(it) },
                                    onDeleteSnap = { vm.deleteSnap(it) },
                                    onAddSnap = { showCreateSnapDialog = true },
                                    onApproveMember = { vm.approveMember(it) },
                                    onRemoveMember = { vm.removeOrDeclineMember(it) },
                                    onRotateCode = { vm.rotateInviteCode() },
                                    onToggleInviteActive = { vm.toggleInviteActive(it) },
                                    notificationSoundLabel = notificationSettings.soundLabel,
                                    availableUpdate = availableUpdate,
                                    onCheckForUpdates = { vm.checkForAppUpdates(userInitiated = true) },
                                    onOpenNotificationSettings = { showNotificationSettingsSheet = true },
                                    onOpenThemePicker = { showThemePickerSheet = true },
                                    onOpenCircleSwitcher = { vm.openCircleSwitcher(true) },
                                    onOpenMemberProfile = { viewedMemberProfile = it },
                                    onOpenAdminPanel = { if (vm.isAppCreator) showAdminPanelSheet = true },
                                    onSignOut = handleSignOut,
                                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeReelForPlayer != null) {
        ReelPlayerDialog(
            reel = activeReelForPlayer!!,
            onDismiss = { vm.openReelPlayer(null) },
        )
    }

    if (showCreateSnapDialog) {
        InAppSnapCameraDialog(
            isBusy = isBusy,
            onDismiss = { showCreateSnapDialog = false },
            onSendSnap = { imageBase64, caption, mediaType, videoBase64 ->
                vm.createSnap(
                    imageBase64 = imageBase64,
                    caption = caption,
                    mediaType = mediaType,
                    videoBase64 = videoBase64,
                )
            },
        )
    }
    }

    val activeSnapGroup = remember(activeSnapAuthorId, snapGroups) {
        activeSnapAuthorId?.let { id -> snapGroups.firstOrNull { it.authorId == id } }
    }
    if (activeSnapGroup != null) {
        val snapAuthorMember = membersById[activeSnapGroup.authorId]
        SnapViewerDialog(
            group = activeSnapGroup,
            currentUserId = currentUserId,
            isAdmin = activeCircle?.adminUid == currentUserId,
            authorDisplayName = snapAuthorMember?.displayName ?: activeSnapGroup.authorName,
            authorAvatarBase64 = snapAuthorMember?.avatarBase64,
            onDismiss = { vm.openSnapGroup(null) },
            onViewed = { snapId -> vm.markSnapViewed(snapId) },
            onDelete = { snapId -> vm.deleteSnap(snapId) },
            onReply = { snap, replyText -> vm.replyToSnap(snap, replyText) },
        )
    }

    if (viewedMemberProfile != null) {
        val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
        MemberProfileSheet(
            member = viewedMemberProfile!!,
            totalMembers = activeCircle?.memberUids?.size ?: membersById.size,
            posts = allPosts,
            snaps = activeSnaps,
            onDismiss = { viewedMemberProfile = null },
        )
    }

    if (showThemePickerSheet) {
        ThemePickerSheet(
            currentTheme = currentTheme,
            onSelectTheme = onSelectTheme,
            onDismiss = { showThemePickerSheet = false },
        )
    }

    if (showNotificationSettingsSheet) {
        NotificationSettingsSheet(
            settings = notificationSettings,
            currentUserName = effectiveDisplayName,
            currentUserAvatarBase64 = effectiveAvatarBase64,
            onToggleSnaps = { enabled ->
                scope.launch { NotificationPreferences.setSnapsEnabled(context, enabled) }
            },
            onToggleReels = { enabled ->
                scope.launch { NotificationPreferences.setReelsEnabled(context, enabled) }
            },
            onSelectSound = { uriStr, label ->
                scope.launch { NotificationPreferences.setSound(context, uriStr, label) }
            },
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { showNotificationSettingsSheet = false },
        )
    }

    if (showAdminPanelSheet && vm.isAppCreator && activeCircle != null) {
        val circle = activeCircle!!
        AdminPanelSheet(
            circle = circle,
            currentUserId = currentUserId,
            inviteActive = inviteCodeDoc?.active ?: true,
            members = (membersState as? UiState.Success)?.data.orEmpty(),
            reels = (reelsState as? UiState.Success)?.data.orEmpty(),
            appUpdateConfig = appUpdateConfig,
            isBusy = isBusy,
            onDismiss = { showAdminPanelSheet = false },
            onToggleCircleReels = { vm.setCircleReelsEnabled(it) },
            onBroadcastReel = { vm.broadcastReelToAll(it) },
            onStopBroadcast = { vm.stopBroadcastReel() },
            onSetMemberReelsAccess = { member, allowed -> vm.setMemberReelsAccess(member, allowed) },
            onApproveMember = { vm.approveMember(it) },
            onRemoveMember = { vm.removeOrDeclineMember(it) },
            onToggleInviteActive = { vm.toggleInviteActive(it) },
            onRotateCode = { vm.rotateInviteCode() },
            onShareNewReel = {
                showAdminPanelSheet = false
                showShareReelDialog = true
            },
            onOpenCreateGroup = {
                showAdminPanelSheet = false
                vm.openCircleSwitcher(true)
            },
            onSaveUpdateConfig = { code, name, url, notes, repo ->
                vm.saveAppUpdateConfig(code, name, url, notes, repo)
            },
        )
    }

    if (showUpdateDialog && availableUpdate != null) {
        val update = availableUpdate!!
        AppUpdateDialog(
            update = update,
            onDismiss = { vm.dismissUpdateDialog() },
            onUpdateNow = {
                vm.dismissUpdateDialog()
                val opened = AppUpdateChecker.openDownloadUrl(context, update.downloadUrl)
                if (!opened) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Couldn't open update download link.")
                    }
                }
            },
        )
    }
}

@Composable
private fun AppUpdateDialog(
    update: AppUpdateInfo,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Update Available · v${update.versionName}") },
        text = {
            Column {
                Text(
                    text = "A new version of Loopin is ready (${update.sourceLabel}). Tap Update Now to download and install.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (update.releaseNotes.isNotBlank()) {
                    Text(
                        text = "\n${update.releaseNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateNow,
                modifier = Modifier.testTag("in_app_update_now_button"),
            ) {
                Text("Update Now", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        },
    )
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    pendingCount: Int,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.PROFILE && pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text("$pendingCount") }
            }
        ) {
            Icon(icon, contentDescription = tab.label, modifier = Modifier.size(24.dp))
        }
    } else {
        Icon(icon, contentDescription = tab.label, modifier = Modifier.size(24.dp))
    }
}
