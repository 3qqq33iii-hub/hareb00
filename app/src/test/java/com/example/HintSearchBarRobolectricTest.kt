package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.AdModel
import com.example.ui.components.HintSearchBar
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h1600dp-xxhdpi")
class HintSearchBarRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleAds = listOf(
        AdModel(
            id = "ad-1",
            title = "جوال آيفون 15 برو",
            category = "جوالات",
            description = "نظيف جداً مع الكرتون",
            price = 3500.0,
            sellerName = "متجر النور"
        ),
        AdModel(
            id = "ad-2",
            title = "سَيَّارَة تويوتا كامري",
            category = "السيارات",
            description = "موديل حديث",
            price = 45000.0,
            sellerName = "معرض حريب"
        ),
        AdModel(
            id = "ad-3",
            title = "عسل سدر حريب أصلي",
            category = "مواد غذائية",
            description = "إنتاج الموسم",
            price = 120.0,
            sellerName = "مناحل حريب"
        )
    )

    @Test
    fun typingShowsNormalizedArabicSuggestions_andClearHidesImmediately() {
        var query by mutableStateOf("")

        composeTestRule.setContent {
            MatjarHaribTheme {
                HintSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    allItems = sampleAds,
                    itemTitle = { it.title },
                    itemSubtitle = { it.category },
                    fieldsSelector = { listOfNotNull(it.title, it.category, it.description) },
                    onResultClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("hint_search_input").performTextInput("ايفون")
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestions_card")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText("جوال آيفون 15 برو").assertIsDisplayed()

        composeTestRule.onNodeWithTag("hint_search_clear_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("", query)
        assertTrue(
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestions_card")
                .fetchSemanticsNodes()
                .isEmpty()
        )
    }

    @Test
    fun clickingSuggestion_invokesCallbackOnceAndDismissesDropdown() {
        var query by mutableStateOf("")
        val clickedIds = mutableListOf<String>()

        composeTestRule.setContent {
            MatjarHaribTheme {
                HintSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    allItems = sampleAds,
                    itemTitle = { it.title },
                    itemSubtitle = { it.category },
                    fieldsSelector = { listOfNotNull(it.title, it.category, it.description) },
                    onResultClick = { clickedIds.add(it.id) }
                )
            }
        }

        composeTestRule.onNodeWithTag("hint_search_input").performTextInput("سياره")
        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestion_0")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule.onNodeWithTag("hint_search_suggestion_0").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("ad-2"), clickedIds)
        assertTrue(
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestions_card")
                .fetchSemanticsNodes()
                .isEmpty()
        )
    }

    @Test
    fun rapidQueryChange_cancelsPreviousLookupWithoutStaleResults() {
        var query by mutableStateOf("")

        composeTestRule.setContent {
            MatjarHaribTheme {
                HintSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    allItems = sampleAds,
                    itemTitle = { it.title },
                    itemSubtitle = { it.category },
                    fieldsSelector = { listOfNotNull(it.title, it.category, it.description) },
                    onResultClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("hint_search_input").performTextInput("ايفون")
        composeTestRule.onNodeWithTag("hint_search_input").performTextClearance()
        composeTestRule.onNodeWithTag("hint_search_input").performTextInput("عسل")

        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestion_0")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule.onNodeWithText("عسل سدر حريب أصلي").assertIsDisplayed()
        assertTrue(
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestion_0")
                .fetchSemanticsNodes()
                .isNotEmpty()
        )
        composeTestRule.onNodeWithText("جوال آيفون 15 برو").assertDoesNotExist()
    }

    @Test
    fun homeScreen_searchBarIsBesideLatestAdsFrameOnRightAndOpensDialog() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MatjarHaribTheme {
                    HomeScreen(
                        uiState = StoreUiState(ads = sampleAds),
                        onSelectCategory = {},
                        onRefresh = {},
                        onCreateAdClick = {},
                        onChatClick = {},
                        onSellerClick = { _, _ -> },
                        unreadChatCounts = emptyMap(),
                        isAuthenticated = false,
                        onLoginClick = {}
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        val searchBounds = composeTestRule.onNodeWithTag("hint_search_input").getUnclippedBoundsInRoot()
        val frameBounds = composeTestRule.onNodeWithTag("latest_ads_frame_box").getUnclippedBoundsInRoot()
        val refreshBounds = composeTestRule.onNodeWithTag("refresh_ads_button").getUnclippedBoundsInRoot()

        assertTrue(
            "Expected search bar ($searchBounds) to sit to the RIGHT of the Latest Ads frame ($frameBounds) in RTL",
            searchBounds.left >= frameBounds.right
        )
        assertTrue(
            "Expected Latest Ads frame ($frameBounds) to sit to the RIGHT of the refresh button ($refreshBounds) in RTL",
            frameBounds.left >= refreshBounds.right
        )
        assertTrue(
            "Expected search bar ($searchBounds) and Latest Ads frame ($frameBounds) to share the same row vertically",
            searchBounds.top < frameBounds.bottom && frameBounds.top < searchBounds.bottom
        )

        composeTestRule.onNodeWithTag("hint_search_input").performTextInput("ايفون")
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.waitUntil(timeoutMillis = 3_000) {
            composeTestRule.mainClock.advanceTimeByFrame()
            composeTestRule
                .onAllNodesWithTag("hint_search_suggestion_0")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        composeTestRule.onNodeWithTag("hint_search_suggestion_0").performClick()
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag("ad_details_dialog").assertIsDisplayed()
    }
}
