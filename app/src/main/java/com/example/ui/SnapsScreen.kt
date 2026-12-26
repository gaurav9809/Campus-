package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.decodeBase64Bitmap
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.Snap
import com.example.data.SnapAuthorGroup
import com.example.ui.components.AvatarCircle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill

@Composable
fun SnapsScreen(
    circle: Circle,
    currentUserId: String,
    currentUserDisplayName: String,
    currentUserAvatarBase64: String?,
    membersById: Map<String, CircleMember>,
    snapGroups: List<SnapAuthorGroup>,
    activeSnaps: List<Snap>,
    onAddSnap: () -> Unit,
    onOpenSnapGroup: (SnapAuthorGroup) -> Unit,
    onDeleteSnap: (String) -> Unit,
) {
    val isAdmin = circle.adminUid == currentUserId
    var snapPendingDelete by remember { mutableStateOf<Snap?>(null) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(2) }, key = "snaps_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Snaps",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            SecurityPill(
                                text = "Auto-delete after 24h · Screenshot blocked",
                                icon = Icons.Filled.Schedule,
                                color = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onAddSnap,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("snaps_tab_send_button"),
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Snap", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (snapGroups.isNotEmpty()) {
                    StoriesTray(
                        currentUserId = currentUserId,
                        currentUserDisplayName = currentUserDisplayName,
                        currentUserAvatarBase64 = currentUserAvatarBase64,
                        membersById = membersById,
                        groups = snapGroups,
                        onAddSnap = onAddSnap,
                        onOpenGroup = onOpenSnapGroup,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.6.dp)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Active Snaps (${activeSnaps.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Delete anytime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (activeSnaps.isEmpty()) {
            item(span = { GridItemSpan(2) }, key = "snaps_empty") {
                EmptyStatePanel(
                    icon = Icons.Filled.CameraAlt,
                    title = "No active snaps",
                    subtitle = "Send a quick snap to your friends. Every snap disappears automatically after 24 hours — or delete it anytime.",
                    action = {
                        Button(
                            onClick = onAddSnap,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("snaps_empty_send_button"),
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send First Snap")
                        }
                    },
                )
            }
        } else {
            items(activeSnaps, key = { it.id }) { snap ->
                val canDelete = snap.authorId == currentUserId || isAdmin
                val member = membersById[snap.authorId]
                val groupForAuthor = snapGroups.firstOrNull { it.authorId == snap.authorId }
                SnapGridCard(
                    snap = snap,
                    authorName = member?.displayName ?: snap.authorName,
                    authorAvatarBase64 = member?.avatarBase64,
                    canDelete = canDelete,
                    onOpen = {
                        if (groupForAuthor != null) {
                            onOpenSnapGroup(groupForAuthor)
                        } else {
                            onOpenSnapGroup(
                                SnapAuthorGroup(
                                    authorId = snap.authorId,
                                    authorName = member?.displayName ?: snap.authorName,
                                    snaps = listOf(snap),
                                    hasUnseen = currentUserId !in snap.viewedByUids,
                                )
                            )
                        }
                    },
                    onDeleteClick = { snapPendingDelete = snap },
                )
            }
        }
    }

    if (snapPendingDelete != null) {
        val target = snapPendingDelete!!
        AlertDialog(
            onDismissRequest = { snapPendingDelete = null },
            icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete this Snap?") },
            text = { Text("This removes the snap immediately for everyone instead of waiting for the 24-hour auto-delete.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSnap(target.id)
                        snapPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_snap_button"),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { snapPendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SnapGridCard(
    snap: Snap,
    authorName: String,
    authorAvatarBase64: String?,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    var decoded by remember(snap.imageBase64) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(snap.imageBase64) {
        decoded = decodeBase64Bitmap(snap.imageBase64)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onOpen)
            .testTag("snap_grid_card_${snap.id}"),
    ) {
        val bmp = decoded
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Snap by $authorName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(24.dp),
                strokeWidth = 2.dp,
            )
        }

        if (snap.isVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier.align(Alignment.Center).size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video Snap",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        // Top gradient + timer pill + explicit Delete button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))
                )
                .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Color.Black.copy(alpha = 0.55f),
            ) {
                Text(
                    text = snap.remainingLabel(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("grid_delete_snap_${snap.id}"),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete snap",
                            tint = Color.White,
                            modifier = Modifier.padding(6.dp).size(18.dp),
                        )
                    }
                }
            }
        }

        // Bottom gradient + author + view count + caption preview
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)))
                )
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!snap.caption.isNullOrBlank()) {
                Text(
                    text = snap.caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    AvatarCircle(
                        name = authorName,
                        size = 24.dp,
                        avatarBase64 = authorAvatarBase64,
                    )
                    Text(
                        text = authorName.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = "Views",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "${snap.viewedByUids.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
