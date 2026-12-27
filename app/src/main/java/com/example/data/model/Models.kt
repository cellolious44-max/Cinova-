package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class AccountRole { USER, ADMIN }

enum class SubscriptionStatus { NONE, ACTIVE, EXPIRED, CANCELED }

enum class PlanTier(val label: String, val priceRangeLabel: String) {
    NORMAL("Normal", "NPR 0 – 500"),
    SILVER("Silver", "NPR 501 – 1,000"),
    GOLDEN("Golden", "Above NPR 1,000");

    companion object {
        fun fromPrice(priceNpr: Long): PlanTier = when {
            priceNpr <= 500L -> NORMAL
            priceNpr <= 1000L -> SILVER
            else -> GOLDEN
        }

        fun fromRaw(raw: String?): PlanTier =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class DurationUnit(val singular: String, val plural: String) {
    HOURS("hour", "hours"),
    DAYS("day", "days"),
    WEEKS("week", "weeks"),
    MONTHS("month", "months");

    fun format(amount: Long): String = if (amount == 1L) "1 $singular" else "$amount $plural"

    fun computeExpiryFrom(startMillis: Long, amount: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = startMillis }
        when (this) {
            HOURS -> cal.add(Calendar.HOUR_OF_DAY, amount.toInt())
            DAYS -> cal.add(Calendar.DAY_OF_YEAR, amount.toInt())
            WEEKS -> cal.add(Calendar.WEEK_OF_YEAR, amount.toInt())
            MONTHS -> cal.add(Calendar.MONTH, amount.toInt())
        }
        return cal.timeInMillis
    }

    companion object {
        fun fromRaw(raw: String?): DurationUnit =
            entries.firstOrNull { it.name == raw } ?: DAYS
    }
}

enum class PaymentStatus {
    PENDING, APPROVED, REJECTED, CANCELED;

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class CinovaAccount(
    @DocumentId val id: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val ownerUid: String = "",
    val role: String = AccountRole.USER.name,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val hashIterations: Long = 100000L,
    val mustChangePassword: Boolean = false,
    val activeSessionId: String? = null,
    val activeDeviceId: String? = null,
    val activeDeviceName: String? = null,
    val sessionExpiresAt: Timestamp? = null,
    val lastHeartbeatAt: Timestamp? = null,
    val activePlanId: String? = null,
    val activePlanName: String? = null,
    val activePlanTier: String? = null,
    val subscriptionStatus: String = SubscriptionStatus.NONE.name,
    val subscriptionStartAt: Timestamp? = null,
    val subscriptionExpiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun roleEnum(): AccountRole = AccountRole.entries.firstOrNull { it.name == role } ?: AccountRole.USER
    fun statusEnum(): SubscriptionStatus = SubscriptionStatus.entries.firstOrNull { it.name == subscriptionStatus } ?: SubscriptionStatus.NONE
    fun tierEnum(): PlanTier? = activePlanTier?.let { PlanTier.fromRaw(it) }

    fun hasActiveUnexpiredSubscription(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val status = statusEnum()
        if (status != SubscriptionStatus.ACTIVE) return false
        val expiryMillis = subscriptionExpiresAt?.toDate()?.time ?: return false
        return expiryMillis > nowMillis
    }

    fun effectiveSubscriptionStatus(nowMillis: Long = System.currentTimeMillis()): SubscriptionStatus {
        val raw = statusEnum()
        if (raw == SubscriptionStatus.ACTIVE) {
            val expiry = subscriptionExpiresAt?.toDate()?.time ?: 0L
            return if (expiry > nowMillis) SubscriptionStatus.ACTIVE else SubscriptionStatus.EXPIRED
        }
        return raw
    }

    fun hasActiveSessionOnOtherDevice(thisDeviceId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val sessionId = activeSessionId
        val devId = activeDeviceId
        if (sessionId.isNullOrBlank() || devId.isNullOrBlank()) return false
        if (devId == thisDeviceId) return false
        val expiry = sessionExpiresAt?.toDate()?.time ?: return false
        return expiry > nowMillis
    }
}

@Keep
@IgnoreExtraProperties
data class Movie(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val releaseYear: Long = 2025L,
    val genre: String = "",
    val duration: String = "",
    val rating: String = "",
    val posterUrl: String = "",
    val posterAssetId: String = "",
    val backdropUrl: String = "",
    val backdropAssetId: String = "",
    val videoUrl: String = "",
    val videoStoragePath: String = "",
    val videoFileName: String = "",
    val videoSizeBytes: Long = 0L,
    val published: Boolean = false,
    val featured: Boolean = false,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SeriesEpisode(
    val id: String = "",
    val seasonNumber: Long = 1L,
    val episodeNumber: Long = 1L,
    val title: String = "",
    val description: String = "",
    val duration: String = "",
    val videoUrl: String = "",
    val videoStoragePath: String = "",
    val videoFileName: String = "",
    val videoSizeBytes: Long = 0L,
    val chapterStartMs: Long = 0L,
) {
    fun codeLabel(): String = "S${seasonNumber}E${episodeNumber}"
    fun hasPlayableVideo(): Boolean = videoUrl.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class Series(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val releaseYear: Long = 2025L,
    val genre: String = "",
    val rating: String = "",
    val posterUrl: String = "",
    val posterAssetId: String = "",
    val backdropUrl: String = "",
    val backdropAssetId: String = "",
    val mergeIntoSingleVideo: Boolean = false,
    val mergedVideoUrl: String = "",
    val mergedVideoStoragePath: String = "",
    val mergedVideoFileName: String = "",
    val mergedVideoSizeBytes: Long = 0L,
    val episodes: List<SeriesEpisode> = emptyList(),
    val published: Boolean = false,
    val featured: Boolean = false,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun sortedEpisodes(): List<SeriesEpisode> =
        episodes.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))

    fun seasonNumbers(): List<Long> =
        episodes.map { it.seasonNumber.coerceAtLeast(1L) }.distinct().sorted()

    fun episodesForSeason(season: Long): List<SeriesEpisode> =
        episodes.filter { it.seasonNumber == season }.sortedBy { it.episodeNumber }

    fun playableEpisodes(): List<SeriesEpisode> =
        sortedEpisodes().filter { it.hasPlayableVideo() }

    fun hasSingleMergedFile(): Boolean =
        mergeIntoSingleVideo && mergedVideoUrl.isNotBlank()

    fun hasAnyPlayableVideo(): Boolean =
        hasSingleMergedFile() || playableEpisodes().isNotEmpty()

    fun summaryLabel(): String {
        val seasons = seasonNumbers().size
        val epCount = episodes.size
        val sLabel = if (seasons == 1) "1 Season" else "$seasons Seasons"
        val eLabel = if (epCount == 1) "1 Episode" else "$epCount Episodes"
        return when {
            epCount == 0 && hasSingleMergedFile() -> "Merged Full Series"
            epCount == 0 -> "No Episodes Yet"
            mergeIntoSingleVideo -> "$sLabel • $eLabel • Merged"
            else -> "$sLabel • $eLabel"
        }
    }

    fun allStoragePaths(): List<String> = buildList {
        if (mergedVideoStoragePath.isNotBlank()) add(mergedVideoStoragePath)
        episodes.forEach { ep ->
            if (ep.videoStoragePath.isNotBlank()) add(ep.videoStoragePath)
        }
    }.distinct()
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val priceNpr: Long = 0L,
    val durationAmount: Long = 1L,
    val durationUnit: String = DurationUnit.MONTHS.name,
    val tier: String = PlanTier.NORMAL.name,
    val description: String = "",
    val qrImageUrl: String = "",
    val qrAssetId: String = "",
    val paymentInstructions: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun tierEnum(): PlanTier = PlanTier.fromPrice(priceNpr)
    fun durationUnitEnum(): DurationUnit = DurationUnit.fromRaw(durationUnit)
    fun formattedDuration(): String = durationUnitEnum().format(durationAmount)
}

@Keep
@IgnoreExtraProperties
data class PaymentRequest(
    @DocumentId val id: String = "",
    val usernameLower: String = "",
    val username: String = "",
    val ownerUid: String = "",
    val planId: String = "",
    val planName: String = "",
    val planTier: String = PlanTier.NORMAL.name,
    val planPriceNpr: Long = 0L,
    val durationAmount: Long = 1L,
    val durationUnit: String = DurationUnit.MONTHS.name,
    val screenshotAssetId: String = "",
    val status: String = PaymentStatus.PENDING.name,
    val rejectionReason: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val submittedAt: Timestamp? = null,
    val reviewedAt: Timestamp? = null,
    val approvedStartAt: Timestamp? = null,
    val approvedExpiresAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): PaymentStatus = PaymentStatus.fromRaw(status)
    fun tierEnum(): PlanTier = PlanTier.fromRaw(planTier)
    fun formattedDuration(): String = DurationUnit.fromRaw(durationUnit).format(durationAmount)
}

@Keep
@IgnoreExtraProperties
data class SubscriptionHistoryEntry(
    @DocumentId val id: String = "",
    val usernameLower: String = "",
    val ownerUid: String = "",
    val planId: String = "",
    val planName: String = "",
    val planTier: String = PlanTier.NORMAL.name,
    val priceNpr: Long = 0L,
    val action: String = "",
    val reason: String = "",
    val actorUsername: String = "",
    val startAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CinovaNotification(
    @DocumentId val id: String = "",
    val usernameLower: String = "",
    val ownerUid: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "SYSTEM",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    val actorUsername: String = "",
    val actorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

// --- Formatting Helpers ---
object CinovaFormatters {
    fun formatNpr(price: Long): String {
        return "NPR %,d".format(Locale.US, price)
    }

    fun formatDateTime(ts: Timestamp?): String {
        if (ts == null) return "—"
        return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(ts.toDate())
    }

    fun formatDate(ts: Timestamp?): String {
        if (ts == null) return "—"
        return SimpleDateFormat("MMM d, yyyy", Locale.US).format(ts.toDate())
    }

    fun formatRemainingTime(expiresAt: Timestamp?, nowMillis: Long = System.currentTimeMillis()): String {
        val exp = expiresAt?.toDate()?.time ?: return "—"
        val diff = exp - nowMillis
        if (diff <= 0L) return "Expired"
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff) % 24
        val mins = TimeUnit.MILLISECONDS.toMinutes(diff) % 60
        return when {
            days > 0 -> "${days}d ${hours}h left"
            hours > 0 -> "${hours}h ${mins}m left"
            mins > 0 -> "${mins}m left"
            else -> "Less than 1m left"
        }
    }

    fun formatDurationMs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        else String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun parseTimestampToMs(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        val parts = clean.split(":").map { it.trim().toLongOrNull() ?: return 0L }
        return when (parts.size) {
            1 -> (parts[0] * 1000L).coerceAtLeast(0L)
            2 -> ((parts[0] * 60L + parts[1]) * 1000L).coerceAtLeast(0L)
            3 -> ((parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L).coerceAtLeast(0L)
            else -> 0L
        }
    }

    fun isExpiredDate(date: Date?): Boolean = date != null && date.time <= System.currentTimeMillis()
}
