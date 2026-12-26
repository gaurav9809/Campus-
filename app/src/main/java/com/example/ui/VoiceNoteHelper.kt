package com.example.ui

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.formatClockTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

const val VOICE_NOTE_PREFIX = "::LOOPIN_VOICE::"
const val MAX_VOICE_NOTE_MS = 90_000L
private const val MAX_VOICE_NOTE_RAW_BYTES = 640_000
private const val WAVEFORM_BAR_COUNT = 28

data class DecodedVoiceNote(
    val durationMs: Long,
    val waveform: List<Float>,
    val audioBase64: String,
)

fun formatVoiceDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}

fun downsampleWaveformDigits(samples: List<Float>, targetCount: Int = WAVEFORM_BAR_COUNT): String {
    if (samples.isEmpty()) return "3".repeat(targetCount)
    return buildString(targetCount) {
        for (i in 0 until targetCount) {
            val start = (i * samples.size) / targetCount
            val end = (((i + 1) * samples.size) / targetCount).coerceAtLeast(start + 1).coerceAtMost(samples.size)
            var peak = 0f
            for (j in start until end) {
                if (samples[j] > peak) peak = samples[j]
            }
            val digit = (peak.coerceIn(0f, 1f) * 8f + 1f).roundToInt().coerceIn(1, 9)
            append(digit)
        }
    }
}

fun parseWaveformDigits(raw: String): List<Float> {
    if (raw.isEmpty()) return List(WAVEFORM_BAR_COUNT) { 0.35f }
    return raw.take(48).map { ch ->
        val d = ch.digitToIntOrNull() ?: 3
        (d.coerceIn(1, 9) / 9f).coerceIn(0.18f, 1f)
    }
}

fun encodeVoiceNotePayload(
    durationMs: Long,
    waveformDigits: String,
    audioBase64: String,
): String? {
    val cleanDuration = durationMs.coerceIn(300L, MAX_VOICE_NOTE_MS + 5_000L)
    val cleanWave = waveformDigits.filter { it in '1'..'9' }.take(48).ifEmpty { "3".repeat(WAVEFORM_BAR_COUNT) }
    val cleanAudio = audioBase64.trim()
    if (cleanAudio.isEmpty() || cleanAudio.length > 870_000) return null
    return "$VOICE_NOTE_PREFIX$cleanDuration::$cleanWave::$cleanAudio"
}

fun parseVoiceNotePayload(plaintext: String?): DecodedVoiceNote? {
    if (plaintext == null || !plaintext.startsWith(VOICE_NOTE_PREFIX)) return null
    val body = plaintext.removePrefix(VOICE_NOTE_PREFIX)
    val firstSplit = body.indexOf("::")
    if (firstSplit <= 0) return null
    val secondSplit = body.indexOf("::", firstSplit + 2)
    if (secondSplit <= firstSplit + 2) return null
    val duration = body.substring(0, firstSplit).toLongOrNull() ?: return null
    if (duration <= 0L || duration > 300_000L) return null
    val waveRaw = body.substring(firstSplit + 2, secondSplit)
    val audioB64 = body.substring(secondSplit + 2).trim()
    if (audioB64.isEmpty()) return null
    return DecodedVoiceNote(
        durationMs = duration,
        waveform = parseWaveformDigits(waveRaw),
        audioBase64 = audioB64,
    )
}

/**
 * Lightweight on-device AAC-LC (.m4a) voice note recorder (~4 KB/sec).
 * Audio bytes stay strictly encrypted in the circle's AES-256-GCM envelope.
 */
class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean get() = recorder != null

    fun start(): Result<Unit> {
        return try {
            cancel()
            val file = File(context.cacheDir, "loopin_vn_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(22050)
            r.setAudioEncodingBitRate(32000)
            r.setMaxDuration(MAX_VOICE_NOTE_MS.toInt())
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            outputFile = file
            recorder = r
            startedAtMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            cancel()
            Result.failure(e)
        }
    }

    fun elapsedMs(): Long = if (startedAtMs > 0L) (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L) else 0L

    fun pollNormalizedAmplitude(): Float {
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 16000f).coerceIn(0.14f, 1f)
        } catch (_: Exception) {
            0.14f
        }
    }

    suspend fun stopAndEncode(samples: List<Float>): Result<String> = withContext(Dispatchers.IO) {
        val r = recorder
        val file = outputFile
        val duration = elapsedMs()
        recorder = null
        outputFile = null
        startedAtMs = 0L

        if (r == null || file == null) {
            return@withContext Result.failure(IllegalStateException("No active recording."))
        }
        try {
            runCatching { r.stop() }
            r.release()
            if (duration < 450L) {
                return@withContext Result.failure(IllegalArgumentException("Hold or speak a little longer to send a voice note."))
            }
            if (!file.exists() || file.length() <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Recorded audio was empty."))
            }
            if (file.length() > MAX_VOICE_NOTE_RAW_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Voice note is too large. Keep it under 90 seconds."))
            }
            val bytes = file.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val wave = downsampleWaveformDigits(samples)
            val payload = encodeVoiceNotePayload(duration, wave, b64)
                ?: return@withContext Result.failure(IllegalArgumentException("Voice note exceeds encrypted chat limit."))
            Result.success(payload)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { file.delete() }
        }
    }

    fun cancel() {
        val r = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtMs = 0L
        if (r != null) {
            runCatching { r.stop() }
            runCatching { r.release() }
        }
        if (file != null) {
            runCatching { file.delete() }
        }
    }
}

