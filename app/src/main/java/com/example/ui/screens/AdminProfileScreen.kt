package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminAuditLog
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaFormatters
import com.example.ui.components.CinovaConfirmDialog
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaBorder
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldSoft
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun AdminProfileScreen(
    adminAccount: CinovaAccount,
    auditLogs: List<AdminAuditLog>,
    isBusy: Boolean,
    onChangePassword: (username: String, current: String, newPass: String, confirm: String, onSuccess: () -> Unit) -> Unit,
    onLogout: () -> Unit,
) {
    var showChangePassword by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Admin Profile", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
        }
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CinemaSurface,
                border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(CinovaGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = CinovaGold, modifier = Modifier.size(30.dp))
                    }
                    Column {
                        Text(adminAccount.username, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Text("Cinova Administrator", style = MaterialTheme.typography.bodySmall, color = CinovaGoldSoft)
                    }
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CinemaSurface,
                border = BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showChangePassword = true },
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_change_password_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = CinovaGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Change Admin Password", color = CinovaGold, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { showLogoutConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRedContainer, contentColor = StatusRed),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Log Out", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (auditLogs.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.History, contentDescription = null, tint = CinovaGold)
                    Text("Recent Admin Actions", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }
            }
            items(auditLogs.take(25), key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CinemaSurface,
                    border = BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${log.action} • ${log.target}", style = MaterialTheme.typography.labelLarge, color = CinovaGoldSoft)
                        Text(log.details, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("${log.actorUsername} • ${CinovaFormatters.formatDateTime(log.createdAt)}", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(20.dp)) }
    }

    if (showChangePassword) {
        ChangePasswordDialog(
            initialUsername = adminAccount.username,
            isAdmin = true,
            isBusy = isBusy,
            onConfirm = { u, curr, newP, conf ->
                onChangePassword(u, curr, newP, conf) { showChangePassword = false }
            },
            onDismiss = { showChangePassword = false }
        )
    }

    if (showLogoutConfirm) {
        CinovaConfirmDialog(
            title = "Log Out of Admin Console?",
            message = "This will end your active administrator session on this device.",
            confirmText = "Log Out",
            isDestructive = true,
            onConfirm = {
                showLogoutConfirm = false
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }
}
