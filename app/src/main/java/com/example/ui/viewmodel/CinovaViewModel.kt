package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.media.ImageAssetHelper
import com.example.data.media.SelectedVideoInfo
import com.example.data.model.AccountRole
import com.example.data.model.AdminAuditLog
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaFormatters
import com.example.data.model.CinovaNotification
import com.example.data.model.DurationUnit
import com.example.data.model.Movie
import com.example.data.model.PaymentRequest
import com.example.data.model.Series
import com.example.data.model.SeriesEpisode
import com.example.data.model.SeriesFormSubmission
import com.example.data.model.SubscriptionHistoryEntry
import com.example.data.model.SubscriptionPlan
import com.example.data.repository.CinovaRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.UploadTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

sealed interface SessionUiState {
    data object Restoring : SessionUiState
    data object SignedOut : SessionUiState
    data class Authenticated(val account: CinovaAccount) : SessionUiState
}

class CinovaViewModel(
    private val repository: CinovaRepository,
    val googleUserId: String,
) : ViewModel() {

    private val _sessionState = MutableStateFlow<SessionUiState>(SessionUiState.Restoring)
    val sessionState: StateFlow<SessionUiState> = _sessionState.asStateFlow()

    private val _isGoogleOwnerAdmin = MutableStateFlow(false)
    val isGoogleOwnerAdmin: StateFlow<Boolean> = _isGoogleOwnerAdmin.asStateFlow()

    private val _movies = MutableStateFlow<List<Movie>>(emptyList())
    val movies: StateFlow<List<Movie>> = _movies.asStateFlow()
    private val _moviesLoading = MutableStateFlow(true)
    val moviesLoading: StateFlow<Boolean> = _moviesLoading.asStateFlow()

    private val _series = MutableStateFlow<List<Series>>(emptyList())
    val series: StateFlow<List<Series>> = _series.asStateFlow()
    private val _seriesLoading = MutableStateFlow(true)
    val seriesLoading: StateFlow<Boolean> = _seriesLoading.asStateFlow()

    private val _plans = MutableStateFlow<List<SubscriptionPlan>>(emptyList())
    val plans: StateFlow<List<SubscriptionPlan>> = _plans.asStateFlow()
    private val _plansLoading = MutableStateFlow(true)
    val plansLoading: StateFlow<Boolean> = _plansLoading.asStateFlow()

    private val _paymentRequests = MutableStateFlow<List<PaymentRequest>>(emptyList())
    val paymentRequests: StateFlow<List<PaymentRequest>> = _paymentRequests.asStateFlow()

    private val _members = MutableStateFlow<List<CinovaAccount>>(emptyList())
    val members: StateFlow<List<CinovaAccount>> = _members.asStateFlow()

    private val _subscriptionHistory = MutableStateFlow<List<SubscriptionHistoryEntry>>(emptyList())
    val subscriptionHistory: StateFlow<List<SubscriptionHistoryEntry>> = _subscriptionHistory.asStateFlow()

    private val _notifications = MutableStateFlow<List<CinovaNotification>>(emptyList())
    val notifications: StateFlow<List<CinovaNotification>> = _notifications.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AdminAuditLog>>(emptyList())
    val auditLogs: StateFlow<List<AdminAuditLog>> = _auditLogs.asStateFlow()

    private val _bannerMessage = MutableStateFlow<Pair<String, Boolean>?>(null)
    val bannerMessage: StateFlow<Pair<String, Boolean>?> = _bannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _movieUploadProgress = MutableStateFlow<Float?>(null)
    val movieUploadProgress: StateFlow<Float?> = _movieUploadProgress.asStateFlow()

    private val _movieUploadLabel = MutableStateFlow<String?>(null)
    val movieUploadLabel: StateFlow<String?> = _movieUploadLabel.asStateFlow()

    private val _seriesUploadProgress = MutableStateFlow<Float?>(null)
    val seriesUploadProgress: StateFlow<Float?> = _seriesUploadProgress.asStateFlow()

    private val _seriesUploadLabel = MutableStateFlow<String?>(null)
    val seriesUploadLabel: StateFlow<String?> = _seriesUploadLabel.asStateFlow()

    private val _nowTickMillis = MutableStateFlow(System.currentTimeMillis())
    val nowTickMillis: StateFlow<Long> = _nowTickMillis.asStateFlow()

    private val publicImageCache = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val imageCache: StateFlow<Map<String, Bitmap>> = publicImageCache.asStateFlow()

    private var dataJobs = mutableListOf<Job>()
    private var heartbeatJob: Job? = null
    private var tickerJob: Job? = null
    private var accountJob: Job? = null
    private var activeLocalSessionId: String? = null
    private var activeVideoUploadTask: UploadTask? = null

    init {
        viewModelScope.launch {
            _isGoogleOwnerAdmin.value = repository.isCurrentGoogleUserAdmin()
            if (_isGoogleOwnerAdmin.value) {
                repository.ensureAdminBootstrapIfEligible()
            }
            val restored = repository.restoreActiveSession().getOrNull()
            if (restored != null) {
                activeLocalSessionId = restored.activeSessionId
                activateSession(restored)
            } else {
                _sessionState.value = SessionUiState.SignedOut
            }
        }
        tickerJob = viewModelScope.launch {
            while (true) {
                delay(15_000L)
                _nowTickMillis.value = System.currentTimeMillis()
                val current = (_sessionState.value as? SessionUiState.Authenticated)?.account
                if (current != null && current.roleEnum() == AccountRole.USER) {
                    repository.markOwnSubscriptionExpiredIfNeeded(current)
                }
            }
        }
    }

    fun showMessage(message: String, isError: Boolean = false) {
        _bannerMessage.value = message to isError
    }

    fun clearMessage() {
        _bannerMessage.value = null
    }

    fun registerUser(username: String, password: String, confirm: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.registerUser(username, password, confirm)
            _isBusy.value = false
            res.onSuccess {
                showMessage("Account \"$it\" created! You can now log in.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Registration failed.", isError = true)
            }
        }
    }

    fun loginCinova(username: String, password: String) {
        viewModelScope.launch {
            _isBusy.value = true
            clearMessage()
            val res = repository.loginCinova(username, password)
            _isBusy.value = false
            res.onSuccess { account ->
                if (account.roleEnum() == AccountRole.ADMIN) {
                    _isGoogleOwnerAdmin.value = true
                }
                activeLocalSessionId = account.activeSessionId
                activateSession(account)
            }.onFailure { err ->
                showMessage(err.message ?: "Login failed.", isError = true)
            }
        }
    }

    fun logoutCinova() {
        val current = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: run {
            _sessionState.value = SessionUiState.SignedOut
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            cancelStreams()
            repository.logoutCinova(current.usernameLower, activeLocalSessionId)
            activeLocalSessionId = null
            _isBusy.value = false
            _sessionState.value = SessionUiState.SignedOut
        }
    }

    fun changePassword(
        username: String,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        forceLogoutAfter: Boolean = false,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.changePassword(
                usernameRaw = username,
                currentPassword = currentPassword,
                newPassword = newPassword,
                confirmNewPassword = confirmPassword,
                clearOtherSession = forceLogoutAfter,
            )
            _isBusy.value = false
            res.onSuccess {
                showMessage("Password updated successfully!")
                if (forceLogoutAfter) {
                    cancelStreams()
                    activeLocalSessionId = null
                    _sessionState.value = SessionUiState.SignedOut
                } else {
                    val cur = (_sessionState.value as? SessionUiState.Authenticated)?.account
                    if (cur != null && cur.mustChangePassword) {
                        _sessionState.value = SessionUiState.Authenticated(cur.copy(mustChangePassword = false))
                    }
                }
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Password change failed.", isError = true)
            }
        }
    }

    private fun activateSession(account: CinovaAccount) {
        cancelStreams()
        _sessionState.value = SessionUiState.Authenticated(account)
        val isAdmin = account.roleEnum() == AccountRole.ADMIN

        accountJob = viewModelScope.launch {
            var sessionConfirmed = false
            repository.observeAccountWithMetadata(account.usernameLower)
                .catch { error ->
                    val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fErr == null && error is CancellationException) throw error
                }
                .collect { snapshot ->
                    val fresh = snapshot.account
                    if (fresh == null) {
                        if (!snapshot.isFromCache) {
                            cancelStreams()
                            _sessionState.value = SessionUiState.SignedOut
                        }
                        return@collect
                    }
                    if (!activeLocalSessionId.isNullOrBlank() && fresh.activeSessionId == activeLocalSessionId) {
                        sessionConfirmed = true
                    }
                    // Strict single-device enforcement: ignore stale pre-login cache snapshots until confirmed by server.
                    if (!activeLocalSessionId.isNullOrBlank() &&
                        fresh.activeSessionId != activeLocalSessionId &&
                        (sessionConfirmed || !snapshot.isFromCache)
                    ) {
                        cancelStreams()
                        activeLocalSessionId = null
                        _sessionState.value = SessionUiState.SignedOut
                        showMessage("Your session was ended or revoked by the administrator.", isError = true)
                        return@collect
                    }
                    if (fresh.activeSessionId == activeLocalSessionId || !snapshot.isFromCache) {
                        _sessionState.value = SessionUiState.Authenticated(fresh)
                    }
                }
        }

        heartbeatJob = viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val sid = activeLocalSessionId ?: break
                val ok = repository.heartbeatSession(account.usernameLower, sid).getOrDefault(true)
                if (!ok) {
                    cancelStreams()
                    activeLocalSessionId = null
                    _sessionState.value = SessionUiState.SignedOut
                    showMessage("Session expired or revoked. Please log in again.", isError = true)
                    break
                }
            }
        }

        // Movies stream
        _moviesLoading.value = true
        dataJobs += viewModelScope.launch {
            val flow = if (isAdmin) repository.observeAllMoviesForAdmin() else repository.observePublishedMovies()
            flow.catch { error ->
                val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fErr == null && error is CancellationException) throw error
                _moviesLoading.value = false
                showMessage(fErr?.message ?: "Failed to load movies.", isError = true)
            }.collect {
                _movies.value = it
                _moviesLoading.value = false
            }
        }

        // Series stream
        _seriesLoading.value = true
        dataJobs += viewModelScope.launch {
            val flow = if (isAdmin) repository.observeAllSeriesForAdmin() else repository.observePublishedSeries()
            flow.catch { error ->
                val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fErr == null && error is CancellationException) throw error
                _seriesLoading.value = false
                showMessage(fErr?.message ?: "Failed to load series.", isError = true)
            }.collect {
                _series.value = it
                _seriesLoading.value = false
            }
        }

        // Plans stream
        _plansLoading.value = true
        dataJobs += viewModelScope.launch {
            val flow = if (isAdmin) repository.observeAllPlansForAdmin() else repository.observeActivePlans()
            flow.catch { error ->
                val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fErr == null && error is CancellationException) throw error
                _plansLoading.value = false
                showMessage(fErr?.message ?: "Failed to load subscription plans.", isError = true)
            }.collect {
                _plans.value = it
                _plansLoading.value = false
            }
        }

        // Payment requests stream
        dataJobs += viewModelScope.launch {
            val flow = if (isAdmin) repository.observeAllPaymentRequestsForAdmin() else repository.observeMyPaymentRequests()
            flow.catch { error ->
                val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fErr == null && error is CancellationException) throw error
            }.collect { _paymentRequests.value = it }
        }

        // Notifications stream
        dataJobs += viewModelScope.launch {
            repository.observeMyNotifications()
                .catch { error ->
                    val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fErr == null && error is CancellationException) throw error
                }
                .collect { _notifications.value = it }
        }

        // Subscription history
        dataJobs += viewModelScope.launch {
            val flow = if (isAdmin) repository.observeAllSubscriptionHistoryForAdmin() else repository.observeMySubscriptionHistory()
            flow.catch { error ->
                val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fErr == null && error is CancellationException) throw error
            }.collect { _subscriptionHistory.value = it }
        }

        if (isAdmin) {
            dataJobs += viewModelScope.launch {
                repository.observeAllMembersForAdmin()
                    .catch { error ->
                        val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fErr == null && error is CancellationException) throw error
                    }
                    .collect { _members.value = it }
            }
            dataJobs += viewModelScope.launch {
                repository.observeAuditLogs()
                    .catch { error ->
                        val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                        if (fErr == null && error is CancellationException) throw error
                    }
                    .collect { _auditLogs.value = it }
            }
        }
    }

    private fun cancelStreams() {
        dataJobs.forEach { it.cancel() }
        dataJobs.clear()
        accountJob?.cancel()
        accountJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        _movies.value = emptyList()
        _series.value = emptyList()
        _plans.value = emptyList()
        _paymentRequests.value = emptyList()
        _members.value = emptyList()
        _subscriptionHistory.value = emptyList()
        _notifications.value = emptyList()
        _auditLogs.value = emptyList()
    }

    // ---------------- Image Asset Loading ----------------

    fun loadPublicImage(assetId: String) {
        if (assetId.isBlank() || publicImageCache.value.containsKey(assetId)) return
        viewModelScope.launch {
            val b64 = repository.getPublicImageBase64(assetId)
            val bmp = ImageAssetHelper.decodeBase64ToBitmap(b64)
            if (bmp != null) {
                publicImageCache.value = publicImageCache.value + (assetId to bmp)
            }
        }
    }

    suspend fun loadPrivateScreenshotBitmap(assetId: String): Bitmap? {
        val b64 = repository.getPrivateScreenshotBase64(assetId).getOrNull()
        return ImageAssetHelper.decodeBase64ToBitmap(b64)
    }

    // ---------------- User Actions ----------------

    fun submitPaymentRequestWithScreenshot(
        plan: SubscriptionPlan,
        screenshotBase64: String,
        onSuccess: () -> Unit,
    ) {
        val account = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val uploadRes = repository.uploadPrivateScreenshot(account.usernameLower, screenshotBase64)
            val assetId = uploadRes.getOrElse {
                _isBusy.value = false
                showMessage("Screenshot upload failed: ${it.message}", isError = true)
                return@launch
            }
            val submitRes = repository.submitPaymentRequest(account, plan, assetId)
            _isBusy.value = false
            submitRes.onSuccess {
                showMessage("Your request has been submitted. The admin will review your payment and activate your subscription after verification.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to submit request.", isError = true)
            }
        }
    }

    fun cancelOwnRequest(requestId: String) {
        viewModelScope.launch {
            repository.cancelOwnPendingRequest(requestId)
                .onSuccess { showMessage("Pending request canceled.") }
                .onFailure { showMessage(it.message ?: "Could not cancel request.", isError = true) }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    // ---------------- Admin Actions ----------------

    fun cancelMovieVideoUpload() {
        activeVideoUploadTask?.cancel()
        activeVideoUploadTask = null
        _movieUploadProgress.value = null
        _movieUploadLabel.value = null
        _isBusy.value = false
    }

    fun saveMovieWithAssets(
        existingId: String?,
        title: String,
        description: String,
        releaseYear: Long,
        genre: String,
        duration: String,
        rating: String,
        posterUrl: String,
        existingPosterAssetId: String,
        newPosterBase64: String?,
        backdropUrl: String,
        existingBackdropAssetId: String,
        newBackdropBase64: String?,
        videoUrl: String,
        existingVideoStoragePath: String,
        existingVideoFileName: String,
        existingVideoSizeBytes: Long,
        selectedVideo: SelectedVideoInfo?,
        published: Boolean,
        featured: Boolean,
        onSuccess: () -> Unit,
    ) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        if (title.isBlank() || description.isBlank() || genre.isBlank() || duration.isBlank()) {
            showMessage("Title, synopsis, genre, and duration are required.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _movieUploadProgress.value = null
            _movieUploadLabel.value = null
            val targetMovieId = existingId?.takeIf { it.isNotBlank() } ?: repository.generateMovieDocId()

            var pAssetId = existingPosterAssetId
            if (!newPosterBase64.isNullOrBlank()) {
                _movieUploadLabel.value = "Uploading poster artwork..."
                val res = repository.uploadPublicImageAsset("POSTER", newPosterBase64)
                pAssetId = res.getOrElse {
                    _isBusy.value = false
                    _movieUploadLabel.value = null
                    showMessage("Poster upload failed: ${it.message}", isError = true)
                    return@launch
                }
            }
            var bAssetId = existingBackdropAssetId
            if (!newBackdropBase64.isNullOrBlank()) {
                _movieUploadLabel.value = "Uploading backdrop artwork..."
                val res = repository.uploadPublicImageAsset("BACKDROP", newBackdropBase64)
                bAssetId = res.getOrElse {
                    _isBusy.value = false
                    _movieUploadLabel.value = null
                    showMessage("Backdrop upload failed: ${it.message}", isError = true)
                    return@launch
                }
            }

            var finalVideoUrl = videoUrl
            var finalStoragePath = existingVideoStoragePath
            var finalFileName = existingVideoFileName
            var finalSizeBytes = existingVideoSizeBytes
            var oldPathToDelete: String? = null

            if (selectedVideo != null) {
                _movieUploadProgress.value = 0f
                _movieUploadLabel.value = "Starting upload: ${selectedVideo.fileName}"
                val uploadRes = repository.uploadMovieVideo(
                    movieId = targetMovieId,
                    videoUri = selectedVideo.uri,
                    fileName = selectedVideo.fileName,
                    mimeType = selectedVideo.mimeType,
                    onTaskCreated = { activeVideoUploadTask = it },
                    onProgress = { transferred, total ->
                        val effectiveTotal = if (total > 0L) total else selectedVideo.sizeBytes
                        if (effectiveTotal > 0L) {
                            val pct = (transferred.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f)
                            _movieUploadProgress.value = pct
                            val percentInt = (pct * 100f).toInt()
                            _movieUploadLabel.value =
                                "Uploading movie… $percentInt% (${CinovaFormatters.formatBytes(transferred)} / ${CinovaFormatters.formatBytes(effectiveTotal)})"
                        } else {
                            _movieUploadLabel.value =
                                "Uploading movie… ${CinovaFormatters.formatBytes(transferred)}"
                        }
                    }
                )
                activeVideoUploadTask = null
                val uploaded = uploadRes.getOrElse {
                    _isBusy.value = false
                    _movieUploadProgress.value = null
                    _movieUploadLabel.value = null
                    showMessage(it.message ?: "Movie video upload failed.", isError = true)
                    return@launch
                }
                if (existingVideoStoragePath.isNotBlank() && existingVideoStoragePath != uploaded.storagePath) {
                    oldPathToDelete = existingVideoStoragePath
                }
                finalVideoUrl = uploaded.downloadUrl
                finalStoragePath = uploaded.storagePath
                finalFileName = selectedVideo.fileName
                finalSizeBytes = selectedVideo.sizeBytes
            }

            _movieUploadProgress.value = null
            _movieUploadLabel.value = "Saving movie details..."
            val saveRes = repository.saveMovie(
                existingId = existingId,
                targetMovieId = targetMovieId,
                title = title,
                description = description,
                releaseYear = releaseYear,
                genre = genre,
                duration = duration,
                rating = rating,
                posterUrl = posterUrl,
                posterAssetId = pAssetId,
                backdropUrl = backdropUrl,
                backdropAssetId = bAssetId,
                videoUrl = finalVideoUrl,
                videoStoragePath = finalStoragePath,
                videoFileName = finalFileName,
                videoSizeBytes = finalSizeBytes,
                published = published,
                featured = featured,
                actorUsername = admin.username,
            )
            _isBusy.value = false
            _movieUploadLabel.value = null
            saveRes.onSuccess {
                oldPathToDelete?.let { path -> repository.deleteMovieVideo(path) }
                showMessage(if (existingId.isNullOrBlank()) "Movie added to Cinova!" else "Movie updated.")
                onSuccess()
            }.onFailure { err ->
                // Clean up newly uploaded orphan file if Firestore save failed
                if (selectedVideo != null && finalStoragePath != existingVideoStoragePath) {
                    repository.deleteMovieVideo(finalStoragePath)
                }
                showMessage(err.message ?: "Failed to save movie.", isError = true)
            }
        }
    }

    fun toggleMoviePublished(movie: Movie) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.toggleMoviePublished(movie, admin.username)
                .onSuccess { showMessage(if (!movie.published) "Movie published." else "Movie unpublished.") }
                .onFailure { showMessage(it.message ?: "Failed to update status.", isError = true) }
        }
    }

    fun deleteMovie(movie: Movie) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.deleteMovie(movie, admin.username)
                .onSuccess { showMessage("Deleted \"${movie.title}\".") }
                .onFailure { showMessage(it.message ?: "Delete failed.", isError = true) }
        }
    }

    // ---------------- Admin Series Actions ----------------

    fun cancelSeriesUpload() {
        activeVideoUploadTask?.cancel()
        activeVideoUploadTask = null
        _seriesUploadProgress.value = null
        _seriesUploadLabel.value = null
        _isBusy.value = false
    }

    fun saveSeriesWithAssets(
        form: SeriesFormSubmission,
        onSuccess: () -> Unit,
    ) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        if (form.title.isBlank() || form.description.isBlank() || form.genre.isBlank()) {
            showMessage("Series title, synopsis, and genre are required.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _seriesUploadProgress.value = null
            _seriesUploadLabel.value = null
            val targetSeriesId = form.existingId?.takeIf { it.isNotBlank() } ?: repository.generateSeriesDocId()
            val newlyUploadedPaths = mutableListOf<String>()
            val oldPathsToDelete = mutableListOf<String>()

            var pAssetId = form.existingPosterAssetId
            if (!form.newPosterBase64.isNullOrBlank()) {
                _seriesUploadLabel.value = "Uploading series poster..."
                pAssetId = repository.uploadPublicImageAsset("POSTER", form.newPosterBase64).getOrElse {
                    _isBusy.value = false
                    _seriesUploadLabel.value = null
                    showMessage("Poster upload failed: ${it.message}", isError = true)
                    return@launch
                }
            }
            var bAssetId = form.existingBackdropAssetId
            if (!form.newBackdropBase64.isNullOrBlank()) {
                _seriesUploadLabel.value = "Uploading series backdrop..."
                bAssetId = repository.uploadPublicImageAsset("BACKDROP", form.newBackdropBase64).getOrElse {
                    _isBusy.value = false
                    _seriesUploadLabel.value = null
                    showMessage("Backdrop upload failed: ${it.message}", isError = true)
                    return@launch
                }
            }

            // 1. Optional single merged full-series video upload
            var finalMergedUrl = form.mergedVideoUrl
            var finalMergedPath = form.existingMergedStoragePath
            var finalMergedFileName = form.existingMergedFileName
            var finalMergedSize = form.existingMergedSizeBytes
            if (form.selectedMergedVideo != null) {
                val info = form.selectedMergedVideo
                _seriesUploadProgress.value = 0f
                _seriesUploadLabel.value = "Uploading merged series video: ${info.fileName}"
                val uploaded = repository.uploadSeriesVideo(
                    seriesId = targetSeriesId,
                    episodeId = null,
                    videoUri = info.uri,
                    fileName = info.fileName,
                    mimeType = info.mimeType,
                    onTaskCreated = { activeVideoUploadTask = it },
                    onProgress = { transferred, total ->
                        val effectiveTotal = if (total > 0L) total else info.sizeBytes
                        if (effectiveTotal > 0L) {
                            val pct = (transferred.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f)
                            _seriesUploadProgress.value = pct
                            _seriesUploadLabel.value =
                                "Uploading merged video… ${(pct * 100f).toInt()}% (${CinovaFormatters.formatBytes(transferred)} / ${CinovaFormatters.formatBytes(effectiveTotal)})"
                        } else {
                            _seriesUploadLabel.value =
                                "Uploading merged video… ${CinovaFormatters.formatBytes(transferred)}"
                        }
                    }
                ).getOrElse {
                    activeVideoUploadTask = null
                    _isBusy.value = false
                    _seriesUploadProgress.value = null
                    _seriesUploadLabel.value = null
                    showMessage(it.message ?: "Merged series video upload failed.", isError = true)
                    return@launch
                }
                activeVideoUploadTask = null
                if (form.existingMergedStoragePath.isNotBlank() && form.existingMergedStoragePath != uploaded.storagePath) {
                    oldPathsToDelete += form.existingMergedStoragePath
                }
                newlyUploadedPaths += uploaded.storagePath
                finalMergedUrl = uploaded.downloadUrl
                finalMergedPath = uploaded.storagePath
                finalMergedFileName = info.fileName
                finalMergedSize = info.sizeBytes
            }

            // 2. Upload any newly selected per-episode video files sequentially
            val sortedDrafts = form.episodes.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            val finalEpisodes = mutableListOf<SeriesEpisode>()
            val pendingEpUploads = sortedDrafts.count { it.selectedVideo != null }
            var uploadedEpCount = 0

            for (draft in sortedDrafts) {
                val epId = draft.id.ifBlank { repository.generateEpisodeId() }
                val selVid = draft.selectedVideo
                if (selVid != null) {
                    uploadedEpCount += 1
                    _seriesUploadProgress.value = 0f
                    _seriesUploadLabel.value = "Uploading ${draft.codeLabel()} ($uploadedEpCount/$pendingEpUploads)…"
                    val uploadRes = repository.uploadSeriesVideo(
                        seriesId = targetSeriesId,
                        episodeId = epId,
                        videoUri = selVid.uri,
                        fileName = selVid.fileName,
                        mimeType = selVid.mimeType,
                        onTaskCreated = { activeVideoUploadTask = it },
                        onProgress = { transferred, total ->
                            val effectiveTotal = if (total > 0L) total else selVid.sizeBytes
                            if (effectiveTotal > 0L) {
                                val pct = (transferred.toFloat() / effectiveTotal.toFloat()).coerceIn(0f, 1f)
                                _seriesUploadProgress.value = pct
                                _seriesUploadLabel.value =
                                    "Uploading ${draft.codeLabel()} ($uploadedEpCount/$pendingEpUploads)… ${(pct * 100f).toInt()}% (${CinovaFormatters.formatBytes(transferred)} / ${CinovaFormatters.formatBytes(effectiveTotal)})"
                            } else {
                                _seriesUploadLabel.value =
                                    "Uploading ${draft.codeLabel()} ($uploadedEpCount/$pendingEpUploads)… ${CinovaFormatters.formatBytes(transferred)}"
                            }
                        }
                    )
                    activeVideoUploadTask = null
                    val uploaded = uploadRes.getOrElse { err ->
                        newlyUploadedPaths.forEach { path -> repository.deleteMovieVideo(path) }
                        _isBusy.value = false
                        _seriesUploadProgress.value = null
                        _seriesUploadLabel.value = null
                        showMessage(err.message ?: "${draft.codeLabel()} upload failed.", isError = true)
                        return@launch
                    }
                    if (draft.videoStoragePath.isNotBlank() && draft.videoStoragePath != uploaded.storagePath) {
                        oldPathsToDelete += draft.videoStoragePath
                    }
                    newlyUploadedPaths += uploaded.storagePath
                    finalEpisodes += SeriesEpisode(
                        id = epId,
                        seasonNumber = draft.seasonNumber,
                        episodeNumber = draft.episodeNumber,
                        title = draft.title.trim().ifBlank { "Episode ${draft.episodeNumber}" },
                        description = draft.description.trim(),
                        duration = draft.duration.trim(),
                        videoUrl = uploaded.downloadUrl,
                        videoStoragePath = uploaded.storagePath,
                        videoFileName = selVid.fileName,
                        videoSizeBytes = selVid.sizeBytes,
                        chapterStartMs = draft.chapterStartMs.coerceAtLeast(0L),
                    )
                } else {
                    finalEpisodes += draft.copy(
                        id = epId,
                        title = draft.title.trim().ifBlank { "Episode ${draft.episodeNumber}" },
                    ).toEpisode()
                }
            }

            _seriesUploadProgress.value = null
            _seriesUploadLabel.value = "Saving series details..."
            val saveRes = repository.saveSeries(
                existingId = form.existingId,
                targetSeriesId = targetSeriesId,
                title = form.title,
                description = form.description,
                releaseYear = form.releaseYear,
                genre = form.genre,
                rating = form.rating,
                posterUrl = form.posterUrl,
                posterAssetId = pAssetId,
                backdropUrl = form.backdropUrl,
                backdropAssetId = bAssetId,
                mergeIntoSingleVideo = form.mergeIntoSingleVideo,
                mergedVideoUrl = finalMergedUrl,
                mergedVideoStoragePath = finalMergedPath,
                mergedVideoFileName = finalMergedFileName,
                mergedVideoSizeBytes = finalMergedSize,
                episodes = finalEpisodes,
                published = form.published,
                featured = form.featured,
                actorUsername = admin.username,
            )
            _isBusy.value = false
            _seriesUploadLabel.value = null
            saveRes.onSuccess {
                oldPathsToDelete.forEach { path -> repository.deleteMovieVideo(path) }
                showMessage(if (form.existingId.isNullOrBlank()) "Series added to Cinova!" else "Series updated.")
                onSuccess()
            }.onFailure { err ->
                newlyUploadedPaths.forEach { path -> repository.deleteMovieVideo(path) }
                showMessage(err.message ?: "Failed to save series.", isError = true)
            }
        }
    }

    fun toggleSeriesPublished(series: Series) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.toggleSeriesPublished(series, admin.username)
                .onSuccess { showMessage(if (!series.published) "Series published." else "Series unpublished.") }
                .onFailure { showMessage(it.message ?: "Failed to update series status.", isError = true) }
        }
    }

    fun deleteSeries(series: Series) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.deleteSeries(series, admin.username)
                .onSuccess { showMessage("Deleted \"${series.title}\".") }
                .onFailure { showMessage(it.message ?: "Delete failed.", isError = true) }
        }
    }

    fun savePlanWithQr(
        existingId: String?,
        name: String,
        priceNpr: Long,
        durationAmount: Long,
        durationUnit: DurationUnit,
        description: String,
        qrImageUrl: String,
        existingQrAssetId: String,
        newQrBase64: String?,
        paymentInstructions: String,
        active: Boolean,
        onSuccess: () -> Unit,
    ) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        if (name.isBlank() || description.isBlank() || paymentInstructions.isBlank()) {
            showMessage("Plan name, description, and payment instructions are required.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            var qrId = existingQrAssetId
            if (!newQrBase64.isNullOrBlank()) {
                val res = repository.uploadPublicImageAsset("QR", newQrBase64)
                qrId = res.getOrElse {
                    _isBusy.value = false
                    showMessage("QR image upload failed: ${it.message}", isError = true)
                    return@launch
                }
            }
            val saveRes = repository.savePlan(
                existingId = existingId,
                name = name,
                priceNpr = priceNpr,
                durationAmount = durationAmount,
                durationUnit = durationUnit,
                description = description,
                qrImageUrl = qrImageUrl,
                qrAssetId = qrId,
                paymentInstructions = paymentInstructions,
                active = active,
                actorUsername = admin.username,
            )
            _isBusy.value = false
            saveRes.onSuccess {
                showMessage(if (existingId.isNullOrBlank()) "Subscription plan created!" else "Plan updated.")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.message ?: "Failed to save plan.", isError = true)
            }
        }
    }

    fun togglePlanActive(plan: SubscriptionPlan) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.togglePlanActive(plan, admin.username)
                .onSuccess { showMessage(if (!plan.active) "Plan activated." else "Plan deactivated.") }
                .onFailure { showMessage(it.message ?: "Failed to toggle plan.", isError = true) }
        }
    }

    fun deletePlan(plan: SubscriptionPlan) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.deletePlan(plan, admin.username)
                .onSuccess { showMessage("Deleted plan \"${plan.name}\".") }
                .onFailure { showMessage(it.message ?: "Delete failed.", isError = true) }
        }
    }

    fun approveRequest(request: PaymentRequest) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.approvePaymentRequest(request, admin.username)
            _isBusy.value = false
            res.onSuccess { showMessage("Approved ${request.username}'s ${request.planName} plan!") }
                .onFailure { showMessage(it.message ?: "Approval failed.", isError = true) }
        }
    }

    fun rejectRequest(request: PaymentRequest, reason: String) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.rejectPaymentRequest(request, reason, admin.username)
            _isBusy.value = false
            res.onSuccess { showMessage("Rejected ${request.username}'s payment request.") }
                .onFailure { showMessage(it.message ?: "Rejection failed.", isError = true) }
        }
    }

    fun cancelMemberSubscription(member: CinovaAccount, reason: String) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.cancelMemberSubscription(member, reason, admin.username)
                .onSuccess { showMessage("Subscription canceled for ${member.username}.") }
                .onFailure { showMessage(it.message ?: "Cancellation failed.", isError = true) }
        }
    }

    fun revokeMemberSession(member: CinovaAccount) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.revokeMemberDeviceSession(member, admin.username)
                .onSuccess { showMessage("Revoked active device session for ${member.username}.") }
                .onFailure { showMessage(it.message ?: "Failed to revoke session.", isError = true) }
        }
    }

    fun grantOrExtendMember(member: CinovaAccount, plan: SubscriptionPlan, reason: String) {
        val admin = (_sessionState.value as? SessionUiState.Authenticated)?.account ?: return
        viewModelScope.launch {
            repository.grantOrExtendSubscription(member, plan, reason, admin.username)
                .onSuccess { showMessage("Granted ${plan.name} to ${member.username}.") }
                .onFailure { showMessage(it.message ?: "Failed to grant subscription.", isError = true) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelStreams()
        tickerJob?.cancel()
    }
}
