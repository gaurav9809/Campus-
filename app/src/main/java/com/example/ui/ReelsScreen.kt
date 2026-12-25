package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.ChatBubbleOutline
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.InstagramReelClient
import com.example.data.PostComment
import com.example.data.SharedReel
import com.example.ui.components.AvatarCircle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill
import com.example.ui.components.formatRelativeTime

@Composable
fun ReelsScreen(
    circle: Circle,
    currentUserId: String,
    reelsState: UiState<List<SharedReel>>,
    commentsState: UiState<List<PostComment>>,
    selectedReelForComments: SharedReel?,
    showShareDialog: Boolean,
    isBusy: Boolean,
    onOpenShareDialog: () -> Unit,
    onDismissShareDialog: () -> Unit,
    onShareReel: (url: String, note: String, alsoSendToChat: Boolean) -> Unit,
    onToggleLike: (String) -> Unit,
    onDeleteReel: (String) -> Unit,
    onOpenComments: (SharedReel?) -> Unit,
    onAddComment: (reelId: String, text: String) -> Unit,
    onDeleteComment: (reelId: String, commentId: String) -> Unit,
) {
    val isAdmin = circle.adminUid == currentUserId
    val hasToken = InstagramReelClient.hasOfficialAccessToken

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
                ReelsEmptyState(hasToken = hasToken)
            } else {
                // Protect reels tab with FLAG_SECURE while reels are visible on screen
                ReelWindowProtectionEffect()

                val pagerState = rememberPagerState(pageCount = { reels.size })

                VerticalPager(
                    state = pagerState,
                    key = { index -> reels[index].id },
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val reel = reels[page]
                    val isActivePage = pagerState.currentPage == page
                    ReelFeedPage(
                        reel = reel,
                        pageIndex = page,
                        totalCount = reels.size,
                        isActivePage = isActivePage,
                        currentUserId = currentUserId,
                        canDelete = reel.sharedByUid == currentUserId || isAdmin,
                        onLike = { onToggleLike(reel.id) },
                        onComment = { onOpenComments(reel) },
                        onShareNew = onOpenShareDialog,
                        onDelete = { onDeleteReel(reel.id) },
                    )
                }
            }
        }
    }

    if (showShareDialog) {
        ShareReelDialog(
            isBusy = isBusy,
            onDismiss = onDismissShareDialog,
            onSubmit = { url, note, sendToChat ->
                onShareReel(url, note, sendToChat)
                onDismissShareDialog()
            },
        )
    }

    if (selectedReelForComments != null) {
        ReelCommentsSheet(
            reel = selectedReelForComments,
            currentUserId = currentUserId,
            isAdmin = isAdmin,
            commentsState = commentsState,
            onDismiss = { onOpenComments(null) },
            onAddComment = { text -> onAddComment(selectedReelForComments.id, text) },
            onDeleteComment = { commentId -> onDeleteComment(selectedReelForComments.id, commentId) },
        )
    }
}

@Composable
private fun ReelsEmptyState(hasToken: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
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
                subtitle = "Tap Share Reel to drop a link. Friends swipe through, like, and comment directly inside CampusCircle with downloads blocked.",
            )
        }
    }
}

@Composable
private fun ReelFeedPage(
    reel: SharedReel,
    pageIndex: Int,
    totalCount: Int,
    isActivePage: Boolean,
    currentUserId: String,
    canDelete: Boolean,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onShareNew: () -> Unit,
    onDelete: () -> Unit,
) {
    val likedByMe = currentUserId in reel.likedByUids

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("reel_card_${reel.id}"),
    ) {
        // Slim swipe-friendly header bar above the embedded player
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SecurityPill(
                text = "View-only · No downloads",
                icon = Icons.Filled.Lock,
                color = MaterialTheme.colorScheme.secondary,
                containerColor = Color.White.copy(alpha = 0.12f),
            )
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Color.White.copy(alpha = 0.14f),
            ) {
                Text(
                    text = "${pageIndex + 1} / $totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        // Main player + right action rail
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainer,
                                Color.Black,
                            )
                        )
                    ),
            ) {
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
                            modifier = Modifier.size(56.dp),
                        )
                    }
                }
            }

            // Vertical action rail (CampusCircle account Like, Comment, Share Reel, Delete)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 6.dp),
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
                    label = "Add",
                    contentDescription = "Share a new reel",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onShareNew,
                    testTag = "rail_share_reel_button",
                )
                if (canDelete) {
                    ReelRailButton(
                        icon = Icons.Filled.DeleteOutline,
                        label = "Del",
                        contentDescription = "Delete shared reel",
                        tint = Color.White.copy(alpha = 0.8f),
                        onClick = onDelete,
                        testTag = "delete_reel_${reel.id}",
                    )
                }
            }
        }

        // Bottom caption bar (also serves as a reliable vertical-swipe handle between reels)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 4.dp, start = 4.dp, end = 4.dp),
        ) {
            Text(
                text = reel.title.ifBlank { "Shared Reel" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Shared by ${reel.sharedByName} · ${formatRelativeTime(reel.createdAt)} · @${reel.authorHandle}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!reel.captionNote.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = reel.captionNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    AvatarCircle(name = comment.authorName, size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(comment.authorName, style = MaterialTheme.typography.labelLarge)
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
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (url: String, note: String, sendToChat: Boolean) -> Unit,
) {
    var url by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var alsoSendToChat by remember { mutableStateOf(true) }

    val isValid = remember(url) { InstagramReelClient.parseAndValidateReelUrl(url) != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Instagram Reel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste any public https://www.instagram.com/reel/... link. Friends can watch view-only, like, and comment inside CampusCircle.",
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
                    modifier = Modifier.clickable { alsoSendToChat = !alsoSendToChat },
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(url, note, alsoSendToChat) },
                enabled = isValid && !isBusy,
                modifier = Modifier.testTag("submit_reel_button"),
            ) {
                Text("Share")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