/**
 * Modern waveform voice-note bubble inspired by the reference UI (Play/Pause button,
 * live interactive waveform bars, elapsed timer, and E2EE lock badge).
 */
@Composable
fun VoiceNoteBubble(
    messageId: String,
    voiceNote: DecodedVoiceNote,
    createdAt: com.google.firebase.Timestamp?,
    isMine: Boolean,
    isActivePlayer: Boolean,
    onRequestPlay: (String) -> Unit,
    onPlaybackStopped: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isPlaying by remember(messageId) { mutableStateOf(false) }
    var progress by remember(messageId) { mutableFloatStateOf(0f) }
    var currentPositionMs by remember(messageId) { mutableStateOf(0L) }
    var mediaPlayerRef by remember(messageId) { mutableStateOf<MediaPlayer?>(null) }
    var tempFileRef by remember(messageId) { mutableStateOf<File?>(null) }

    fun releasePlayer() {
        mediaPlayerRef?.run {
            runCatching { if (isPlaying) stop() }
            runCatching { release() }
        }
        mediaPlayerRef = null
        tempFileRef?.let { runCatching { it.delete() } }
        tempFileRef = null
        isPlaying = false
    }

    // Stop automatically when another voice note starts playing
    LaunchedEffect(isActivePlayer) {
        if (!isActivePlayer && isPlaying) {
            mediaPlayerRef?.let { runCatching { it.pause() } }
            isPlaying = false
        }
    }

    // Live progress ticker while playing
    LaunchedEffect(isPlaying, mediaPlayerRef) {
        while (isPlaying) {
            val mp = mediaPlayerRef
            if (mp != null) {
                val dur = mp.duration.coerceAtLeast(1)
                val pos = mp.currentPosition.coerceIn(0, dur)
                currentPositionMs = pos.toLong()
                progress = pos.toFloat() / dur.toFloat()
            }
            delay(80)
        }
    }

    DisposableEffect(messageId) {
        onDispose { releasePlayer() }
    }

    fun togglePlayback() {
        val existing = mediaPlayerRef
        if (existing != null) {
            if (isPlaying) {
                runCatching { existing.pause() }
                isPlaying = false
            } else {
                onRequestPlay(messageId)
                runCatching { existing.start() }
                isPlaying = true
            }
            return
        }

        // First tap: decode E2EE bytes into a temporary cache file and play immediately
        val decodedBytes = runCatching { Base64.decode(voiceNote.audioBase64, Base64.NO_WRAP) }.getOrNull() ?: return
        val file = File(context.cacheDir, "loopin_play_${abs(messageId.hashCode())}.m4a")
        val ok = runCatching { file.writeBytes(decodedBytes) }.isSuccess
        if (!ok) return
        tempFileRef = file

        onRequestPlay(messageId)
        val mp = MediaPlayer()
        val prepared = runCatching {
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            mp.setOnCompletionListener {
                isPlaying = false
                progress = 0f
                currentPositionMs = 0L
                runCatching { it.seekTo(0) }
                onPlaybackStopped(messageId)
            }
            mp.start()
        }.isSuccess
        if (prepared) {
            mediaPlayerRef = mp
            isPlaying = true
        } else {
            runCatching { mp.release() }
            runCatching { file.delete() }
            tempFileRef = null
        }
    }

    val bubbleShape = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = if (isMine) 22.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 22.dp,
    )
    val surfaceColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val playGradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
        )
    )
    val activeBarColor = MaterialTheme.colorScheme.primary
    val inactiveBarColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)

    Surface(
        shape = bubbleShape,
        color = surfaceColor,
        tonalElevation = if (isMine) 0.dp else 2.dp,
        modifier = modifier
            .border(
                width = 1.dp,
                color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                else MaterialTheme.colorScheme.outlineVariant,
                shape = bubbleShape,
            )
            .testTag("voice_note_bubble"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Play / Pause circle button (48dp touch target)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { togglePlayback() }
                        .testTag("voice_note_play_button"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(playGradient),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Interactive waveform bars
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .pointerInput(mediaPlayerRef) {
                            detectTapGestures { offset ->
                                val mp = mediaPlayerRef ?: return@detectTapGestures
                                val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val targetMs = (mp.duration * ratio).toInt()
                                runCatching { mp.seekTo(targetMs) }
                                progress = ratio
                                currentPositionMs = targetMs.toLong()
                            }
                        },
                ) {
                    val bars = voiceNote.waveform
                    bars.forEachIndexed { idx, amp ->
                        val frac = idx.toFloat() / bars.size.coerceAtLeast(1).toFloat()
                        val filled = frac <= progress && progress > 0f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((8f + amp * 24f).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (filled) activeBarColor else inactiveBarColor)
                        )
                    }
                }

                Text(
                    text = formatVoiceDuration(if (isPlaying || currentPositionMs > 0L) currentPositionMs else voiceNote.durationMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "End-to-end encrypted",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatClockTime(createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
