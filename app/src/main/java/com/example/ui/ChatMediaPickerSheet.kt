package com.example.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URI
import kotlin.math.max

private const val STICKER_PREFIX = "::LOOPIN_STICKER::"
private const val GIF_PREFIX = "::LOOPIN_GIF::"
const val CHAT_MEDIA_PREFIX = "::LOOPIN_MEDIA::"
const val MAX_CHAT_MEDIA_RAW_BYTES = 650_000
private const val MAX_CHAT_MEDIA_STATIC_BYTES = 520_000
private const val MAX_CHAT_MEDIA_EDGE_PX = 640
private val ALLOWED_CHAT_MEDIA_MIMES = setOf("image/gif", "image/webp", "image/png", "image/jpeg")

data class DecodedMediaMessage(
    val mimeType: String,
    val bytes: ByteArray,
)

data class ChatStickerItem(
    val id: String,
    val pack: String,
    val emoji: String,
    val label: String,
)

data class DecodedGifMessage(
    val url: String,
    val caption: String?,
)

private val STICKER_PACKS: Map<String, List<ChatStickerItem>> = linkedMapOf(
    "Winter Ice" to listOf(
        ChatStickerItem("ice_freeze", "Winter Ice", "❄️", "Freeze!"),
        ChatStickerItem("ice_chill", "Winter Ice", "🧊", "Ice Cold"),
        ChatStickerItem("ice_snowman", "Winter Ice", "⛄", "Snow Squad"),
        ChatStickerItem("ice_shiver", "Winter Ice", "🥶", "Too Cold"),
        ChatStickerItem("ice_cocoa", "Winter Ice", "☕", "Hot Cocoa"),
        ChatStickerItem("ice_scarf", "Winter Ice", "🧣", "Cozy Mode"),
        ChatStickerItem("ice_mountain", "Winter Ice", "🏔️", "Chill Peak"),
        ChatStickerItem("ice_penguin", "Winter Ice", "🐧", "Frosty"),
    ),
    "Squad" to listOf(
        ChatStickerItem("sq_fire", "Squad", "🔥", "Straight Fire"),
        ChatStickerItem("sq_crown", "Squad", "👑", "Legend"),
        ChatStickerItem("sq_100", "Squad", "💯", "No Cap"),
        ChatStickerItem("sq_rocket", "Squad", "🚀", "Let's Go"),
        ChatStickerItem("sq_salute", "Squad", "🫡", "Got You"),
        ChatStickerItem("sq_cool", "Squad", "😎", "Iconic"),
        ChatStickerItem("sq_handshake", "Squad", "🤝", "Deal!"),
        ChatStickerItem("sq_sparkle", "Squad", "✨", "Vibe Check"),
    ),
    "Reactions" to listOf(
        ChatStickerItem("rx_lol", "Reactions", "😂", "Dead LOL"),
        ChatStickerItem("rx_shock", "Reactions", "🤯", "Mind Blown"),
        ChatStickerItem("rx_heart", "Reactions", "❤️", "Love This"),
        ChatStickerItem("rx_eyes", "Reactions", "👀", "Spill Tea"),
        ChatStickerItem("rx_clap", "Reactions", "👏", "Respect"),
        ChatStickerItem("rx_cry", "Reactions", "😭", "I Can't"),
        ChatStickerItem("rx_side", "Reactions", "🤨", "Sus Bro"),
        ChatStickerItem("rx_skull", "Reactions", "💀", "Finished"),
    ),
    "Party" to listOf(
        ChatStickerItem("pt_party", "Party", "🎉", "Celebrate"),
        ChatStickerItem("pt_gg", "Party", "🏆", "GG EZ"),
        ChatStickerItem("pt_music", "Party", "🎧", "Jamming"),
        ChatStickerItem("pt_pizza", "Party", "🍕", "Snacks?"),
        ChatStickerItem("pt_pop", "Party", "🍿", "Drama Time"),
        ChatStickerItem("pt_sleep", "Party", "😴", "Goodnight"),
        ChatStickerItem("pt_moon", "Party", "🌙", "Late Night"),
        ChatStickerItem("pt_bolt", "Party", "⚡", "Hyped!"),
    ),
)

