package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.SelectedVideoInfo
import com.example.data.model.AdminAuditLog
import com.example.data.model.CinovaAccount
import com.example.data.model.DurationUnit
import com.example.data.model.Movie
import com.example.data.model.PaymentRequest
import com.example.data.model.Series
import com.example.data.model.SeriesFormSubmission
import com.example.data.model.SubscriptionHistoryEntry
import com.example.data.model.SubscriptionPlan
import com.example.ui.components.CinovaLogo
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCharcoal
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldContainer
import com.example.ui.theme.TextSecondary

private data class AdminTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val adminTabs = listOf(
    AdminTabItem("Movies", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "admin_tab_home"),
    AdminTabItem("Series", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "admin_tab_series"),
    AdminTabItem("Members", Icons.Filled.Group, Icons.Outlined.Group, "admin_tab_members"),
    AdminTabItem("Plans", Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium, "admin_tab_subscriptions"),
    AdminTabItem("Profile", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "admin_tab_profile"),
)

@Composable
fun AdminMainShell(
    adminAccount: CinovaAccount,
    movies: List<Movie>,
    series: List<Series>,
    members: List<CinovaAccount>,
    plans: List<SubscriptionPlan>,
    paymentRequests: List<PaymentRequest>,
    history: List<SubscriptionHistoryEntry>,
    auditLogs: List<AdminAuditLog>,
    nowTickMillis: Long,
    imageCache: Map<String, Bitmap>,
    isBusy: Boolean,
    movieUploadProgress: Float?,
    movieUploadLabel: String?,
    seriesUploadProgress: Float?,
    seriesUploadLabel: String?,
    onCancelVideoUpload: () -> Unit,
    onCancelSeriesUpload: () -> Unit,
    bannerMessage: Pair<String, Boolean>?,
    onDismissBanner: () -> Unit,
    onRequestAsset: (String) -> Unit,
    loadPrivateScreenshot: suspend (String) -> Bitmap?,
    onSaveMovie: (String?, String, String, Long, String, String, String, String, String, String?, String, String, String?, String, String, String, Long, SelectedVideoInfo?, Boolean, Boolean, () -> Unit) -> Unit,
    onToggleMoviePublished: (Movie) -> Unit,
    onDeleteMovie: (Movie) -> Unit,
    onSaveSeries: (SeriesFormSubmission, () -> Unit) -> Unit,
    onToggleSeriesPublished: (Series) -> Unit,
    onDeleteSeries: (Series) -> Unit,
    onCancelMemberSubscription: (CinovaAccount, String) -> Unit,
    onRevokeMemberSession: (CinovaAccount) -> Unit,
    onGrantOrExtendMember: (CinovaAccount, SubscriptionPlan, String) -> Unit,
    onSavePlan: (String?, String, Long, Long, DurationUnit, String, String, String, String?, String, Boolean, () -> Unit) -> Unit,
    onTogglePlanActive: (SubscriptionPlan) -> Unit,
    onDeletePlan: (SubscriptionPlan) -> Unit,
    onApproveRequest: (PaymentRequest) -> Unit,
    onRejectRequest: (PaymentRequest, String) -> Unit,
    onChangePassword: (String, String, String, String, () -> Unit) -> Unit,
    onShowError: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var reminderDismissed by rememberSaveable { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(CinemaBlack)) {
        val useRail = maxWidth >= 600.dp

        val tabContent: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxSize()) {
                if (adminAccount.mustChangePassword && !reminderDismissed) {
                    Surface(
                        color = CinovaGoldContainer,
                        border = BorderStroke(1.dp, CinovaGold.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("admin_password_reminder_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = CinovaGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Using default password. Update it anytime for stronger security.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CinovaGold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { showChangePasswordDialog = true },
                                modifier = Modifier.testTag("admin_reminder_change_password")
                            ) {
                                Text("Change", color = CinovaGold, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { reminderDismissed = true },
                                modifier = Modifier.testTag("admin_reminder_dismiss")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss reminder", tint = TextSecondary)
                            }
                        }
                    }
                }
                if (bannerMessage != null) {
                    InlineStatusBanner(
                        message = bannerMessage.first,
                        isError = bannerMessage.second,
                        onDismiss = onDismissBanner
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> AdminHomeScreen(
                            movies = movies,
                            seriesCount = series.size,
                            members = members,
                            paymentRequests = paymentRequests,
                            nowTickMillis = nowTickMillis,
                            imageCache = imageCache,
                            isBusy = isBusy,
                            movieUploadProgress = movieUploadProgress,
                            movieUploadLabel = movieUploadLabel,
                            onCancelVideoUpload = onCancelVideoUpload,
                            onRequestAsset = onRequestAsset,
                            onSaveMovie = onSaveMovie,
                            onTogglePublished = onToggleMoviePublished,
                            onDeleteMovie = onDeleteMovie,
                            onShowError = onShowError
                        )
                        1 -> AdminSeriesScreen(
                            seriesList = series,
                            imageCache = imageCache,
                            isBusy = isBusy,
                            uploadProgress = seriesUploadProgress,
                            uploadLabel = seriesUploadLabel,
                            onCancelUpload = onCancelSeriesUpload,
                            onRequestAsset = onRequestAsset,
                            onSaveSeries = onSaveSeries,
                            onTogglePublished = onToggleSeriesPublished,
                            onDeleteSeries = onDeleteSeries,
                            onShowError = onShowError
                        )
                        2 -> AdminMembersScreen(
                            members = members,
                            plans = plans,
                            history = history,
                            nowTickMillis = nowTickMillis,
                            onCancelSubscription = onCancelMemberSubscription,
                            onRevokeSession = onRevokeMemberSession,
                            onGrantOrExtend = onGrantOrExtendMember
                        )
                        3 -> AdminSubscriptionsScreen(
                            plans = plans,
                            paymentRequests = paymentRequests,
                            isBusy = isBusy,
                            loadPrivateScreenshot = loadPrivateScreenshot,
                            onSavePlan = onSavePlan,
                            onTogglePlanActive = onTogglePlanActive,
                            onDeletePlan = onDeletePlan,
                            onApproveRequest = onApproveRequest,
                            onRejectRequest = onRejectRequest,
                            onShowError = onShowError
                        )
                        else -> AdminProfileScreen(
                            adminAccount = adminAccount,
                            auditLogs = auditLogs,
                            isBusy = isBusy,
                            onChangePassword = onChangePassword,
                            onLogout = onLogout
                        )
                    }
                }
            }
        }

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                NavigationRail(
                    containerColor = CinemaCharcoal,
                    header = {
                        Spacer(modifier = Modifier.height(10.dp))
                        CinovaLogo(size = 42.dp, cornerRadius = 10.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                    },
                    modifier = Modifier.fillMaxHeight()
                ) {
                    adminTabs.forEachIndexed { idx, tab ->
                        NavigationRailItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = CinovaGold,
                                selectedTextColor = CinovaGold,
                                indicatorColor = CinovaGoldContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            modifier = Modifier.testTag(tab.tag)
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f)) { tabContent() }
            }
        } else {
            Scaffold(
                containerColor = CinemaBlack,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = CinemaCharcoal,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        adminTabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CinovaGold,
                                    selectedTextColor = CinovaGold,
                                    indicatorColor = CinovaGoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    tabContent()
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            initialUsername = adminAccount.username,
            isAdmin = true,
            isBusy = isBusy,
            onConfirm = { u, curr, newP, conf ->
                onChangePassword(u, curr, newP, conf) { showChangePasswordDialog = false }
            },
            onDismiss = { showChangePasswordDialog = false }
        )
    }
}
