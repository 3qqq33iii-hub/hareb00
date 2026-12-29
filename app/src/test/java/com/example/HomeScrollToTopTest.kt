package com.example

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.model.AdModel
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeScrollToTopTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun homeScreen_scrollToTopTriggerReturnsBrowsingUserToTopOfList() {
    val ads = (1..40).map { idx ->
      AdModel(
        id = "ad_$idx",
        title = "إعلان رقم $idx",
        price = (idx * 1000).toDouble(),
        category = "جوالات",
        sellerName = "متجر حريب",
      )
    }
    val listState = LazyListState()
    var scrollTrigger by mutableIntStateOf(0)
    lateinit var scope: CoroutineScope

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      scope = rememberCoroutineScope()
      MatjarHaribTheme {
        HomeScreen(
          uiState = StoreUiState(ads = ads),
          onSelectCategory = {},
          onRefresh = {},
          onCreateAdClick = {},
          onChatClick = {},
          onSellerClick = { _, _ -> },
          unreadChatCounts = emptyMap(),
          isAuthenticated = true,
          onLoginClick = {},
          scrollToTopTrigger = scrollTrigger,
          listState = listState,
        )
      }
    }
    repeat(5) { composeTestRule.mainClock.advanceTimeByFrame() }

    // Simulate user scrolling deep down through ad cards
    composeTestRule.runOnUiThread {
      scope.launch {
        listState.scrollToItem(15)
      }
    }
    repeat(5) { composeTestRule.mainClock.advanceTimeByFrame() }
    assertTrue(listState.firstVisibleItemIndex >= 10)

    // Simulate user tapping the Home button ("الرئيسية")
    composeTestRule.runOnUiThread {
      scrollTrigger += 1
    }
    repeat(60) { composeTestRule.mainClock.advanceTimeBy(16L) }

    assertEquals(0, listState.firstVisibleItemIndex)
    assertEquals(0, listState.firstVisibleItemScrollOffset)
  }
}
