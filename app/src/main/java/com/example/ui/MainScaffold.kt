package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.UiState
import com.example.core.signOutUser
import com.example.data.CircleRepository
import com.example.data.MemberStatus
import com.example.ui.theme.AppThemeOption
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    CHAT("Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_tab_chat"),
    FEED("Feed", Icons.Filled.DynamicFeed, Icons.Outlined.DynamicFeed, "nav_tab_feed"),
    REELS("Reels", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, "nav_tab_reels"),
    CIRCLE("Circle", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_tab_circle"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppHost(
    currentUserId: String,
    displayName: String,
    currentTheme: AppThemeOption,
    onSelectTheme: (AppThemeOption) -> Unit,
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
    val snapGroups by vm.snapGroupsState.collectAsStateWithLifecycle()
    val activeSnapAuthorId by vm.activeSnapGroupAuthorId.collectAsStateWithLifecycle()
    val showCircleSwitcher by vm.showCircleSwitcher.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.FEED) }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var showShareReelDialog by remember { mutableStateOf(false) }
    var showCreateSnapDialog by remember { mutableStateOf(false) }
    var showThemePickerSheet by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onCleanup = { vm.clearSessionKeys() },
        )
    }

    // Back from secondary tabs returns to Feed tab first (Instagram home)
    BackHandler(enabled = showCircleSwitcher || currentTab != AppTab.FEED) {
        if (showCircleSwitcher) {
            vm.openCircleSwitcher(false)
        } else {
            currentTab = AppTab.FEED
        }
    }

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
                        displayName = displayName,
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

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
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
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = if (currentTab == AppTab.FEED) "CampusCircle" else circle.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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
                        },
                        floatingActionButton = {
                            when (currentTab) {
                                AppTab.FEED -> {
                                    ExtendedFloatingActionButton(
                                        onClick = { showCreatePostDialog = true },
                                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                        text = { Text("New Post") },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("fab_new_post"),
                                    )
                                }
                                AppTab.REELS -> {
                                    val hasReels = (reelsState as? UiState.Success)?.data?.isNotEmpty() == true
                                    if (!hasReels) {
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
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    windowInsets = WindowInsets.navigationBars,
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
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
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            when (currentTab) {
                                AppTab.CHAT -> ChatScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    isKeyUnlocked = activeGroupKey != null,
                                    messagesState = messagesState,
                                    onSendMessage = { vm.sendMessage(it) },
                                    onDeleteMessage = { vm.deleteMessage(it) },
                                    onOpenReelUrl = { vm.openReelByUrl(it) },
                                )
                                AppTab.FEED -> FeedScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    currentUserDisplayName = displayName,
                                    snapGroups = snapGroups,
                                    postsState = postsState,
                                    commentsState = commentsState,
                                    selectedPostForComments = selectedPostForComments,
                                    showCreateDialog = showCreatePostDialog,
                                    isBusy = isBusy,
                                    onAddSnap = { showCreateSnapDialog = true },
                                    onOpenSnapGroup = { vm.openSnapGroup(it.authorId) },
                                    onDismissCreateDialog = { showCreatePostDialog = false },
                                    onCreatePost = { cap, tag, img -> vm.createPost(cap, tag, img) },
                                    onToggleLike = { vm.togglePostLike(it) },
                                    onDeletePost = { vm.deletePost(it) },
                                    onOpenComments = { vm.openComments(it) },
                                    onAddComment = { postId, text -> vm.addComment(postId, text) },
                                )
                                AppTab.REELS -> ReelsScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    reelsState = reelsState,
                                    commentsState = reelCommentsState,
                                    selectedReelForComments = selectedReelForComments,
                                    showShareDialog = showShareReelDialog,
                                    isBusy = isBusy,
                                    onOpenShareDialog = { showShareReelDialog = true },
                                    onDismissShareDialog = { showShareReelDialog = false },
                                    onShareReel = { url, note, toChat -> vm.shareInstagramReel(url, note, toChat) },
                                    onToggleLike = { vm.toggleReelLike(it) },
                                    onDeleteReel = { vm.deleteReel(it) },
                                    onOpenComments = { vm.openReelComments(it) },
                                    onAddComment = { reelId, text -> vm.addReelComment(reelId, text) },
                                    onDeleteComment = { reelId, commentId -> vm.deleteReelComment(reelId, commentId) },
                                )
                                AppTab.CIRCLE -> CircleScreen(
                                    circle = circle,
                                    currentUserId = currentUserId,
                                    currentTheme = currentTheme,
                                    deviceFingerprint = deviceFingerprint,
                                    inviteCodeDoc = inviteCodeDoc,
                                    membersState = membersState,
                                    isBusy = isBusy,
                                    onApproveMember = { vm.approveMember(it) },
                                    onRemoveMember = { vm.removeOrDeclineMember(it) },
                                    onRotateCode = { vm.rotateInviteCode() },
                                    onToggleInviteActive = { vm.toggleInviteActive(it) },
                                    onOpenThemePicker = { showThemePickerSheet = true },
                                    onOpenCircleSwitcher = { vm.openCircleSwitcher(true) },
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
        CreateSnapDialog(
            isBusy = isBusy,
            onDismiss = { showCreateSnapDialog = false },
            onSendSnap = { base64, caption ->
                vm.createSnap(base64, caption)
                showCreateSnapDialog = false
            },
        )
    }

    val activeSnapGroup = remember(activeSnapAuthorId, snapGroups) {
        activeSnapAuthorId?.let { id -> snapGroups.firstOrNull { it.authorId == id } }
    }
    if (activeSnapGroup != null) {
        SnapViewerDialog(
            group = activeSnapGroup,
            currentUserId = currentUserId,
            isAdmin = activeCircle?.adminUid == currentUserId,
            onDismiss = { vm.openSnapGroup(null) },
            onViewed = { snapId -> vm.markSnapViewed(snapId) },
            onDelete = { snapId -> vm.deleteSnap(snapId) },
            onReply = { snap, replyText -> vm.replyToSnap(snap, replyText) },
        )
    }

    if (showThemePickerSheet) {
        ThemePickerSheet(
            currentTheme = currentTheme,
            onSelectTheme = onSelectTheme,
            onDismiss = { showThemePickerSheet = false },
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    pendingCount: Int,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.CIRCLE && pendingCount > 0) {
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
