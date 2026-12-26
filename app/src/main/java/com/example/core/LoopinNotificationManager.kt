package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object LoopinNotificationManager {
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_SNAPS = "SNAPS"
    const val TAB_REELS = "REELS"
    const val TAB_CHAT = "CHAT"

    private const val CHANNEL_PREFIX = "loopin_social_v"

    fun hasPostNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    private fun channelIdFor(version: Int): String = "$CHANNEL_PREFIX$version"

    /**
     * Ensures a NotificationChannel exists with the user's selected sound.
     * On Android 8+, channel sound is immutable once created, so we version the channel ID
     * and delete older channels whenever the user picks a new sound.
     */
    fun ensureChannel(context: Context, settings: NotificationSettings): String {
        val id = channelIdFor(settings.soundVersion)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return id
            // Clean up old sound-version channels
            runCatching {
                nm.notificationChannels
                    .filter { it.id.startsWith(CHANNEL_PREFIX) && it.id != id }
                    .forEach { nm.deleteNotificationChannel(it.id) }
            }
            if (nm.getNotificationChannel(id) == null) {
                val channel = NotificationChannel(
                    id,
                    "Snaps, Reels & Chat",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Alerts showing sender name and photo"
                    enableVibration(true)
                    val soundUri = settings.resolveSoundUri()
                    if (soundUri != null) {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        setSound(soundUri, attrs)
                    } else {
                        setSound(null, null)
                    }
                }
                nm.createNotificationChannel(channel)
            }
        }
        return id
    }

    fun showSnapNotification(
        context: Context,
        settings: NotificationSettings,
        senderName: String,
        senderAvatarBase64: String?,
        snapId: String,
    ) {
        if (!settings.snapsEnabled || !hasPostNotificationPermission(context)) return
        val channelId = ensureChannel(context, settings)
        val cleanName = senderName.ifBlank { "Friend" }
        val avatarBitmap = buildCircularAvatarBitmap(cleanName, senderAvatarBase64)
        dispatchNotification(
            context = context,
            channelId = channelId,
            settings = settings,
            notificationId = ("snap_$snapId").hashCode(),
            title = cleanName,
            largeIcon = avatarBitmap,
            targetTab = TAB_SNAPS,
        )
    }

    fun showReelNotification(
        context: Context,
        settings: NotificationSettings,
        senderName: String,
        senderAvatarBase64: String?,
        reelId: String,
    ) {
        if (!settings.reelsEnabled || !hasPostNotificationPermission(context)) return
        val channelId = ensureChannel(context, settings)
        val cleanName = senderName.ifBlank { "Friend" }
        val avatarBitmap = buildCircularAvatarBitmap(cleanName, senderAvatarBase64)
        dispatchNotification(
            context = context,
            channelId = channelId,
            settings = settings,
            notificationId = ("reel_$reelId").hashCode(),
            title = cleanName,
            largeIcon = avatarBitmap,
            targetTab = TAB_REELS,
        )
    }

    fun showChatNotification(
        context: Context,
        settings: NotificationSettings,
        senderName: String,
        senderAvatarBase64: String?,
        messageId: String,
    ) {
        if (!hasPostNotificationPermission(context)) return
        val channelId = ensureChannel(context, settings)
        val cleanName = senderName.ifBlank { "Friend" }
        val avatarBitmap = buildCircularAvatarBitmap(cleanName, senderAvatarBase64)
        dispatchNotification(
            context = context,
            channelId = channelId,
            settings = settings,
            notificationId = ("chat_$messageId").hashCode(),
            title = cleanName,
            largeIcon = avatarBitmap,
            targetTab = TAB_CHAT,
        )
    }

    fun showTestNotification(
        context: Context,
        settings: NotificationSettings,
        userName: String,
        userAvatarBase64: String?,
    ) {
        if (!hasPostNotificationPermission(context)) return
        val channelId = ensureChannel(context, settings)
        val cleanName = userName.ifBlank { "Friend" }
        val avatarBitmap = buildCircularAvatarBitmap(cleanName, userAvatarBase64)
        dispatchNotification(
            context = context,
            channelId = channelId,
            settings = settings,
            notificationId = 99421,
            title = cleanName,
            largeIcon = avatarBitmap,
            targetTab = TAB_SNAPS,
        )
    }

    private fun dispatchNotification(
        context: Context,
        channelId: String,
        settings: NotificationSettings,
        notificationId: Int,
        title: String,
        largeIcon: Bitmap?,
        targetTab: String,
        body: String? = null,
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, targetTab)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (!body.isNullOrBlank()) {
            builder
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        // For pre-Oreo devices, apply sound directly on the notification builder
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(settings.resolveSoundUri())
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    /**
     * Decodes a Base64 avatar into a crisp circular 144x144 Bitmap for the notification large icon,
     * falling back to an Aurora-colored initial badge if no avatar photo is set.
     */
    private fun buildCircularAvatarBitmap(name: String, avatarBase64: String?): Bitmap? {
        val sizePx = 144
        val source = decodeBase64Bitmap(avatarBase64)
        return runCatching {
            val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())

            if (source != null) {
                canvas.drawOval(rect, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                val srcSize = minOf(source.width, source.height)
                val left = (source.width - srcSize) / 2
                val top = (source.height - srcSize) / 2
                val srcRect = Rect(left, top, left + srcSize, top + srcSize)
                canvas.drawBitmap(source, srcRect, rect, paint)
                source.recycle()
            } else {
                paint.color = Color.parseColor("#6E62E5")
                canvas.drawOval(rect, paint)
                val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "L"
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = sizePx * 0.48f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val textY = sizePx / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(initial, sizePx / 2f, textY, textPaint)
            }
            output
        }.getOrNull()
    }
}
