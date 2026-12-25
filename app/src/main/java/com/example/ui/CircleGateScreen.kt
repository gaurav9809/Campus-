package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Circle
import com.example.data.UserMembership
import com.example.ui.components.SecurityPill
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CircleGateScreen(
    displayName: String,
    canCreateCircles: Boolean,
    existingCircles: List<Circle>,
    memberships: List<UserMembership>,
    deviceFingerprint: String,
    isBusy: Boolean,
    onCreateCircle: (name: String, description: String) -> Unit,
    onJoinWithCode: (code: String) -> Unit,
    onSelectCircle: (String) -> Unit,
    onDismiss: (() -> Unit)? = null,
    onSignOut: () -> Unit,
) {
    var mode by remember(canCreateCircles) { mutableIntStateOf(if (canCreateCircles) 0 else 1) } // 0 = Create, 1 = Join
    var circleName by remember { mutableStateOf("") }
    var circleDesc by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }

    val approvedIds = remember(existingCircles) { existingCircles.map { it.id }.toSet() }
    val pendingMemberships = remember(memberships, approvedIds) {
        memberships.filter { it.circleId !in approvedIds }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (onDismiss != null) "Switch or add circle" else "Welcome, ${displayName.substringBefore(" ")}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Invite-only squads with end-to-end encryption",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_circle_switcher_button"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close circle switcher")
                    }
                } else {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("gate_sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (deviceFingerprint.isNotBlank()) {
                SecurityPill(
                    text = "Device Key: $deviceFingerprint",
                    icon = Icons.Filled.Lock,
                )
                Spacer(Modifier.height(18.dp))
            }

            if (existingCircles.isNotEmpty() && onDismiss != null) {
                Text(
                    text = "Your Circles",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                existingCircles.forEach { circle ->
                    Card(
                        onClick = { onSelectCircle(circle.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .testTag("switch_circle_${circle.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(circle.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${circle.memberUids.size} members · Code ${circle.inviteCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = "Encrypted",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (canCreateCircles) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = { Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("mode_create_circle"),
                    ) {
                        Text("Create Circle")
                    }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = { Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("mode_join_circle"),
                    ) {
                        Text("Enter Invite")
                    }
                }
                Spacer(Modifier.height(16.dp))
            } else {
                SecurityPill(
                    text = "Invite-only access · Ask admin for a code",
                    icon = Icons.Filled.Key,
                    color = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                )
                Spacer(Modifier.height(14.dp))
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    if (canCreateCircles && mode == 0) {
                        Text(
                            text = "Start your private college circle",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "We'll generate a unique AES-256 group key and invite code. Only friends you approve can join.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = circleName,
                            onValueChange = { circleName = it.take(60) },
                            label = { Text("Circle Name") },
                            placeholder = { Text("e.g., Hostel Wing B, CS Batch '27") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("circle_name_input"),
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = circleDesc,
                            onValueChange = { circleDesc = it.take(200) },
                            label = { Text("Tagline (optional)") },
                            placeholder = { Text("Late night chai, memes & reels") },
                            maxLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("circle_desc_input"),
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { onCreateCircle(circleName, circleDesc) },
                            enabled = !isBusy && circleName.trim().length >= 2,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_circle_submit_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text("Create Encrypted Circle", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            text = "Join with a friend's invite code",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Enter the 6-character code shared by your circle admin. Your request goes to their approval queue.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = inviteCode,
                            onValueChange = { inviteCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                            label = { Text("Invite Code") },
                            placeholder = { Text("e.g., AB7K9P") },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                            textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invite_code_input"),
                        )
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { onJoinWithCode(inviteCode) },
                            enabled = !isBusy && inviteCode.length >= 6,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("join_circle_submit_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text("Request to Join", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (pendingMemberships.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Pending Admin Approval",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                pendingMemberships.forEach { membership ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.HourglassTop,
                                contentDescription = "Pending approval",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(membership.circleName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Waiting for admin to approve & share the encrypted group key.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (onDismiss == null) {
                Spacer(Modifier.height(20.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_gate_outline_button"),
                ) {
                    Text("Sign out of Google account", textAlign = TextAlign.Center)
                }
            }
        }
    }
}
