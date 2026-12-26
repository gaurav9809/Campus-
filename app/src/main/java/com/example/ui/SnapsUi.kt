package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.ImagePresets
import com.example.core.bitmapToCompressedBase64
import com.example.core.decodeBase64Bitmap
import com.example.core.uriToCompressedBase64
import com.example.data.CircleMember
import com.example.data.Snap
import com.example.data.SnapAuthorGroup
import com.example.ui.components.AvatarCircle
import com.example.ui.components.SecurityPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.storyRingBrush
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
 * Dialog for creating a 24-hour expiring Snap using zero-permission system Camera or Photo Picker.
 */
@Composable
fun CreateSnapDialog(
    isBusy: Boolean,
    savedImagePath: String? = null,
    savedCaption: String = "",
    onSavedImagePathChange: (String?) -> Unit = {},
    onSavedCaptionChange: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSendSnap: (imageBase64: String, caption: String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewUri by remember { mutableStateOf<Uri?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var encodedBase64 by remember { mutableStateOf<String?>(null) }
    var isEncoding by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var caption by remember { mutableStateOf(savedCaption) }

    // Restore captured snap automatically if Activity was recreated while camera was open
    LaunchedEffect(savedImagePath) {
        if (!savedImagePath.isNullOrBlank() && encodedBase64 == null) {
            val file = java.io.File(savedImagePath)
            if (file.exists() && file.length() > 0L) {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                if (bytes != null) {
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        previewBitmap = bmp
                        previewUri = null
                        encodedBase64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    }
                }
            }
        }
    }

    fun persistSnapBase64(b64: String) {
        val raw = runCatching { android.util.Base64.decode(b64, android.util.Base64.NO_WRAP) }.getOrNull() ?: return
        val file = java.io.File(context.cacheDir, "loopin_pending_snap.jpg")
        if (runCatching { file.writeBytes(raw) }.isSuccess) {
            onSavedImagePathChange(file.absolutePath)
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewUri = uri
            previewBitmap = null
            errorMsg = null
            isEncoding = true
            scope.launch {
                val b64 = uriToCompressedBase64(
                    context = context,
                    uri = uri,
                    maxEdgePx = ImagePresets.SNAP_MAX_EDGE_PX,
                    maxBytes = ImagePresets.SNAP_MAX_BYTES,
                )
                isEncoding = false
                if (b64 != null) {
                    encodedBase64 = b64
                    persistSnapBase64(b64)
                } else {
                    previewUri = null
                    errorMsg = "Could not process this image. Try another photo."
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            previewBitmap = bitmap
            previewUri = null
            errorMsg = null
            isEncoding = true
            scope.launch {
                val b64 = bitmapToCompressedBase64(
                    bitmap = bitmap,
                    maxEdgePx = ImagePresets.SNAP_MAX_EDGE_PX,
                    maxBytes = ImagePresets.SNAP_MAX_BYTES,
                )
                isEncoding = false
                if (b64 != null) {
                    encodedBase64 = b64
                    persistSnapBase64(b64)
                } else {
                    previewBitmap = null
                    errorMsg = "Could not compress camera snap."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Send 24h Snap")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecurityPill(
                    text = "Auto-deletes in 24 hours · View-only",
                    icon = Icons.Filled.Schedule,
                    color = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                )

                if (previewUri != null || previewBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black),
                    ) {
                        when {
                            previewBitmap != null -> Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = "Snap camera preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            previewUri != null -> AsyncImage(
                                model = previewUri,
                                contentDescription = "Snap gallery preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (caption.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = caption,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Capture a moment or pick a photo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(
                        onClick = { runCatching { cameraLauncher.launch(null) } },
                        enabled = !isEncoding,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("snap_camera_button"),
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                    }
                    OutlinedButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isEncoding,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("snap_gallery_button"),
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = {
                        val trimmed = it.take(180)
                        caption = trimmed
                        onSavedCaptionChange(trimmed)
                    },
                    label = { Text("Snap caption (optional)") },
                    placeholder = { Text("College canteen vibes") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snap_caption_input"),
                )

                if (isEncoding) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Preparing snap…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val b64 = encodedBase64 ?: return@Button
                    onSendSnap(b64, caption.trim().ifBlank { null })
                },
                enabled = encodedBase64 != null && !isBusy && !isEncoding,
                modifier = Modifier.testTag("submit_snap_button"),
            ) {
                Text("Send Snap")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Full-screen Instagram/Snapchat-style 24h Snap Viewer with FLAG_SECURE screenshot protection,
 * animated segmented progress bars, tap left/right navigation, countdown timer, and encrypted reply.
 */
@Composable
fun SnapViewerDialog(
    group: SnapAuthorGroup,
    currentUserId: String,
    isAdmin: Boolean,
    authorAvatarBase64: String? = null,
    onDismiss: () -> Unit,
    onViewed: (String) -> Unit,
    onDelete: (String) -> Unit,
    onReply: (Snap, String) -> Unit,
) {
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
    var decodedBitmap by remember(currentSnap.imageBase64) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(currentSnap.imageBase64) {
        decodedBitmap = decodeBase64Bitmap(currentSnap.imageBase64)
    }

    // Mark viewed and run 6-second auto-advance bar (pauses while typing a reply)
    LaunchedEffect(currentSnap.id, replyDraft.isNotBlank()) {
        onViewed(currentSnap.id)
        if (replyDraft.isNotBlank()) return@LaunchedEffect
        val stepMs = 60L
        val totalMs = 6000L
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
            // Main Snap Image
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
                        name = currentSnap.authorName,
                        size = 36.dp,
                        avatarBase64 = authorAvatarBase64,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSnap.authorName,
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
                        text = "Screenshots blocked · 24h",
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
