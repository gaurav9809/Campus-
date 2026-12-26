package com.example.ui

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.util.Base64
import android.view.SurfaceView
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.decodeBase64Bitmap
import com.example.data.CircleMember
import com.example.data.Snap
import com.example.data.SnapAuthorGroup
import com.example.ui.components.AvatarCircle
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.storyRingBrush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Instagram / Snapchat-style horizontal 24-hour Stories & Snaps tray.
 */
@Composable
fun StoriesTray(
    currentUserId: String,
    currentUserDisplayName: String,
    currentUserAvatarBase64: String? = null,
    membersById: Map<String, CircleMember> = emptyMap(),
    groups: List<SnapAuthorGroup>,
    onAddSnap: () -> Unit,
    onOpenGroup: (SnapAuthorGroup) -> Unit,
) {
    val myGroup = groups.firstOrNull { it.authorId == currentUserId }
    val friendGroups = groups.filter { it.authorId != currentUserId }
    val ringBrush = storyRingBrush()

    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stories_tray"),
    ) {
        // First slot: Your Snap (tap ring to view if posted, or + badge to add a new 24h Snap)
        item(key = "your_snap") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable {
                        if (myGroup != null) onOpenGroup(myGroup) else onAddSnap()
                    }
                    .testTag("your_snap_ring"),
            ) {
                Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    val hasMyActive = myGroup != null
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .then(
                                if (hasMyActive) Modifier.border(2.5.dp, ringBrush, CircleShape)
                                else Modifier.border(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape,
                                )
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AvatarCircle(
                            name = currentUserDisplayName,
                            size = 56.dp,
                            avatarBase64 = currentUserAvatarBase64,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.BottomEnd)
                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                            .clickable(onClick = onAddSnap)
                            .testTag("add_snap_badge_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Send a 24h Snap",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (myGroup != null) "Your Snap" else "Add Snap",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Friends' active 24h Snaps
        items(friendGroups, key = { it.authorId }) { group ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable { onOpenGroup(group) }
                    .testTag("snap_ring_${group.authorId}"),
            ) {
                Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .then(
                                if (group.hasUnseen) {
                                    Modifier.border(3.dp, ringBrush, CircleShape)
                                } else {
                                    Modifier.border(
                                        1.5.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        CircleShape,
                                    )
                                }
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val member = membersById[group.authorId]
                        AvatarCircle(
                            name = member?.displayName ?: group.authorName,
                            size = 56.dp,
                            avatarBase64 = member?.avatarBase64,
                        )
                    }
                    if (group.snaps.size > 1) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                        ) {
                            Text(
                                text = "${group.snaps.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = (membersById[group.authorId]?.displayName ?: group.authorName).substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (group.hasUnseen) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (group.hasUnseen) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Full-screen Instagram/Snapchat-style 24h Snap Viewer supporting both Photo and Video Snaps
 * with FLAG_SECURE screenshot protection, segmented progress bars, tap left/right navigation,
 * countdown timer, and encrypted reply.
 */
@Composable
fun SnapViewerDialog(
    group: SnapAuthorGroup,
    currentUserId: String,
    isAdmin: Boolean,
    authorDisplayName: String = group.authorName,
    authorAvatarBase64: String? = null,
    onDismiss: () -> Unit,
    onViewed: (String) -> Unit,
    onDelete: (String) -> Unit,
    onReply: (Snap, String) -> Unit,
) {
    val context = LocalContext.current
    val snaps = group.snaps
    if (snaps.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    var currentIndex by remember(group.authorId) {
        val firstUnseen = snaps.indexOfFirst { currentUserId !in it.viewedByUids }
        mutableIntStateOf(if (firstUnseen >= 0) firstUnseen else 0)
    }
    val safeIndex = currentIndex.coerceIn(0, snaps.lastIndex)
    val currentSnap = snaps[safeIndex]
    var progress by remember(currentSnap.id) { mutableFloatStateOf(0f) }
    var replyDraft by remember { mutableStateOf("") }
    var isMuted by remember { mutableStateOf(false) }
    var decodedBitmap by remember(currentSnap.id, currentSnap.imageBase64) { mutableStateOf<Bitmap?>(null) }
    var videoCachePath by remember(currentSnap.id) { mutableStateOf<String?>(null) }
    var videoDurationMs by remember(currentSnap.id) { mutableLongStateOf(10_000L) }
    var viewerMediaPlayer by remember(currentSnap.id) { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(currentSnap.id, currentSnap.imageBase64, currentSnap.videoBase64) {
        if (currentSnap.isVideo) {
            val b64 = currentSnap.videoBase64.orEmpty()
            val tempFile = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = Base64.decode(b64, Base64.NO_WRAP)
                    val out = File(context.cacheDir, "loopin_view_${currentSnap.id}.mp4")
                    out.writeBytes(bytes)
                    out.absolutePath
                }.getOrNull()
            }
            videoCachePath = tempFile
        } else {
            videoCachePath = null
            decodedBitmap = decodeBase64Bitmap(currentSnap.imageBase64)
        }
    }

    DisposableEffect(currentSnap.id) {
        onDispose {
            runCatching {
                File(context.cacheDir, "loopin_view_${currentSnap.id}.mp4").delete()
            }
        }
    }

    LaunchedEffect(isMuted, viewerMediaPlayer) {
        val vol = if (isMuted) 0f else 1f
        runCatching { viewerMediaPlayer?.setVolume(vol, vol) }
    }

    // Mark viewed and run auto-advance bar (6s for photos, video duration up to 12s for videos)
    LaunchedEffect(currentSnap.id, replyDraft.isNotBlank(), videoDurationMs) {
        onViewed(currentSnap.id)
        if (replyDraft.isNotBlank()) return@LaunchedEffect
        val stepMs = 60L
        val totalMs = if (currentSnap.isVideo) videoDurationMs.coerceIn(2000L, 12_000L) else 6000L
        while (progress < 1f) {
            delay(stepMs)
            progress = (progress + stepMs.toFloat() / totalMs.toFloat()).coerceAtMost(1f)
        }
        if (safeIndex < snaps.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ReelWindowProtectionEffect()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding(),
        ) {
            // Main Snap Media (Video or Photo)
            if (currentSnap.isVideo) {
                val path = videoCachePath
                if (path != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                (this as? SurfaceView)?.setSecure(true)
                                setVideoPath(path)
                                setOnPreparedListener { mp ->
                                    viewerMediaPlayer = mp
                                    mp.isLooping = true
                                    val vol = if (isMuted) 0f else 1f
                                    mp.setVolume(vol, vol)
                                    if (mp.duration > 0) {
                                        videoDurationMs = mp.duration.toLong()
                                    }
                                    start()
                                }
                            }
                        },
                        update = { vv ->
                            val vol = if (isMuted) 0f else 1f
                            runCatching { viewerMediaPlayer?.setVolume(vol, vol) }
                            if (!vv.isPlaying) {
                                runCatching { vv.start() }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            } else {
                decodedBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Snap by ${currentSnap.authorName}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } ?: CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // Invisible left / right tap zones to jump prev / next
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(safeIndex, snaps.size) {
                            detectTapGestures {
                                if (safeIndex > 0) currentIndex = safeIndex - 1
                            }
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(safeIndex, snaps.size) {
                            detectTapGestures {
                                if (safeIndex < snaps.lastIndex) currentIndex = safeIndex + 1
                                else onDismiss()
                            }
                        }
                )
            }

            // Top segmented progress bar + author header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    snaps.forEachIndexed { idx, _ ->
                        val barProgress = when {
                            idx < safeIndex -> 1f
                            idx == safeIndex -> progress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { barProgress },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AvatarCircle(
                        name = authorDisplayName,
                        size = 36.dp,
                        avatarBase64 = authorAvatarBase64,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = authorDisplayName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatRelativeTime(currentSnap.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                text = "· ${currentSnap.remainingLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                    if (currentSnap.isVideo) {
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier.testTag("snap_viewer_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = Color.White,
                            )
                        }
                    }
                    if (currentSnap.authorId == currentUserId || isAdmin) {
                        IconButton(
                            onClick = { onDelete(currentSnap.id) },
                            modifier = Modifier.testTag("delete_snap_button"),
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete snap", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_snap_viewer_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close snap viewer", tint = Color.White)
                    }
                }
            }

            // Bottom overlay: caption + views count + encrypted reply input
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!currentSnap.caption.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = currentSnap.caption,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = "Views",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${currentSnap.viewedByUids.size} viewed",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                    Text(
                        text = if (currentSnap.isVideo) "Video · 24h · Blocked SS" else "Screenshots blocked · 24h",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it.take(200) },
                        placeholder = { Text("Reply privately in chat…", color = Color.White.copy(alpha = 0.7f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.8f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                            cursorColor = Color.White,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("snap_reply_input"),
                    )
                    IconButton(
                        onClick = {
                            val trimmed = replyDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onReply(currentSnap, trimmed)
                                replyDraft = ""
                            }
                        },
                        enabled = replyDraft.isNotBlank(),
                        modifier = Modifier.testTag("snap_reply_send_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send encrypted reply",
                            tint = if (replyDraft.isNotBlank()) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}
