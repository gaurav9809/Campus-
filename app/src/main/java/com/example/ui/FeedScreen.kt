package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.ImagePresets
import com.example.core.UiState
import com.example.core.decodeBase64Bitmap
import com.example.core.uriToPostBase64Result
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.SnapAuthorGroup
import com.example.ui.components.AvatarCircle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill
import com.example.ui.components.formatRelativeTime
import kotlinx.coroutines.launch

private val POST_TAGS = listOf("All", "Campus", "Memes", "Plans", "Study", "Events")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    circle: Circle,
    currentUserId: String,
    currentUserDisplayName: String,
    currentUserAvatarBase64: String? = null,
    membersById: Map<String, CircleMember> = emptyMap(),
    snapGroups: List<SnapAuthorGroup>,
    postsState: UiState<List<Post>>,
    commentsState: UiState<List<PostComment>>,
    selectedPostForComments: Post?,
    showCreateDialog: Boolean,
    isBusy: Boolean,
    onAddSnap: () -> Unit,
    onOpenSnapGroup: (SnapAuthorGroup) -> Unit,
    onOpenMemberProfile: (CircleMember) -> Unit = {},
    onDismissCreateDialog: () -> Unit,
    onCreatePost: (caption: String, tag: String, imageBase64: String?) -> Unit,
    onToggleLike: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    onOpenComments: (Post?) -> Unit,
    onAddComment: (postId: String, text: String) -> Unit,
) {
    val isAdmin = circle.adminUid == currentUserId
    var selectedFilter by remember { mutableStateOf("All") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        // Instagram / Snapchat 24h Stories & Snaps Tray
        item(key = "stories_tray_item") {
            StoriesTray(
                currentUserId = currentUserId,
                currentUserDisplayName = currentUserDisplayName,
                currentUserAvatarBase64 = currentUserAvatarBase64,
                membersById = membersById,
                groups = snapGroups,
                onAddSnap = onAddSnap,
                onOpenGroup = onOpenSnapGroup,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.7.dp)
        }

        // Clean category filter chips
        item(key = "feed_filters") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(POST_TAGS) { tag ->
                    FilterChip(
                        selected = selectedFilter == tag,
                        onClick = { selectedFilter = tag },
                        label = {
                            Text(
                                text = tag,
                                fontWeight = if (selectedFilter == tag) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        shape = RoundedCornerShape(50.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == tag,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("feed_filter_${tag.lowercase()}"),
                    )
                }
            }
        }

        when (postsState) {
            is UiState.Loading -> item(key = "feed_loading") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item(key = "feed_error") {
                EmptyStatePanel(
                    icon = Icons.Filled.DynamicFeed,
                    title = "Couldn't load feed",
                    subtitle = postsState.message,
                )
            }
            is UiState.Success -> {
                val filtered = if (selectedFilter == "All") postsState.data
                else postsState.data.filter { it.tag.equals(selectedFilter, ignoreCase = true) }

                if (filtered.isEmpty()) {
                    item(key = "feed_empty") {
                        EmptyStatePanel(
                            icon = Icons.Filled.DynamicFeed,
                            title = if (selectedFilter == "All") "No posts yet" else "No $selectedFilter posts",
                            subtitle = "Drop a campus update, meme, or weekend plan for your circle — or tap Add Snap above!",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { post ->
                        val authorMember = membersById[post.authorId]
                        PostCard(
                            post = post,
                            authorName = authorMember?.displayName ?: post.authorName,
                            authorAvatarBase64 = authorMember?.avatarBase64,
                            currentUserId = currentUserId,
                            canDelete = post.authorId == currentUserId || isAdmin,
                            onAuthorClick = { authorMember?.let(onOpenMemberProfile) },
                            onLike = { onToggleLike(post.id) },
                            onComment = { onOpenComments(post) },
                            onDelete = { onDeletePost(post.id) },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePostDialog(
            isBusy = isBusy,
            onDismiss = onDismissCreateDialog,
            onSubmit = { caption, tag, imageBase64 ->
                onCreatePost(caption, tag, imageBase64)
                onDismissCreateDialog()
            },
        )
    }

    if (selectedPostForComments != null) {
        CommentsSheet(
            post = selectedPostForComments,
            commentsState = commentsState,
            membersById = membersById,
            onDismiss = { onOpenComments(null) },
            onAddComment = { text -> onAddComment(selectedPostForComments.id, text) },
        )
    }
}

@Composable
private fun PostCard(
    post: Post,
    authorName: String,
    authorAvatarBase64: String?,
    currentUserId: String,
    canDelete: Boolean,
    onAuthorClick: () -> Unit,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onDelete: () -> Unit,
) {
    val likedByMe = currentUserId in post.likedByUids
    var decodedBitmap by remember(post.imageBase64) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(post.imageBase64) {
        decodedBitmap = decodeBase64Bitmap(post.imageBase64)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("post_card_${post.id}"),
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
    ) {
        // Instagram-style header row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onAuthorClick),
            ) {
                AvatarCircle(
                    name = authorName,
                    size = 36.dp,
                    avatarBase64 = authorAvatarBase64,
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${post.tag} · ${formatRelativeTime(post.createdAt)} · ${post.remainingLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = "Delete post",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Edge-to-edge Instagram photo when attached
        decodedBitmap?.let { bmp ->
            Spacer(Modifier.height(4.dp))
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Post photo by ${post.authorName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .aspectRatio(4f / 4.2f)
                    .clip(RoundedCornerShape(18.dp)),
            )
        }

        // Action row (Heart, Comment)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            IconButton(
                onClick = onLike,
                modifier = Modifier.testTag("like_post_${post.id}"),
            ) {
                Icon(
                    imageVector = if (likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (likedByMe) "Unlike post" else "Like post",
                    tint = if (likedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
            }
            IconButton(
                onClick = onComment,
                modifier = Modifier.testTag("comment_post_${post.id}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.ChatBubbleOutline,
                    contentDescription = "Open comments",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Likes + Caption block (Instagram style)
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
            if (post.likesCount > 0L) {
                Text(
                    text = "${post.likesCount} ${if (post.likesCount == 1L) "like" else "likes"}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(3.dp))
            }
            Text(
                text = "$authorName  ${post.caption}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (post.commentsCount > 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "View all ${post.commentsCount} ${if (post.commentsCount == 1L) "comment" else "comments"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
    }
}

@Composable
private fun CreatePostDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (caption: String, tag: String, imageBase64: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("Campus") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var encodedImage by remember { mutableStateOf<String?>(null) }
    var encodingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            photoError = null
            encodingPhoto = true
            scope.launch {
                uriToPostBase64Result(context = context, uri = uri)
                    .onSuccess { b64 ->
                        encodedImage = b64
                    }
                    .onFailure { err ->
                        pickedUri = null
                        photoError = err.message ?: "Could not prepare this photo. Try another image."
                    }
                encodingPhoto = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Circle Post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecurityPill(
                    text = "Auto-deletes in 24h · Up to 10 MB",
                    icon = Icons.Filled.Schedule,
                    color = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(1000) },
                    label = { Text("What's happening on campus?") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_caption_input"),
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(POST_TAGS.filter { it != "All" }) { tag ->
                        FilterChip(
                            selected = selectedTag == tag,
                            onClick = { selectedTag = tag },
                            label = { Text(tag) },
                        )
                    }
                }

                if (pickedUri != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = pickedUri,
                            contentDescription = "Selected post image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        IconButton(
                            onClick = {
                                pickedUri = null
                                encodedImage = null
                            },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50.dp),
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove photo",
                                    modifier = Modifier.padding(4.dp).size(18.dp),
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !encodingPhoto,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_photo_button"),
                ) {
                    if (encodingPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Preparing photo…")
                    } else {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (pickedUri == null) "Attach Photo (up to 10 MB)" else "Change Photo")
                    }
                }

                if (photoError != null) {
                    Text(photoError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(caption, selectedTag, encodedImage) },
                enabled = caption.isNotBlank() && !isBusy && !encodingPhoto,
                modifier = Modifier.testTag("submit_post_button"),
            ) {
                Text("Post")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentsSheet(
    post: Post,
    commentsState: UiState<List<PostComment>>,
    membersById: Map<String, CircleMember>,
    onDismiss: () -> Unit,
    onAddComment: (String) -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text("Comments", style = MaterialTheme.typography.titleLarge)
            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            )

            when (commentsState) {
                is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                is UiState.Error -> Text(commentsState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (commentsState.data.isEmpty()) {
                        Text(
                            text = "No comments yet — be the first to reply!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(commentsState.data, key = { it.id }) { c ->
                                val member = membersById[c.authorId]
                                val name = member?.displayName ?: c.authorName
                                Row(verticalAlignment = Alignment.Top) {
                                    AvatarCircle(
                                        name = name,
                                        size = 32.dp,
                                        avatarBase64 = member?.avatarBase64,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(name, style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                formatRelativeTime(c.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(c.text, style = MaterialTheme.typography.bodyMedium)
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
                    placeholder = { Text("Add a comment…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input"),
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
                    modifier = Modifier.testTag("comment_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Post comment",
                        tint = if (commentDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