fun encodeStickerPayload(sticker: ChatStickerItem): String =
    "$STICKER_PREFIX${sticker.pack}::${sticker.emoji}::${sticker.label}"

fun parseStickerPayload(plaintext: String?): ChatStickerItem? {
    if (plaintext == null || !plaintext.startsWith(STICKER_PREFIX)) return null
    val parts = plaintext.removePrefix(STICKER_PREFIX).split("::")
    if (parts.size < 3) return null
    val pack = parts[0].trim()
    val emoji = parts[1].trim()
    val label = parts[2].trim()
    if (emoji.isEmpty()) return null
    return ChatStickerItem(id = "${pack}_${label}", pack = pack, emoji = emoji, label = label)
}

fun isValidHttpsGifUrl(raw: String?): Boolean {
    if (raw.isNullOrBlank()) return false
    val trimmed = raw.trim()
    if (trimmed.length > 600) return false
    return try {
        val uri = URI(trimmed)
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        if (scheme != "https") return false
        val pathLower = uri.path?.lowercase().orEmpty()
        pathLower.endsWith(".gif") ||
            pathLower.endsWith(".webp") ||
            host.contains("giphy.com") ||
            host.contains("tenor.com") ||
            host.contains("gifer.com") ||
            host.contains("media.giphy.com") ||
            host.contains("media.tenor.com")
    } catch (_: Exception) {
        false
    }
}

fun encodeGifUrlPayload(url: String, caption: String = ""): String {
    val cleanUrl = url.trim().take(600)
    val cleanCap = caption.trim().take(120)
    return if (cleanCap.isNotEmpty()) "$GIF_PREFIX$cleanUrl::$cleanCap" else "$GIF_PREFIX$cleanUrl"
}

fun parseGifUrlPayload(plaintext: String?): DecodedGifMessage? {
    if (plaintext == null || !plaintext.startsWith(GIF_PREFIX)) return null
    val body = plaintext.removePrefix(GIF_PREFIX)
    val splitIdx = body.indexOf("::")
    val url = if (splitIdx >= 0) body.substring(0, splitIdx).trim() else body.trim()
    val cap = if (splitIdx >= 0) body.substring(splitIdx + 2).trim().ifBlank { null } else null
    if (!isValidHttpsGifUrl(url)) return null
    return DecodedGifMessage(url = url, caption = cap)
}

fun detectImageMimeFromMagicBytes(bytes: ByteArray): String? {
    if (bytes.size >= 6) {
        val header6 = String(bytes, 0, 6, Charsets.US_ASCII)
        if (header6 == "GIF87a" || header6 == "GIF89a") return "image/gif"
    }
    if (bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() &&
        bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() &&
        bytes[3] == 0x47.toByte()
    ) {
        return "image/png"
    }
    if (bytes.size >= 12 &&
        String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
        String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP"
    ) {
        return "image/webp"
    }
    if (bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() &&
        bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
    ) {
        return "image/jpeg"
    }
    return null
}

fun encodeMediaBytesPayload(mimeType: String, base64Data: String): String? {
    val cleanMime = mimeType.trim().lowercase()
    if (cleanMime !in ALLOWED_CHAT_MEDIA_MIMES) return null
    val cleanB64 = base64Data.trim()
    if (cleanB64.isEmpty() || cleanB64.length > 875_000) return null
    return "$CHAT_MEDIA_PREFIX$cleanMime::$cleanB64"
}

fun parseMediaBytesPayload(plaintext: String?): DecodedMediaMessage? {
    if (plaintext == null || !plaintext.startsWith(CHAT_MEDIA_PREFIX)) return null
    val body = plaintext.removePrefix(CHAT_MEDIA_PREFIX)
    val splitIdx = body.indexOf("::")
    if (splitIdx <= 0) return null
    val mime = body.substring(0, splitIdx).trim().lowercase()
    if (mime !in ALLOWED_CHAT_MEDIA_MIMES) return null
    val b64 = body.substring(splitIdx + 2).trim()
    if (b64.isEmpty()) return null
    return try {
        val bytes = Base64.decode(b64, Base64.NO_WRAP)
        if (bytes.isEmpty()) null else DecodedMediaMessage(mimeType = mime, bytes = bytes)
    } catch (_: Exception) {
        null
    }
}

