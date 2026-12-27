package com.example

import com.example.data.model.CinovaAccount
import com.example.data.model.DurationUnit
import com.example.data.model.PlanTier
import com.example.data.model.SubscriptionStatus
import com.example.data.security.PasswordHasher
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class CinovaUnitTest {

    @Test
    fun tierCategorization_respectsExactNonOverlappingRanges() {
        assertEquals(PlanTier.NORMAL, PlanTier.fromPrice(0L))
        assertEquals(PlanTier.NORMAL, PlanTier.fromPrice(250L))
        assertEquals(PlanTier.NORMAL, PlanTier.fromPrice(500L))
        assertEquals(PlanTier.SILVER, PlanTier.fromPrice(501L))
        assertEquals(PlanTier.SILVER, PlanTier.fromPrice(750L))
        assertEquals(PlanTier.SILVER, PlanTier.fromPrice(1000L))
        assertEquals(PlanTier.GOLDEN, PlanTier.fromPrice(1001L))
        assertEquals(PlanTier.GOLDEN, PlanTier.fromPrice(3500L))
        assertEquals(PlanTier.GOLDEN, PlanTier.fromPrice(15000L))
    }

    @Test
    fun durationExpiry_calculatesExpectedIntervals() {
        val base = 1_700_000_000_000L
        assertEquals(base + 2L * 3600_000L, DurationUnit.HOURS.computeExpiryFrom(base, 2L))
        assertEquals(base + 2L * 86_400_000L, DurationUnit.DAYS.computeExpiryFrom(base, 2L))
        assertEquals(base + 7L * 86_400_000L, DurationUnit.WEEKS.computeExpiryFrom(base, 1L))
        assertTrue(DurationUnit.MONTHS.computeExpiryFrom(base, 3L) > base + 80L * 86_400_000L)
    }

    @Test
    fun passwordHasher_verifiesCorrectAndRejectsIncorrect() {
        val digest = PasswordHasher.hashPassword("CinovaTest#123", iterations = 10_000L)
        assertTrue(
            PasswordHasher.verifyPassword(
                password = "CinovaTest#123",
                expectedHashBase64 = digest.hashBase64,
                saltBase64 = digest.saltBase64,
                iterations = digest.iterations,
            )
        )
        assertFalse(
            PasswordHasher.verifyPassword(
                password = "WrongPassword",
                expectedHashBase64 = digest.hashBase64,
                saltBase64 = digest.saltBase64,
                iterations = digest.iterations,
            )
        )
    }

    @Test
    fun passwordHasher_fallbackMatchesJvmPbkdf2AndBase64RoundTrips() {
        val sample = byteArrayOf(0, 1, 2, 127, -128, -1, 42, 99, 17)
        val encoded = PasswordHasher.encodeBase64(sample)
        assertTrue(sample.contentEquals(PasswordHasher.decodeBase64(encoded)))

        val salt = PasswordHasher.decodeBase64("op0QyhUypJq3ZeHd2Qy9fw==")
        val digest = PasswordHasher.hashPassword("SyntheticCheck#42", iterations = 2_000L)
        val fallbackBytes = PasswordHasher.pbkdf2HmacSha256Fallback(
            password = "SyntheticCheck#42".toCharArray(),
            salt = PasswordHasher.decodeBase64(digest.saltBase64),
            iterations = digest.iterations.toInt(),
            dkLen = 32,
        )
        assertEquals(digest.hashBase64, PasswordHasher.encodeBase64(fallbackBytes))
        assertEquals(16, salt.size)
    }

    @Test
    fun singleDeviceSession_blocksSecondDeviceUntilLoggedOutOrExpired() {
        val now = System.currentTimeMillis()
        val activeOther = CinovaAccount(
            activeSessionId = "sess_a",
            activeDeviceId = "dev_one",
            sessionExpiresAt = Timestamp(Date(now + 60_000L))
        )
        assertTrue(activeOther.hasActiveSessionOnOtherDevice("dev_two", now))
        assertFalse(activeOther.hasActiveSessionOnOtherDevice("dev_one", now))

        val expiredOther = activeOther.copy(sessionExpiresAt = Timestamp(Date(now - 1_000L)))
        assertFalse(expiredOther.hasActiveSessionOnOtherDevice("dev_two", now))

        val loggedOut = activeOther.copy(activeSessionId = "", activeDeviceId = "")
        assertFalse(loggedOut.hasActiveSessionOnOtherDevice("dev_two", now))
    }

    @Test
    fun subscriptionStatus_automaticallyReportsExpired() {
        val now = System.currentTimeMillis()
        val activeAcc = CinovaAccount(
            subscriptionStatus = SubscriptionStatus.ACTIVE.name,
            subscriptionExpiresAt = Timestamp(Date(now + 120_000L))
        )
        assertTrue(activeAcc.hasActiveUnexpiredSubscription(now))
        assertEquals(SubscriptionStatus.ACTIVE, activeAcc.effectiveSubscriptionStatus(now))

        val expiredAcc = activeAcc.copy(subscriptionExpiresAt = Timestamp(Date(now - 5_000L)))
        assertFalse(expiredAcc.hasActiveUnexpiredSubscription(now))
        assertEquals(SubscriptionStatus.EXPIRED, expiredAcc.effectiveSubscriptionStatus(now))
    }

    @Test
    fun videoMetadataHelpers_formatBytesAndPickSafeExtension() {
        assertEquals("", com.example.data.model.CinovaFormatters.formatBytes(0L))
        assertEquals("512 B", com.example.data.model.CinovaFormatters.formatBytes(512L))
        assertEquals("1.5 MB", com.example.data.model.CinovaFormatters.formatBytes(1_572_864L))
        assertEquals("1.25 GB", com.example.data.model.CinovaFormatters.formatBytes(1_342_177_280L))

        assertEquals("mkv", com.example.data.media.VideoFileHelper.safeFileExtension("Feature.MKV", "video/mp4"))
        assertEquals("webm", com.example.data.media.VideoFileHelper.safeFileExtension("clip", "video/webm"))
        assertEquals("mp4", com.example.data.media.VideoFileHelper.safeFileExtension("clip.bin", "application/octet-stream"))
    }

    @Test
    fun seriesHelpers_sortGroupSummarizeAndParseChapters() {
        val ep2s1 = com.example.data.model.SeriesEpisode(id = "e2", seasonNumber = 1, episodeNumber = 2, title = "Second", videoUrl = "https://example.com/2.mp4", videoStoragePath = "series/s1/episodes/e2.mp4")
        val ep1s2 = com.example.data.model.SeriesEpisode(id = "e3", seasonNumber = 2, episodeNumber = 1, title = "Season 2 Open", videoUrl = "https://example.com/3.mp4")
        val ep1s1 = com.example.data.model.SeriesEpisode(id = "e1", seasonNumber = 1, episodeNumber = 1, title = "Pilot", videoUrl = "https://example.com/1.mp4", videoStoragePath = "series/s1/episodes/e1.mp4")

        val series = com.example.data.model.Series(
            id = "s1",
            title = "Himalaya Tales",
            mergeIntoSingleVideo = true,
            mergedVideoStoragePath = "series/s1/merged_1.mp4",
            episodes = listOf(ep2s1, ep1s2, ep1s1)
        )

        assertEquals(listOf(1L, 2L), series.seasonNumbers())
        assertEquals(listOf("e1", "e2", "e3"), series.sortedEpisodes().map { it.id })
        assertEquals(listOf("S1E1", "S1E2"), series.episodesForSeason(1L).map { it.codeLabel() })
        assertEquals("2 Seasons • 3 Episodes • Merged", series.summaryLabel())
        assertEquals(3, series.allStoragePaths().size)

        assertEquals(0L, com.example.data.model.CinovaFormatters.parseTimestampToMs(""))
        assertEquals(45_000L, com.example.data.model.CinovaFormatters.parseTimestampToMs("45"))
        assertEquals(2_535_000L, com.example.data.model.CinovaFormatters.parseTimestampToMs("42:15"))
        assertEquals(5_105_000L, com.example.data.model.CinovaFormatters.parseTimestampToMs("1:25:05"))
    }
}
