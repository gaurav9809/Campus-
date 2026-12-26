package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Image compression presets tuned to stay strictly inside Firestore's 1 MiB document limit
 * while keeping photos crisp (Base64 adds ~33% size overhead).
 */
object ImagePresets {
    // Source images picked from the device are accepted up to 10 MB and auto-optimized cleanly.
    const val POST_MAX_SOURCE_BYTES = 10L * 1024L * 1024L

    // ~675 KB JPEG -> ~900 KB Base64 (maximum safe crisp photo within Firestore's 1 MiB doc limit)
    const val POST_MAX_EDGE_PX = 1600
    const val POST_MAX_BYTES = 675_000

    // ~340 KB JPEG -> ~453 KB Base64
    const val SNAP_MAX_EDGE_PX = 1080
    const val SNAP_MAX_BYTES = 340_000

    // ~100 KB JPEG -> ~133 KB Base64
    const val AVATAR_MAX_EDGE_PX = 384
    const val AVATAR_MAX_BYTES = 100_000
}

/**
 * Compresses a zero-permission Photo Picker image Uri to a crisp JPEG Base64 string.
 */
suspend fun uriToCompressedBase64(
    context: Context,
    uri: Uri,
    maxEdgePx: Int = ImagePresets.POST_MAX_EDGE_PX,
    maxBytes: Int = ImagePresets.POST_MAX_BYTES,
): String? = withContext(Dispatchers.IO) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return@withContext null

        val longest = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (longest / sampleSize > maxEdgePx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@withContext null

        val scaledBitmap = if (max(rawBitmap.width, rawBitmap.height) > maxEdgePx) {
            val ratio = maxEdgePx.toFloat() / max(rawBitmap.width, rawBitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                rawBitmap,
                (rawBitmap.width * ratio).toInt().coerceAtLeast(1),
                (rawBitmap.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            rawBitmap
        }

        val out = ByteArrayOutputStream()
        var quality = 90
        do {
            out.reset()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            quality -= 8
        } while (out.size() > maxBytes && quality >= 30)

        if (scaledBitmap !== rawBitmap) {
            rawBitmap.recycle()
        }
        scaledBitmap.recycle()

        val bytes = out.toByteArray()
        if (bytes.size > maxBytes) null else Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

private fun getUriFileSizeBytes(context: Context, uri: Uri): Long? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
            } else null
        } ?: context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            if (afd.length >= 0L) afd.length else null
        }
    }.getOrNull()
}

/**
 * Validates that a picked post photo is <= 10 MB, then progressively optimizes it so even
 * detailed 10 MB photos upload reliably within Firestore's 1 MiB document limit.
 */
suspend fun uriToPostBase64Result(
    context: Context,
    uri: Uri,
    maxSourceBytes: Long = ImagePresets.POST_MAX_SOURCE_BYTES,
    maxBytes: Int = ImagePresets.POST_MAX_BYTES,
): Result<String> = withContext(Dispatchers.IO) {
    val sizeBytes = getUriFileSizeBytes(context, uri)
    if (sizeBytes != null && sizeBytes > maxSourceBytes) {
        return@withContext Result.failure(
            IllegalArgumentException("Please select an image up to 10 MB.")
        )
    }
    val edgeSteps = listOf(ImagePresets.POST_MAX_EDGE_PX, 1280, 1024, 860)
    for (edge in edgeSteps) {
        val encoded = uriToCompressedBase64(
            context = context,
            uri = uri,
            maxEdgePx = edge,
            maxBytes = maxBytes,
        )
        if (encoded != null) {
            return@withContext Result.success(encoded)
        }
    }
    Result.failure(IllegalArgumentException("Could not prepare this image. Please try another photo."))
}

fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

suspend fun bitmapToCompressedBase64(
    bitmap: Bitmap,
    maxEdgePx: Int = ImagePresets.SNAP_MAX_EDGE_PX,
    maxBytes: Int = ImagePresets.SNAP_MAX_BYTES,
): String? = withContext(Dispatchers.IO) {
    try {
        val scaled = if (max(bitmap.width, bitmap.height) > maxEdgePx) {
            val ratio = maxEdgePx.toFloat() / max(bitmap.width, bitmap.height).toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        var quality = 88
        do {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            quality -= 8
        } while (out.size() > maxBytes && quality >= 30)
        if (scaled !== bitmap) scaled.recycle()
        val bytes = out.toByteArray()
        if (bytes.size > maxBytes) null else Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
