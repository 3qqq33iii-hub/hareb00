package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.StoreStatusModel
import com.example.data.remote.SupabaseAdsClient
import com.example.ui.screens.STATUS_VIEW_DURATION_MS
import com.example.ui.screens.StatusesScreen
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StatusesViewerRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val sampleStatuses = listOf(
    StoreStatusModel(
      id = "s-a1",
      userId = "user-a",
      authorName = "أحمد",
      caption = "حالة أولى للمستخدم الأول",
      backgroundColor = "#1B4D46",
      isSeen = false,
      createdAt = "2026-12-25T10:00:00Z",
    ),
    StoreStatusModel(
      id = "s-a2",
      userId = "user-a",
      authorName = "أحمد",
      caption = "حالة ثانية للمستخدم الأول",
      backgroundColor = "#1565C0",
      isSeen = false,
      createdAt = "2026-12-25T10:05:00Z",
    ),
    StoreStatusModel(
      id = "s-b1",
      userId = "user-b",
      authorName = "بدر",
      caption = "حالة المستخدم الثاني",
      backgroundColor = "#6A1B9A",
      isSeen = false,
      createdAt = "2026-12-25T09:50:00Z",
    ),
  )

  private fun viewerText(text: String) =
    composeTestRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag("status_story_viewer")))

  @Test
  fun autoAdvance_waitsFull10Seconds_thenMovesAcrossStatusesAndUsers() {
    assertEquals(10_000, STATUS_VIEW_DURATION_MS)
    composeTestRule.mainClock.autoAdvance = false

    var statuses by mutableStateOf(sampleStatuses)
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          StatusesScreen(
            uiState = StoreUiState(statuses = statuses),
            onRefresh = {},
            onPublishStatus = { _, _, _, _ -> },
            onDeleteStatus = {},
            onViewStatus = { id ->
              statuses = statuses.map { if (it.id == id) it.copy(isSeen = true) else it }
            },
            onRequireLogin = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("status_bubble_user-a").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()

    // Immediately after opening: status A1 visible
    composeTestRule.onNodeWithTag("status_story_viewer").assertIsDisplayed()
    viewerText("حالة أولى للمستخدم الأول").assertIsDisplayed()

    // At 9.0 seconds: MUST still be on status A1 (not 5s like before!)
    composeTestRule.mainClock.advanceTimeBy(9_000L)
    viewerText("حالة أولى للمستخدم الأول").assertIsDisplayed()
    viewerText("حالة ثانية للمستخدم الأول").assertDoesNotExist()

    // Past 10.0 seconds: advances to status A2
    composeTestRule.mainClock.advanceTimeBy(1_200L)
    viewerText("حالة ثانية للمستخدم الأول").assertIsDisplayed()

    // At 9.0 seconds into A2: still on A2
    composeTestRule.mainClock.advanceTimeBy(9_000L)
    viewerText("حالة ثانية للمستخدم الأول").assertIsDisplayed()

    // Past 10.0 seconds of A2: advances seamlessly to user B's status B1
    composeTestRule.mainClock.advanceTimeBy(1_200L)
    viewerText("حالة المستخدم الثاني").assertIsDisplayed()

    // Past 10.0 seconds of B1: viewer closes cleanly
    composeTestRule.mainClock.advanceTimeBy(10_200L)
    composeTestRule.onNodeWithTag("status_story_viewer").assertDoesNotExist()
  }

  @Test
  fun tapAnywhere_includingRightSide_advancesImmediatelyEvenBefore10Seconds() {
    composeTestRule.mainClock.autoAdvance = false

    var statuses by mutableStateOf(sampleStatuses)
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          StatusesScreen(
            uiState = StoreUiState(statuses = statuses),
            onRefresh = {},
            onPublishStatus = { _, _, _, _ -> },
            onDeleteStatus = {},
            onViewStatus = { id ->
              statuses = statuses.map { if (it.id == id) it.copy(isSeen = true) else it }
            },
            onRequireLogin = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("status_bubble_user-a").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    viewerText("حالة أولى للمستخدم الأول").assertIsDisplayed()

    // Tap after only 1 second on the RIGHT side (previously went back instead of forward)
    composeTestRule.mainClock.advanceTimeBy(1_000L)
    composeTestRule.onNodeWithTag("status_story_viewer").performTouchInput {
      click(Offset(width * 0.9f, centerY))
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    viewerText("حالة ثانية للمستخدم الأول").assertIsDisplayed()

    // Tap again on the RIGHT side after 500ms -> advances to user B's status B1 (not back to A1!)
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.onNodeWithTag("status_story_viewer").performTouchInput {
      click(Offset(width * 0.9f, centerY))
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    viewerText("حالة المستخدم الثاني").assertIsDisplayed()

    // Tap on center -> last status finishes and viewer closes
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.onNodeWithTag("status_story_viewer").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("status_story_viewer").assertDoesNotExist()
  }

  @Test
  fun liveSeenUpdates_neverReorderQueueOrSkipNextUser() {
    composeTestRule.mainClock.autoAdvance = false

    val onePerUser = listOf(
      StoreStatusModel(
        id = "only-a",
        userId = "user-a",
        authorName = "أحمد",
        caption = "حالة أ الوحيدة",
        isSeen = false,
        createdAt = "2026-12-25T11:00:00Z",
      ),
      StoreStatusModel(
        id = "only-b",
        userId = "user-b",
        authorName = "بدر",
        caption = "حالة ب الوحيدة",
        isSeen = false,
        createdAt = "2026-12-25T10:00:00Z",
      ),
    )

    var statuses by mutableStateOf(onePerUser)
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          StatusesScreen(
            uiState = StoreUiState(statuses = statuses),
            onRefresh = {},
            onPublishStatus = { _, _, _, _ -> },
            onDeleteStatus = {},
            onViewStatus = { id ->
              statuses = statuses.map { if (it.id == id) it.copy(isSeen = true) else it }
            },
            onRequireLogin = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("status_bubble_user-a").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    viewerText("حالة أ الوحيدة").assertIsDisplayed()

    // Even though only-a is now marked seen and re-sorted after only-b, tapping advances straight to only-b
    composeTestRule.onNodeWithTag("status_story_viewer").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    viewerText("حالة ب الوحيدة").assertIsDisplayed()

    // And tapping on only-b closes the viewer
    composeTestRule.onNodeWithTag("status_story_viewer").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("status_story_viewer").assertDoesNotExist()
  }

  @Test
  fun isStatusActiveAt_usesServerTimestampAcrossIsoFormats() {
    val serverNow = Instant.parse("2026-12-29T12:00:00Z")

    assertTrue(SupabaseAdsClient.isStatusActiveAt("2026-12-29T12:00:01Z", serverNow))
    assertTrue(SupabaseAdsClient.isStatusActiveAt("2026-12-29T14:00:00+02:00", serverNow.minusSeconds(1)))
    assertFalse(SupabaseAdsClient.isStatusActiveAt("2026-12-29T12:00:00Z", serverNow))
    assertFalse(SupabaseAdsClient.isStatusActiveAt("2026-12-29T11:59:59+00:00", serverNow))
    assertFalse(SupabaseAdsClient.isStatusActiveAt("", serverNow))
    assertFalse(SupabaseAdsClient.isStatusActiveAt("invalid-date", serverNow))
  }
}
