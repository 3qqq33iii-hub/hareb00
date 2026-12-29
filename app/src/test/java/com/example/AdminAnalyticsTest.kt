package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.AnalyticsAggregator
import com.example.data.model.AppClickEventType
import com.example.data.model.DailyAnalyticsPoint
import com.example.data.model.LocalClickSnapshot
import com.example.data.model.RawClickEventRecord
import com.example.services.LocalAnalyticsTracker
import com.example.ui.screens.AdminAnalyticsPanel
import com.example.ui.theme.MatjarHaribTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminAnalyticsTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @After
  fun tearDown() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    LocalAnalyticsTracker.clearForTests(context)
  }

  @Test
  fun aggregator_computesExactDayYesterdayMonthAndTotalCountsWithoutGuessing() {
    val zone = ZoneId.of("Asia/Aden") // UTC+3
    // 2026-12-26 14:00:00 +03:00 -> 11:00:00Z
    val now = Instant.parse("2026-12-26T11:00:00Z")

    val userTimestamps = listOf(
      "2026-12-26T00:05:00+03:00", // Today
      "2026-12-25T21:10:00Z",      // 2026-12-26 00:10 +03:00 -> Today!
      "2026-12-25T15:00:00+03:00", // Yesterday
      "2026-12-03T10:00:00+00:00", // Same month earlier day
      "2026-11-30T23:59:59+03:00", // Previous month
    )

    val clickEvents = listOf(
      RawClickEventRecord("ad_open", "2026-12-26T08:00:00Z"),
      RawClickEventRecord("ad_whatsapp", "2026-12-26T09:00:00Z"),
      RawClickEventRecord("ad_open", "2026-12-26T10:00:00Z"),
      RawClickEventRecord("category_click", "2026-12-25T12:00:00+03:00"),
      RawClickEventRecord("banner_click", "2026-12-10T10:00:00+03:00"),
      RawClickEventRecord("nav_click", "2026-11-28T10:00:00+03:00"),
    )

    val summary = AnalyticsAggregator.buildSummaryFromRaw(
      userCreatedAtList = userTimestamps,
      clickEvents = clickEvents,
      clicksBackendReady = true,
      zoneId = zone,
      now = now,
    )

    assertEquals(2, summary.newUsersToday)
    assertEquals(1, summary.newUsersYesterday)
    assertEquals(4, summary.newUsersThisMonth)
    assertEquals(5, summary.totalUsers)

    assertEquals(3, summary.clicksToday)
    assertEquals(1, summary.clicksYesterday)
    assertEquals(5, summary.clicksThisMonth)
    assertEquals(6, summary.clicksTotal)
    assertEquals(2, summary.clicksByTypeToday["ad_open"])
    assertEquals(1, summary.clicksByTypeToday["ad_whatsapp"])
    assertEquals(26, summary.dailySeries.size)
    assertEquals(2, summary.dailySeries.last().newUsersCount)
    assertEquals(3, summary.dailySeries.last().clicksCount)
  }

  @Test
  fun aggregator_fromServerJson_parsesExactMetricsAndDailySeries() {
    val zone = ZoneId.of("UTC")
    val now = Instant.parse("2026-12-03T12:00:00Z")
    val json = JSONObject()
      .put("users_today", 4)
      .put("users_yesterday", 2)
      .put("users_month", 19)
      .put("users_total", 142)
      .put("clicks_today", 87)
      .put("clicks_yesterday", 65)
      .put("clicks_month", 1240)
      .put("clicks_total", 5890)
      .put("clicks_by_type_today", JSONObject().put("ad_open", 50).put("ad_whatsapp", 37))
      .put("clicks_by_type_month", JSONObject().put("ad_open", 700).put("ad_chat", 540))
      .put(
        "daily_series",
        JSONArray()
          .put(JSONObject().put("date", "2026-12-01").put("users_count", 6).put("clicks_count", 310))
          .put(JSONObject().put("date", "2026-12-03").put("users_count", 4).put("clicks_count", 87))
      )

    val summary = AnalyticsAggregator.fromServerJson(json, zoneId = zone, now = now)
    assertTrue(summary.clicksBackendReady)
    assertEquals(4, summary.newUsersToday)
    assertEquals(19, summary.newUsersThisMonth)
    assertEquals(87, summary.clicksToday)
    assertEquals(1240, summary.clicksThisMonth)
    assertEquals(3, summary.dailySeries.size)
    assertEquals(0, summary.dailySeries[1].newUsersCount)
    assertEquals(87, summary.dailySeries[2].clicksCount)
  }

  @Test
  fun localAnalyticsTracker_recordsAndSummarizesTodayAndMonthClicksAccurately() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    LocalAnalyticsTracker.clearForTests(context)
    val zone = ZoneId.of("UTC")
    val now = Instant.parse("2026-12-26T10:00:00Z")

    LocalAnalyticsTracker.recordClick(
      context,
      AppClickEventType.AD_OPEN,
      nowEpochMs = Instant.parse("2026-12-26T09:00:00Z").toEpochMilli(),
    )
    LocalAnalyticsTracker.recordClick(
      context,
      AppClickEventType.AD_WHATSAPP,
      nowEpochMs = Instant.parse("2026-12-20T09:00:00Z").toEpochMilli(),
    )
    LocalAnalyticsTracker.recordClick(
      context,
      AppClickEventType.BANNER_CLICK,
      nowEpochMs = Instant.parse("2026-11-29T09:00:00Z").toEpochMilli(),
    )

    val snapshot = LocalAnalyticsTracker.snapshot(context, zoneId = zone, now = now)
    assertEquals(1, snapshot.clicksToday)
    assertEquals(2, snapshot.clicksThisMonth)
    assertEquals(3, snapshot.clicksTotal)
  }

  @Test
  fun adminAnalyticsPanel_displaysExactMetricsAndHandlesPeriodToggle() {
    val summary = AdminAnalyticsSummary(
      newUsersToday = 7,
      newUsersYesterday = 5,
      newUsersThisMonth = 83,
      totalUsers = 510,
      clicksToday = 214,
      clicksYesterday = 190,
      clicksThisMonth = 4320,
      clicksTotal = 19800,
      clicksByTypeToday = mapOf("ad_open" to 120, "ad_whatsapp" to 94),
      clicksByTypeMonth = mapOf("ad_open" to 2500, "banner_click" to 1820),
      dailySeries = listOf(
        DailyAnalyticsPoint("2026-12-25", 5, 190),
        DailyAnalyticsPoint("2026-12-26", 7, 214),
      ),
      clicksBackendReady = true,
      activeDateLabel = "2026/12/26",
      activeMonthLabel = "ديسمبر 2026",
    )

    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          AdminAnalyticsPanel(
            summary = summary,
            isLoading = false,
            errorMessage = null,
            onRefresh = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_analytics_panel").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("7").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("83").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("214").onFirst().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("4320").onFirst().assertIsDisplayed()
    composeTestRule.onNodeWithTag("analytics_migration_notice").assertDoesNotExist()

    composeTestRule.onNodeWithTag("analytics_tab_month").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("الإعلان العلوي المميز").performScrollTo().assertIsDisplayed()
    composeTestRule.onAllNodesWithText("1820").onFirst().performScrollTo().assertIsDisplayed()
  }

  @Test
  fun adminAnalyticsPanel_showsTransparentMigrationNoticeWithoutFakingGlobalClicks() {
    val summary = AdminAnalyticsSummary(
      newUsersToday = 3,
      newUsersYesterday = 1,
      newUsersThisMonth = 28,
      totalUsers = 120,
      clicksToday = 0,
      clicksThisMonth = 0,
      clicksBackendReady = false,
      localClicksToday = 11,
      localClicksThisMonth = 44,
      localClicksByTypeToday = mapOf("ad_open" to 11),
      dailySeries = listOf(DailyAnalyticsPoint("2026-12-26", 3, 0)),
      activeDateLabel = "2026/12/26",
      activeMonthLabel = "ديسمبر 2026",
    )

    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          AdminAnalyticsPanel(
            summary = summary,
            isLoading = false,
            errorMessage = null,
            onRefresh = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    assertFalse(summary.clicksBackendReady)
    composeTestRule.onNodeWithTag("analytics_migration_notice").assertIsDisplayed()
    composeTestRule.onNodeWithText("نقرات هذا الجهاز اليوم: 11").assertIsDisplayed()
    composeTestRule.onNodeWithText("نقرات هذا الجهاز بالشهر: 44").assertIsDisplayed()
  }
}
