package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.AppUpdateInfo
import com.example.core.ImagePresets
import com.example.core.UiState
import com.example.core.bitmapToCompressedBase64
import com.example.core.decodeBase64Bitmap
import com.example.core.uriToCompressedBase64
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.InviteCodeDoc
import com.example.data.MemberRole
import com.example.data.MemberStatus
import com.example.data.Post
import com.example.data.Snap
import com.example.ui.components.AvatarCircle
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SecurityPill
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.storyRingBrush
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    circle: Circle,
    currentUserId: String,
    isAppCreator: Boolean,
    displayName: String,
    bio: String,
    avatarBase64: String?,
    currentTheme: AppThemeOption,
    deviceFingerprint: String,
    inviteCodeDoc: InviteCodeDoc?,
    membersState: UiState<List<CircleMember>>,
    postsState: UiState<List<Post>>,
    activeSnaps: List<Snap>,
    isBusy: Boolean,
    onUpdateProfile: (name: String, bio: String, avatarBase64: String?, clearAvatar: Boolean) -> Unit,
    onDeletePost: (String) -> Unit,
    onOpenPostComments: (Post) -> Unit,
    onDeleteSnap: (String) -> Unit,
    onAddSnap: () -> Unit,
    onApproveMember: (CircleMember) -> Unit,
    onRemoveMember: (CircleMember) -> Unit,
    onRotateCode: () -> Unit,
    onToggleInviteActive: (Boolean) -> Unit,
    notificationSoundLabel: String = "Default",
    availableUpdate: AppUpdateInfo? = null,
    onCheckForUpdates: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenThemePicker: () -> Unit,
    onOpenCircleSwitcher: () -> Unit,
    onOpenMemberProfile: (CircleMember) -> Unit,
    onOpenAdminPanel: () -> Unit = {},
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val isAdmin = circle.adminUid == currentUserId
    val allMembers = (membersState as? UiState.Success)?.data.orEmpty()
    val pendingMembers = allMembers.filter { it.parsedStatus == MemberStatus.PENDING }
    val approvedMembers = allMembers.filter { it.parsedStatus == MemberStatus.APPROVED }
    val allPosts = (postsState as? UiState.Success)?.data.orEmpty()
    val myPosts = remember(allPosts, currentUserId) { allPosts.filter { it.authorId == currentUserId } }
    val mySnaps = remember(activeSnaps, currentUserId) { activeSnaps.filter { it.authorId == currentUserId } }
    val inviteActive = inviteCodeDoc?.active ?: true
    val ringBrush = storyRingBrush()

    var selectedGridTab by remember { mutableIntStateOf(0) } // 0 = Posts Grid, 1 = Snaps Grid
    var showEditDialog by remember { mutableStateOf(false) }
    var showMembersSheet by remember { mutableStateOf(false) }
    var snapToDelete by remember { mutableStateOf<Snap?>(null) }
    var postToView by remember { mutableStateOf<Post?>(null) }

    val handle = remember(displayName) {
        displayName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "friend" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        // Instagram-style Profile Top Info
        item(key = "profile_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                // Handle + quick icons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "@$handle",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row {
                        IconButton(
                            onClick = onOpenThemePicker,
                            modifier = Modifier.testTag("profile_theme_button"),
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = "Change theme")
                        }
                        IconButton(
                            onClick = onOpenCircleSwitcher,
                            modifier = Modifier.testTag("profile_switch_circle_button"),
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = if (isAppCreator) "Switch or create circle" else "Switch circle")
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("profile_sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Avatar + Instagram Stats Row (Posts | Snaps | Members)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .clickable { showEditDialog = true }
                            .testTag("profile_avatar_edit_trigger"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .clip(CircleShape)
                                .then(
                                    if (mySnaps.isNotEmpty()) Modifier.border(3.dp, ringBrush, CircleShape)
                                    else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AvatarCircle(
                                name = displayName,
                                size = 78.dp,
                                avatarBase64 = avatarBase64,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(26.dp)
                                .align(Alignment.BottomEnd)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CameraAlt,
                                    contentDescription = "Change avatar photo",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ProfileStatColumn(
                            count = myPosts.size.toString(),
                            label = "Posts",
                            onClick = { selectedGridTab = 0 },
                        )
                        ProfileStatColumn(
                            count = mySnaps.size.toString(),
                            label = "Snaps",
                            onClick = { selectedGridTab = 1 },
                        )
                        ProfileStatColumn(
                            count = approvedMembers.size.toString(),
                            label = "Members",
                            badgeCount = if (isAdmin) pendingMembers.size else 0,
                            onClick = { showMembersSheet = true },
                            testTag = "profile_members_stat",
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Name, Role Badge, Bio
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (isAdmin) {
                        SecurityPill(
                            text = "Admin",
                            icon = Icons.Filled.AdminPanelSettings,
                            color = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                }

                if (bio.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${circle.name} · ${approvedMembers.size} users added · Invite-only",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(14.dp))

                // Instagram-style action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_profile_button"),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Profile", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { showMembersSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("view_members_button"),
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isAdmin && pendingMembers.isNotEmpty()) {
                                "Members (${pendingMembers.size}!)"
                            } else {
                                "Members (${approvedMembers.size})"
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }

                if (isAppCreator) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onOpenAdminPanel,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_open_admin_panel_button"),
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Admin Panel (Reels & Access)", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Notifications & Custom Sound quick setting card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenNotificationSettings)
                        .testTag("profile_notification_settings_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "Notifications & Sound",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Sound: $notificationSoundLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // In-app update check strip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (availableUpdate != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onCheckForUpdates)
                        .testTag("profile_check_updates_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = if (availableUpdate != null) {
                                        "Update available: v${availableUpdate.versionName}"
                                    } else {
                                        "App Updates"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Installed: v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = if (availableUpdate != null) "Update" else "Check",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Compact Circle Invite Code Strip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Invite Code · ${if (inviteActive) "Active" else "Paused"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = circle.inviteCode,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Invite Code", circle.inviteCode))
                                    onShowMessage("Invite code ${circle.inviteCode} copied!")
                                },
                                modifier = Modifier.testTag("profile_copy_code_button"),
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy invite code")
                            }
                            IconButton(
                                onClick = {
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join our private Loopin circle \"${circle.name}\"! Use invite code: ${circle.inviteCode}",
                                        )
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Invite Code"))
                                },
                                modifier = Modifier.testTag("profile_share_code_button"),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "Share invite code")
                            }
                        }
                    }
                }
            }
        }

        // Instagram-style Posts / Snaps Grid Switcher Tabs
        item(key = "profile_tabs") {
            TabRow(selectedTabIndex = selectedGridTab) {
                Tab(
                    selected = selectedGridTab == 0,
                    onClick = { selectedGridTab = 0 },
                    icon = { Icon(Icons.Filled.GridOn, contentDescription = "My posts") },
                    text = { Text("Posts (24h)") },
                    modifier = Modifier.testTag("profile_tab_posts"),
                )
                Tab(
                    selected = selectedGridTab == 1,
                    onClick = { selectedGridTab = 1 },
                    icon = { Icon(Icons.Filled.CameraAlt, contentDescription = "My snaps") },
                    text = { Text("Snaps (24h)") },
                    modifier = Modifier.testTag("profile_tab_snaps"),
                )
            }
        }

        if (selectedGridTab == 0) {
            if (myPosts.isEmpty()) {
                item(key = "my_posts_empty") {
                    EmptyStatePanel(
                        icon = Icons.Filled.GridOn,
                        title = "No active posts",
                        subtitle = "Your posts appear in this Instagram-style grid and auto-delete after 24 hours.",
                    )
                }
            } else {
                val rows = myPosts.chunked(3)
                items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowPosts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 1.5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        rowPosts.forEach { post ->
                            PostGridTile(
                                post = post,
                                modifier = Modifier.weight(1f),
                                onClick = { postToView = post },
                            )
                        }
                        repeat(3 - rowPosts.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            if (mySnaps.isEmpty()) {
                item(key = "my_snaps_empty") {
                    EmptyStatePanel(
                        icon = Icons.Filled.CameraAlt,
                        title = "No active snaps",
                        subtitle = "Snaps you share auto-delete after 24 hours — or you can delete them right here anytime.",
                        action = {
                            Button(onClick = onAddSnap, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send Snap")
                            }
                        },
                    )
                }
            } else {
                val rows = mySnaps.chunked(3)
                items(rows, key = { row -> "snap_" + row.joinToString("_") { it.id } }) { rowSnaps ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 1.5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        rowSnaps.forEach { snap ->
                            SnapProfileGridTile(
                                snap = snap,
                                modifier = Modifier.weight(1f),
                                onDelete = { snapToDelete = snap },
                            )
                        }
                        repeat(3 - rowSnaps.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Theme + E2E summary footer
        item(key = "profile_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Theme: ${currentTheme.displayName}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                currentTheme.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = onOpenThemePicker) { Text("Change") }
                    }
                }
                if (deviceFingerprint.isNotBlank()) {
                    SecurityPill(
                        text = "E2E Key: $deviceFingerprint",
                        icon = Icons.Filled.Lock,
                    )
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            currentName = displayName,
            currentBio = bio,
            currentAvatarBase64 = avatarBase64,
            isBusy = isBusy,
            onDismiss = { showEditDialog = false },
            onSave = { newName, newBio, newAvatar, clearAvatar ->
                onUpdateProfile(newName, newBio, newAvatar, clearAvatar)
                showEditDialog = false
            },
        )
    }

    if (showMembersSheet) {
        MembersDirectorySheet(
            circle = circle,
            currentUserId = currentUserId,
            isAdmin = isAdmin,
            inviteActive = inviteActive,
            pendingMembers = pendingMembers,
            approvedMembers = approvedMembers,
            isBusy = isBusy,
            onDismiss = { showMembersSheet = false },
            onApproveMember = onApproveMember,
            onRemoveMember = onRemoveMember,
            onRotateCode = onRotateCode,
            onToggleInviteActive = onToggleInviteActive,
            onTapMember = { member ->
                showMembersSheet = false
                onOpenMemberProfile(member)
            },
        )
    }

    if (postToView != null) {
        val post = postToView!!
        AlertDialog(
            onDismissRequest = { postToView = null },
            title = { Text(post.tag) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(post.caption, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "${post.likesCount} likes · ${post.commentsCount} comments · ${post.remainingLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onOpenPostComments(post)
                        postToView = null
                    }
                ) { Text("Comments") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDeletePost(post.id)
                        postToView = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
        )
    }

    if (snapToDelete != null) {
        val target = snapToDelete!!
        AlertDialog(
            onDismissRequest = { snapToDelete = null },
            title = { Text("Delete this Snap?") },
            text = { Text("It will be removed immediately for everyone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSnap(target.id)
                        snapToDelete = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { snapToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProfileStatColumn(
    count: String,
    label: String,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Text(
            text = if (badgeCount > 0) "$count (+$badgeCount)" else count,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PostGridTile(
    post: Post,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var bmp by remember(post.imageBase64) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(post.imageBase64) { bmp = decodeBase64Bitmap(post.imageBase64) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick),
    ) {
        val image = bmp
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = post.caption,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = post.caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(8.dp),
            )
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.58f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp),
        ) {
            Text(
                text = post.remainingLabel(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun SnapProfileGridTile(
    snap: Snap,
    modifier: Modifier = Modifier,
    onDelete: () -> Unit,
) {
    var bmp by remember(snap.imageBase64) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(snap.imageBase64) { bmp = decodeBase64Bitmap(snap.imageBase64) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        val image = bmp
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = snap.caption ?: "Snap",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.58f)) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete snap",
                    tint = Color.White,
                    modifier = Modifier.padding(5.dp).size(16.dp),
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.58f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp),
        ) {
            Text(
                text = snap.remainingLabel(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun EditProfileDialog(
    currentName: String,
    currentBio: String,
    currentAvatarBase64: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, bio: String, avatarBase64: String?, clearAvatar: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(currentName) }
    var bio by remember { mutableStateOf(currentBio) }
    var newAvatarBase64 by remember { mutableStateOf<String?>(null) }
    var clearAvatar by remember { mutableStateOf(false) }
    var isEncoding by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val previewAvatar = if (clearAvatar) null else (newAvatarBase64 ?: currentAvatarBase64)

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isEncoding = true
            errorMsg = null
            scope.launch {
                val b64 = uriToCompressedBase64(
                    context = context,
                    uri = uri,
                    maxEdgePx = ImagePresets.AVATAR_MAX_EDGE_PX,
                    maxBytes = ImagePresets.AVATAR_MAX_BYTES,
                )
                isEncoding = false
                if (b64 != null) {
                    newAvatarBase64 = b64
                    clearAvatar = false
                } else {
                    errorMsg = "Could not compress avatar image."
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            isEncoding = true
            errorMsg = null
            scope.launch {
                val b64 = bitmapToCompressedBase64(
                    bitmap = bitmap,
                    maxEdgePx = ImagePresets.AVATAR_MAX_EDGE_PX,
                    maxBytes = ImagePresets.AVATAR_MAX_BYTES,
                )
                isEncoding = false
                if (b64 != null) {
                    newAvatarBase64 = b64
                    clearAvatar = false
                } else {
                    errorMsg = "Could not process camera avatar."
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AvatarCircle(
                    name = name.ifBlank { currentName },
                    size = 86.dp,
                    avatarBase64 = previewAvatar,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isEncoding,
                        modifier = Modifier.height(48.dp).testTag("pick_avatar_gallery_button"),
                    ) {
                        Text("Gallery")
                    }
                    OutlinedButton(
                        onClick = { runCatching { cameraLauncher.launch(null) } },
                        enabled = !isEncoding,
                        modifier = Modifier.height(48.dp).testTag("pick_avatar_camera_button"),
                    ) {
                        Text("Camera")
                    }
                }
                if (previewAvatar != null) {
                    TextButton(
                        onClick = {
                            newAvatarBase64 = null
                            clearAvatar = true
                        }
                    ) { Text("Remove photo", color = MaterialTheme.colorScheme.error) }
                }
                if (isEncoding) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input"),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(200) },
                    label = { Text("Bio (optional)") },
                    placeholder = { Text("College life · Reels & chai") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio_input"),
                )
                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), bio.trim(), newAvatarBase64, clearAvatar) },
                enabled = name.trim().isNotEmpty() && !isEncoding && !isBusy,
                modifier = Modifier.testTag("save_profile_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MembersDirectorySheet(
    circle: Circle,
    currentUserId: String,
    isAdmin: Boolean,
    inviteActive: Boolean,
    pendingMembers: List<CircleMember>,
    approvedMembers: List<CircleMember>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onApproveMember: (CircleMember) -> Unit,
    onRemoveMember: (CircleMember) -> Unit,
    onRotateCode: () -> Unit,
    onToggleInviteActive: (Boolean) -> Unit,
    onTapMember: (CircleMember) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Members (${approvedMembers.size}/50)",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
            if (isAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Accept invite code joins", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = inviteActive, onCheckedChange = onToggleInviteActive)
                }
                TextButton(
                    onClick = onRotateCode,
                    enabled = !isBusy,
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rotate invite code (${circle.inviteCode})")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isAdmin && pendingMembers.isNotEmpty()) {
                    item(key = "pending_hdr") {
                        Text(
                            text = "Pending Approval (${pendingMembers.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(pendingMembers, key = { "p_${it.userId}" }) { member ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvatarCircle(
                                    name = member.displayName,
                                    size = 40.dp,
                                    avatarBase64 = member.avatarBase64,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Requested access",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onRemoveMember(member) }, enabled = !isBusy) {
                                    Icon(Icons.Filled.Close, contentDescription = "Decline", tint = MaterialTheme.colorScheme.error)
                                }
                                Button(
                                    onClick = { onApproveMember(member) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve")
                                }
                            }
                        }
                    }
                }

                items(approvedMembers, key = { "a_${it.userId}" }) { member ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTapMember(member) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarCircle(
                                name = member.displayName,
                                size = 42.dp,
                                avatarBase64 = member.avatarBase64,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = member.displayName + if (member.userId == currentUserId) " (You)" else "",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    if (member.parsedRole == MemberRole.ADMIN) {
                                        Icon(
                                            Icons.Filled.AdminPanelSettings,
                                            contentDescription = "Admin",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                if (!member.bio.isNullOrBlank()) {
                                    Text(
                                        text = member.bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (isAdmin && member.userId != currentUserId && member.parsedRole != MemberRole.ADMIN) {
                                IconButton(onClick = { onRemoveMember(member) }) {
                                    Icon(
                                        Icons.Filled.PersonRemove,
                                        contentDescription = "Remove member",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberProfileSheet(
    member: CircleMember,
    totalMembers: Int,
    posts: List<Post>,
    snaps: List<Snap>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val memberPosts = remember(posts, member.userId) { posts.filter { it.authorId == member.userId } }
    val memberSnaps = remember(snaps, member.userId) { snaps.filter { it.authorId == member.userId } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AvatarCircle(
                    name = member.displayName,
                    size = 76.dp,
                    avatarBase64 = member.avatarBase64,
                )
                Spacer(Modifier.width(16.dp))
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ProfileStatColumn(count = memberPosts.size.toString(), label = "Posts", onClick = {})
                    ProfileStatColumn(count = memberSnaps.size.toString(), label = "Snaps", onClick = {})
                    ProfileStatColumn(count = totalMembers.toString(), label = "Members", onClick = {})
                }
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = member.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    if (member.parsedRole == MemberRole.ADMIN) {
                        SecurityPill(
                            text = "Admin",
                            icon = Icons.Filled.AdminPanelSettings,
                            color = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                }
                if (!member.bio.isNullOrBlank()) {
                    Text(
                        text = member.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (memberPosts.isEmpty()) {
                Text(
                    text = "No active posts from ${member.displayName} right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                memberPosts.chunked(3).forEach { rowPosts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        rowPosts.forEach { post ->
                            PostGridTile(
                                post = post,
                                modifier = Modifier.weight(1f),
                                onClick = {},
                            )
                        }
                        repeat(3 - rowPosts.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
