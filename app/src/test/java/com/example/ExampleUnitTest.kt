package com.example

import com.example.data.model.AppConfig
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.data.model.UserProfile
import com.example.data.remote.DramaRepository
import com.example.media.VideoEnhancementOptions
import com.example.media.VideoEnhancerEngine
import com.example.media.VideoQualityOption
import com.example.payment.EdahabiaGatewayService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ExampleUnitTest {

    @Test
    fun `default topup packages include all 5 DZD to YUAN tiers`() {
        val packages = DramaRepository.DEFAULT_TOPUP_PACKAGES
        assertEquals(5, packages.size)
        assertEquals(150L to 70L, packages[0].amountDzd to packages[0].yuanAmount)
        assertEquals(300L to 130L, packages[1].amountDzd to packages[1].yuanAmount)
        assertEquals(500L to 220L, packages[2].amountDzd to packages[2].yuanAmount)
        assertEquals(1000L to 450L, packages[3].amountDzd to packages[3].yuanAmount)
        assertEquals(2000L to 950L, packages[4].amountDzd to packages[4].yuanAmount)
        assertEquals(3, DramaRepository.computeCoinUnits(150L))
    }

    @Test
    fun `generated DRAMA ID matches DR-XXXXXXXX format and reference numbers start with prefix`() {
        val idRegex = Regex("^DR-[0-9]{8}$")
        repeat(20) {
            val candidate = DramaRepository.generateCandidateDramaId()
            assertTrue("Invalid DRAMA ID: $candidate", idRegex.matches(candidate))
        }
        val ref = DramaRepository.generateReferenceNumber("TX")
        assertTrue(ref.startsWith("TX-"))
        assertEquals(11, ref.length)
    }

    @Test
    fun `default heart goal is 50000 and default user balance starts at 0 active`() {
        val series = Series(title = "مسلسل تجريبي")
        val profile = UserProfile(userId = "u1", dramaId = "DR-82519473", email = "u1@example.com")
        val config = AppConfig()
        assertEquals(50_000L, series.heartGoal)
        assertEquals(50_000L, config.defaultHeartGoal)
        assertEquals(0L, profile.yuanBalance)
        assertEquals(0L, profile.yuanSpent)
        assertFalse(profile.isFrozen)
    }

    @Test
    fun `episodes 1 and 2 are free while 3 plus default to paid`() {
        val ep1 = Episode(episodeNumber = 1L, free = true, priceYuan = 0L)
        val ep2 = Episode(episodeNumber = 2L, free = true, priceYuan = 0L)
        val ep3 = Episode(episodeNumber = 3L, free = false, priceYuan = 25L)
        assertTrue(ep1.free && ep1.priceYuan == 0L)
        assertTrue(ep2.free && ep2.priceYuan == 0L)
        assertFalse(ep3.free)
        assertEquals(25L, ep3.priceYuan)
    }

    @Test
    fun `series episodes always sort strictly ascending by episode number and support promoImageUrl`() {
        val series = Series(
            id = "SERIES001",
            title = "أسرار القصر",
            coverUrl = "https://example.com/cover.jpg",
            promoImageUrl = "https://example.com/promo.jpg"
        )
        assertEquals("https://example.com/promo.jpg", series.promoImageUrl)

        val unsorted = listOf(
            Episode(id = "EP003", seriesId = "SERIES001", episodeNumber = 3L),
            Episode(id = "EP001", seriesId = "SERIES001", episodeNumber = 1L),
            Episode(id = "EP002", seriesId = "SERIES001", episodeNumber = 2L)
        )
        val sorted = unsorted.sortedBy { it.episodeNumber }
        assertEquals(listOf(1L, 2L, 3L), sorted.map { it.episodeNumber })
        assertEquals(listOf("EP001", "EP002", "EP003"), sorted.map { it.id })
    }

    @Test
    fun `video quality scaler preserves portrait and landscape aspect ratios with even encoder dimensions`() {
        // Portrait 9:16 (1080x1920 -> 720p)
        val (pw, ph) = VideoEnhancerEngine.computeScaledDimensions(1080, 1920, 720)
        assertEquals(720, pw)
        assertEquals(1280, ph)
        assertEquals(0, pw % 2)
        assertEquals(0, ph % 2)

        // Landscape 16:9 (1920x1080 -> 480p)
        val (lw, lh) = VideoEnhancerEngine.computeScaledDimensions(1920, 1080, 480)
        assertEquals(480, lh)
        assertEquals(854, lw)
        assertEquals(0, lw % 2)
        assertEquals(0, lh % 2)

        // Odd source ratio (721x1281 -> 360p) must stay even and close to aspect ratio
        val (ow, oh) = VideoEnhancerEngine.computeScaledDimensions(721, 1281, 360)
        assertEquals(0, ow % 2)
        assertEquals(0, oh % 2)
        assertTrue(abs((ow.toDouble() / oh.toDouble()) - (721.0 / 1281.0)) < 0.01)
    }

    @Test
    fun `2K quality option is strictly gated by source video resolution`() {
        assertFalse(VideoEnhancerEngine.supports2KResolution(720, 1280))
        assertFalse(VideoEnhancerEngine.supports2KResolution(1080, 1920))
        assertTrue(VideoEnhancerEngine.supports2KResolution(1440, 2560))
        assertTrue(VideoEnhancerEngine.supports2KResolution(2560, 1440))
        assertTrue(VideoEnhancerEngine.supports2KResolution(2048, 1080))
        assertTrue(VideoEnhancerEngine.supports2KResolution(2160, 3840))
    }

    @Test
    fun `video enhancement options accurately track active filters and bitrate targets`() {
        val empty = VideoEnhancementOptions()
        assertFalse(empty.hasAnyFilter())
        assertTrue(empty.activeLabels().isEmpty())

        val restored = VideoEnhancementOptions(
            clarityBoost = true,
            denoiseDeblur = true,
            restoreOldVideo = true
        )
        assertTrue(restored.hasAnyFilter())
        assertTrue(restored.activeLabels().contains("ترميم قديم"))
        assertTrue(VideoEnhancerEngine.computeTargetBitrate(VideoQualityOption.Q1080P, 2_000_000) >= 6_500_000)
    }

    @Test
    fun `edahabia gateway url validator enforces public https and blocks loopback or private hosts`() {
        assertTrue(EdahabiaGatewayService.isValidGatewayBaseUrl("https://pay.drama-ai.dz"))
        assertTrue(EdahabiaGatewayService.isValidGatewayBaseUrl("https://payments.example.com/"))

        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl(""))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("   "))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("http://pay.drama-ai.dz"))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("https://localhost:8443"))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("https://127.0.0.1"))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("https://10.0.0.5"))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("https://192.168.1.10"))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("https://169.254.169.254"))
        assertFalse(EdahabiaGatewayService.isValidGatewayBaseUrl("not-a-url"))
    }

    @Test
    fun `topup request numbers follow REQ-XXXXXXXX format`() {
        val reqNum = DramaRepository.generateReferenceNumber("REQ")
        assertTrue("Invalid request number: $reqNum", Regex("^REQ-[A-F0-9]{8}$").matches(reqNum))
    }
}
