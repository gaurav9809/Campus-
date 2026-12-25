package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.InviteCodeDoc
import com.example.data.MemberRole
import com.example.data.MemberStatus
import com.example.ui.components.AvatarCircle
import com.example.ui.components.SecurityPill
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CircleScreen(
    circle: Circle,
    currentUserId: String,
    currentTheme: AppThemeOption,
    deviceFingerprint: String,
    inviteCodeDoc: InviteCodeDoc?,
    membersState: UiState<List<CircleMember>>,
    isBusy: Boolean,
    onApproveMember: (CircleMember) -> Unit,
    onRemoveMember: (CircleMember) -> Unit,
    onRotateCode: () -> Unit,
    onToggleInviteActive: (Boolean) -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenCircleSwitcher: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val isAdmin = circle.adminUid == currentUserId
    val allMembers = (membersState as? UiState.Success)?.data.orEmpty()
    val pendingMembers = allMembers.filter { it.parsedStatus == MemberStatus.PENDING }
    val approvedMembers = allMembers.filter { it.parsedStatus == MemberStatus.APPROVED }
    val inviteActive = inviteCodeDoc?.active ?: true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Invite Code Card
        item(key = "invite_card") {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Invite Code", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (inviteActive) "Share only with trusted college friends" else "Invites paused by admin",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isAdmin) {
                            Switch(
                                checked = inviteActive,
                                onCheckedChange = onToggleInviteActive,
                                modifier = Modifier.testTag("toggle_invite_active_switch"),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = circle.inviteCode,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Invite Code", circle.inviteCode))
                                        onShowMessage("Invite code ${circle.inviteCode} copied!")
                                    },
                                    modifier = Modifier.testTag("copy_invite_code_button"),
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy invite code")
                                }
                                IconButton(
                                    onClick = {
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Join my private encrypted circle \"${circle.name}\" on CampusCircle! Use invite code: ${circle.inviteCode}"
                                            )
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share Invite Code"))
                                    },
                                    modifier = Modifier.testTag("share_invite_code_button"),
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share invite code")
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            onClick = onRotateCode,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("rotate_invite_code_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate new code (invalidates old)")
                        }
                    }
                }
            }
        }

        // App Theme Card
        item(key = "theme_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text("App Theme", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${currentTheme.displayName} · ${currentTheme.subtitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenThemePicker,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("circle_theme_picker_button"),
                    ) {
                        Text("Change")
                    }
                }
            }
        }

        // Encryption Status Card
        item(key = "encryption_card") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SecurityPill(text = "End-to-End Encryption Active", icon = Icons.Filled.Lock)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Messages are encrypted on your phone with AES-256-GCM. The group key is wrapped with each approved friend's Android Keystore RSA-2048 public key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (deviceFingerprint.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Your Device Key: $deviceFingerprint",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }

        // Pending Requests Queue (Admin only)
        if (isAdmin && pendingMembers.isNotEmpty()) {
            item(key = "pending_header") {
                Text(
                    text = "Pending Approval (${pendingMembers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(pendingMembers, key = { "pending_${it.userId}" }) { member ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AvatarCircle(name = member.displayName, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Key: ${member.keyFingerprint}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { onRemoveMember(member) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("decline_member_${member.userId}"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Decline request", tint = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = { onApproveMember(member) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("approve_member_${member.userId}"),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Approve")
                        }
                    }
                }
            }
        }

        // Approved Members
        item(key = "members_header") {
            Text(
                text = "Squad Members (${approvedMembers.size}/50)",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        items(approvedMembers, key = { "member_${it.userId}" }) { member ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarCircle(name = member.displayName, size = 40.dp)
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
                        Text(
                            text = "Key: ${member.keyFingerprint}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isAdmin && member.userId != currentUserId && member.parsedRole != MemberRole.ADMIN) {
                        IconButton(
                            onClick = { onRemoveMember(member) },
                            modifier = Modifier.testTag("remove_member_${member.userId}"),
                        ) {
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

        // Actions
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(
                    onClick = onOpenCircleSwitcher,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("switch_or_create_circle_button"),
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Switch or Create Another Circle")
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
