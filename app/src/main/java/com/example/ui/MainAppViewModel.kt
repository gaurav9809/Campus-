package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppUpdateChecker
import com.example.core.AppUpdateInfo
import com.example.core.UiState
import com.example.core.friendlyFirestoreMessage
import com.example.data.AppUpdateConfig
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.CircleRepository
import com.example.data.DecryptedMessageItem
import com.example.data.InstagramReelClient
import com.example.data.InviteCodeDoc
import com.example.data.MemberStatus
import com.example.data.MessageType
import com.example.data.Post
import com.example.data.PostComment
import com.example.data.SharedReel
import com.example.data.Snap
import com.example.data.SnapAuthorGroup
import com.example.data.UserMembership
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.crypto.SecretKey

@OptIn(ExperimentalCoroutinesApi::class)
class MainAppViewModel(
    private val repository: CircleRepository,
    val currentUserId: String,
    val currentUserDisplayName: String,
) : ViewModel() {

    val isAppCreator: Boolean = repository.isCurrentUserAppCreator()

    private val _selectedCircleId = MutableStateFlow<String?>(null)
    val selectedCircleId: StateFlow<String?> = _selectedCircleId.asStateFlow()

    private val _showCircleSwitcher = MutableStateFlow(false)
    val showCircleSwitcher: StateFlow<Boolean> = _showCircleSwitcher.asStateFlow()

    private val _activeGroupKey = MutableStateFlow<SecretKey?>(null)
    val activeGroupKey: StateFlow<SecretKey?> = _activeGroupKey.asStateFlow()

    private val _deviceFingerprint = MutableStateFlow("")
    val deviceFingerprint: StateFlow<String> = _deviceFingerprint.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _selectedPostForComments = MutableStateFlow<Post?>(null)
    val selectedPostForComments: StateFlow<Post?> = _selectedPostForComments.asStateFlow()

    private val _activeReelForPlayer = MutableStateFlow<SharedReel?>(null)
    val activeReelForPlayer: StateFlow<SharedReel?> = _activeReelForPlayer.asStateFlow()

    private val _selectedReelForComments = MutableStateFlow<SharedReel?>(null)
    val selectedReelForComments: StateFlow<SharedReel?> = _selectedReelForComments.asStateFlow()

    private val _activeSnapGroupAuthorId = MutableStateFlow<String?>(null)
    val activeSnapGroupAuthorId: StateFlow<String?> = _activeSnapGroupAuthorId.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    val circlesState: StateFlow<UiState<List<Circle>>> = repository.observeMyCircles(currentUserId)
        .map<List<Circle>, UiState<List<Circle>>> { circles ->
            if (_selectedCircleId.value == null && circles.isNotEmpty()) {
                _selectedCircleId.value = circles.first().id
            } else if (_selectedCircleId.value != null && circles.none { it.id == _selectedCircleId.value }) {
                _selectedCircleId.value = circles.firstOrNull()?.id
            }
            UiState.Success(circles)
        }
        .catch { error -> emit(unwrapToError(error, "Failed to load circles")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val appUpdateConfig: StateFlow<AppUpdateConfig?> = repository.observeAppUpdateConfig(currentUserId)
        .catch { error ->
            if (error is CancellationException && !hasFirestoreCause(error)) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val myUserProfile: StateFlow<UserProfile?> = repository.observeMyUserProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException && !hasFirestoreCause(error)) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val effectiveDisplayName: StateFlow<String> = myUserProfile
        .map { it?.displayName?.trim()?.ifBlank { null } ?: currentUserDisplayName }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), currentUserDisplayName)

    val effectiveAvatarBase64: StateFlow<String?> = myUserProfile
        .map { it?.avatarBase64 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val effectiveBio: StateFlow<String> = myUserProfile
        .map { it?.bio.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), "")

    val membershipsState: StateFlow<List<UserMembership>> = repository.observeMyMemberships(currentUserId)
        .catch { error ->
            if (error is CancellationException && !hasFirestoreCause(error)) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val activeCircle: StateFlow<Circle?> = combine(circlesState, _selectedCircleId) { state, selectedId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val membersState: StateFlow<UiState<List<CircleMember>>> = activeCircle
        .flatMapLatest { circle ->
            if (circle == null) {
                flowOf<UiState<List<CircleMember>>>(UiState.Success(emptyList()))
            } else {
                repository.observeCircleMembers(circle.id, currentUserId)
                    .map<List<CircleMember>, UiState<List<CircleMember>>> { members ->
                        // Automatically unwrap E2E group key from my own approved member doc
                        val me = members.firstOrNull { it.userId == currentUserId }
                        val wrapped = me?.wrappedGroupKeyBase64
                        if (!wrapped.isNullOrBlank()) {
                            val cached = repository.cryptoManager.getCachedCircleKey(circle.id)
                            if (cached != null) {
                                _activeGroupKey.value = cached
                            } else {
                                val unwrapped = repository.cryptoManager.unwrapGroupKey(currentUserId, wrapped)
                                if (unwrapped != null) {
                                    repository.cryptoManager.cacheCircleKey(circle.id, unwrapped)
                                    _activeGroupKey.value = unwrapped
                                } else {
                                    _activeGroupKey.value = null
                                }
                            }
                        } else {
                            _activeGroupKey.value = repository.cryptoManager.getCachedCircleKey(circle.id)
                        }
                        UiState.Success(members)
                    }
                    .catch { error -> emit(unwrapToError(error, "Failed to load members")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val inviteCodeDoc: StateFlow<InviteCodeDoc?> = activeCircle
        .flatMapLatest { circle ->
            if (circle == null) flowOf(null)
            else repository.observeInviteCodeDoc(circle.inviteCode, currentUserId)
                .catch { error ->
                    if (error is CancellationException && !hasFirestoreCause(error)) throw error
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val messagesState: StateFlow<UiState<List<DecryptedMessageItem>>> = combine(
        activeCircle.flatMapLatest { circle ->
            if (circle == null) flowOf<UiState<List<com.example.data.EncryptedMessage>>>(UiState.Success(emptyList()))
            else repository.observeEncryptedMessages(circle.id, currentUserId)
                .map<List<com.example.data.EncryptedMessage>, UiState<List<com.example.data.EncryptedMessage>>> {
                    UiState.Success(it)
                }
                .catch { error -> emit(unwrapToError(error, "Failed to load encrypted chat")) }
        },
        _activeGroupKey
    ) { msgState, groupKey ->
        when (msgState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> msgState
            is UiState.Success -> {
                val decrypted = msgState.data.map { enc ->
                    val plain = if (!enc.deleted && groupKey != null) {
                        repository.cryptoManager.decryptMessage(enc.ciphertext, enc.iv, groupKey)
                    } else null
                    DecryptedMessageItem(
                        id = enc.id,
                        senderId = enc.senderId,
                        senderName = enc.senderName,
                        plaintext = plain,
                        messageType = enc.parsedType,
                        createdAt = enc.createdAt,
                        decryptedSuccessfully = !enc.deleted && plain != null,
                        isDeleted = enc.deleted,
                    )
                }
                UiState.Success(decrypted)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val postsState: StateFlow<UiState<List<Post>>> = activeCircle
        .flatMapLatest { circle ->
            if (circle == null) flowOf<UiState<List<Post>>>(UiState.Success(emptyList()))
            else repository.observePosts(circle.id, currentUserId)
                .map<List<Post>, UiState<List<Post>>> { rawPosts ->
                    val now = System.currentTimeMillis()
                    val (expired, active) = rawPosts.partition { it.isExpired(now) }
                    if (expired.isNotEmpty()) {
                        viewModelScope.launch {
                            repository.purgeExpiredPosts(circle.id, expired.map { it.id })
                        }
                    }
                    UiState.Success(active)
                }
                .catch { error -> emit(unwrapToError(error, "Failed to load posts")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val commentsState: StateFlow<UiState<List<PostComment>>> = combine(activeCircle, _selectedPostForComments) { circle, post ->
        circle?.id to post?.id
    }.flatMapLatest { (circleId, postId) ->
        if (circleId == null || postId == null) {
            flowOf<UiState<List<PostComment>>>(UiState.Success(emptyList()))
        } else {
            repository.observeComments(circleId, postId, currentUserId)
                .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                .catch { error -> emit(unwrapToError(error, "Failed to load comments")) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Success(emptyList()))

    val reelsState: StateFlow<UiState<List<SharedReel>>> = activeCircle
        .flatMapLatest { circle ->
            if (circle == null) flowOf<UiState<List<SharedReel>>>(UiState.Success(emptyList()))
            else repository.observeReels(circle.id, currentUserId)
                .map<List<SharedReel>, UiState<List<SharedReel>>> { UiState.Success(it) }
                .catch { error -> emit(unwrapToError(error, "Failed to load reels")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val reelCommentsState: StateFlow<UiState<List<PostComment>>> = combine(activeCircle, _selectedReelForComments) { circle, reel ->
        circle?.id to reel?.id
    }.flatMapLatest { (circleId, reelId) ->
        if (circleId == null || reelId == null) {
            flowOf<UiState<List<PostComment>>>(UiState.Success(emptyList()))
        } else {
            repository.observeReelComments(circleId, reelId, currentUserId)
                .map<List<PostComment>, UiState<List<PostComment>>> { UiState.Success(it) }
                .catch { error -> emit(unwrapToError(error, "Failed to load reel comments")) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Success(emptyList()))

    private val _snapsLoadedForCircleId = MutableStateFlow<String?>(null)
    val snapsLoadedForCircleId: StateFlow<String?> = _snapsLoadedForCircleId.asStateFlow()

    val activeSnapsList: StateFlow<List<Snap>> = activeCircle
        .flatMapLatest { circle ->
            if (circle == null) flowOf(emptyList())
            else repository.observeSnaps(circle.id, currentUserId)
                .map { rawSnaps ->
                    val now = System.currentTimeMillis()
                    val (expired, active) = rawSnaps.partition { it.isExpired(now) }
                    if (expired.isNotEmpty()) {
                        viewModelScope.launch {
                            repository.purgeExpiredSnaps(circle.id, expired.map { it.id })
                        }
                    }
                    _snapsLoadedForCircleId.value = circle.id
                    active.sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    if (error is CancellationException && !hasFirestoreCause(error)) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val snapGroupsState: StateFlow<List<SnapAuthorGroup>> = activeSnapsList
        .map { active ->
            active
                .groupBy { it.authorId }
                .map { (authorId, list) ->
                    val ordered = list.sortedBy { it.createdAt?.seconds ?: 0L }
                    SnapAuthorGroup(
                        authorId = authorId,
                        authorName = ordered.last().authorName,
                        snaps = ordered,
                        hasUnseen = ordered.any { currentUserId !in it.viewedByUids },
                    )
                }
                .sortedWith(
                    compareByDescending<SnapAuthorGroup> { it.authorId == currentUserId }
                        .thenByDescending { it.hasUnseen }
                        .thenByDescending { it.snaps.lastOrNull()?.createdAt?.seconds ?: 0L }
                )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    init {
        viewModelScope.launch {
            runCatching {
                _deviceFingerprint.value = repository.cryptoManager.getOrCreateDeviceKeyInfo(currentUserId).fingerprint
            }
            repository.syncUserProfile()
        }
    }

    fun selectCircle(circleId: String) {
        _selectedCircleId.value = circleId
        _activeGroupKey.value = repository.cryptoManager.getCachedCircleKey(circleId)
        _showCircleSwitcher.value = false
    }

    fun openCircleSwitcher(show: Boolean) {
        _showCircleSwitcher.value = show
    }

    fun updateMyProfile(
        displayName: String,
        bio: String,
        avatarBase64: String?,
        clearAvatar: Boolean,
    ) {
        val circleIds = (circlesState.value as? UiState.Success)?.data?.map { it.id }.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMyProfile(
                displayName = displayName,
                bio = bio,
                avatarBase64 = avatarBase64,
                clearAvatar = clearAvatar,
                circleIds = circleIds,
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Profile updated!")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun createCircle(name: String, description: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createCircle(name, description)
            _isBusy.value = false
            res.onSuccess { circle ->
                _selectedCircleId.value = circle.id
                _activeGroupKey.value = repository.cryptoManager.getCachedCircleKey(circle.id)
                _showCircleSwitcher.value = false
                _events.tryEmit("Circle \"${circle.name}\" created! Invite code: ${circle.inviteCode}")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun joinWithInviteCode(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.requestToJoinWithCode(code)
            _isBusy.value = false
            res.onSuccess { circleName ->
                _events.tryEmit("Request sent to \"$circleName\". Ask the admin to approve you.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun approveMember(member: CircleMember) {
        val circle = activeCircle.value ?: return
        val groupKey = _activeGroupKey.value
        if (groupKey == null) {
            _events.tryEmit("Group encryption key not unlocked on this device.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.approveMember(circle.id, member, groupKey)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("${member.displayName} approved with encrypted group key.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun removeOrDeclineMember(member: CircleMember) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.removeOrDeclineMember(circle.id, member.userId)
            _isBusy.value = false
            res.onSuccess {
                val action = if (member.parsedStatus == MemberStatus.PENDING) "declined" else "removed"
                _events.tryEmit("${member.displayName} $action.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun rotateInviteCode() {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.rotateInviteCode(circle)
            _isBusy.value = false
            res.onSuccess { newCode ->
                _events.tryEmit("New invite code: $newCode (old code deactivated)")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun toggleInviteActive(active: Boolean) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.toggleInviteActive(circle.inviteCode, active)
                .onSuccess {
                    _events.tryEmit(if (active) "Invite code enabled" else "Invite code paused")
                }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun setCircleReelsEnabled(enabled: Boolean) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.setCircleReelsEnabled(circle.id, enabled)
                .onSuccess {
                    _events.tryEmit(if (enabled) "Reels enabled for everyone!" else "Reels paused for members.")
                }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun broadcastReelToAll(reel: SharedReel) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.setBroadcastReel(circle.id, reel.id, reel.title.ifBlank { "Shared Reel" })
                .onSuccess {
                    _events.tryEmit("Showing \"${reel.title.ifBlank { "Reel" }}\" live to all allowed members!")
                }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun stopBroadcastReel() {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.setBroadcastReel(circle.id, null, null)
                .onSuccess { _events.tryEmit("Stopped Watch-Together broadcast.") }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun setMemberReelsAccess(member: CircleMember, allowed: Boolean) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.setMemberReelsAccess(circle.id, member.userId, allowed)
                .onSuccess {
                    val state = if (allowed) "allowed" else "blocked"
                    _events.tryEmit("${member.displayName} is now $state to watch Reels.")
                }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun sendMessage(text: String, type: MessageType = MessageType.TEXT) {
        val circle = activeCircle.value ?: return
        val groupKey = _activeGroupKey.value
        if (groupKey == null) {
            _events.tryEmit("Waiting for encryption key before sending messages.")
            return
        }
        viewModelScope.launch {
            repository.sendEncryptedMessage(
                circleId = circle.id,
                plaintext = text,
                groupKey = groupKey,
                messageType = type,
                senderNameOverride = effectiveDisplayName.value,
            )
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deleteMessage(messageId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.deleteMessage(circle.id, messageId)
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun createPost(caption: String, tag: String, imageBase64: String?) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createPost(
                circleId = circle.id,
                caption = caption,
                tag = tag,
                imageBase64 = imageBase64,
                authorNameOverride = effectiveDisplayName.value,
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Posted! Auto-deletes in 24 hours.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun togglePostLike(postId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.togglePostLike(circle.id, postId)
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deletePost(postId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.deletePost(circle.id, postId)
                .onSuccess { _events.tryEmit("Post deleted") }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun openComments(post: Post?) {
        _selectedPostForComments.value = post
    }

    fun addComment(postId: String, text: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.addComment(circle.id, postId, text, authorNameOverride = effectiveDisplayName.value)
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun shareInstagramReel(
        rawUrl: String,
        note: String,
        alsoSendToChat: Boolean,
        broadcastLive: Boolean = false,
    ) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val metaRes = InstagramReelClient.fetchMetadata(rawUrl)
            metaRes.onSuccess { metadata ->
                val saveRes = repository.shareReel(
                    circleId = circle.id,
                    metadata = metadata,
                    captionNote = note,
                    sharedByNameOverride = effectiveDisplayName.value,
                )
                saveRes.onSuccess { reelId ->
                    val canBroadcast = isAppCreator || circle.adminUid == currentUserId
                    val broadcasted = if (broadcastLive && canBroadcast) {
                        repository.setBroadcastReel(
                            circleId = circle.id,
                            reelId = reelId,
                            title = metadata.title.ifBlank { "Shared Reel" },
                        ).isSuccess
                    } else false

                    if (alsoSendToChat) {
                        val key = _activeGroupKey.value
                        if (key != null) {
                            val chatMsg = buildString {
                                if (note.isNotBlank()) append(note.trim()).append("\n")
                                append(metadata.parsedLink.canonicalUrl)
                            }
                            repository.sendEncryptedMessage(
                                circleId = circle.id,
                                plaintext = chatMsg,
                                groupKey = key,
                                messageType = MessageType.REEL,
                                senderNameOverride = effectiveDisplayName.value,
                            )
                        }
                    }
                    val apiNote = when {
                        broadcasted -> "Reel shared & showing live to all allowed members!"
                        metadata.fetchedViaOfficialApi -> "Reel added via Instagram API!"
                        else -> "Reel added! Friends can watch without Insta login."
                    }
                    _events.tryEmit(apiNote)
                }.onFailure { err ->
                    _events.tryEmit(friendlyFirestoreMessage(err))
                }
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Invalid Instagram Reel link")
            }
            _isBusy.value = false
        }
    }

    fun toggleReelLike(reelId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.toggleReelLike(circle.id, reelId)
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deleteReel(reelId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.deleteReel(circle.id, reelId)
                .onSuccess { _events.tryEmit("Reel removed") }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun openReelPlayer(reel: SharedReel?) {
        _activeReelForPlayer.value = reel
    }

    fun openReelComments(reel: SharedReel?) {
        _selectedReelForComments.value = reel
    }

    fun addReelComment(reelId: String, text: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.addReelComment(circle.id, reelId, text, authorNameOverride = effectiveDisplayName.value)
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun deleteReelComment(reelId: String, commentId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.deleteReelComment(circle.id, reelId, commentId)
                .onSuccess { _events.tryEmit("Comment deleted") }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun openReelByUrl(url: String) {
        val parsed = InstagramReelClient.parseAndValidateReelUrl(url) ?: return
        _activeReelForPlayer.value = SharedReel(
            id = parsed.shortcode,
            reelUrl = parsed.canonicalUrl,
            shortcode = parsed.shortcode,
            title = "Shared Reel",
            authorHandle = "instagram",
        )
    }

    fun openSnapGroup(authorId: String?) {
        _activeSnapGroupAuthorId.value = authorId
    }

    fun createSnap(
        imageBase64: String,
        caption: String?,
        mediaType: String = "IMAGE",
        videoBase64: String? = null,
    ) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createSnap(
                circleId = circle.id,
                imageBase64 = imageBase64,
                caption = caption,
                authorNameOverride = effectiveDisplayName.value,
                mediaType = mediaType,
                videoBase64 = videoBase64,
            )
            _isBusy.value = false
            res.onSuccess {
                val label = if (mediaType == "VIDEO") "Video Snap" else "Snap"
                _events.tryEmit("$label sent! Auto-deletes after 24 hours.")
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun markSnapViewed(snapId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.markSnapViewed(circle.id, snapId)
        }
    }

    fun deleteSnap(snapId: String) {
        val circle = activeCircle.value ?: return
        viewModelScope.launch {
            repository.deleteSnap(circle.id, snapId)
                .onSuccess { _events.tryEmit("Snap deleted") }
                .onFailure { err -> _events.tryEmit(friendlyFirestoreMessage(err)) }
        }
    }

    fun replyToSnap(snap: Snap, replyText: String) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        val label = if (!snap.caption.isNullOrBlank()) "\"${snap.caption.take(30)}\"" else "your Snap"
        sendMessage("Replied to ${snap.authorName} ($label): $clean", MessageType.TEXT)
        _events.tryEmit("Encrypted reply sent to chat!")
    }

    fun checkForAppUpdates(userInitiated: Boolean = false) {
        viewModelScope.launch {
            val found = AppUpdateChecker.checkForUpdate(appUpdateConfig.value)
            _availableUpdate.value = found
            if (found != null) {
                _showUpdateDialog.value = true
            } else if (userInitiated) {
                _events.tryEmit("You are on the latest version!")
            }
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun saveAppUpdateConfig(
        versionCode: Int,
        versionName: String,
        apkUrl: String?,
        releaseNotes: String?,
        githubRepo: String?,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveAppUpdateConfig(
                latestVersionCode = versionCode,
                latestVersionName = versionName,
                apkUrl = apkUrl,
                releaseNotes = releaseNotes,
                githubRepo = githubRepo,
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("App update config saved!")
                checkForAppUpdates(userInitiated = false)
            }.onFailure { err ->
                _events.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun clearSessionKeys() {
        repository.cryptoManager.clearSessionKeys()
        _activeGroupKey.value = null
    }

    private fun hasFirestoreCause(error: Throwable): Boolean =
        generateSequence(error) { it.cause }
            .any { it is FirebaseFirestoreException }

    private fun unwrapToError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, fallback, root)
        return UiState.Error(friendlyFirestoreMessage(root))
    }

    private companion object {
        const val TAG = "MainAppVM"
        const val STOP_TIMEOUT = 5000L
    }
}
