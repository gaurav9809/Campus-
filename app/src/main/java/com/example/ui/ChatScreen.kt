package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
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
    currentUserDisplayName: String = "",
    currentUserAvatarBase64: String? = null,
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
    var isSendingVoice by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var recordedWaveSamples by remember { mutableStateOf<List<Float>>(emptyList()) }
    var activeVoiceMessageId by remember { mutableStateOf<String?>(null) }
    var messageToDelete by remember { mutableStateOf<DecryptedMessageItem?>(null) }
    val listState = rememberLazyListState()
    val gifImageLoader = rememberGifImageLoader()
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }

    DisposableEffect(Unit) {
        onDispose { voiceRecorder.cancel() }
    }

    fun startVoiceRecording() {
        if (!isKeyUnlocked) {
            onShowMessage("Waiting for encryption key before recording a voice note.")
            return
        }
        activeVoiceMessageId = null
        recordedWaveSamples = emptyList()
        recordingElapsedMs = 0L
        voiceRecorder.start()
            .onSuccess { isRecording = true }
            .onFailure { err ->
                isRecording = false
                onShowMessage(err.message ?: "Couldn't start microphone recording.")
            }
    }

    fun stopAndSendVoiceRecording() {
        if (!isRecording) return
        val capturedSamples = recordedWaveSamples
        isRecording = false
        scope.launch {
            isSendingVoice = true
            try {
                voiceRecorder.stopAndEncode(capturedSamples)
                    .onSuccess { encoded -> onSendMessage(encoded) }
                    .onFailure { err ->
                        onShowMessage(err.message ?: "Couldn't send voice note.")
                    }
            } finally {
                isSendingVoice = false
                recordingElapsedMs = 0L
                recordedWaveSamples = emptyList()
            }
        }
    }

    fun cancelVoiceRecording() {
        isRecording = false
        voiceRecorder.cancel()
        recordingElapsedMs = 0L
        recordedWaveSamples = emptyList()
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            recordingElapsedMs = voiceRecorder.elapsedMs()
            val sample = voiceRecorder.pollNormalizedAmplitude()
            recordedWaveSamples = (recordedWaveSamples + sample).takeLast(900)
            if (recordingElapsedMs >= MAX_VOICE_NOTE_MS) {
                stopAndSendVoiceRecording()
                break
            }
            delay(100)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            onShowMessage("Allow microphone access to record voice notes.")
        }
    }

    fun onMicButtonClick() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val handleKeyboardMedia: (Uri, String?, String?, () -> Unit) -> Unit = { uri, mime, fallbackLink, onDone ->
        if (!isKeyUnlocked) {
            onDone()
            onShowMessage("Waiting for encryption key before sending GIF or sticker.")
        } else {
            scope.launch {
                isSendingKeyboardMedia = true
                try {
                    val res = readUriAsChatMediaPayload(context, uri, mime)
                    res.onSuccess { encoded ->
                        onSendMessage(encoded)
                    }.onFailure { err ->
                        if (isValidHttpsGifUrl(fallbackLink)) {
                            onSendMessage(encodeGifUrlPayload(fallbackLink!!))
                        } else {
                            onShowMessage(err.message ?: "Couldn't send GIF or sticker from keyboard.")
                        }
                    }
                } finally {
                    isSendingKeyboardMedia = false
                    onDone()
                }
            }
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
                                val resolvedName = if (isMine) {
                                    currentUserDisplayName.ifBlank {
                                        member?.displayName?.takeIf { it.isNotBlank() } ?: msg.senderName
                                    }
                                } else {
                                    member?.displayName?.takeIf { it.isNotBlank() } ?: msg.senderName
                                }
                                val resolvedAvatar = if (isMine) {
                                    currentUserAvatarBase64 ?: member?.avatarBase64
                                } else {
                                    member?.avatarBase64
                                }
                                MessageBubble(
                                    message = msg,
                                    displaySenderName = resolvedName,
                                    senderAvatarBase64 = resolvedAvatar,
                                    isMine = isMine,
                                    canDelete = !msg.isDeleted && (isMine || isAdmin),
                                    gifImageLoader = gifImageLoader,
                                    activeVoiceMessageId = activeVoiceMessageId,
                                    onRequestPlayVoice = { activeVoiceMessageId = it },
                                    onVoicePlaybackStopped = { stoppedId ->
                                        if (activeVoiceMessageId == stoppedId) activeVoiceMessageId = null
                                    },
                                    onLongPressDelete = { messageToDelete = msg },
                                    onOpenReelUrl = onOpenReelUrl,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Modern floating rounded pill composer bar (inspired by Image 2)
        val auroraBrush = Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.tertiary,
                MaterialTheme.colorScheme.secondary,
            )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (isSendingKeyboardMedia || isSendingVoice) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = if (isSendingVoice) "Encrypting & sending voice note…" else "Encrypting & sending GIF/sticker…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (isRecording) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(30.dp),
                    ),
            ) {
                if (isRecording) {
                    VoiceRecordingBar(
                        elapsedMs = recordingElapsedMs,
                        samples = recordedWaveSamples,
                        sendBrush = auroraBrush,
                        onCancel = { cancelVoiceRecording() },
                        onSend = { stopAndSendVoiceRecording() },
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { showStickerGifSheet = true },
                            enabled = isKeyUnlocked,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_sticker_gif_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEmotions,
                                contentDescription = "Send sticker or GIF",
                                tint = if (isKeyUnlocked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                        RichContentChatInput(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = "Message, GIF or sticker…",
                            maxLength = 2000,
                            onMediaReceived = handleKeyboardMedia,
                            modifier = Modifier.weight(1f),
                        )
                        val hasText = draft.isNotBlank()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = isKeyUnlocked) {
                                    if (hasText) {
                                        val toSend = draft.trim()
                                        if (toSend.isNotEmpty()) {
                                            onSendMessage(toSend)
                                            draft = ""
                                        }
                                    } else {
                                        onMicButtonClick()
                                    }
                                }
                                .testTag(if (hasText) "chat_send_button" else "chat_mic_button"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isKeyUnlocked) Modifier.background(auroraBrush)
                                        else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    ),
                            ) {
                                Icon(
                                    imageVector = if (hasText) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                                    contentDescription = if (hasText) "Send encrypted message" else "Record voice note",
                                    tint = if (isKeyUnlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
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
            text = { Text("This will replace the message with \"This message was deleted\" for everyone in the circle.") },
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

@Composable
private fun VoiceRecordingBar(
    elapsedMs: Long,
    samples: List<Float>,
    sendBrush: Brush,
    onCancel: () -> Unit,
    onSend: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "rec_dot_alpha",
    )
    val displayBars = remember(samples) {
        val tail = samples.takeLast(22)
        if (tail.size >= 22) tail else List(22 - tail.size) { 0.16f } + tail
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .size(48.dp)
                .testTag("chat_voice_cancel_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Discard voice note",
                tint = MaterialTheme.colorScheme.error,
            )
        }

        Box(
            modifier = Modifier
                .size(10.dp)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.error),
        )
        Text(
            text = formatVoiceDuration(elapsedMs),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        ) {
            displayBars.forEach { amp ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height((6f + amp.coerceIn(0.14f, 1f) * 22f).dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onSend)
                .testTag("chat_voice_send_button"),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(sendBrush),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send voice note",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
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
    activeVoiceMessageId: String?,
    onRequestPlayVoice: (String) -> Unit,
    onVoicePlaybackStopped: (String) -> Unit,
    onLongPressDelete: () -> Unit,
    onOpenReelUrl: (String) -> Unit,
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = if (isMine) 22.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 22.dp,
    )
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val bubbleBorderColor = if (isMine) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    }
    val textColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val voicePayload = remember(message.plaintext) {
        parseVoiceNotePayload(message.plaintext)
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
                size = 32.dp,
                avatarBase64 = senderAvatarBase64,
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 270.dp),
        ) {
            Text(
                text = displaySenderName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    start = if (isMine) 0.dp else 4.dp,
                    end = if (isMine) 4.dp else 0.dp,
                    bottom = 2.dp,
                ),
            )
            if (message.isDeleted) {
                Surface(
                    shape = bubbleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                            shape = bubbleShape,
                        )
                        .testTag("deleted_message_${message.id}"),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = "Deleted message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "This message was deleted",
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = formatClockTime(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            } else if (message.decryptedSuccessfully && voicePayload != null) {
                VoiceNoteBubble(
                    messageId = message.id,
                    voiceNote = voicePayload,
                    createdAt = message.createdAt,
                    isMine = isMine,
                    isActivePlayer = activeVoiceMessageId == message.id,
                    onRequestPlay = onRequestPlayVoice,
                    onPlaybackStopped = onVoicePlaybackStopped,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(bubbleShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { if (canDelete) onLongPressDelete() },
                        ),
                )
            } else if (message.decryptedSuccessfully && stickerPayload != null) {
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
                        .border(width = 1.dp, color = bubbleBorderColor, shape = bubbleShape)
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

        if (isMine) {
            Spacer(Modifier.width(8.dp))
            AvatarCircle(
                name = displaySenderName,
                size = 32.dp,
                avatarBase64 = senderAvatarBase64,
            )
        }
    }
}
