package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.signOutGoogle
import com.example.data.model.AccountRole
import com.example.data.repository.CinovaRepository
import com.example.data.security.DeviceSessionStore
import com.example.ui.screens.AdminMainShell
import com.example.ui.screens.CinovaAuthPortalScreen
import com.example.ui.screens.CinovaSplashScreen
import com.example.ui.screens.GoogleCloudAuthGateScreen
import com.example.ui.screens.UserMainShell
import com.example.ui.theme.CinovaTheme
import com.example.ui.viewmodel.CinovaViewModel
import com.example.ui.viewmodel.SessionUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            CinovaTheme {
                CinovaRoot()
            }
        }
    }
}

@Composable
private fun CinovaRoot() {
    var currentGoogleUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentGoogleUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentGoogleUser
    if (user == null) {
        GoogleCloudAuthGateScreen(
            onAuthSuccess = { currentGoogleUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            CinovaAuthenticatedApp(googleUid = user.uid)
        }
    }
}

@Composable
private fun CinovaAuthenticatedApp(googleUid: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: CinovaViewModel = viewModel(
        key = googleUid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val sessionStore = DeviceSessionStore(app.applicationContext)
                CinovaViewModel(
                    repository = CinovaRepository(db = db, sessionStore = sessionStore),
                    googleUserId = googleUid,
                )
            }
        }
    )

    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val isGoogleOwnerAdmin by viewModel.isGoogleOwnerAdmin.collectAsStateWithLifecycle()
    val movies by viewModel.movies.collectAsStateWithLifecycle()
    val moviesLoading by viewModel.moviesLoading.collectAsStateWithLifecycle()
    val series by viewModel.series.collectAsStateWithLifecycle()
    val seriesLoading by viewModel.seriesLoading.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val plansLoading by viewModel.plansLoading.collectAsStateWithLifecycle()
    val paymentRequests by viewModel.paymentRequests.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val history by viewModel.subscriptionHistory.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val movieUploadProgress by viewModel.movieUploadProgress.collectAsStateWithLifecycle()
    val movieUploadLabel by viewModel.movieUploadLabel.collectAsStateWithLifecycle()
    val seriesUploadProgress by viewModel.seriesUploadProgress.collectAsStateWithLifecycle()
    val seriesUploadLabel by viewModel.seriesUploadLabel.collectAsStateWithLifecycle()
    val nowTickMillis by viewModel.nowTickMillis.collectAsStateWithLifecycle()
    val imageCache by viewModel.imageCache.collectAsStateWithLifecycle()

    when (val state = sessionState) {
        SessionUiState.Restoring -> CinovaSplashScreen()

        SessionUiState.SignedOut -> CinovaAuthPortalScreen(
            isBusy = isBusy,
            bannerMessage = bannerMessage,
            isGoogleOwnerAdmin = isGoogleOwnerAdmin,
            onLogin = { u, p -> viewModel.loginCinova(u, p) },
            onRegister = { u, p, c, onOk -> viewModel.registerUser(u, p, c, onOk) },
            onDismissBanner = { viewModel.clearMessage() },
            onSwitchGoogleAccount = {
                signOutGoogle(credentialManager, scope)
            }
        )

        is SessionUiState.Authenticated -> {
            val account = state.account
            if (account.roleEnum() == AccountRole.ADMIN) {
                AdminMainShell(
                    adminAccount = account,
                    movies = movies,
                    series = series,
                    members = members,
                    plans = plans,
                    paymentRequests = paymentRequests,
                    history = history,
                    auditLogs = auditLogs,
                    nowTickMillis = nowTickMillis,
                    imageCache = imageCache,
                    isBusy = isBusy,
                    movieUploadProgress = movieUploadProgress,
                    movieUploadLabel = movieUploadLabel,
                    seriesUploadProgress = seriesUploadProgress,
                    seriesUploadLabel = seriesUploadLabel,
                    onCancelVideoUpload = { viewModel.cancelMovieVideoUpload() },
                    onCancelSeriesUpload = { viewModel.cancelSeriesUpload() },
                    bannerMessage = bannerMessage,
                    onDismissBanner = { viewModel.clearMessage() },
                    onRequestAsset = { viewModel.loadPublicImage(it) },
                    loadPrivateScreenshot = { viewModel.loadPrivateScreenshotBitmap(it) },
                    onSaveMovie = { id, t, d, y, g, dur, r, pU, pA, nP, bU, bA, nB, vU, vPath, vName, vSize, selVid, pub, feat, ok ->
                        viewModel.saveMovieWithAssets(id, t, d, y, g, dur, r, pU, pA, nP, bU, bA, nB, vU, vPath, vName, vSize, selVid, pub, feat, ok)
                    },
                    onToggleMoviePublished = { viewModel.toggleMoviePublished(it) },
                    onDeleteMovie = { viewModel.deleteMovie(it) },
                    onSaveSeries = { submission, ok -> viewModel.saveSeriesWithAssets(submission, ok) },
                    onToggleSeriesPublished = { viewModel.toggleSeriesPublished(it) },
                    onDeleteSeries = { viewModel.deleteSeries(it) },
                    onCancelMemberSubscription = { m, reason -> viewModel.cancelMemberSubscription(m, reason) },
                    onRevokeMemberSession = { viewModel.revokeMemberSession(it) },
                    onGrantOrExtendMember = { m, p, r -> viewModel.grantOrExtendMember(m, p, r) },
                    onSavePlan = { id, name, price, amt, unit, desc, qU, qA, nQ, instr, act, ok ->
                        viewModel.savePlanWithQr(id, name, price, amt, unit, desc, qU, qA, nQ, instr, act, ok)
                    },
                    onTogglePlanActive = { viewModel.togglePlanActive(it) },
                    onDeletePlan = { viewModel.deletePlan(it) },
                    onApproveRequest = { viewModel.approveRequest(it) },
                    onRejectRequest = { req, reason -> viewModel.rejectRequest(req, reason) },
                    onChangePassword = { u, curr, newP, conf, ok ->
                        viewModel.changePassword(u, curr, newP, conf, forceLogoutAfter = false, onSuccess = ok)
                    },
                    onShowError = { viewModel.showMessage(it, isError = true) },
                    onLogout = { viewModel.logoutCinova() }
                )
            } else {
                UserMainShell(
                    account = account,
                    movies = movies,
                    moviesLoading = moviesLoading,
                    series = series,
                    seriesLoading = seriesLoading,
                    plans = plans,
                    plansLoading = plansLoading,
                    requests = paymentRequests,
                    notifications = notifications,
                    nowTickMillis = nowTickMillis,
                    imageCache = imageCache,
                    isBusy = isBusy,
                    bannerMessage = bannerMessage,
                    onDismissBanner = { viewModel.clearMessage() },
                    onRequestAsset = { viewModel.loadPublicImage(it) },
                    onSubmitPaymentRequest = { plan, b64, ok ->
                        viewModel.submitPaymentRequestWithScreenshot(plan, b64, ok)
                    },
                    onCancelPendingRequest = { viewModel.cancelOwnRequest(it) },
                    onChangePassword = { u, curr, newP, conf, ok ->
                        viewModel.changePassword(u, curr, newP, conf, forceLogoutAfter = false, onSuccess = ok)
                    },
                    onMarkNotificationRead = { viewModel.markNotificationRead(it) },
                    onShowError = { viewModel.showMessage(it, isError = true) },
                    onLogout = { viewModel.logoutCinova() }
                )
            }
        }
    }
}
