package com.example.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.UiState
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.InstagramReelClient
import com.example.data.PostComment
import com.example.data.SharedReel
import com.example.ui.components.AvatarCircle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill
import com.example.ui.components.formatRelativeTime
import kotlinx.coroutines.launch

fun openPersonalInstagram(context: Context) {
    val reelsUri = Uri.parse("https://www.instagram.com/reels/")
    val appIntent = Intent(Intent.ACTION_VIEW, reelsUri).apply {
        setPackage("com.instagram.android")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(appIntent)
    } catch (_: ActivityNotFoundException) {
        val browserIntent = Intent(Intent.ACTION_VIEW, reelsUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(browserIntent) }
    }
}

private enum class ReelsTabMode(val label: String) {
    CIRCLE_REELS("Circle Reels"),
    MY_INSTAGRAM("My Instagram"),
}

@Composable
fun ReelsScreen(
    circle: Circle,
    currentUserId: String,
    isAppCreator: Boolean = false,
    canWatchReels: Boolean = true,
    membersById: Map<String, CircleMember> = emptyMap(),
    reelsState: UiState<List<SharedReel>>,
    commentsState: UiState<List<PostComment>>,
    selectedReelForComments: SharedReel?,
    showShareDialog: Boolean,
    initialShareUrl: String = "",
    isBusy: Boolean,
    onOpenShareDialog: () -> Unit,
    onOpenShareDialogWithUrl: (String) -> Unit = { onOpenShareDialog() },
    onDismissShareDialog: () -> Unit,
    onShareReel: (url: String, note: String, alsoSendToChat: Boolean, broadcastLive: Boolean) -> Unit,
    onToggleLike: (String) -> Unit,
    onDeleteReel: (String) -> Unit,
    onOpenComments: (SharedReel?) -> Unit,
    onAddComment: (reelId: String, text: String) -> Unit,
    onDeleteComment: (reelId: String, commentId: String) -> Unit,
    onBroadcastReel: (SharedReel) -> Unit = {},
    onStopBroadcast: () -> Unit = {},
    onOpenMemberProfile: (CircleMember) -> Unit = {},
    onImmersiveChanged: (Boolean) -> Unit = {},
    onBackToFeed: () -> Unit = {},
) {
    val context = LocalContext.current
    val isAdmin = circle.adminUid == currentUserId || isAppCreator
    val hasToken = InstagramReelClient.hasOfficialAccessToken
    val accessAllowed = isAdmin || (circle.reelsEnabled && canWatchReels)
    var tabMode by remember { mutableStateOf(ReelsTabMode.CIRCLE_REELS) }
    var isBrowserImmersive by remember { mutableStateOf(false) }
    val hasCircleReels = (reelsState as? UiState.Success)?.data?.isNotEmpty() == true
    val isCircleReelsFullScreen = tabMode == ReelsTabMode.CIRCLE_REELS && hasCircleReels

    LaunchedEffect(tabMode, isBrowserImmersive, isCircleReelsFullScreen) {
        onImmersiveChanged(
            (tabMode == ReelsTabMode.MY_INSTAGRAM && isBrowserImmersive) || isCircleReelsFullScreen
        )
    }

    if (!accessAllowed) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStatePanel(
                icon = Icons.Filled.Lock,
                title = "Reels access paused",
                subtitle = if (!circle.reelsEnabled) {
                    "The admin has temporarily paused Reels for the circle."
                } else {
                    "Ask the admin to allow Reels access for your account."
                },
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Sleek floating dark glass Circle Reels | My Instagram segmented pill switch
        if (!(tabMode == ReelsTabMode.MY_INSTAGRAM && isBrowserImmersive)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isCircleReelsFullScreen) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.size(48.dp),
                ) {
                    IconButton(
                        onClick = onBackToFeed,
                        modifier = Modifier.testTag("circle_reels_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Feed",
                            tint = Color.White,
                        )
                    }
                }
            }
            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ReelsTabMode.entries.forEach { mode ->
                        val selected = tabMode == mode
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50.dp))
                                .clickable { tabMode = mode }
                                .testTag(
                                    if (mode == ReelsTabMode.CIRCLE_REELS) "reels_mode_circle"
                                    else "reels_mode_my_instagram"
                                ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (tabMode == ReelsTabMode.MY_INSTAGRAM) {
            PersonalInstagramBrowser(
                onShareReelUrl = { reelUrl ->
                    onOpenShareDialogWithUrl(reelUrl)
                },
                onOpenManualShare = onOpenShareDialog,
                onOpenInstagramApp = { openPersonalInstagram(context) },
                onImmersiveModeChanged = { isBrowserImmersive = it },
                onExitToCircleReels = {
                    isBrowserImmersive = false
                    tabMode = ReelsTabMode.CIRCLE_REELS
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {



    when (reelsState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
            ) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.PlayCircle,
                        title = "Couldn't load reels",
                        subtitle = reelsState.message,
                    )
                }
            }
        }
        is UiState.Success -> {
            val reels = reelsState.data
            if (reels.isEmpty()) {
                ReelsEmptyState(
                    hasToken = hasToken,
                    onOpenInstagram = { openPersonalInstagram(context) },
                )
            } else {
                // Protect reels tab with FLAG_SECURE while reels are visible on screen
                ReelWindowProtectionEffect()

                val pagerState = rememberPagerState(pageCount = { reels.size })
                val scope = rememberCoroutineScope()
                val liveId = circle.activeBroadcastReelId
                val liveIndex = remember(liveId, reels) {
                    if (liveId.isNullOrBlank()) -1 else reels.indexOfFirst { it.id == liveId }
                }

                // Auto-jump to Watch-Together Reel when admin pushes it live
                LaunchedEffect(liveId, liveIndex) {
                    if (liveIndex >= 0 && pagerState.currentPage != liveIndex) {
                        pagerState.animateScrollToPage(liveIndex)
                    }
                }

                Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    if (liveIndex >= 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(liveIndex) }
                                }
                                .testTag("watch_together_live_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        Icons.Filled.Cast,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Live Watch-Together: ${circle.activeBroadcastTitle ?: "Admin's Reel"}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isAdmin) {
                                    TextButton(onClick = onStopBroadcast) {
                                        Text("Stop")
                                    }
                                }
                            }
                        }
                    }

                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        key = { index -> reels[index].id },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) { page ->
                        val reel = reels[page]
                        val isActivePage = pagerState.currentPage == page
                        val isLive = liveId == reel.id
                        val sharerMember = membersById[reel.sharedByUid]
                        ReelFeedPage(
                            reel = reel,
                            sharerName = sharerMember?.displayName ?: reel.sharedByName,
                            sharerAvatarBase64 = sharerMember?.avatarBase64,
                            pageIndex = page,
                            totalCount = reels.size,
                            isActivePage = isActivePage,
                            isAdmin = isAdmin,
                            isLiveBroadcast = isLive,
                            currentUserId = currentUserId,
                            canDelete = reel.sharedByUid == currentUserId || isAdmin,
                            onSharerClick = { sharerMember?.let(onOpenMemberProfile) },
                            onLike = { onToggleLike(reel.id) },
                            onComment = { onOpenComments(reel) },
                            onShareNew = onOpenShareDialog,
                            onOpenInstagram = { openPersonalInstagram(context) },
                            onToggleBroadcast = {
                                if (isLive) onStopBroadcast() else onBroadcastReel(reel)
                            },
                            onDelete = { onDeleteReel(reel.id) },
                        )
                    }
                }
            }
        }
    }
    }
    }
    } // end when, Box, else, Column

    if (showShareDialog) {
        ShareReelDialog(
            initialUrl = initialShareUrl,
            isAdmin = isAdmin,
            isBusy = isBusy,
            onOpenInstagram = { tabMode = ReelsTabMode.MY_INSTAGRAM; onDismissShareDialog() },
            onDismiss = onDismissShareDialog,
            onSubmit = { url, note, sendToChat, broadcastLive ->
                onShareReel(url, note, sendToChat, broadcastLive)
                tabMode = ReelsTabMode.CIRCLE_REELS
                onDismissShareDialog()
            },
        )
    }

    if (selectedReelForComments != null) {
        ReelCommentsSheet(
            reel = selectedReelForComments,
            currentUserId = currentUserId,
            isAdmin = isAdmin,
            membersById = membersById,
            commentsState = commentsState,
            onDismiss = { onOpenComments(null) },
            onAddComment = { text -> onAddComment(selectedReelForComments.id, text) },
            onDeleteComment = { commentId -> onDeleteComment(selectedReelForComments.id, commentId) },
        )
    }
}