/**
 * Reads a GIF/sticker/image content:// URI from Gboard, Samsung Keyboard, or the Photo Picker
 * into an encrypted-ready Base64 payload that fits safely within Firestore's 1 MiB document limit.
 */
suspend fun readUriAsChatMediaPayload(
    context: Context,
    uri: Uri,
    declaredMime: String? = null,
): Result<String> = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val rawBytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                // Cap read at 4 MB so oversized files cannot cause OOM
                if (total > 4 * 1024 * 1024) {
                    return@withContext Result.failure(
                        IllegalArgumentException("That GIF or sticker is too large (over 4 MB). Pick a smaller one.")
                    )
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: return@withContext Result.failure(
            IllegalArgumentException("Couldn't read that keyboard GIF or sticker.")
        )

        if (rawBytes.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Empty GIF or sticker file."))
        }

        val resolvedMime = detectImageMimeFromMagicBytes(rawBytes)
            ?: declaredMime?.lowercase()?.takeIf { it in ALLOWED_CHAT_MEDIA_MIMES }
            ?: resolver.getType(uri)?.lowercase()?.takeIf { it in ALLOWED_CHAT_MEDIA_MIMES }
            ?: return@withContext Result.failure(
                IllegalArgumentException("Unsupported image format. Send a GIF, WebP, PNG, or JPEG.")
            )

        // Preserve animated GIFs / WebPs and crisp transparent PNG stickers untouched when within budget
        if (rawBytes.size <= MAX_CHAT_MEDIA_RAW_BYTES) {
            val encoded = encodeMediaBytesPayload(resolvedMime, Base64.encodeToString(rawBytes, Base64.NO_WRAP))
                ?: return@withContext Result.failure(IllegalArgumentException("GIF or sticker exceeds encrypted chat limit."))
            return@withContext Result.success(encoded)
        }

        // Animated GIFs cannot be recompressed via BitmapFactory without losing animation
        if (resolvedMime == "image/gif") {
            return@withContext Result.failure(
                IllegalArgumentException("GIF is too large for encrypted chat (>650 KB). Try a shorter GIF or paste its link.")
            )
        }

        // Downscale oversized static stickers/photos (WebP/PNG/JPEG) cleanly while keeping transparency when supported
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val longest = max(bounds.outWidth, bounds.outHeight)
        if (longest <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Couldn't decode sticker image."))
        }
        var sampleSize = 1
        while (longest / sampleSize > MAX_CHAT_MEDIA_EDGE_PX * 2) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeByteArray(
            rawBytes,
            0,
            rawBytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: return@withContext Result.failure(IllegalArgumentException("Couldn't decode sticker image."))

        val scaled = if (max(decoded.width, decoded.height) > MAX_CHAT_MEDIA_EDGE_PX) {
            val ratio = MAX_CHAT_MEDIA_EDGE_PX.toFloat() / max(decoded.width, decoded.height).toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }

        val format = if (resolvedMime == "image/jpeg") {
            Bitmap.CompressFormat.JPEG
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val outputMime = if (resolvedMime == "image/jpeg") "image/jpeg" else "image/webp"

        val out = ByteArrayOutputStream()
        var quality = 88
        do {
            out.reset()
            scaled.compress(format, quality, out)
            quality -= 10
        } while (out.size() > MAX_CHAT_MEDIA_STATIC_BYTES && quality >= 30)

        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()

        val finalBytes = out.toByteArray()
        if (finalBytes.size > MAX_CHAT_MEDIA_RAW_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("Sticker is still too large after compressing."))
        }
        val encoded = encodeMediaBytesPayload(outputMime, Base64.encodeToString(finalBytes, Base64.NO_WRAP))
            ?: return@withContext Result.failure(IllegalArgumentException("Sticker exceeds encrypted chat limit."))
        Result.success(encoded)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

@Composable
fun rememberGifImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}

private enum class MediaPickerTab(val label: String) {
    STICKERS("Stickers"),
    GIFS("GIFs"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerGifPickerSheet(
    onSendSticker: (ChatStickerItem) -> Unit,
    onSendGif: (url: String, caption: String) -> Unit,
    onSendMediaPayload: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val gifImageLoader = rememberGifImageLoader()

    var activeTab by remember { mutableStateOf(MediaPickerTab.STICKERS) }
    var selectedPack by remember { mutableStateOf(STICKER_PACKS.keys.first()) }
    var gifUrl by remember { mutableStateOf("") }
    var gifCaption by remember { mutableStateOf("") }
    var isProcessingPick by remember { mutableStateOf(false) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPick = true
                val res = readUriAsChatMediaPayload(context, uri)
                isProcessingPick = false
                res.onSuccess { encoded ->
                    onSendMediaPayload(encoded)
                    onDismiss()
                }.onFailure { err ->
                    onShowMessage(err.message ?: "Couldn't load that GIF or sticker.")
                }
            }
        }
    }

    val isGifValid = remember(gifUrl) { isValidHttpsGifUrl(gifUrl) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Stickers & GIFs",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "Sent end-to-end encrypted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Segmented Stickers | GIFs toggle
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    MediaPickerTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(50.dp))
                                .clickable { activeTab = tab }
                                .testTag("picker_tab_${tab.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            when (activeTab) {
                MediaPickerTab.STICKERS -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                    ) {
                        items(STICKER_PACKS.keys.toList(), key = { it }) { pack ->
                            FilterChip(
                                selected = selectedPack == pack,
                                onClick = { selectedPack = pack },
                                label = { Text(pack) },
                                modifier = Modifier.testTag("sticker_pack_${pack.replace(" ", "_").lowercase()}"),
                            )
                        }
                    }

                    val stickers = STICKER_PACKS[selectedPack].orEmpty()
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp),
                    ) {
                        items(stickers, key = { it.id }) { sticker ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(18.dp),
                                    )
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onSendSticker(sticker)
                                        onDismiss()
                                    }
                                    .testTag("sticker_${sticker.id}"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                                    Color.Transparent,
                                                )
                                            )
                                        )
                                        .padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(text = sticker.emoji, fontSize = 30.sp)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = sticker.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }

                MediaPickerTab.GIFS -> {
                    Text(
                        text = "Tip: You can send Tenor GIFs & stickers straight from Gboard / Google Keyboard inside the chat box — or pick a GIF below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Button(
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingPick,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_device_gif_button"),
                    ) {
                        Icon(Icons.Filled.GifBox, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isProcessingPick) "Encrypting…" else "Pick GIF / Sticker from Phone")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://giphy.com/trending-gifs")).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("browse_giphy_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Giphy")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://tenor.com/")).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("browse_tenor_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tenor")
                        }
                    }

                    OutlinedTextField(
                        value = gifUrl,
                        onValueChange = { gifUrl = it },
                        label = { Text("HTTPS GIF URL") },
                        placeholder = { Text("https://media.giphy.com/media/.../giphy.gif") },
                        singleLine = true,
                        isError = gifUrl.isNotBlank() && !isGifValid,
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                    if (!text.isNullOrBlank()) gifUrl = text.trim()
                                },
                                modifier = Modifier.testTag("paste_gif_url_button"),
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "Paste GIF URL")
                            }
                        },
                        supportingText = if (gifUrl.isNotBlank() && !isGifValid) {
                            { Text("Enter a valid https://... .gif, Giphy, or Tenor link") }
                        } else null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gif_url_input"),
                    )

                    if (isGifValid) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                        ) {
                            AsyncImage(
                                model = gifUrl.trim(),
                                imageLoader = gifImageLoader,
                                contentDescription = "GIF preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = gifCaption,
                        onValueChange = { gifCaption = it.take(120) },
                        label = { Text("Caption (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gif_caption_input"),
                    )

                    Button(
                        onClick = {
                            onSendGif(gifUrl.trim(), gifCaption.trim())
                            onDismiss()
                        },
                        enabled = isGifValid,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("send_gif_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send Encrypted GIF")
                    }
                }
            }
        }
    }
}
