package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MemberRole {
    ADMIN, MEMBER;

    companion object {
        fun fromRaw(raw: String?): MemberRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class MemberStatus {
    PENDING, APPROVED, REMOVED;

    companion object {
        fun fromRaw(raw: String?): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MessageType {
    TEXT, REEL;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val avatarBase64: String? = null,
    val bio: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserMembership(
    @DocumentId val id: String = "",
    val circleId: String = "",
    val circleName: String = "",
    val role: String = MemberRole.MEMBER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InviteCodeDoc(
    @DocumentId val id: String = "",
    val code: String = "",
    val circleId: String = "",
    val circleName: String = "",
    val adminUid: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Circle(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val adminUid: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val reelsEnabled: Boolean = true,
    val activeBroadcastReelId: String? = null,
    val activeBroadcastTitle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CircleMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val avatarBase64: String? = null,
    val bio: String? = null,
    val role: String = MemberRole.MEMBER.name,
    val status: String = MemberStatus.PENDING.name,
    val canWatchReels: Boolean = true,
    val inviteCodeUsed: String? = null,
    val publicKeyBase64: String = "",
    val keyFingerprint: String = "",
    val wrappedGroupKeyBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: MemberRole get() = MemberRole.fromRaw(role)
    val parsedStatus: MemberStatus get() = MemberStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class EncryptedMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    val messageType: String = MessageType.TEXT.name,
    val encryptionVersion: Long = 1L,
    val deleted: Boolean = false,
    val deletedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedType: MessageType get() = MessageType.fromRaw(messageType)
}

data class DecryptedMessageItem(
    val id: String,
    val senderId: String,
    val senderName: String,
    val plaintext: String?,
    val messageType: MessageType,
    val createdAt: Timestamp?,
    val decryptedSuccessfully: Boolean,
    val isDeleted: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val caption: String = "",
    val tag: String = "Campus",
    val imageBase64: String? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val likedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val expMs = expiresAt?.toDate()?.time ?: return false
        return expMs <= nowMs
    }

    fun remainingLabel(nowMs: Long = System.currentTimeMillis()): String {
        val expMs = expiresAt?.toDate()?.time ?: return "24h auto-delete"
        val diffMin = ((expMs - nowMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin <= 0L -> "Expired"
            diffMin < 60L -> "${diffMin}m left"
            else -> {
                val hours = diffMin / 60L
                val mins = diffMin % 60L
                if (mins == 0L) "${hours}h left" else "${hours}h ${mins}m left"
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SharedReel(
    @DocumentId val id: String = "",
    val sharedByUid: String = "",
    val sharedByName: String = "",
    val reelUrl: String = "",
    val shortcode: String = "",
    val title: String = "",
    val authorHandle: String = "",
    val thumbnailUrl: String? = null,
    val captionNote: String? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val likedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Snap(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val imageBase64: String = "",
    val mediaType: String = "IMAGE",
    val videoBase64: String? = null,
    val caption: String? = null,
    val viewedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
) {
    val isVideo: Boolean
        get() = mediaType == "VIDEO" && !videoBase64.isNullOrBlank()

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val expMs = expiresAt?.toDate()?.time ?: return false
        return expMs <= nowMs
    }

    fun remainingLabel(nowMs: Long = System.currentTimeMillis()): String {
        val expMs = expiresAt?.toDate()?.time ?: return "24h left"
        val diffMin = ((expMs - nowMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin <= 0L -> "Expired"
            diffMin < 60L -> "${diffMin}m left"
            else -> {
                val hours = diffMin / 60L
                val mins = diffMin % 60L
                if (mins == 0L) "${hours}h left" else "${hours}h ${mins}m left"
            }
        }
    }
}

data class SnapAuthorGroup(
    val authorId: String,
    val authorName: String,
    val snaps: List<Snap>,
    val hasUnseen: Boolean,
)

@Keep
@IgnoreExtraProperties
data class AppUpdateConfig(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val apkUrl: String? = null,
    val releaseNotes: String? = null,
    val githubRepo: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
