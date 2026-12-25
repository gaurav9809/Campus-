package com.example.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.SharedReel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill
import com.example.ui.components.formatRelativeTime

@Composable
fun ReelsScreen(
    circle: Circle,
    currentUserId: String,
    reelsState: UiState<List<SharedReel>>,
    showShareDialog: Boolean,
    isBusy: Boolean,
    onDismissShareDialog: () -> Unit,
    onShareReel: (url: String, note: String, alsoSendToChat: Boolean) -> Unit,
    onWatchReel: (SharedReel) -> Unit,
    onToggleLike: (String) -> Unit,
    onDeleteReel: (String) -> Unit,
) {
    val isAdmin = circle.adminUid == currentUserId
    val hasToken = InstagramReelClient.hasOfficialAccessToken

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
                            text = "Paste any public Instagram Reel link to play it right here — no Insta account needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        SecurityPill(
                            text = if (hasToken) "Meta oEmbed API Connected" else "No-Login Embed Mode",
                            icon = if (hasToken) Icons.Filled.PlayCircle else Icons.Filled.Info,
                            color = if (hasToken) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                            containerColor = if (hasToken) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.tertiaryContainer,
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

        when (reelsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(40.dp)) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.PlayCircle,
                        title = "Couldn't load reels",
                        subtitle = reelsState.message,
                    )
                }
            }
            is UiState.Success -> {
                if (reelsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.AddLink,
                            title = "No reels shared yet",
                            subtitle = "Tap Share Reel to drop a funny Instagram link for the squad to watch without logging in.",
                        )
                    }
                } else {
                    items(reelsState.data, key = { it.id }) { reel ->
                        ReelCard(
                            reel = reel,
                            currentUserId = currentUserId,
                            canDelete = reel.sharedByUid == currentUserId || isAdmin,
                            onWatch = { onWatchReel(reel) },
                            onLike = { onToggleLike(reel.id) },
                            onDelete = { onDeleteReel(reel.id) },
                        )
                    }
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
}

@Composable
private fun ReelCard(
    reel: SharedReel,
    currentUserId: String,
    canDelete: Boolean,
    onWatch: () -> Unit,
    onLike: () -> Unit,
    onDelete: () -> Unit,
) {
    val likedByMe = currentUserId in reel.likedByUids

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reel_card_${reel.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Thumbnail / Playable hero area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.tertiaryContainer,
                            )
                        )
                    )
                    .clickable(onClick = onWatch),
            ) {
                if (!reel.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = reel.thumbnailUrl,
                        contentDescription = reel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f))
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.Center),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play Reel",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                SecurityPill(
                    text = "Watch · No Login",
                    icon = Icons.Filled.PlayCircle,
                    color = Color.White,
                    containerColor = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reel.title.ifBlank { "Shared Reel" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Shared by ${reel.sharedByName} · ${formatRelativeTime(reel.createdAt)} · @${reel.authorHandle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete shared reel",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!reel.captionNote.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = reel.captionNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(
                    onClick = onLike,
                    modifier = Modifier.testTag("like_reel_${reel.id}"),
                ) {
                    Icon(
                        imageVector = if (likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (likedByMe) "Unlike reel" else "Like reel",
                        tint = if (likedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${reel.likesCount}")
                }
                Button(
                    onClick = onWatch,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("watch_reel_${reel.id}"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Watch")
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
                    text = "Paste any public https://www.instagram.com/reel/... link. Friends can play it directly inside CampusCircle.",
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
                    placeholder = { Text("Bro literally our hostel 😂") },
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
