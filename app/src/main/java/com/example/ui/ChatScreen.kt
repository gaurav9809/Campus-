package com.example.ui

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.ReceiveContentListener
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import coil.ImageLoader
import coil.compose.AsyncImage
import com.example.core.UiState
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.DecryptedMessageItem
import com.example.data.InstagramReelClient
import com.example.data.MessageType
import com.example.ui.components.AvatarCircle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill
import com.example.ui.components.formatClockTime

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    circle: Circle,
    currentUserId: String,
    membersById: Map<String, CircleMember> = emptyMap(),
    isKeyUnlocked: Boolean,
    messagesState: UiState<List<DecryptedMessageItem>>,
    onSendMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onOpenReelUrl: (String) -> Unit,
    onShowMessage: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = circle.adminUid == currentUserId
    var draft by remember { mutableStateOf("") }
    var showStickerGifSheet by remember { mutableStateOf(false) }
    var isSendingKeyboardMedia by remember { mutableStateOf(false) }
    var messageToDelete by remember { mutableStateOf<DecryptedMessageItem?>(null) }
    val listState = rememberLazyListState()
    val gifImageLoader = rememberGifImageLoader()

    val receiveContentListener = remember(context, isKeyUnlocked) {
        ReceiveContentListener { transferableContent ->
            if (!isKeyUnlocked) return@ReceiveContentListener transferableContent
            if (!transferableContent.hasMediaType(MediaType.Image)) return@ReceiveContentListener transferableContent

            var mediaUri: Uri? = null
            var mediaMime: String? = null
            val remaining = transferableContent.consume { item ->
                val uri = item.uri
                if (uri != null && mediaUri == null) {
                    mediaUri = uri
                    mediaMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                    true
                } else {
                    false
                }
            }
            val fallbackLink = transferableContent.platformTransferableContent?.linkUri?.toString()
            val uriToRead = mediaUri
            if (uriToRead != null) {
                scope.launch {
                    isSendingKeyboardMedia = true
                    val res = readUriAsChatMediaPayload(context, uriToRead, mediaMime)
                    isSendingKeyboardMedia = false
                    res.onSuccess { encoded ->
                        onSendMessage(encoded)
                    }.onFailure { err ->
                        if (isValidHttpsGifUrl(fallbackLink)) {
                            onSendMessage(encodeGifUrlPayload(fallbackLink!!))
                        } else {
                            onShowMessage(err.message ?: "Couldn't send GIF or sticker from keyboard.")
                        }
                    }
                }
            } else if (isValidHttpsGifUrl(fallbackLink)) {
                onSendMessage(encodeGifUrlPayload(fallbackLink!!))
            }
            remaining
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Subtle E2E verification header banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            SecurityPill(
                text = if (isKeyUnlocked) {
                    "AES-256-GCM encrypted · Only ${circle.name} can read"
                } else {
                    "Waiting for encrypted group key…"
                },
                color = if (isKeyUnlocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                containerColor = if (isKeyUnlocked) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    EmptyStatePanel(
                        icon = Icons.Filled.Lock,
                        title = "Couldn't load chat",
                        subtitle = messagesState.message,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                is UiState.Success -> {
                    if (messagesState.data.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Filled.Lock,
                            title = "Say hi to ${circle.name}",
                            subtitle = "Every message here is locked with your circle's private AES-256 key before leaving your phone.",
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(messagesState.data, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                val member = membersById[msg.senderId]
                                MessageBubble(
                                    message = msg,
                                    displaySenderName = member?.displayName ?: msg.senderName,
                                    senderAvatarBase64 = member?.avatarBase64,
                                    isMine = isMine,
                                    canDelete = isMine || isAdmin,
                                    gifImageLoader = gifImageLoader,
                                    onLongPressDelete = { messageToDelete = msg },
                                    onOpenReelUrl = onOpenReelUrl,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isSendingKeyboardMedia) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Encrypting & sending GIF/sticker…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledIconButton(
                        onClick = { showStickerGifSheet = true },
                        enabled = isKeyUnlocked,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_sticker_gif_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEmotions,
                            contentDescription = "Send sticker or GIF",
                        )
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(2000) },
                        placeholder = { Text("Message, GIF or sticker…") },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .contentReceiver(receiveContentListener)
                            .testTag("chat_message_input"),
                    )
                    FilledIconButton(
                        onClick = {
                            val toSend = draft.trim()
                            if (toSend.isNotEmpty()) {
                                onSendMessage(toSend)
                                draft = ""
                            }
                        },
                        enabled = draft.isNotBlank() && isKeyUnlocked,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("chat_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send encrypted message",
                        )
                    }
                }
            }
        }
    }

    if (showStickerGifSheet) {
        StickerGifPickerSheet(
            onSendSticker = { sticker ->
                onSendMessage(encodeStickerPayload(sticker))
            },
            onSendGif = { url, caption ->
                onSendMessage(encodeGifUrlPayload(url, caption))
            },
            onSendMediaPayload = { encoded ->
                onSendMessage(encoded)
            },
            onShowMessage = onShowMessage,
            onDismiss = { showStickerGifSheet = false },
        )
    }

    if (messageToDelete != null) {
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text("Delete message?") },
            text = { Text("This removes the encrypted message for everyone in the circle.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        messageToDelete?.let { onDeleteMessage(it.id) }
                        messageToDelete = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: DecryptedMessageItem,
    displaySenderName: String,
    senderAvatarBase64: String?,
    isMine: Boolean,
    canDelete: Boolean,
    gifImageLoader: ImageLoader,
    onLongPressDelete: () -> Unit,
    onOpenReelUrl: (String) -> Unit,
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp,
    )
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val stickerPayload = remember(message.plaintext) {
        parseStickerPayload(message.plaintext)
    }
    val gifPayload = remember(message.plaintext) {
        parseGifUrlPayload(message.plaintext)
    }
    val mediaPayload = remember(message.plaintext) {
        parseMediaBytesPayload(message.plaintext)
    }
    val extractedReelUrl = remember(message.plaintext) {
        val text = message.plaintext ?: return@remember null
        text.split(Regex("\\s+")).firstOrNull { InstagramReelClient.parseAndValidateReelUrl(it) != null }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMine) {
            AvatarCircle(
                name = displaySenderName,
                size = 30.dp,
                avatarBase64 = senderAvatarBase64,
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 290.dp),
        ) {
            if (!isMine) {
                Text(
                    text = displaySenderName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                )
            }
            if (message.decryptedSuccessfully && stickerPayload != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    modifier = Modifier
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                                )
                            ),
                            shape = RoundedCornerShape(24.dp),
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { if (canDelete) onLongPressDelete() },
                        ),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(text = stickerPayload.emoji, fontSize = 56.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stickerPayload.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "End-to-end encrypted",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(10.dp),
                            )
                            Text(
                                text = formatClockTime(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (message.decryptedSuccessfully && mediaPayload != null) {
                val isGifMedia = mediaPayload.mimeType == "image/gif"
                val isStickerMedia = mediaPayload.mimeType == "image/png" || mediaPayload.mimeType == "image/webp"
                Surface(
                    shape = bubbleShape,
                    color = if (isStickerMedia) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f) else bubbleColor,
                    modifier = Modifier
                        .clip(bubbleShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { if (canDelete) onLongPressDelete() },
                        ),
                ) {
                    Column(modifier = if (isStickerMedia) Modifier.padding(6.dp) else Modifier) {
                        AsyncImage(
                            model = mediaPayload.bytes,
                            imageLoader = gifImageLoader,
                            contentDescription = if (isGifMedia) "Encrypted animated GIF" else "Encrypted sticker",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isStickerMedia) 170.dp else 200.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    isGifMedia -> "GIF"
                                    isStickerMedia -> "STICKER"
                                    else -> "PHOTO"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "End-to-end encrypted",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(10.dp),
                                )
                                Text(
                                    text = formatClockTime(message.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else if (message.decryptedSuccessfully && gifPayload != null) {
                Surface(
                    shape = bubbleShape,
                    color = bubbleColor,
                    modifier = Modifier
                        .clip(bubbleShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { if (canDelete) onLongPressDelete() },
                        ),
                ) {
                    Column {
                        AsyncImage(
                            model = gifPayload.url,
                            imageLoader = gifImageLoader,
                            contentDescription = gifPayload.caption ?: "Animated GIF",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                        )
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            if (!gifPayload.caption.isNullOrBlank()) {
                                Text(
                                    text = gifPayload.caption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = textColor,
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "GIF",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "End-to-end encrypted",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(10.dp),
                                    )
                                    Text(
                                        text = formatClockTime(message.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = bubbleShape,
                    color = bubbleColor,
                    modifier = Modifier
                        .clip(bubbleShape)
                        .combinedClickable(
                            onClick = {
                                if (extractedReelUrl != null) onOpenReelUrl(extractedReelUrl)
                            },
                            onLongClick = { if (canDelete) onLongPressDelete() },
                        ),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        if (!message.decryptedSuccessfully) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Encrypted message (key mismatch)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            if (message.messageType == MessageType.REEL || extractedReelUrl != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayCircle,
                                            contentDescription = "Watch Reel",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Tap to watch Reel (No Insta login)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = message.plaintext.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "End-to-end encrypted",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(10.dp),
                            )
                            Text(
                                text = formatClockTime(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
