package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaNotification
import com.example.data.model.Movie
import com.example.data.model.PaymentRequest
import com.example.data.model.PlaybackRequest
import com.example.data.model.Series
import com.example.data.model.SubscriptionPlan
import com.example.ui.components.CinovaLogo
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCharcoal
import com.example.ui.theme.CinovaGold
import com.example.ui.theme.CinovaGoldContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val userTabs = listOf(
    NavTabItem("Home", Icons.Filled.Home, Icons.Outlined.Home, "user_tab_home"),
    NavTabItem("Series", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "user_tab_series"),
    NavTabItem("Search", Icons.Filled.Search, Icons.Outlined.Search, "user_tab_search"),
    NavTabItem("Plans", Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium, "user_tab_subscriptions"),
    NavTabItem("Profile", Icons.Filled.Person, Icons.Outlined.Person, "user_tab_profile"),
)

@Composable
fun UserMainShell(
    account: CinovaAccount,
    movies: List<Movie>,
    moviesLoading: Boolean,
    series: List<Series>,
    seriesLoading: Boolean,
    plans: List<SubscriptionPlan>,
    plansLoading: Boolean,
    requests: List<PaymentRequest>,
    notifications: List<CinovaNotification>,
    nowTickMillis: Long,
    imageCache: Map<String, Bitmap>,
    isBusy: Boolean,
    bannerMessage: Pair<String, Boolean>?,
    onDismissBanner: () -> Unit,
    onRequestAsset: (String) -> Unit,
    onSubmitPaymentRequest: (SubscriptionPlan, String, () -> Unit) -> Unit,
    onCancelPendingRequest: (String) -> Unit,
    onChangePassword: (String, String, String, String, () -> Unit) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onShowError: (String) -> Unit,
    onLogout: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedMovie by remember { mutableStateOf<Movie?>(null) }
    var selectedSeries by remember { mutableStateOf<Series?>(null) }
    var activePlayback by remember { mutableStateOf<PlaybackRequest?>(null) }
    val isSubscribed = account.hasActiveUnexpiredSubscription(nowTickMillis)

    if (activePlayback != null) {
        VideoPlayerScreen(
            request = activePlayback!!,
            isSubscriptionValid = isSubscribed,
            onRenewSubscription = {
                activePlayback = null
                selectedMovie = null
                selectedSeries = null
                selectedTab = 3
            },
            onBack = { activePlayback = null }
        )
        return
    }

    if (selectedSeries != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinemaBlack)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            SeriesDetailsScreen(
                series = selectedSeries!!,
                isSubscribed = isSubscribed,
                imageCache = imageCache,
                onRequestAsset = onRequestAsset,
                onStartPlayback = { activePlayback = it },
                onViewSubscriptionPlans = {
                    selectedSeries = null
                    selectedTab = 3
                },
                onBack = { selectedSeries = null }
            )
        }
        return
    }

    if (selectedMovie != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinemaBlack)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            MovieDetailsScreen(
                movie = selectedMovie!!,
                isSubscribed = isSubscribed,
                imageCache = imageCache,
                onRequestAsset = onRequestAsset,
                onWatchNow = { activePlayback = PlaybackRequest.MoviePlayback(selectedMovie!!) },
                onViewSubscriptionPlans = {
                    selectedMovie = null
                    selectedTab = 3
                },
                onBack = { selectedMovie = null }
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(CinemaBlack)) {
        val useRail = maxWidth >= 600.dp

        val tabContent: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxSize()) {
                if (bannerMessage != null) {
                    InlineStatusBanner(
                        message = bannerMessage.first,
                        isError = bannerMessage.second,
                        onDismiss = onDismissBanner
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> UserHomeScreen(
                            movies = movies,
                            isLoading = moviesLoading,
                            isSubscribed = isSubscribed,
                            imageCache = imageCache,
                            onRequestAsset = onRequestAsset,
                            onSelectMovie = { selectedMovie = it },
                            onViewPlans = { selectedTab = 3 }
                        )
                        1 -> UserSeriesScreen(
                            seriesList = series,
                            isLoading = seriesLoading,
                            isSubscribed = isSubscribed,
                            imageCache = imageCache,
                            onRequestAsset = onRequestAsset,
                            onSelectSeries = { selectedSeries = it },
                            onViewPlans = { selectedTab = 3 }
                        )
                        2 -> UserSearchScreen(
                            movies = movies,
                            series = series,
                            isSubscribed = isSubscribed,
                            imageCache = imageCache,
                            onRequestAsset = onRequestAsset,
                            onSelectMovie = { selectedMovie = it },
                            onSelectSeries = { selectedSeries = it }
                        )
                        3 -> UserSubscriptionsScreen(
                            account = account,
                            plans = plans,
                            plansLoading = plansLoading,
                            requests = requests,
                            nowTickMillis = nowTickMillis,
                            imageCache = imageCache,
                            isBusy = isBusy,
                            onRequestAsset = onRequestAsset,
                            onSubmitPaymentRequest = onSubmitPaymentRequest,
                            onCancelPendingRequest = onCancelPendingRequest,
                            onShowError = onShowError
                        )
                        else -> UserProfileScreen(
                            account = account,
                            notifications = notifications,
                            nowTickMillis = nowTickMillis,
                            isBusy = isBusy,
                            onChangePassword = onChangePassword,
                            onMarkNotificationRead = onMarkNotificationRead,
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
                    userTabs.forEachIndexed { idx, tab ->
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
                        userTabs.forEachIndexed { idx, tab ->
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
}

@Composable
fun InlineStatusBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) StatusRedContainer else Color(0xFF0C2B18),
        border = BorderStroke(
            1.dp,
            if (isError) StatusRed.copy(alpha = 0.5f) else Color(0xFF22C55E).copy(alpha = 0.5f)
        ),
        onClick = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("inline_status_banner")
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) Color(0xFFFFB4B4) else Color(0xFF86EFAC),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
