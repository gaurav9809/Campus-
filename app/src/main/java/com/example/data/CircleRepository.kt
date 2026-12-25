package com.example.data

import android.content.Context
import com.example.R
import com.example.core.CryptoManager
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date
import javax.crypto.SecretKey

class CircleRepository(
    private val db: FirebaseFirestore,
    val cryptoManager: CryptoManager = CryptoManager(),
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun displayNameOrFallback(): String =
        auth.currentUser?.displayName?.trim()?.take(80)?.ifBlank { null }
            ?: auth.currentUser?.email?.substringBefore("@")?.take(80)?.ifBlank { null }
            ?: "Friend"

    private fun safePhotoUrl(): String? =
        auth.currentUser?.photoUrl?.toString()?.takeIf { it.startsWith("https://") && it.length <= 500 }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ---- User Profile & Memberships ----

    suspend fun syncUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val name = displayNameOrFallback()
            val email = auth.currentUser?.email?.take(200)?.ifBlank { null }
            val photo = safePhotoUrl()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to name,
                    "email" to email,
                    "photoUrl" to photo,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (email != null) updates["email"] = email
                if (photo != null) updates["photoUrl"] = photo
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeMyCircles(userId: String): Flow<List<Circle>> = flow {
        val path = "circles"
        emitAll(
            db.collection("circles")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Circle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeMyMemberships(userId: String): Flow<List<UserMembership>> = flow {
        val path = "users/$userId/memberships"
        emitAll(
            db.collection("users").document(userId).collection("memberships")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, userId)
        )
    }

    fun observeMyMemberRecord(circleId: String, userId: String): Flow<CircleMember?> = flow {
        val path = "circles/$circleId/members/$userId"
        emitAll(
            db.collection("circles").document(circleId)
                .collection("members").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CircleMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(OperationType.GET, path, userId)
        )
    }

    // ---- Invite-Only Circle Creation & Joining ----

    private fun generateInviteCode(length: Int = 6): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(length) {
            repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun createCircle(name: String, description: String): Result<Circle> {
        var logPath = "circles"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            require(cleanName.length in 2..60) { "Circle name must be 2–60 characters." }
            require(cleanDesc.length <= 200) { "Description must be under 200 characters." }

            val keyInfo = cryptoManager.getOrCreateDeviceKeyInfo(uid)
            val groupKey = cryptoManager.generateCircleKey()
            val wrappedSelfKey = cryptoManager.wrapGroupKeyForMember(groupKey, keyInfo.publicKeyBase64)

            val circleRef = db.collection("circles").document()
            val circleId = circleRef.id
            val inviteCode = generateInviteCode(6)
            logPath = circleRef.path

            // 1. Create Circle doc first so subsequent rules referencing isCircleAdmin(circleId) succeed
            val circlePayload = mapOf(
                "name" to cleanName,
                "description" to cleanDesc,
                "adminUid" to uid,
                "inviteCode" to inviteCode,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            circleRef.set(circlePayload).await()

            // 2. Register invite code, creator's APPROVED member doc with wrapped key, and owner membership pointer
            val batch = db.batch()
            val inviteRef = db.collection("inviteCodes").document(inviteCode)
            batch.set(
                inviteRef,
                mapOf(
                    "code" to inviteCode,
                    "circleId" to circleId,
                    "circleName" to cleanName,
                    "adminUid" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val memberRef = circleRef.collection("members").document(uid)
            val memberPayload = mapOf(
                "userId" to uid,
                "displayName" to displayNameOrFallback(),
                "photoUrl" to safePhotoUrl(),
                "role" to MemberRole.ADMIN.name,
                "status" to MemberStatus.APPROVED.name,
                "publicKeyBase64" to keyInfo.publicKeyBase64,
                "keyFingerprint" to keyInfo.fingerprint,
                "wrappedGroupKeyBase64" to wrappedSelfKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(memberRef, memberPayload)

            val pointerRef = db.collection("users").document(uid).collection("memberships").document(circleId)
            batch.set(
                pointerRef,
                mapOf(
                    "circleId" to circleId,
                    "circleName" to cleanName,
                    "role" to MemberRole.ADMIN.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            cryptoManager.cacheCircleKey(circleId, groupKey)

            Result.success(
                Circle(
                    id = circleId,
                    name = cleanName,
                    description = cleanDesc,
                    adminUid = uid,
                    inviteCode = inviteCode,
                    memberUids = listOf(uid),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun requestToJoinWithCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        var logPath = "inviteCodes/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{6,12}$"))) {
                "Invite code must be 6–12 uppercase letters or numbers."
            }

            val inviteSnap = db.collection("inviteCodes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("No circle found for code $code."))
            }
            val invite = inviteSnap.toObject(InviteCodeDoc::class.java)
                ?: return Result.failure(IllegalStateException("Invalid invite code record."))
            if (!invite.active) {
                return Result.failure(IllegalStateException("This invite code has been paused by the admin."))
            }

            val keyInfo = cryptoManager.getOrCreateDeviceKeyInfo(uid)
            val circleId = invite.circleId
            val memberRef = db.collection("circles").document(circleId).collection("members").document(uid)
            logPath = memberRef.path

            val existingMember = memberRef.get().await()
            if (!existingMember.exists()) {
                val memberPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayNameOrFallback(),
                    "photoUrl" to safePhotoUrl(),
                    "role" to MemberRole.MEMBER.name,
                    "status" to MemberStatus.PENDING.name,
                    "inviteCodeUsed" to code,
                    "publicKeyBase64" to keyInfo.publicKeyBase64,
                    "keyFingerprint" to keyInfo.fingerprint,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                memberRef.set(memberPayload).await()
            }

            val pointerRef = db.collection("users").document(uid).collection("memberships").document(circleId)
            pointerRef.set(
                mapOf(
                    "circleId" to circleId,
                    "circleName" to invite.circleName,
                    "role" to MemberRole.MEMBER.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(invite.circleName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, logPath)
            Result.failure(e)
        }
    }

    suspend fun approveMember(circleId: String, member: CircleMember, groupKey: SecretKey): Result<Unit> {
        val logPath = "circles/$circleId/members/${member.userId}"
        return try {
            requireUserId()
            require(member.publicKeyBase64.isNotBlank()) { "Member public key is missing." }
            val wrappedKey = cryptoManager.wrapGroupKeyForMember(groupKey, member.publicKeyBase64)

            val batch = db.batch()
            val memberRef = db.collection("circles").document(circleId)
                .collection("members").document(member.userId)
            batch.update(
                memberRef,
                mapOf(
                    "status" to MemberStatus.APPROVED.name,
                    "wrappedGroupKeyBase64" to wrappedKey,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val circleRef = db.collection("circles").document(circleId)
            batch.update(
                circleRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(member.userId),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun removeOrDeclineMember(circleId: String, memberUid: String): Result<Unit> {
        val logPath = "circles/$circleId/members/$memberUid"
        return try {
            requireUserId()
            val batch = db.batch()
            val memberRef = db.collection("circles").document(circleId).collection("members").document(memberUid)
            batch.update(
                memberRef,
                mapOf(
                    "status" to MemberStatus.REMOVED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val circleRef = db.collection("circles").document(circleId)
            batch.update(
                circleRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(memberUid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun rotateInviteCode(circle: Circle): Result<String> {
        val logPath = "circles/${circle.id}"
        return try {
            val uid = requireUserId()
            val newCode = generateInviteCode(6)
            val batch = db.batch()
            batch.update(
                db.collection("circles").document(circle.id),
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("inviteCodes").document(circle.inviteCode),
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("inviteCodes").document(newCode),
                mapOf(
                    "code" to newCode,
                    "circleId" to circle.id,
                    "circleName" to circle.name,
                    "adminUid" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    suspend fun toggleInviteActive(code: String, active: Boolean): Result<Unit> {
        val logPath = "inviteCodes/$code"
        return try {
            requireUserId()
            db.collection("inviteCodes").document(code)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, logPath)
            Result.failure(e)
        }
    }

    fun observeInviteCodeDoc(code: String, currentUserId: String): Flow<InviteCodeDoc?> = flow {
        val path = "inviteCodes/$code"
        emitAll(
            db.collection("inviteCodes").document(code)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(InviteCodeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(OperationType.GET, path, currentUserId)
        )
    }

    fun observeCircleMembers(circleId: String, currentUserId: String): Flow<List<CircleMember>> = flow {
        val path = "circles/$circleId/members"
        emitAll(
            db.collection("circles").document(circleId).collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CircleMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<CircleMember> { it.parsedRole.ordinal }.thenBy { it.displayName })
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    // ---- E2E Encrypted Group Chat ----

    fun observeEncryptedMessages(circleId: String, currentUserId: String): Flow<List<EncryptedMessage>> = flow {
        val path = "circles/$circleId/messages"
        emitAll(
            db.collection("circles").document(circleId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EncryptedMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun sendEncryptedMessage(
        circleId: String,
        plaintext: String,
        groupKey: SecretKey,
        messageType: MessageType = MessageType.TEXT,
    ): Result<Unit> {
        val path = "circles/$circleId/messages"
        return try {
            val uid = requireUserId()
            val trimmed = plaintext.trim()
            require(trimmed.isNotEmpty() && trimmed.length <= 2000) {
                "Message must be between 1 and 2000 characters."
            }
            val encrypted = cryptoManager.encryptMessage(trimmed, groupKey)
            val payload = mapOf(
                "senderId" to uid,
                "senderName" to displayNameOrFallback(),
                "ciphertext" to encrypted.ciphertextBase64,
                "iv" to encrypted.ivBase64,
                "messageType" to messageType.name,
                "encryptionVersion" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("circles").document(circleId).collection("messages").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(circleId: String, messageId: String): Result<Unit> {
        val path = "circles/$circleId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("circles").document(circleId).collection("messages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- Social Posts Feed ----

    fun observePosts(circleId: String, currentUserId: String): Flow<List<Post>> = flow {
        val path = "circles/$circleId/posts"
        emitAll(
            db.collection("circles").document(circleId).collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun createPost(
        circleId: String,
        caption: String,
        tag: String,
        imageBase64: String? = null,
    ): Result<Unit> {
        val path = "circles/$circleId/posts"
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim()
            val cleanTag = tag.trim().take(24).ifBlank { "Campus" }
            require(cleanCaption.length in 1..1000) { "Caption must be 1–1000 characters." }
            if (imageBase64 != null) {
                require(imageBase64.length <= 300_000) { "Image is too large. Please pick a smaller photo." }
            }
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to displayNameOrFallback(),
                "caption" to cleanCaption,
                "tag" to cleanTag,
                "imageBase64" to imageBase64,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "likedByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("circles").document(circleId).collection("posts").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePostLike(circleId: String, postId: String): Result<Unit> {
        val path = "circles/$circleId/posts/$postId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("circles").document(circleId).collection("posts").document(postId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val existingLikes = (snap.get("likedByUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: mutableListOf()
                if (uid in existingLikes) {
                    existingLikes.remove(uid)
                } else {
                    if (existingLikes.size < 50) existingLikes.add(uid)
                }
                tx.update(
                    docRef,
                    mapOf(
                        "likedByUids" to existingLikes,
                        "likesCount" to existingLikes.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(circleId: String, postId: String): Result<Unit> {
        val path = "circles/$circleId/posts/$postId"
        return try {
            requireUserId()
            db.collection("circles").document(circleId).collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeComments(circleId: String, postId: String, currentUserId: String): Flow<List<PostComment>> = flow {
        val path = "circles/$circleId/posts/$postId/comments"
        emitAll(
            db.collection("circles").document(circleId).collection("posts")
                .document(postId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun addComment(circleId: String, postId: String, text: String): Result<Unit> {
        val path = "circles/$circleId/posts/$postId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..400) { "Comment must be 1–400 characters." }

            val postRef = db.collection("circles").document(circleId).collection("posts").document(postId)
            val commentRef = postRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to displayNameOrFallback(),
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // ---- Shared Instagram Reels ----

    fun observeReels(circleId: String, currentUserId: String): Flow<List<SharedReel>> = flow {
        val path = "circles/$circleId/reels"
        emitAll(
            db.collection("circles").document(circleId).collection("reels")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedReel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun shareReel(
        circleId: String,
        metadata: ReelMetadata,
        captionNote: String,
    ): Result<Unit> {
        val path = "circles/$circleId/reels"
        return try {
            val uid = requireUserId()
            val note = captionNote.trim().take(300).ifBlank { null }
            val payload = mapOf(
                "sharedByUid" to uid,
                "sharedByName" to displayNameOrFallback(),
                "reelUrl" to metadata.parsedLink.canonicalUrl,
                "shortcode" to metadata.parsedLink.shortcode,
                "title" to metadata.title.take(200),
                "authorHandle" to metadata.authorHandle.take(100),
                "thumbnailUrl" to metadata.thumbnailUrl?.take(1000),
                "captionNote" to note,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "likedByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("circles").document(circleId).collection("reels").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReelLike(circleId: String, reelId: String): Result<Unit> {
        val path = "circles/$circleId/reels/$reelId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("circles").document(circleId).collection("reels").document(reelId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val existingLikes = (snap.get("likedByUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: mutableListOf()
                if (uid in existingLikes) {
                    existingLikes.remove(uid)
                } else {
                    if (existingLikes.size < 50) existingLikes.add(uid)
                }
                tx.update(
                    docRef,
                    mapOf(
                        "likedByUids" to existingLikes,
                        "likesCount" to existingLikes.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReel(circleId: String, reelId: String): Result<Unit> {
        val path = "circles/$circleId/reels/$reelId"
        return try {
            requireUserId()
            db.collection("circles").document(circleId).collection("reels").document(reelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeReelComments(circleId: String, reelId: String, currentUserId: String): Flow<List<PostComment>> = flow {
        val path = "circles/$circleId/reels/$reelId/comments"
        emitAll(
            db.collection("circles").document(circleId).collection("reels")
                .document(reelId).collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun addReelComment(circleId: String, reelId: String, text: String): Result<Unit> {
        val path = "circles/$circleId/reels/$reelId/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..400) { "Comment must be 1–400 characters." }

            val reelRef = db.collection("circles").document(circleId).collection("reels").document(reelId)
            val commentRef = reelRef.collection("comments").document()
            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to displayNameOrFallback(),
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                reelRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReelComment(circleId: String, reelId: String, commentId: String): Result<Unit> {
        val path = "circles/$circleId/reels/$reelId/comments/$commentId"
        return try {
            requireUserId()
            val reelRef = db.collection("circles").document(circleId).collection("reels").document(reelId)
            val commentRef = reelRef.collection("comments").document(commentId)
            db.runTransaction { tx ->
                val reelSnap = tx.get(reelRef)
                val currentCount = reelSnap.getLong("commentsCount") ?: 0L
                val nextCount = (currentCount - 1L).coerceAtLeast(0L)
                tx.delete(commentRef)
                tx.update(
                    reelRef,
                    mapOf(
                        "commentsCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ---- 24-Hour Ephemeral Snaps / Stories ----

    fun observeSnaps(circleId: String, currentUserId: String): Flow<List<Snap>> = flow {
        val path = "circles/$circleId/snaps"
        emitAll(
            db.collection("circles").document(circleId).collection("snaps")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Snap::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(OperationType.LIST, path, currentUserId)
        )
    }

    suspend fun createSnap(
        circleId: String,
        imageBase64: String,
        caption: String?,
    ): Result<Unit> {
        val path = "circles/$circleId/snaps"
        return try {
            val uid = requireUserId()
            require(imageBase64.isNotBlank() && imageBase64.length <= 300_000) {
                "Snap image is too large. Please pick a smaller photo."
            }
            val cleanCaption = caption?.trim()?.take(180)?.ifBlank { null }
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + SNAP_TTL_MS))
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to displayNameOrFallback(),
                "imageBase64" to imageBase64,
                "caption" to cleanCaption,
                "viewedByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt,
            ).filterValues { it != null }
            db.collection("circles").document(circleId).collection("snaps").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markSnapViewed(circleId: String, snapId: String): Result<Unit> {
        val path = "circles/$circleId/snaps/$snapId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("circles").document(circleId).collection("snaps").document(snapId)
            db.runTransaction { tx ->
                val doc = tx.get(ref)
                if (!doc.exists()) return@runTransaction
                val viewers = (doc.get("viewedByUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: mutableListOf()
                if (uid !in viewers && viewers.size < 50) {
                    viewers.add(uid)
                    tx.update(
                        ref,
                        mapOf(
                            "viewedByUids" to viewers,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSnap(circleId: String, snapId: String): Result<Unit> {
        val path = "circles/$circleId/snaps/$snapId"
        return try {
            requireUserId()
            db.collection("circles").document(circleId).collection("snaps").document(snapId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun purgeExpiredSnaps(circleId: String, expiredSnapIds: List<String>) {
        if (expiredSnapIds.isEmpty()) return
        try {
            val batch = db.batch()
            val snapsCol = db.collection("circles").document(circleId).collection("snaps")
            expiredSnapIds.take(25).forEach { id ->
                batch.delete(snapsCol.document(id))
            }
            batch.commit().await()
        } catch (_: Exception) {
            // Best-effort opportunistic purge; expired snaps are already hidden in UI.
        }
    }

    private companion object {
        const val SNAP_TTL_MS = 24L * 60L * 60L * 1000L
    }
}
