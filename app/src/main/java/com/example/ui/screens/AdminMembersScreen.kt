package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaFormatters
import com.example.data.model.SubscriptionHistoryEntry
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.ui.components.CinovaConfirmDialog
import com.example.ui.components.CinovaEmptyState
import com.example.ui.components.SubscriptionStatusChip
import com.example.ui.components.TierBadge
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private enum class MemberFilter(val label: String) {
    ALL("All Members"),
    ACTIVE("Active Members"),
    EXPIRED("Expired Members"),
}

@Composable
fun AdminMembersScreen(
    members: List<CinovaAccount>,
    plans: List<SubscriptionPlan>,
    history: List<SubscriptionHistoryEntry>,
    nowTickMillis: Long,
    onCancelSubscription: (CinovaAccount, String) -> Unit,
    onRevokeSession: (CinovaAccount) -> Unit,
    onGrantOrExtend: (CinovaAccount, SubscriptionPlan, String) -> Unit,
) {
    var filter by remember { mutableStateOf(MemberFilter.ALL) }
    var search by remember { mutableStateOf("") }
    var selectedMember by remember { mutableStateOf<CinovaAccount?>(null) }

    val filtered = remember(members, filter, search, nowTickMillis) {
        members.filter { m ->
            val st = m.effectiveSubscriptionStatus(nowTickMillis)
            val matchesFilter = when (filter) {
                MemberFilter.ALL -> true
                MemberFilter.ACTIVE -> st == SubscriptionStatus.ACTIVE
                MemberFilter.EXPIRED -> st == SubscriptionStatus.EXPIRED
            }
            val matchesSearch = search.isBlank() || m.username.contains(search.trim(), ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Members (${members.size})", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search member username...", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = CinovaGold) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                colors = cinovaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_members_search")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberFilter.entries.forEach { f ->
                    val active = filter == f
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) CinovaGold else CinemaSurface,
                        border = BorderStroke(1.dp, if (active) CinovaGold else CinemaBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { filter = f }
                            .testTag("member_filter_${f.name.lowercase()}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(
                                text = f.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                color = if (active) Color(0xFF140D00) else TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            CinovaEmptyState(
                icon = Icons.Outlined.Group,
                title = "No members match",
                subtitle = "Registered Cinova users will appear here once they create an account."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.usernameLower }) { member ->
                    val status = member.effectiveSubscriptionStatus(nowTickMillis)
                    val hasDevice = !member.activeSessionId.isNullOrBlank()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CinemaSurface,
                        border = BorderStroke(1.dp, CinemaBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedMember = member }
                            .testTag("member_card_${member.usernameLower}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(member.username, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                SubscriptionStatusChip(status = status)
                            }
                            Text(
                                text = "Joined: ${CinovaFormatters.formatDate(member.createdAt)} • Plan: ${member.activePlanName ?: "None"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (member.subscriptionExpiresAt != null) {
                                Text(
                                    text = "Expiry: ${CinovaFormatters.formatDateTime(member.subscriptionExpiresAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CinovaGoldSoft
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.PhoneAndroid,
                                    contentDescription = null,
                                    tint = if (hasDevice) StatusGreen else TextTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (hasDevice) "Session active: ${member.activeDeviceName ?: "Device"}" else "No active device session",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasDevice) StatusGreen else TextTertiary
                                )
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (selectedMember != null) {
        val fresh = members.firstOrNull { it.usernameLower == selectedMember!!.usernameLower } ?: selectedMember!!
        MemberDetailsDialog(
            member = fresh,
            plans = plans,
            memberHistory = history.filter { it.usernameLower == fresh.usernameLower },
            nowTickMillis = nowTickMillis,
            onCancelSubscription = { reason -> onCancelSubscription(fresh, reason) },
            onRevokeSession = { onRevokeSession(fresh) },
            onGrantOrExtend = { plan, reason -> onGrantOrExtend(fresh, plan, reason) },
            onDismiss = { selectedMember = null }
        )
    }
}

@Composable
private fun MemberDetailsDialog(
    member: CinovaAccount,
    plans: List<SubscriptionPlan>,
    memberHistory: List<SubscriptionHistoryEntry>,
    nowTickMillis: Long,
    onCancelSubscription: (String) -> Unit,
    onRevokeSession: () -> Unit,
    onGrantOrExtend: (SubscriptionPlan, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showCancelConfirm by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }
    var grantReason by remember { mutableStateOf("") }
    var selectedGrantPlan by remember { mutableStateOf(plans.firstOrNull()) }
    val status = member.effectiveSubscriptionStatus(nowTickMillis)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CinemaSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(member.username, color = TextPrimary)
                SubscriptionStatusChip(status)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Registered: ${CinovaFormatters.formatDateTime(member.createdAt)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Current Plan: ${member.activePlanName ?: "None"}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                member.tierEnum()?.let { TierBadge(it) }
                if (member.subscriptionExpiresAt != null) {
                    Text("Expires: ${CinovaFormatters.formatDateTime(member.subscriptionExpiresAt)}", style = MaterialTheme.typography.bodySmall, color = CinovaGoldSoft)
                }

                // Device Session
                Surface(shape = RoundedCornerShape(12.dp), color = CinemaSurfaceHigh, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Device Session", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        val active = !member.activeSessionId.isNullOrBlank()
                        Text(
                            text = if (active) "Locked to ${member.activeDeviceName ?: "active device"}" else "Unlocked (no active session)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) StatusGreen else TextTertiary
                        )
                        if (active) {
                            OutlinedButton(
                                onClick = onRevokeSession,
                                border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("revoke_session_button")
                            ) {
                                Text("Revoke Active Device Session", color = CinovaGold)
                            }
                        }
                    }
                }

                // Cancel Subscription
                if (status == SubscriptionStatus.ACTIVE) {
                    Button(
                        onClick = { showCancelConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRedContainer, contentColor = StatusRed),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cancel_member_sub_button")
                    ) {
                        Text("Cancel Active Subscription", fontWeight = FontWeight.Bold)
                    }
                }

                // Manual Grant / Extend
                if (plans.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = CinemaSurfaceHigh, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Manually Grant / Extend Plan", style = MaterialTheme.typography.labelLarge, color = CinovaGold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(plans, key = { it.id }) { p ->
                                    val chosen = selectedGrantPlan?.id == p.id
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (chosen) CinovaGold else CinemaSurface,
                                        modifier = Modifier.height(48.dp).clickable { selectedGrantPlan = p }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
                                            Text(p.name, style = MaterialTheme.typography.labelSmall, color = if (chosen) Color(0xFF140D00) else TextSecondary)
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = grantReason,
                                onValueChange = { grantReason = it },
                                label = { Text("Reason (recorded in history)") },
                                singleLine = true,
                                colors = cinovaTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { selectedGrantPlan?.let { onGrantOrExtend(it, grantReason); grantReason = "" } },
                                enabled = selectedGrantPlan != null,
                                colors = ButtonDefaults.buttonColors(containerColor = CinovaGold, contentColor = Color(0xFF140D00)),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Grant / Extend Access", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Subscription History
                if (memberHistory.isNotEmpty()) {
                    Text("Subscription History", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    memberHistory.take(8).forEach { h ->
                        Surface(shape = RoundedCornerShape(10.dp), color = CinemaSurfaceHigh, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${h.action} • ${h.planName}", style = MaterialTheme.typography.labelMedium, color = CinovaGoldSoft)
                                if (h.reason.isNotBlank()) Text(h.reason, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(CinovaFormatters.formatDateTime(h.createdAt), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = CinovaGold) }
        }
    )

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            containerColor = CinemaSurface,
            title = { Text("Cancel Subscription?", color = StatusRed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Canceling immediately revokes ${member.username}'s movie playback access.", color = TextSecondary)
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("Reason (optional)") },
                        colors = cinovaTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelConfirm = false
                        onCancelSubscription(cancelReason)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = Color.White)
                ) {
                    Text("Confirm Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) { Text("Keep Active", color = TextSecondary) }
            }
        )
    }
}
