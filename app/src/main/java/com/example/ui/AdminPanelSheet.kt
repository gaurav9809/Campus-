package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Circle
import com.example.data.CircleMember
import com.example.data.CircleRepository
import com.example.data.MemberRole
import com.example.data.MemberStatus
import com.example.data.SharedReel
import com.example.ui.components.AvatarCircle
import com.example.ui.components.SecurityPill

/**
 * Creator-only Admin Panel locked to jangidgaurav184@gmail.com.
 * Controls circle-wide & per-member Reels access, live Watch-Together Reel sync,
 * pending approvals, and invite codes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelSheet(
    circle: Circle,
    currentUserId: String,
    inviteActive: Boolean,
    members: List<CircleMember>,
    reels: List<SharedReel>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onToggleCircleReels: (Boolean) -> Unit,
    onBroadcastReel: (SharedReel) -> Unit,
    onStopBroadcast: () -> Unit,
    onSetMemberReelsAccess: (CircleMember, Boolean) -> Unit,
    onApproveMember: (CircleMember) -> Unit,
    onRemoveMember: (CircleMember) -> Unit,
    onToggleInviteActive: (Boolean) -> Unit,
    onRotateCode: () -> Unit,
    onShareNewReel: () -> Unit,
    onOpenCreateGroup: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pendingMembers = members.filter { it.parsedStatus == MemberStatus.PENDING }
    val approvedMembers = members.filter { it.parsedStatus == MemberStatus.APPROVED }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "admin_hdr") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            text = "Admin Control Panel",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    SecurityPill(
                        text = "Locked to ${CircleRepository.APP_ADMIN_EMAIL}",
                        icon = Icons.Filled.AdminPanelSettings,
                        color = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                }
            }

            // Honest safety note explaining Watch-Together vs private Instagram login/screen sharing
            item(key = "admin_ig_notice") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "For account safety, personal Instagram login/cookie sharing is disabled. Use Watch-Together below to push public Reels live to allowed friends inside the Reels tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Master Reels Switch & Live Watch-Together Card
            item(key = "admin_reels_master") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reels Access (Everyone)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = if (circle.reelsEnabled) "Allowed members can watch Reels" else "Paused for all members",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = circle.reelsEnabled,
                                onCheckedChange = onToggleCircleReels,
                                modifier = Modifier.testTag("admin_master_reels_switch"),
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Watch-Together Broadcast", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = if (!circle.activeBroadcastReelId.isNullOrBlank()) {
                                        "Live: ${circle.activeBroadcastTitle ?: "Shared Reel"}"
                                    } else {
                                        "Pick a Reel below to show on everyone's screen"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!circle.activeBroadcastReelId.isNullOrBlank()) {
                                        MaterialTheme.colorScheme.primary
                                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!circle.activeBroadcastReelId.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = onStopBroadcast,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp).testTag("admin_stop_broadcast_button"),
                                ) {
                                    Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop")
                                }
                            } else {
                                TextButton(onClick = onShareNewReel) {
                                    Text("+ Add Reel")
                                }
                            }
                        }
                    }
                }
            }

            if (reels.isNotEmpty()) {
                item(key = "broadcast_list_hdr") {
                    Text(
                        text = "Push a Reel Live (${reels.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(reels.take(10), key = { "bc_${it.id}" }) { reel ->
                    val isLive = circle.activeBroadcastReelId == reel.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isLive) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Filled.Cast else Icons.Filled.PlayCircle,
                                contentDescription = null,
                                tint = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reel.title.ifBlank { "Shared Reel" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${reel.authorHandle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { if (isLive) onStopBroadcast() else onBroadcastReel(reel) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(48.dp).testTag("admin_push_reel_${reel.id}"),
                            ) {
                                Text(if (isLive) "Live" else "Show All")
                            }
                        }
                    }
                }
            }

            // Invite Controls
            item(key = "admin_invite_controls") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Invite Code (${circle.inviteCode})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Switch(checked = inviteActive, onCheckedChange = onToggleInviteActive)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onRotateCode, enabled = !isBusy) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Rotate Code")
                            }
                            TextButton(onClick = onOpenCreateGroup) {
                                Text("New Group")
                            }
                        }
                    }
                }
            }

            // Pending Join Requests
            if (pendingMembers.isNotEmpty()) {
                item(key = "admin_pending_hdr") {
                    Text(
                        text = "Pending Requests (${pendingMembers.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                items(pendingMembers, key = { "ap_${it.userId}" }) { member ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarCircle(name = member.displayName, size = 38.dp, avatarBase64 = member.avatarBase64)
                            Spacer(Modifier.width(10.dp))
                            Text(member.displayName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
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
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Allow")
                            }
                        }
                    }
                }
            }

            // Per-Member Reels Permission Toggles
            item(key = "admin_members_hdr") {
                Text(
                    text = "Allow Users to Watch Reels (${approvedMembers.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(approvedMembers, key = { "am_${it.userId}" }) { member ->
                val isSelf = member.userId == currentUserId || member.parsedRole == MemberRole.ADMIN
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AvatarCircle(name = member.displayName, size = 38.dp, avatarBase64 = member.avatarBase64)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.displayName + if (isSelf) " (Admin)" else "",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (isSelf || member.canWatchReels) "Reels allowed" else "Reels blocked by admin",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelf || member.canWatchReels) {
                                    MaterialTheme.colorScheme.secondary
                                } else MaterialTheme.colorScheme.error,
                            )
                        }
                        if (!isSelf) {
                            Switch(
                                checked = member.canWatchReels,
                                onCheckedChange = { allowed -> onSetMemberReelsAccess(member, allowed) },
                                modifier = Modifier.testTag("admin_reel_access_${member.userId}"),
                            )
                        }
                    }
                }
            }
        }
    }
}
