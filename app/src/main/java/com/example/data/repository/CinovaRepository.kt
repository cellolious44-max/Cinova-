package com.example.data.repository

import android.net.Uri
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.media.VideoFileHelper
import com.example.data.model.AccountRole
import com.example.data.model.AdminAuditLog
import com.example.data.model.CinovaAccount
import com.example.data.model.CinovaNotification
import com.example.data.model.DurationUnit
import com.example.data.model.Movie
import com.example.data.model.Series
import com.example.data.model.SeriesEpisode
import com.example.data.model.PaymentRequest
import com.example.data.model.PaymentStatus
import com.example.data.model.PlanTier
import com.example.data.model.SubscriptionHistoryEntry
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.data.security.DeviceSessionStore
import com.example.data.security.PasswordHasher
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class AccountSnapshot(
    val account: CinovaAccount?,
    val isFromCache: Boolean,
)

class CinovaRepository(
    private val db: FirebaseFirestore,
    private val sessionStore: DeviceSessionStore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val sessionDurationMillis = TimeUnit.DAYS.toMillis(7)

    private fun requireUid(): String =
        auth.currentUser?.uid ?: error("Please sign in with Google first.")

    private fun normalizeUsername(raw: String): String =
        raw.trim().lowercase(Locale.US)

    private fun validUsernameFormat(username: String): Boolean =
        username.length in 3..32 && username.matches(Regex("^[a-zA-Z0-9_]+$"))

    private fun sanitizeDocId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(20)}"

    // ---------------- Admin Bootstrap ----------------

    suspend fun ensureAdminBootstrapIfEligible(): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.success(Unit)
            val isOwnerEmail = user.email.equals("cellolious44@gmail.com", ignoreCase = true) && user.isEmailVerified
            val adminRef = db.collection("admins").document(user.uid)
            val adminSnap = try { adminRef.get().await() } catch (_: Exception) { null }
            val isAlreadyAdmin = isOwnerEmail || (adminSnap?.exists() == true)
            if (!isAlreadyAdmin) return Result.success(Unit)

            // Ensure /admins/{uid} exists
            if (adminSnap?.exists() != true && isOwnerEmail) {
                adminRef.set(
                    mapOf(
                        "uid" to user.uid,
                        "usernameLower" to PasswordHasher.ADMIN_USERNAME,
                        "grantedByUid" to user.uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Provision initial cinovaadmin account using pre-derived salted PBKDF2 hash (no plaintext password!)
            val adminAccountRef = db.collection("cinova_accounts").document(PasswordHasher.ADMIN_USERNAME)
            val existingAccount = try {
                adminAccountRef.get(Source.SERVER).await()
            } catch (_: Exception) {
                adminAccountRef.get().await()
            }
            val missingOrCorruptHash = !existingAccount.exists() ||
                existingAccount.getString("passwordHash").isNullOrBlank() ||
                existingAccount.getString("passwordSalt").isNullOrBlank()
            if (missingOrCorruptHash) {
                adminAccountRef.set(
                    mapOf(
                        "username" to PasswordHasher.ADMIN_USERNAME,
                        "usernameLower" to PasswordHasher.ADMIN_USERNAME,
                        "ownerUid" to user.uid,
                        "role" to AccountRole.ADMIN.name,
                        "passwordHash" to PasswordHasher.INITIAL_ADMIN_HASH_B64,
                        "passwordSalt" to PasswordHasher.INITIAL_ADMIN_SALT_B64,
                        "hashIterations" to PasswordHasher.INITIAL_ADMIN_ITERATIONS,
                        "mustChangePassword" to true,
                        "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "cinova_accounts/cinovaadmin")
            Result.failure(e)
        }
    }

    suspend fun isCurrentGoogleUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals("cellolious44@gmail.com", ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    // ---------------- Cinova Auth & Strict Single-Device Sessions ----------------

    suspend fun registerUser(
        usernameRaw: String,
        password: String,
        confirmPassword: String,
    ): Result<String> {
        val trimmed = usernameRaw.trim()
        val lower = normalizeUsername(trimmed)
        if (!validUsernameFormat(trimmed)) {
            return Result.failure(IllegalArgumentException("Username must be 3–32 characters using letters, numbers, or underscores."))
        }
        if (lower == PasswordHasher.ADMIN_USERNAME) {
            return Result.failure(IllegalArgumentException("This username is reserved and cannot be registered."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters long."))
        }
        if (password != confirmPassword) {
            return Result.failure(IllegalArgumentException("Passwords do not match."))
        }

        val docPath = "cinova_accounts/$lower"
        return try {
            val uid = requireUid()
            val ref = db.collection("cinova_accounts").document(lower)
            val existing = try {
                ref.get(Source.SERVER).await()
            } catch (_: Exception) {
                ref.get().await()
            }
            if (existing.exists()) {
                return Result.failure(IllegalArgumentException("Username \"$trimmed\" is already taken. Please choose another."))
            }

            val digest = withContext(Dispatchers.Default) {
                PasswordHasher.hashPassword(password)
            }
            val payload = mapOf(
                "username" to trimmed,
                "usernameLower" to lower,
                "ownerUid" to uid,
                "role" to AccountRole.USER.name,
                "passwordHash" to digest.hashBase64,
                "passwordSalt" to digest.saltBase64,
                "hashIterations" to digest.iterations,
                "mustChangePassword" to false,
                "subscriptionStatus" to SubscriptionStatus.NONE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(trimmed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(Exception("Registration failed: ${e.localizedMessage ?: "Please try again."}"))
        }
    }

    suspend fun loginCinova(usernameRaw: String, password: String): Result<CinovaAccount> {
        val lower = normalizeUsername(usernameRaw)
        if (lower.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter both username and password."))
        }
        if (!validUsernameFormat(lower)) {
            return Result.failure(IllegalArgumentException("Invalid username or password."))
        }

        val docPath = "cinova_accounts/$lower"
        return try {
            val uid = requireUid()
            val isAdminLoginAttempt = lower == PasswordHasher.ADMIN_USERNAME

            // Ensure admin bootstrap completes before checking credentials (eliminates init race condition).
            var bootstrapFailure: Throwable? = null
            if (isAdminLoginAttempt) {
                val bootstrapRes = ensureAdminBootstrapIfEligible()
                bootstrapFailure = bootstrapRes.exceptionOrNull()
            }

            val deviceInfo = sessionStore.readSession()
            val ref = db.collection("cinova_accounts").document(lower)

            val initialSnap = try {
                ref.get(Source.SERVER).await()
            } catch (_: Exception) {
                ref.get().await()
            }

            if (!initialSnap.exists()) {
                if (isAdminLoginAttempt) {
                    if (!isCurrentGoogleUserAdmin()) {
                        return Result.failure(
                            IllegalStateException("Admin console access requires signing in with the verified owner Google account first. Tap \"Switch Cloud Google Account\" below.")
                        )
                    }
                    if (bootstrapFailure != null) {
                        return Result.failure(
                            IllegalStateException("Unable to initialize admin account: ${bootstrapFailure.localizedMessage ?: "Please check your connection and try again."}")
                        )
                    }
                }
                return Result.failure(IllegalArgumentException("Invalid username or password."))
            }

            val fetched = initialSnap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("Unable to read account record."))

            // Perform expensive PBKDF2 verification on Dispatchers.Default outside the Firestore transaction.
            val validPassword = withContext(Dispatchers.Default) {
                PasswordHasher.verifyPassword(
                    password = password,
                    expectedHashBase64 = fetched.passwordHash,
                    saltBase64 = fetched.passwordSalt,
                    iterations = fetched.hashIterations,
                )
            }
            if (!validPassword) {
                return Result.failure(IllegalArgumentException("Invalid username or password."))
            }

            // Ensure the Google session holds cloud admin privileges before opening Admin Console.
            if (fetched.roleEnum() == AccountRole.ADMIN && !isCurrentGoogleUserAdmin()) {
                return Result.failure(
                    IllegalStateException("Admin console access requires signing in with the verified owner Google account. Tap \"Switch Cloud Google Account\" below.")
                )
            }

            val newSessionId = sanitizeDocId("sess")
            val nowMs = System.currentTimeMillis()
            val expiresAt = Timestamp(Date(nowMs + sessionDurationMillis))

            val accountResult = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    throw IllegalArgumentException("Invalid username or password.")
                }
                val acc = snap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalArgumentException("Unable to read account record.")

                // Guard against password changing concurrently between pre-check and transaction commit.
                if (acc.passwordHash != fetched.passwordHash || acc.passwordSalt != fetched.passwordSalt) {
                    throw IllegalStateException("Account credentials changed. Please try signing in again.")
                }

                // Strict single-device block for regular users; admins atomically rotate their active session
                // so a stale un-logged-out device can never permanently lock out the administrator.
                if (acc.roleEnum() == AccountRole.USER && acc.hasActiveSessionOnOtherDevice(deviceInfo.deviceId, nowMs)) {
                    throw IllegalStateException("This account is already active on another device. Please log out from the previous device or contact the administrator.")
                }

                tx.update(
                    ref,
                    mapOf(
                        "activeSessionId" to newSessionId,
                        "activeDeviceId" to deviceInfo.deviceId,
                        "activeDeviceName" to deviceInfo.deviceName,
                        "sessionExpiresAt" to expiresAt,
                        "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val sessionRef = db.collection("device_sessions").document(newSessionId)
                tx.set(
                    sessionRef,
                    mapOf(
                        "usernameLower" to acc.usernameLower,
                        "ownerUid" to uid,
                        "deviceId" to deviceInfo.deviceId,
                        "deviceName" to deviceInfo.deviceName,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "expiresAt" to expiresAt,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                    )
                )

                acc.copy(
                    activeSessionId = newSessionId,
                    activeDeviceId = deviceInfo.deviceId,
                    activeDeviceName = deviceInfo.deviceName,
                    sessionExpiresAt = expiresAt,
                )
            }.await()

            try {
                sessionStore.saveSession(accountResult.usernameLower, newSessionId)
            } catch (_: Exception) {
                // Do not block entry after server session commit succeeded.
            }
            Result.success(accountResult)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            val code = (e as? FirebaseFirestoreException)?.code?.name
            val detail = e.localizedMessage ?: "Please try again."
            Result.failure(Exception(if (code != null) "Sign in failed ($code): $detail" else "Sign in failed: $detail"))
        }
    }

    suspend fun restoreActiveSession(): Result<CinovaAccount?> {
        return try {
            requireUid()
            val local = sessionStore.readSession()
            val username = local.usernameLower ?: return Result.success(null)
            val sessionId = local.sessionId ?: return Result.success(null)

            val snap = db.collection("cinova_accounts").document(username).get().await()
            if (!snap.exists()) {
                sessionStore.clearSession()
                return Result.success(null)
            }
            val acc = snap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(null)

            val now = System.currentTimeMillis()
            val sessionMatches = acc.activeSessionId == sessionId && acc.activeDeviceId == local.deviceId
            val notExpired = (acc.sessionExpiresAt?.toDate()?.time ?: 0L) > now
            if (!sessionMatches || !notExpired) {
                sessionStore.clearSession()
                return Result.success(null)
            }

            Result.success(acc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "cinova_accounts/restore")
            Result.failure(e)
        }
    }

    suspend fun heartbeatSession(usernameLower: String, sessionId: String): Result<Boolean> {
        return try {
            requireUid()
            val local = sessionStore.readSession()
            val ref = db.collection("cinova_accounts").document(usernameLower)
            val snap = ref.get().await()
            val acc = snap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(false)

            val now = System.currentTimeMillis()
            val valid = acc.activeSessionId == sessionId &&
                acc.activeDeviceId == local.deviceId &&
                (acc.sessionExpiresAt?.toDate()?.time ?: 0L) > now

            if (!valid) {
                sessionStore.clearSession()
                return Result.success(false)
            }

            ref.update(
                mapOf(
                    "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                    "sessionExpiresAt" to Timestamp(Date(now + sessionDurationMillis)),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(true)
        }
    }

    suspend fun logoutCinova(usernameLower: String, sessionId: String?): Result<Unit> {
        return try {
            val uid = requireUid()
            val ref = db.collection("cinova_accounts").document(usernameLower)
            val snap = ref.get().await()
            if (snap.exists()) {
                val acc = snap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (acc?.activeSessionId == sessionId || acc?.activeSessionId != null) {
                    ref.update(
                        mapOf(
                            "activeSessionId" to "",
                            "activeDeviceId" to "",
                            "activeDeviceName" to "",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            if (!sessionId.isNullOrBlank()) {
                try {
                    val sessRef = db.collection("device_sessions").document(sessionId)
                    val sessSnap = sessRef.get().await()
                    if (sessSnap.exists() && sessSnap.getString("ownerUid") == uid) {
                        sessRef.update(
                            mapOf(
                                "status" to "REVOKED",
                                "lastSeenAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                    }
                } catch (_: Exception) { }
            }
            sessionStore.clearSession()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            sessionStore.clearSession()
            handleFirestoreError(e, OperationType.UPDATE, "cinova_accounts/$usernameLower")
            Result.failure(e)
        }
    }

    suspend fun changePassword(
        usernameRaw: String,
        currentPassword: String,
        newPassword: String,
        confirmNewPassword: String,
        clearOtherSession: Boolean = false,
    ): Result<Unit> {
        val lower = normalizeUsername(usernameRaw)
        if (lower.isBlank() || currentPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter username and current password."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        if (newPassword == currentPassword) {
            return Result.failure(IllegalArgumentException("New password must be different from your current password."))
        }
        if (newPassword != confirmNewPassword) {
            return Result.failure(IllegalArgumentException("New passwords do not match."))
        }

        val docPath = "cinova_accounts/$lower"
        return try {
            requireUid()
            val ref = db.collection("cinova_accounts").document(lower)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Account not found."))
            }
            val acc = snap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalArgumentException("Account data unavailable."))

            val ok = withContext(Dispatchers.Default) {
                PasswordHasher.verifyPassword(
                    password = currentPassword,
                    expectedHashBase64 = acc.passwordHash,
                    saltBase64 = acc.passwordSalt,
                    iterations = acc.hashIterations,
                )
            }
            if (!ok) {
                return Result.failure(IllegalArgumentException("Current password is incorrect."))
            }

            val digest = withContext(Dispatchers.Default) {
                PasswordHasher.hashPassword(newPassword)
            }
            val updates = mutableMapOf<String, Any>(
                "passwordHash" to digest.hashBase64,
                "passwordSalt" to digest.saltBase64,
                "hashIterations" to digest.iterations,
                "mustChangePassword" to false,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (clearOtherSession) {
                updates["activeSessionId"] = ""
                updates["activeDeviceId"] = ""
                updates["activeDeviceName"] = ""
            }
            ref.update(updates).await()
            if (clearOtherSession) {
                sessionStore.clearSession()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(Exception("Password update failed: ${e.localizedMessage ?: "Please try again."}"))
        }
    }

    suspend fun markOwnSubscriptionExpiredIfNeeded(account: CinovaAccount): Result<Unit> {
        val expiry = account.subscriptionExpiresAt?.toDate()?.time ?: return Result.success(Unit)
        if (account.statusEnum() != SubscriptionStatus.ACTIVE || expiry > System.currentTimeMillis()) {
            return Result.success(Unit)
        }
        return try {
            val uid = requireUid()
            if (account.ownerUid != uid) return Result.success(Unit)
            db.collection("cinova_accounts").document(account.usernameLower)
                .update(
                    mapOf(
                        "subscriptionStatus" to SubscriptionStatus.EXPIRED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            db.collection("notifications").document(sanitizeDocId("notif")).set(
                mapOf(
                    "usernameLower" to account.usernameLower,
                    "ownerUid" to uid,
                    "title" to "Subscription expired",
                    "message" to "Your ${account.activePlanName ?: "Cinova"} plan has expired. Renew to continue streaming.",
                    "type" to "EXPIRED",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAccountWithMetadata(usernameLower: String): Flow<AccountSnapshot> =
        db.collection("cinova_accounts").document(usernameLower)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snap ->
                val account = if (!snap.exists()) null
                else snap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                AccountSnapshot(account = account, isFromCache = snap.metadata.isFromCache)
            }
            .catch { error ->
                val fErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fErr == null && error is CancellationException) throw error
                if (fErr != null) handleFirestoreError(fErr, OperationType.GET, "cinova_accounts/$usernameLower")
                throw error
            }

    // ---------------- Movies ----------------

    fun observePublishedMovies(): Flow<List<Movie>> =
        db.collection("movies")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllMoviesForAdmin(): Flow<List<Movie>> =
        db.collection("movies")
            .snapshots()
            .map { snap ->
                snap.toObjects(Movie::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun generateMovieDocId(): String = sanitizeDocId("mov")

    data class UploadedVideoResult(
        val downloadUrl: String,
        val storagePath: String,
    )

    suspend fun uploadMovieVideo(
        movieId: String,
        videoUri: Uri,
        fileName: String,
        mimeType: String,
        onTaskCreated: (UploadTask) -> Unit,
        onProgress: (bytesTransferred: Long, totalBytes: Long) -> Unit,
    ): Result<UploadedVideoResult> {
        return try {
            requireUid()
            val ext = VideoFileHelper.safeFileExtension(fileName, mimeType)
            val storagePath = "movies/$movieId/video_${System.currentTimeMillis()}.$ext"
            val storageRef = Firebase.storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType.ifBlank { "video/mp4" })
                .setCustomMetadata("originalFileName", fileName.take(120))
                .build()

            val uploadTask = storageRef.putFile(videoUri, metadata)
            onTaskCreated(uploadTask)
            uploadTask.addOnProgressListener { snapshot ->
                onProgress(snapshot.bytesTransferred, snapshot.totalByteCount)
            }
            uploadTask.await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            Result.success(UploadedVideoResult(downloadUrl = downloadUrl, storagePath = storagePath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            val message = when (e.errorCode) {
                StorageException.ERROR_CANCELED -> "Video upload canceled."
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_OBJECT_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Cloud Storage isn't enabled yet for this Firebase project. Enable Storage in the Firebase Console and try uploading again."
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Storage permission denied. Make sure you're signed in as the verified owner admin and Storage rules allow admin uploads."
                else -> "Video upload failed: ${e.localizedMessage ?: "Please check your connection and try again."}"
            }
            Result.failure(Exception(message, e))
        } catch (e: Exception) {
            Result.failure(Exception("Video upload failed: ${e.localizedMessage ?: "Please try again."}", e))
        }
    }

    suspend fun deleteMovieVideo(storagePath: String) {
        if (storagePath.isBlank()) return
        try {
            Firebase.storage.reference.child(storagePath).delete().await()
        } catch (_: Exception) {
            // Best-effort cleanup; ignore missing files or storage errors.
        }
    }

    suspend fun saveMovie(
        existingId: String?,
        targetMovieId: String? = null,
        title: String,
        description: String,
        releaseYear: Long,
        genre: String,
        duration: String,
        rating: String,
        posterUrl: String,
        posterAssetId: String,
        backdropUrl: String,
        backdropAssetId: String,
        videoUrl: String,
        videoStoragePath: String = "",
        videoFileName: String = "",
        videoSizeBytes: Long = 0L,
        published: Boolean,
        featured: Boolean,
        actorUsername: String,
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() }
            ?: targetMovieId?.takeIf { it.isNotBlank() }
            ?: sanitizeDocId("mov")
        return try {
            val uid = requireUid()
            val payload = mutableMapOf<String, Any>(
                "title" to title.trim(),
                "description" to description.trim(),
                "releaseYear" to releaseYear.coerceIn(1900L, 2100L),
                "genre" to genre.trim(),
                "duration" to duration.trim(),
                "rating" to rating.trim().take(20),
                "posterUrl" to posterUrl.trim(),
                "posterAssetId" to posterAssetId.trim(),
                "backdropUrl" to backdropUrl.trim(),
                "backdropAssetId" to backdropAssetId.trim(),
                "videoUrl" to videoUrl.trim(),
                "videoStoragePath" to videoStoragePath.trim().take(400),
                "videoFileName" to videoFileName.trim().take(255),
                "videoSizeBytes" to videoSizeBytes.coerceAtLeast(0L),
                "published" to published,
                "featured" to featured,
                "createdByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val ref = db.collection("movies").document(docId)
            if (existingId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
                logAudit("MOVIE_ADDED", title.trim(), "Published=$published, Featured=$featured", actorUsername, uid)
            } else {
                payload.remove("createdByUid")
                ref.update(payload).await()
                logAudit("MOVIE_UPDATED", title.trim(), "Published=$published, Featured=$featured", actorUsername, uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "movies/$docId")
            Result.failure(e)
        }
    }

    suspend fun toggleMoviePublished(movie: Movie, actorUsername: String): Result<Unit> =
        try {
            val uid = requireUid()
            db.collection("movies").document(movie.id).update(
                mapOf(
                    "published" to !movie.published,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit(
                if (!movie.published) "MOVIE_PUBLISHED" else "MOVIE_UNPUBLISHED",
                movie.title,
                "Changed publish status to ${!movie.published}",
                actorUsername,
                uid,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "movies/${movie.id}")
            Result.failure(e)
        }

    suspend fun deleteMovie(movie: Movie, actorUsername: String): Result<Unit> =
        try {
            val uid = requireUid()
            db.collection("movies").document(movie.id).delete().await()
            deleteMovieVideo(movie.videoStoragePath)
            logAudit("MOVIE_DELETED", movie.title, "Removed movie from catalog", actorUsername, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "movies/${movie.id}")
            Result.failure(e)
        }

    // ---------------- Series ----------------

    fun observePublishedSeries(): Flow<List<Series>> =
        db.collection("series")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAllSeriesForAdmin(): Flow<List<Series>> =
        db.collection("series")
            .snapshots()
            .map { snap ->
                snap.toObjects(Series::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun generateSeriesDocId(): String = sanitizeDocId("ser")
    fun generateEpisodeId(): String = sanitizeDocId("ep")

    suspend fun uploadSeriesVideo(
        seriesId: String,
        episodeId: String?,
        videoUri: Uri,
        fileName: String,
        mimeType: String,
        onTaskCreated: (UploadTask) -> Unit,
        onProgress: (bytesTransferred: Long, totalBytes: Long) -> Unit,
    ): Result<UploadedVideoResult> {
        return try {
            requireUid()
            val ext = VideoFileHelper.safeFileExtension(fileName, mimeType)
            val storagePath = if (episodeId.isNullOrBlank()) {
                "series/$seriesId/merged_${System.currentTimeMillis()}.$ext"
            } else {
                "series/$seriesId/episodes/${episodeId}_${System.currentTimeMillis()}.$ext"
            }
            val storageRef = Firebase.storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType.ifBlank { "video/mp4" })
                .setCustomMetadata("originalFileName", fileName.take(120))
                .build()

            val uploadTask = storageRef.putFile(videoUri, metadata)
            onTaskCreated(uploadTask)
            uploadTask.addOnProgressListener { snapshot ->
                onProgress(snapshot.bytesTransferred, snapshot.totalByteCount)
            }
            uploadTask.await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            Result.success(UploadedVideoResult(downloadUrl = downloadUrl, storagePath = storagePath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            val message = when (e.errorCode) {
                StorageException.ERROR_CANCELED -> "Video upload canceled."
                StorageException.ERROR_BUCKET_NOT_FOUND,
                StorageException.ERROR_OBJECT_NOT_FOUND,
                StorageException.ERROR_PROJECT_NOT_FOUND ->
                    "Cloud Storage isn't enabled yet for this Firebase project. Enable Storage in the Firebase Console and try uploading again."
                StorageException.ERROR_NOT_AUTHORIZED,
                StorageException.ERROR_NOT_AUTHENTICATED ->
                    "Storage permission denied. Make sure you're signed in as the verified owner admin and Storage rules allow admin uploads."
                else -> "Series video upload failed: ${e.localizedMessage ?: "Please check your connection and try again."}"
            }
            Result.failure(Exception(message, e))
        } catch (e: Exception) {
            Result.failure(Exception("Series video upload failed: ${e.localizedMessage ?: "Please try again."}", e))
        }
    }

    suspend fun saveSeries(
        existingId: String?,
        targetSeriesId: String? = null,
        title: String,
        description: String,
        releaseYear: Long,
        genre: String,
        rating: String,
        posterUrl: String,
        posterAssetId: String,
        backdropUrl: String,
        backdropAssetId: String,
        mergeIntoSingleVideo: Boolean,
        mergedVideoUrl: String,
        mergedVideoStoragePath: String,
        mergedVideoFileName: String,
        mergedVideoSizeBytes: Long,
        episodes: List<SeriesEpisode>,
        published: Boolean,
        featured: Boolean,
        actorUsername: String,
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() }
            ?: targetSeriesId?.takeIf { it.isNotBlank() }
            ?: generateSeriesDocId()
        return try {
            val uid = requireUid()
            val sortedEpisodeMaps = episodes
                .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                .take(500)
                .map { ep ->
                    mapOf(
                        "id" to ep.id.ifBlank { generateEpisodeId() },
                        "seasonNumber" to ep.seasonNumber.coerceIn(1L, 100L),
                        "episodeNumber" to ep.episodeNumber.coerceIn(1L, 999L),
                        "title" to ep.title.trim().take(160),
                        "description" to ep.description.trim().take(1000),
                        "duration" to ep.duration.trim().take(40),
                        "videoUrl" to ep.videoUrl.trim().take(1200),
                        "videoStoragePath" to ep.videoStoragePath.trim().take(400),
                        "videoFileName" to ep.videoFileName.trim().take(255),
                        "videoSizeBytes" to ep.videoSizeBytes.coerceAtLeast(0L),
                        "chapterStartMs" to ep.chapterStartMs.coerceAtLeast(0L),
                    )
                }

            val payload = mutableMapOf<String, Any>(
                "title" to title.trim(),
                "description" to description.trim(),
                "releaseYear" to releaseYear.coerceIn(1900L, 2100L),
                "genre" to genre.trim(),
                "rating" to rating.trim().take(20),
                "posterUrl" to posterUrl.trim(),
                "posterAssetId" to posterAssetId.trim(),
                "backdropUrl" to backdropUrl.trim(),
                "backdropAssetId" to backdropAssetId.trim(),
                "mergeIntoSingleVideo" to mergeIntoSingleVideo,
                "mergedVideoUrl" to mergedVideoUrl.trim().take(1200),
                "mergedVideoStoragePath" to mergedVideoStoragePath.trim().take(400),
                "mergedVideoFileName" to mergedVideoFileName.trim().take(255),
                "mergedVideoSizeBytes" to mergedVideoSizeBytes.coerceAtLeast(0L),
                "episodes" to sortedEpisodeMaps,
                "published" to published,
                "featured" to featured,
                "createdByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val ref = db.collection("series").document(docId)
            if (existingId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
                logAudit("SERIES_ADDED", title.trim(), "Episodes=${sortedEpisodeMaps.size}, Merged=$mergeIntoSingleVideo, Published=$published", actorUsername, uid)
            } else {
                payload.remove("createdByUid")
                ref.update(payload).await()
                logAudit("SERIES_UPDATED", title.trim(), "Episodes=${sortedEpisodeMaps.size}, Merged=$mergeIntoSingleVideo, Published=$published", actorUsername, uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "series/$docId")
            Result.failure(e)
        }
    }

    suspend fun toggleSeriesPublished(series: Series, actorUsername: String): Result<Unit> =
        try {
            val uid = requireUid()
            db.collection("series").document(series.id).update(
                mapOf(
                    "published" to !series.published,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit(
                if (!series.published) "SERIES_PUBLISHED" else "SERIES_UNPUBLISHED",
                series.title,
                "Changed publish status to ${!series.published}",
                actorUsername,
                uid,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "series/${series.id}")
            Result.failure(e)
        }

    suspend fun deleteSeries(series: Series, actorUsername: String): Result<Unit> =
        try {
            val uid = requireUid()
            db.collection("series").document(series.id).delete().await()
            series.allStoragePaths().forEach { path -> deleteMovieVideo(path) }
            logAudit("SERIES_DELETED", series.title, "Removed series (${series.episodes.size} episodes) from catalog", actorUsername, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "series/${series.id}")
            Result.failure(e)
        }

    // ---------------- Media Assets ----------------

    suspend fun uploadPublicImageAsset(kind: String, base64Data: String, mimeType: String = "image/jpeg"): Result<String> {
        val id = sanitizeDocId("img")
        return try {
            val uid = requireUid()
            db.collection("media_assets").document(id).set(
                mapOf(
                    "kind" to kind,
                    "base64Data" to base64Data,
                    "mimeType" to mimeType,
                    "uploadedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "media_assets/$id")
            Result.failure(e)
        }
    }

    suspend fun uploadPrivateScreenshot(usernameLower: String, base64Data: String, mimeType: String = "image/jpeg"): Result<String> {
        val id = sanitizeDocId("pay")
        return try {
            val uid = requireUid()
            db.collection("private_media").document(id).set(
                mapOf(
                    "ownerUid" to uid,
                    "usernameLower" to usernameLower,
                    "base64Data" to base64Data,
                    "mimeType" to mimeType,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "private_media/$id")
            Result.failure(e)
        }
    }

    suspend fun getPublicImageBase64(assetId: String): String? {
        if (assetId.isBlank()) return null
        return try {
            db.collection("media_assets").document(assetId).get().await().getString("base64Data")
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getPrivateScreenshotBase64(assetId: String): Result<String?> {
        if (assetId.isBlank()) return Result.success(null)
        return try {
            requireUid()
            val data = db.collection("private_media").document(assetId).get().await().getString("base64Data")
            Result.success(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "private_media/$assetId")
            Result.failure(e)
        }
    }

    // ---------------- Subscription Plans ----------------

    fun observeActivePlans(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.priceNpr }
            }

    fun observeAllPlansForAdmin(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans")
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.priceNpr }
            }

    suspend fun savePlan(
        existingId: String?,
        name: String,
        priceNpr: Long,
        durationAmount: Long,
        durationUnit: DurationUnit,
        description: String,
        qrImageUrl: String,
        qrAssetId: String,
        paymentInstructions: String,
        active: Boolean,
        actorUsername: String,
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: sanitizeDocId("pln")
        val autoTier = PlanTier.fromPrice(priceNpr)
        return try {
            val uid = requireUid()
            val payload = mutableMapOf<String, Any>(
                "name" to name.trim(),
                "priceNpr" to priceNpr.coerceAtLeast(0L),
                "durationAmount" to durationAmount.coerceAtLeast(1L),
                "durationUnit" to durationUnit.name,
                "tier" to autoTier.name,
                "description" to description.trim(),
                "qrImageUrl" to qrImageUrl.trim(),
                "qrAssetId" to qrAssetId.trim(),
                "paymentInstructions" to paymentInstructions.trim(),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val ref = db.collection("subscription_plans").document(docId)
            if (existingId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
                logAudit("PLAN_CREATED", name.trim(), "NPR $priceNpr (${autoTier.label}), ${durationUnit.format(durationAmount)}", actorUsername, uid)
            } else {
                ref.update(payload).await()
                logAudit("PLAN_UPDATED", name.trim(), "NPR $priceNpr (${autoTier.label}), Active=$active", actorUsername, uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "subscription_plans/$docId")
            Result.failure(e)
        }
    }

    suspend fun togglePlanActive(plan: SubscriptionPlan, actorUsername: String): Result<Unit> =
        try {
            val uid = requireUid()
            db.collection("subscription_plans").document(plan.id).update(
                mapOf("active" to !plan.active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            logAudit("PLAN_TOGGLED", plan.name, "Active=${!plan.active}", actorUsername, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "subscription_plans/${plan.id}")
            Result.failure(e)
        }

    suspend fun deletePlan(plan: SubscriptionPlan, actorUsername: String): Result<Unit> =
        try {
            val uid = requireUid()
            db.collection("subscription_plans").document(plan.id).delete().await()
            logAudit("PLAN_DELETED", plan.name, "Deleted plan NPR ${plan.priceNpr}", actorUsername, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "subscription_plans/${plan.id}")
            Result.failure(e)
        }

    // ---------------- Payment Requests ----------------

    fun observeMyPaymentRequests(): Flow<List<PaymentRequest>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("payment_requests")
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.submittedAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeAllPaymentRequestsForAdmin(): Flow<List<PaymentRequest>> =
        db.collection("payment_requests")
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.submittedAt ?: Timestamp(0, 0) }
            }

    suspend fun submitPaymentRequest(
        account: CinovaAccount,
        plan: SubscriptionPlan,
        screenshotAssetId: String,
    ): Result<Unit> {
        val docId = sanitizeDocId("req")
        return try {
            val uid = requireUid()
            // Prevent accidental duplicate pending submission for the same plan
            val existingPending = db.collection("payment_requests")
                .whereEqualTo("ownerUid", uid)
                .get()
                .await()
                .toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .any { it.usernameLower == account.usernameLower && it.planId == plan.id && it.status == PaymentStatus.PENDING.name }

            if (existingPending) {
                return Result.failure(IllegalStateException("You already have a pending payment request for ${plan.name}."))
            }

            db.collection("payment_requests").document(docId).set(
                mapOf(
                    "usernameLower" to account.usernameLower,
                    "username" to account.username,
                    "ownerUid" to uid,
                    "planId" to plan.id,
                    "planName" to plan.name,
                    "planTier" to plan.tierEnum().name,
                    "planPriceNpr" to plan.priceNpr,
                    "durationAmount" to plan.durationAmount,
                    "durationUnit" to plan.durationUnit,
                    "screenshotAssetId" to screenshotAssetId,
                    "status" to PaymentStatus.PENDING.name,
                    "submittedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "payment_requests/$docId")
            Result.failure(e)
        }
    }

    suspend fun cancelOwnPendingRequest(requestId: String): Result<Unit> =
        try {
            requireUid()
            db.collection("payment_requests").document(requestId).update(
                mapOf(
                    "status" to PaymentStatus.CANCELED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "payment_requests/$requestId")
            Result.failure(e)
        }

    suspend fun approvePaymentRequest(request: PaymentRequest, adminUsername: String): Result<Unit> =
        try {
            val adminUid = requireUid()
            val reqRef = db.collection("payment_requests").document(request.id)
            val accRef = db.collection("cinova_accounts").document(request.usernameLower)
            val histRef = db.collection("subscription_history").document(sanitizeDocId("hist"))
            val notifRef = db.collection("notifications").document(sanitizeDocId("notif"))
            val auditRef = db.collection("admin_audit_logs").document(sanitizeDocId("aud"))

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                val accSnap = tx.get(accRef)
                val currentStatus = reqSnap.getString("status")
                if (currentStatus != PaymentStatus.PENDING.name) {
                    throw IllegalStateException("This request has already been processed ($currentStatus).")
                }
                val acc = accSnap.toObject(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Member account not found.")

                val nowMs = System.currentTimeMillis()
                val existingExpiry = acc.subscriptionExpiresAt?.toDate()?.time ?: 0L
                val isExtending = acc.statusEnum() == SubscriptionStatus.ACTIVE && existingExpiry > nowMs
                val baseStartMs = if (isExtending) existingExpiry else nowMs
                val unit = DurationUnit.fromRaw(request.durationUnit)
                val newExpiresMs = unit.computeExpiryFrom(baseStartMs, request.durationAmount)
                val startTs = Timestamp(Date(nowMs))
                val expiresTs = Timestamp(Date(newExpiresMs))

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to PaymentStatus.APPROVED.name,
                        "reviewedBy" to adminUsername,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "approvedStartAt" to FieldValue.serverTimestamp(),
                        "approvedExpiresAt" to expiresTs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                tx.update(
                    accRef,
                    mapOf(
                        "activePlanId" to request.planId,
                        "activePlanName" to request.planName,
                        "activePlanTier" to request.planTier,
                        "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                        "subscriptionStartAt" to FieldValue.serverTimestamp(),
                        "subscriptionExpiresAt" to expiresTs,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                tx.set(
                    histRef,
                    mapOf(
                        "usernameLower" to acc.usernameLower,
                        "ownerUid" to acc.ownerUid,
                        "planId" to request.planId,
                        "planName" to request.planName,
                        "planTier" to request.planTier,
                        "priceNpr" to request.planPriceNpr,
                        "action" to if (isExtending) "EXTENDED" else "APPROVED",
                        "reason" to if (isExtending) "Renewed from previous expiry" else "Payment screenshot verified",
                        "actorUsername" to adminUsername,
                        "startAt" to startTs,
                        "expiresAt" to expiresTs,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                tx.set(
                    notifRef,
                    mapOf(
                        "usernameLower" to acc.usernameLower,
                        "ownerUid" to acc.ownerUid,
                        "title" to "Subscription Approved",
                        "message" to "Your ${request.planName} subscription has been approved. Enjoy watching on Cinova!",
                        "type" to "APPROVED",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )

                tx.set(
                    auditRef,
                    mapOf(
                        "action" to "PAYMENT_APPROVED",
                        "target" to acc.username,
                        "details" to "Approved ${request.planName} (NPR ${request.planPriceNpr})",
                        "actorUsername" to adminUsername,
                        "actorUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "payment_requests/${request.id}")
            Result.failure(e)
        }

    suspend fun rejectPaymentRequest(
        request: PaymentRequest,
        reason: String,
        adminUsername: String,
    ): Result<Unit> =
        try {
            val adminUid = requireUid()
            val cleanReason = reason.trim().ifBlank { "Payment could not be verified. Please check your transaction screenshot and try again." }
            val reqRef = db.collection("payment_requests").document(request.id)
            val notifRef = db.collection("notifications").document(sanitizeDocId("notif"))
            val auditRef = db.collection("admin_audit_logs").document(sanitizeDocId("aud"))

            db.runTransaction { tx ->
                val snap = tx.get(reqRef)
                val status = snap.getString("status")
                if (status != PaymentStatus.PENDING.name) {
                    throw IllegalStateException("Request already processed ($status).")
                }
                tx.update(
                    reqRef,
                    mapOf(
                        "status" to PaymentStatus.REJECTED.name,
                        "rejectionReason" to cleanReason,
                        "reviewedBy" to adminUsername,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    notifRef,
                    mapOf(
                        "usernameLower" to request.usernameLower,
                        "ownerUid" to request.ownerUid,
                        "title" to "Payment Request Rejected",
                        "message" to "Your ${request.planName} request was rejected: $cleanReason",
                        "type" to "REJECTED",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    auditRef,
                    mapOf(
                        "action" to "PAYMENT_REJECTED",
                        "target" to request.username,
                        "details" to "Rejected ${request.planName}: $cleanReason",
                        "actorUsername" to adminUsername,
                        "actorUid" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "payment_requests/${request.id}")
            Result.failure(e)
        }

    // ---------------- Admin Members Management ----------------

    fun observeAllMembersForAdmin(): Flow<List<CinovaAccount>> =
        db.collection("cinova_accounts")
            .snapshots()
            .map { snap ->
                snap.toObjects(CinovaAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.roleEnum() == AccountRole.USER }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeMySubscriptionHistory(): Flow<List<SubscriptionHistoryEntry>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("subscription_history")
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeAllSubscriptionHistoryForAdmin(): Flow<List<SubscriptionHistoryEntry>> =
        db.collection("subscription_history")
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    suspend fun cancelMemberSubscription(member: CinovaAccount, reason: String, adminUsername: String): Result<Unit> =
        try {
            val adminUid = requireUid()
            val cleanReason = reason.trim().ifBlank { "Canceled by administrator" }
            val accRef = db.collection("cinova_accounts").document(member.usernameLower)
            val batch = db.batch()
            batch.update(
                accRef,
                mapOf(
                    "subscriptionStatus" to SubscriptionStatus.CANCELED.name,
                    "subscriptionExpiresAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("subscription_history").document(sanitizeDocId("hist")),
                mapOf(
                    "usernameLower" to member.usernameLower,
                    "ownerUid" to member.ownerUid,
                    "planId" to (member.activePlanId ?: ""),
                    "planName" to (member.activePlanName ?: "Unknown"),
                    "planTier" to (member.activePlanTier ?: PlanTier.NORMAL.name),
                    "priceNpr" to 0L,
                    "action" to "CANCELED",
                    "reason" to cleanReason,
                    "actorUsername" to adminUsername,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("notifications").document(sanitizeDocId("notif")),
                mapOf(
                    "usernameLower" to member.usernameLower,
                    "ownerUid" to member.ownerUid,
                    "title" to "Subscription Canceled",
                    "message" to "Your subscription was canceled by admin: $cleanReason",
                    "type" to "CANCELED",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("admin_audit_logs").document(sanitizeDocId("aud")),
                mapOf(
                    "action" to "SUBSCRIPTION_CANCELED",
                    "target" to member.username,
                    "details" to cleanReason,
                    "actorUsername" to adminUsername,
                    "actorUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "cinova_accounts/${member.usernameLower}")
            Result.failure(e)
        }

    suspend fun revokeMemberDeviceSession(member: CinovaAccount, adminUsername: String): Result<Unit> =
        try {
            val adminUid = requireUid()
            db.collection("cinova_accounts").document(member.usernameLower).update(
                mapOf(
                    "activeSessionId" to "",
                    "activeDeviceId" to "",
                    "activeDeviceName" to "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("SESSION_REVOKED", member.username, "Reset single-device access", adminUsername, adminUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "cinova_accounts/${member.usernameLower}")
            Result.failure(e)
        }

    suspend fun grantOrExtendSubscription(
        member: CinovaAccount,
        plan: SubscriptionPlan,
        reason: String,
        adminUsername: String,
    ): Result<Unit> =
        try {
            val adminUid = requireUid()
            val cleanReason = reason.trim().ifBlank { "Manually granted by admin" }
            val nowMs = System.currentTimeMillis()
            val existingExp = member.subscriptionExpiresAt?.toDate()?.time ?: 0L
            val extending = member.statusEnum() == SubscriptionStatus.ACTIVE && existingExp > nowMs
            val startBase = if (extending) existingExp else nowMs
            val expiresTs = Timestamp(Date(plan.durationUnitEnum().computeExpiryFrom(startBase, plan.durationAmount)))
            val batch = db.batch()
            batch.update(
                db.collection("cinova_accounts").document(member.usernameLower),
                mapOf(
                    "activePlanId" to plan.id,
                    "activePlanName" to plan.name,
                    "activePlanTier" to plan.tierEnum().name,
                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                    "subscriptionStartAt" to FieldValue.serverTimestamp(),
                    "subscriptionExpiresAt" to expiresTs,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("subscription_history").document(sanitizeDocId("hist")),
                mapOf(
                    "usernameLower" to member.usernameLower,
                    "ownerUid" to member.ownerUid,
                    "planId" to plan.id,
                    "planName" to plan.name,
                    "planTier" to plan.tierEnum().name,
                    "priceNpr" to plan.priceNpr,
                    "action" to if (extending) "EXTENDED" else "GRANTED",
                    "reason" to cleanReason,
                    "actorUsername" to adminUsername,
                    "expiresAt" to expiresTs,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("notifications").document(sanitizeDocId("notif")),
                mapOf(
                    "usernameLower" to member.usernameLower,
                    "ownerUid" to member.ownerUid,
                    "title" to if (extending) "Subscription Extended" else "Subscription Activated",
                    "message" to "Your ${plan.name} subscription has been approved. Enjoy watching on Cinova!",
                    "type" to "APPROVED",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("admin_audit_logs").document(sanitizeDocId("aud")),
                mapOf(
                    "action" to if (extending) "SUBSCRIPTION_EXTENDED" else "SUBSCRIPTION_GRANTED",
                    "target" to member.username,
                    "details" to "${plan.name}: $cleanReason",
                    "actorUsername" to adminUsername,
                    "actorUid" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "cinova_accounts/${member.usernameLower}")
            Result.failure(e)
        }

    // ---------------- Notifications & Audit Logs ----------------

    fun observeMyNotifications(): Flow<List<CinovaNotification>> = flow {
        val uid = requireUid()
        emitAll(
            db.collection("notifications")
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CinovaNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        try {
            requireUid()
            db.collection("notifications").document(notificationId).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    fun observeAuditLogs(): Flow<List<AdminAuditLog>> =
        db.collection("admin_audit_logs")
            .snapshots()
            .map { snap ->
                snap.toObjects(AdminAuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(50)
            }

    private suspend fun logAudit(action: String, target: String, details: String, actorUsername: String, actorUid: String) {
        try {
            db.collection("admin_audit_logs").document(sanitizeDocId("aud")).set(
                mapOf(
                    "action" to action,
                    "target" to target,
                    "details" to details,
                    "actorUsername" to actorUsername,
                    "actorUid" to actorUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) { }
    }
}
