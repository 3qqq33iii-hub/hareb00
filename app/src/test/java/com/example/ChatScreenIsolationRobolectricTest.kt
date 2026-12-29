package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.example.data.model.AdModel
import com.example.data.model.ChatMessage
import com.example.data.model.UserProfile
import com.example.ui.screens.ChatScreen
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import com.google.firebase.Timestamp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatScreenIsolationRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val ad1 = AdModel(
    id = "ad-1",
    userId = "owner-uid",
    profileId = "owner-profile",
    title = "سيارة كامري",
    sellerName = "معرض حريب",
  )

  private val mixedMessages = listOf(
    ChatMessage(
      id = "m1",
      adId = "ad-1",
      senderId = "buyer-a",
      recipientId = "owner-uid",
      participants = listOf("buyer-a", "owner-uid"),
      body = "رسالة سرية من المشتري أ",
      senderName = "أحمد",
      read = false,
      createdAt = Timestamp(100, 0),
    ),
    ChatMessage(
      id = "m2",
      adId = "ad-1",
      senderId = "buyer-b",
      recipientId = "owner-uid",
      participants = listOf("buyer-b", "owner-uid"),
      body = "رسالة سرية من المشتري ب",
      senderName = "بدر",
      read = false,
      createdAt = Timestamp(200, 0),
    ),
    ChatMessage(
      id = "m3",
      adId = "ad-other",
      senderId = "buyer-a",
      recipientId = "owner-uid",
      participants = listOf("buyer-a", "owner-uid"),
      body = "رسالة إعلان مختلف تماماً",
      senderName = "أحمد",
      read = false,
      createdAt = Timestamp(300, 0),
    ),
  )

  @Test
  fun adOwner_seesSeparatedBuyerThreads_andOpeningOneNeverShowsAnother() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          ChatScreen(
            ad = ad1,
            uiState = StoreUiState(
              isAuthenticated = true,
              currentUserId = "owner-uid",
              currentUser = UserProfile(id = "owner-uid", userId = "owner-uid", profileId = "owner-profile", fullName = "معرض حريب"),
              activeChatAdId = "ad-1",
              chatMessages = mixedMessages,
            ),
            onBack = {},
            onRefresh = {},
            onOpenConversation = {},
            onSend = { _, _, _ -> },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("chat_conversation_buyer-a").assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_conversation_buyer-b").assertIsDisplayed()
    composeTestRule.onNodeWithText("رسالة إعلان مختلف تماماً").assertDoesNotExist()

    composeTestRule.onNodeWithTag("chat_conversation_buyer-a").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("رسالة سرية من المشتري أ").assertIsDisplayed()
    composeTestRule.onNodeWithText("رسالة سرية من المشتري ب").assertDoesNotExist()
    composeTestRule.onNodeWithText("رسالة إعلان مختلف تماماً").assertDoesNotExist()
  }

  @Test
  fun buyer_neverSeesAnotherBuyersMessageOrStaleAdMessages() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          ChatScreen(
            ad = ad1,
            uiState = StoreUiState(
              isAuthenticated = true,
              currentUserId = "buyer-b",
              currentUser = UserProfile(id = "buyer-b", userId = "buyer-b", fullName = "بدر"),
              activeChatAdId = "ad-1",
              chatMessages = mixedMessages,
            ),
            onBack = {},
            onRefresh = {},
            onOpenConversation = {},
            onSend = { _, _, _ -> },
          )
        }
      }
    }

    composeTestRule.onNodeWithText("رسالة سرية من المشتري أ").assertDoesNotExist()
    composeTestRule.onNodeWithText("رسالة إعلان مختلف تماماً").assertDoesNotExist()
    composeTestRule.onNodeWithTag("chat_conversation_owner-uid").assertIsDisplayed()
  }

  @Test
  fun staleActiveChatAdId_hidesMessagesBelongingToPreviousAd() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          ChatScreen(
            ad = ad1,
            uiState = StoreUiState(
              isAuthenticated = true,
              currentUserId = "owner-uid",
              currentUser = UserProfile(id = "owner-uid", userId = "owner-uid", profileId = "owner-profile", fullName = "معرض حريب"),
              activeChatAdId = "ad-previous",
              chatMessages = mixedMessages,
            ),
            onBack = {},
            onRefresh = {},
            onOpenConversation = {},
            onSend = { _, _, _ -> },
          )
        }
      }
    }

    composeTestRule.onNodeWithText("رسالة سرية من المشتري أ").assertDoesNotExist()
    composeTestRule.onNodeWithText("رسالة سرية من المشتري ب").assertDoesNotExist()
    composeTestRule.onNodeWithText("لا توجد محادثات لهذا الإعلان حتى الآن").assertIsDisplayed()
  }
}
