package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DramaLocalDatabase
import com.example.data.local.DownloadedEpisodeEntity
import com.example.data.local.OfflineDownloadManager
import com.example.data.model.AppConfig
import com.example.data.model.Episode
import com.example.data.model.Series
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.DramaRepository
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.DramaAiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `app metadata and firestore database id are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("DRAMA AI", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `first topup package is 150 DZD for 70 YUAN`() {
        val firstPack = DramaRepository.DEFAULT_TOPUP_PACKAGES.first()
        assertEquals(150L, firstPack.amountDzd)
        assertEquals(70L, firstPack.yuanAmount)
        assertEquals(3, firstPack.coinUnits50Dzd)
    }

    @Test
    fun `offline download manager enforces access rights and persists downloads`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DramaLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val manager = OfflineDownloadManager(context, db.downloadedEpisodeDao())

        val lockedEpisode = Episode(
            id = "ep_locked",
            seriesId = "ser_1",
            seriesTitle = "ليالي",
            channelId = "ch_1",
            channelName = "استوديو",
            ownerId = "owner_1",
            episodeNumber = 3L,
            title = "الحلقة الثالثة",
            videoUrl = "https://example.com/video.mp4",
            priceYuan = 15L,
            free = false
        )

        val denied = manager.downloadEpisode("user_1", lockedEpisode, hasAccess = false, coverUrl = "")
        assertTrue(denied.isFailure)

        val tempVideo = File(context.cacheDir, "sample_ep.mp4").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4, 5))
        }
        val unlockedEpisode = lockedEpisode.copy(
            id = "ep_free_1",
            episodeNumber = 1L,
            free = true,
            priceYuan = 0L,
            videoUrl = tempVideo.toURI().toString()
        )
        val saved = manager.downloadEpisode("user_1", unlockedEpisode, hasAccess = true, coverUrl = "")
        assertTrue(saved.isSuccess)
        assertNotNull(manager.getLocalFileIfValid("user_1", "ep_free_1"))
        assertEquals(1, manager.observeDownloads("user_1").first().size)

        manager.deleteDownload("user_1", "ep_free_1")
        assertNull(manager.getLocalFileIfValid("user_1", "ep_free_1"))
        db.close()
    }

    @Test
    fun `home screen hides publishing CTA from normal users and shows series and YUAN pill`() {
        val sampleSeries = listOf(
            Series(
                id = "SERIES001",
                ownerId = "admin_1",
                channelId = "studio_official",
                channelName = "DRAMA AI Studio",
                title = "بوابة السماء",
                description = "قصة",
                episodesCount = 3L,
                heartGoal = 50000L
            )
        )
        composeTestRule.setContent {
            DramaAiTheme {
                HomeScreen(
                    seriesState = UiState.Success(sampleSeries),
                    userProfile = UserProfile(userId = "u1", displayName = "سارة", yuanBalance = 70L),
                    watchHistory = emptyList(),
                    isAdmin = false,
                    onOpenSeries = {},
                    onOpenPublish = {},
                    onOpenWallet = {},
                    onOpenAdmin = {},
                    onOpenReels = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_studio_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_panel_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("yuan_balance_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("series_card_SERIES001").assertIsDisplayed()
    }

    @Test
    fun `home screen renders publishing studio and admin buttons exclusively for main admin`() {
        composeTestRule.setContent {
            DramaAiTheme {
                HomeScreen(
                    seriesState = UiState.Success(emptyList()),
                    userProfile = UserProfile(userId = "admin_1", displayName = "المدير", yuanBalance = 500L),
                    watchHistory = emptyList(),
                    isAdmin = true,
                    onOpenSeries = {},
                    onOpenPublish = {},
                    onOpenWallet = {},
                    onOpenAdmin = {},
                    onOpenReels = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_studio_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_panel_button").assertIsDisplayed()
    }

    @Test
    fun `wallet screen renders balance, DRAMA ID, copy button, and first 150 DZD package`() {
        composeTestRule.setContent {
            DramaAiTheme {
                WalletScreen(
                    userProfile = UserProfile(
                        userId = "u1",
                        dramaId = "DR-82519473",
                        displayName = "سارة",
                        email = "sara@example.com",
                        yuanBalance = 70L,
                        yuanSpent = 20L
                    ),
                    appConfig = AppConfig(),
                    packages = DramaRepository.DEFAULT_TOPUP_PACKAGES,
                    topUpRequests = emptyList(),
                    walletTransactions = emptyList(),
                    isBusy = false,
                    onSubmitBaridiMobTopUp = { _, _, _, _ -> },
                    onStartEdahabiaPayment = { _, _ -> },
                    onVerifyEdahabiaPayment = {},
                    onCancelEdahabiaPayment = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("customer_drama_id_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("copy_drama_id_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("select_edahabia_method").assertIsDisplayed()
        composeTestRule.onNodeWithTag("select_baridimob_method").assertIsDisplayed()
        composeTestRule.onNodeWithTag("topup_package_pack_150").assertIsDisplayed()
    }
}