@Composable
private fun ReelsEmptyState(
    hasToken: Boolean,
    onOpenInstagram: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "reels_header") {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_reels_banner_1798204270684)
            } else null

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_reels_banner_1798204270684,
                        contentDescription = "Instagram Reels viewer illustration",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Watch Reels together",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Share any public Instagram Reel link — friends watch view-only, like, and comment with their account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        SecurityPill(
                            text = if (hasToken) "View-only · Meta API" else "View-only · No Login",
                            icon = Icons.Filled.Lock,
                            color = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }
                }
            }
        }

        item(key = "open_my_instagram_card") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Use your own Instagram account",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Browse Reels in your own Instagram app/browser (private to you — no passwords shared here). Tap Share → Loopin on any Reel to drop it straight into this tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                    )
                    OutlinedButton(
                        onClick = onOpenInstagram,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("empty_open_instagram_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Open My Instagram")
                    }
                }
            }
        }

        if (!hasToken) {
            item(key = "token_notice") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.api_token_missing_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            EmptyStatePanel(
                icon = Icons.Filled.AddLink,
                title = "No reels shared yet",
                subtitle = "Tap Share Reel to drop a link. Friends swipe through, like, and comment directly inside Loopin with downloads blocked.",
            )
        }
    }
}

@Composable
private fun ReelFeedPage(
    reel: SharedReel,
    sharerName: String,
    sharerAvatarBase64: String?,
    pageIndex: Int,
    totalCount: Int,
    isActivePage: Boolean,
    isAdmin: Boolean,
    isLiveBroadcast: Boolean,
    currentUserId: String,
    canDelete: Boolean,
    onSharerClick: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onShareNew: () -> Unit,
    onOpenInstagram: () -> Unit,
    onToggleBroadcast: () -> Unit,
    onDelete: () -> Unit,
) {
    val likedByMe = currentUserId in reel.likedByUids

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("reel_card_${reel.id}"),
    ) {
        // Full-bleed edge-to-edge Instagram Reel player
        if (isActivePage) {
            ViewOnlyReelWebView(
                reelUrl = reel.reelUrl,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            if (!reel.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = reel.thumbnailUrl,
                    contentDescription = reel.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = "Swipe to play reel",
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(64.dp),
                )
            }
        }

        // Minimal page counter (only shown when more than 1 Reel exists)
        if (totalCount > 1) {
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Color.Black.copy(alpha = 0.42f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp, top = 8.dp),
            ) {
                Text(
                    text = "${pageIndex + 1} / $totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        // Clean bottom overlay with sharer's avatar photo, display name, and caption
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 14.dp, end = 76.dp, bottom = 18.dp)
                .align(Alignment.BottomStart),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color.Black.copy(alpha = 0.44f))
                    .clickable(onClick = onSharerClick)
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("reel_sharer_chip_${reel.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    AvatarCircle(
                        name = sharerName,
                        size = 34.dp,
                        avatarBase64 = sharerAvatarBase64,
                    )
                }
                Column {
                    Text(
                        text = sharerName.ifBlank { "Friend" },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (reel.authorHandle.isNotBlank()) "@${reel.authorHandle}" else "Shared a Reel",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val subText = reel.captionNote?.takeIf { it.isNotBlank() } ?: reel.title.takeIf { it.isNotBlank() }
            if (!subText.isNullOrBlank()) {
                Text(
                    text = subText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Clean minimal Instagram-style right action rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 10.dp, bottom = 16.dp),
        ) {
            ReelRailButton(
                icon = if (likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = "${reel.likesCount}",
                contentDescription = if (likedByMe) "Unlike reel" else "Like reel",
                tint = if (likedByMe) MaterialTheme.colorScheme.primary else Color.White,
                onClick = onLike,
                testTag = "like_reel_${reel.id}",
            )
            ReelRailButton(
                icon = Icons.Filled.ChatBubbleOutline,
                label = "${reel.commentsCount}",
                contentDescription = "Open reel comments",
                tint = Color.White,
                onClick = onComment,
                testTag = "comment_reel_${reel.id}",
            )
            ReelRailButton(
                icon = Icons.Filled.AddLink,
                label = "Share",
                contentDescription = "Share a new reel",
                tint = Color.White,
                onClick = onShareNew,
                testTag = "rail_share_reel_button",
            )
            if (isAdmin) {
                ReelRailButton(
                    icon = Icons.Filled.Cast,
                    label = if (isLiveBroadcast) "Live" else "Cast",
                    contentDescription = if (isLiveBroadcast) "Stop showing live to all" else "Show live to everyone",
                    tint = if (isLiveBroadcast) MaterialTheme.colorScheme.primary else Color.White,
                    onClick = onToggleBroadcast,
                    testTag = "rail_broadcast_reel_${reel.id}",
                )
            }
            if (canDelete) {
                ReelRailButton(
                    icon = Icons.Filled.DeleteOutline,
                    label = "Del",
                    contentDescription = "Delete shared reel",
                    tint = Color.White.copy(alpha = 0.85f),
                    onClick = onDelete,
                    testTag = "delete_reel_${reel.id}",
                )
            }
        }
    }
}

@Composable
private fun ReelRailButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            modifier = Modifier.size(48.dp),
        ) {
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(testTag),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReelCommentsSheet(
    reel: SharedReel,
    currentUserId: String,
    isAdmin: Boolean,
    membersById: Map<String, CircleMember>,
    commentsState: UiState<List<PostComment>>,
    onDismiss: () -> Unit,
    onAddComment: (String) -> Unit,
    onDeleteComment: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Text("Reel Comments", style = MaterialTheme.typography.titleLarge)
            Text(
                text = reel.title.ifBlank { "Shared Reel" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )

            when (commentsState) {
                is UiState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Text(commentsState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (commentsState.data.isEmpty()) {
                        Text(
                            text = "No comments yet — be the first to drop a reaction!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(commentsState.data, key = { it.id }) { comment ->
                                val member = membersById[comment.authorId]
                                val displayAuthor = member?.displayName ?: comment.authorName
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    AvatarCircle(
                                        name = displayAuthor,
                                        size = 32.dp,
                                        avatarBase64 = member?.avatarBase64,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(displayAuthor, style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                formatRelativeTime(comment.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (comment.authorId == currentUserId || isAdmin) {
                                        IconButton(
                                            onClick = { onDeleteComment(comment.id) },
                                            modifier = Modifier.testTag("delete_reel_comment_${comment.id}"),
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete comment",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it.take(400) },
                    placeholder = { Text("Comment with your account…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reel_comment_input"),
                )
                IconButton(
                    onClick = {
                        val trimmed = commentDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddComment(trimmed)
                            commentDraft = ""
                        }
                    },
                    enabled = commentDraft.isNotBlank(),
                    modifier = Modifier.testTag("reel_comment_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Post reel comment",
                        tint = if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareReelDialog(
    initialUrl: String,
    isAdmin: Boolean,
    isBusy: Boolean,
    onOpenInstagram: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (url: String, note: String, sendToChat: Boolean, broadcastLive: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var note by remember { mutableStateOf("") }
    var alsoSendToChat by remember { mutableStateOf(true) }
    var broadcastLive by remember { mutableStateOf(false) }

    val parsedLink = remember(url) { InstagramReelClient.extractReelUrlFromSharedText(url) }
    val isValid = parsedLink != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialUrl.isNotBlank()) "Share Reel from Instagram" else "Share Instagram Reel")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Browse your own Instagram account, tap Share → Loopin on any public Reel, or paste a link below. Friends watch view-only, like, and comment.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Instagram Reel URL") },
                    placeholder = { Text("https://www.instagram.com/reel/...") },
                    singleLine = true,
                    isError = url.isNotBlank() && !isValid,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                if (!clipText.isNullOrBlank()) {
                                    url = InstagramReelClient.extractReelUrlFromSharedText(clipText)?.canonicalUrl
                                        ?: clipText.trim()
                                }
                            },
                            modifier = Modifier.testTag("paste_reel_url_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = "Paste link from clipboard",
                            )
                        }
                    },
                    supportingText = if (url.isNotBlank() && !isValid) {
                        { Text("Use a valid https://instagram.com/reel/... link") }
                    } else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reel_url_input"),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Add a note (optional)") },
                    placeholder = { Text("Bro literally our hostel") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reel_note_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { alsoSendToChat = !alsoSendToChat },
                ) {
                    Checkbox(
                        checked = alsoSendToChat,
                        onCheckedChange = { alsoSendToChat = it },
                    )
                    Text(
                        text = "Also drop into encrypted group chat",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (isAdmin) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { broadcastLive = !broadcastLive },
                    ) {
                        Checkbox(
                            checked = broadcastLive,
                            onCheckedChange = { broadcastLive = it },
                        )
                        Text(
                            text = "Show live to all allowed members (Watch-Together)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                TextButton(
                    onClick = onOpenInstagram,
                    modifier = Modifier.testTag("dialog_open_instagram_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open My Instagram")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeUrl = parsedLink?.canonicalUrl ?: url.trim()
                    onSubmit(safeUrl, note, alsoSendToChat, broadcastLive)
                },
                enabled = isValid && !isBusy,
                modifier = Modifier.testTag("submit_reel_button"),
            ) {
                Text(if (isAdmin && broadcastLive) "Share & Broadcast" else "Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
