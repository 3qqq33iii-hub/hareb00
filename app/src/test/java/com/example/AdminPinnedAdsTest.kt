package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.model.AdModel
import com.example.data.model.PinnedAdsCodec
import com.example.data.model.StaffPermissionKey
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.StaffRolePermissions
import com.example.ui.screens.AdDetailsDialog
import com.example.ui.screens.AdItemCard
import com.example.ui.screens.AdminControlDashboard
import com.example.ui.screens.AdminPinnedAdsPanel
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminPinnedAdsTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val sampleAds = listOf(
    AdModel(id = "ad_1", title = "جوال آيفون", price = 250000.0, category = "جوالات", sellerName = "متجر النخبة"),
    AdModel(id = "ad_2", title = "ساعة ذكية", price = 35000.0, category = "إكسسوارات", sellerName = "ركن التقنية"),
    AdModel(id = "ad_3", title = "عسل سدر حريب", price = 45000.0, category = "مواد غذائية", sellerName = "مناحل حريب"),
  )

  @Test
  fun pinnedAdsCodec_sortsPinnedAdsFirstInExactOrder() {
    val sorted = PinnedAdsCodec.sortAdsWithPinnedFirst(
      ads = sampleAds,
      pinnedIds = listOf("ad_3", "ad_1"),
    )
    assertEquals(listOf("ad_3", "ad_1", "ad_2"), sorted.map { it.id })
  }

  @Test
  fun pinnedAdsCodec_toggleAndMovePreserveOrderCleanly() {
    val afterPin1 = PinnedAdsCodec.togglePin(emptyList(), "ad_2")
    assertEquals(listOf("ad_2"), afterPin1)

    val afterPin2 = PinnedAdsCodec.togglePin(afterPin1, "ad_3")
    assertEquals(listOf("ad_3", "ad_2"), afterPin2)

    val afterMoveDown = PinnedAdsCodec.movePinned(afterPin2, "ad_3", moveUp = false)
    assertEquals(listOf("ad_2", "ad_3"), afterMoveDown)

    val afterUnpin = PinnedAdsCodec.togglePin(afterMoveDown, "ad_2")
    assertEquals(listOf("ad_3"), afterUnpin)
  }

  @Test
  fun pinnedAdsCodec_encodeAndParseRoundTripIgnoresDuplicatesAndBlanks() {
    val encoded = PinnedAdsCodec.encodePinnedIds(listOf("ad_1", "  ", "ad_1", "null", "ad_3"))
    val parsed = PinnedAdsCodec.parsePinnedIds(encoded)
    assertEquals(listOf("ad_1", "ad_3"), parsed)
  }

  @Test
  fun canPinAdsToTop_isRestrictedStrictlyToAdminRole() {
    val adminState = StoreUiState(isAuthenticated = true, appRole = "admin")
    val supervisorState = StoreUiState(
      isAuthenticated = true,
      appRole = "supervisor",
      staffPermissions = StaffPermissionsConfig(
        supervisor = StaffRolePermissions.allGranted(),
      ),
    )
    val guestState = StoreUiState(isAuthenticated = false, appRole = "admin")

    assertTrue(adminState.canPinAdsToTop)
    assertFalse(supervisorState.canPinAdsToTop)
    assertFalse(guestState.canPinAdsToTop)
    assertTrue(StaffPermissionKey.VIEW_USERS in StaffPermissionKey.DELEGATABLE_ENTRIES)
  }

  @Test
  fun adminControlDashboard_showsPinnedAdsMenuOnlyForGeneralAdmin() {
    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          AdminControlDashboard(
            role = "admin",
            currentUserId = "uid_admin",
            registeredUsers = emptyList(),
            isLoadingRegisteredUsers = false,
            registeredUsersError = null,
            isManagingUser = false,
            userManagementFeedback = null,
            onRefreshRegisteredUsers = {},
            onAssignUserRole = { _, _ -> },
            onUpdateUserRestrictions = { _, _, _, _, _ -> },
            onDeleteUser = { _, _, _, _ -> },
            onClearUserManagementFeedback = {},
            categoryFrameSettings = emptyList(),
            isSavingCategoryFrame = false,
            categoryFrameFeedback = null,
            onSaveCategoryFrame = { _, _, _, _, _, _, _, _, _ -> },
            onResetCategoryFrame = {},
            displaySettings = com.example.data.model.AppDisplaySettings(),
            isSavingDisplaySettings = false,
            displaySettingsFeedback = null,
            onSaveDisplaySettings = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_menu_analytics").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_menu_pinned_ads").assertIsDisplayed()
  }

  @Test
  fun adminControlDashboard_hidesPinnedAdsMenuFromSupervisor() {
    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          AdminControlDashboard(
            role = "supervisor",
            currentUserId = "uid_sup",
            registeredUsers = emptyList(),
            isLoadingRegisteredUsers = false,
            registeredUsersError = null,
            isManagingUser = false,
            userManagementFeedback = null,
            onRefreshRegisteredUsers = {},
            onAssignUserRole = { _, _ -> },
            onUpdateUserRestrictions = { _, _, _, _, _ -> },
            onDeleteUser = { _, _, _, _ -> },
            onClearUserManagementFeedback = {},
            categoryFrameSettings = emptyList(),
            isSavingCategoryFrame = false,
            categoryFrameFeedback = null,
            onSaveCategoryFrame = { _, _, _, _, _, _, _, _, _ -> },
            onResetCategoryFrame = {},
            displaySettings = com.example.data.model.AppDisplaySettings(),
            isSavingDisplaySettings = false,
            displaySettingsFeedback = null,
            onSaveDisplaySettings = {},
            staffPermissions = StaffPermissionsConfig(
              supervisor = StaffRolePermissions.allGranted(),
            ),
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_menu_pinned_ads").assertDoesNotExist()
  }

  @Test
  fun adCardAndDetailsDialog_showPinButtonOnlyForAdminWith48DpTouchTarget() {
    var toggledCount = 0
    composeTestRule.setContent {
      MatjarHaribTheme {
        Row(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AdItemCard(
            ad = sampleAds[0],
            isPinned = true,
            isAdmin = true,
            onTogglePinClick = { toggledCount += 1 },
            onShareClick = {},
            onWhatsAppClick = {},
            onChatClick = {},
            onCardClick = {},
            onSellerClick = {},
            unreadCount = 0,
            modifier = Modifier.weight(1f),
          )
          AdItemCard(
            ad = sampleAds[1],
            isPinned = false,
            isAdmin = false,
            onTogglePinClick = {},
            onShareClick = {},
            onWhatsAppClick = {},
            onChatClick = {},
            onCardClick = {},
            onSellerClick = {},
            unreadCount = 0,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("pinned_badge_ad_1", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
    val adminPinBounds = composeTestRule.onNodeWithTag("pin_ad_card_button_ad_1")
      .performScrollTo()
      .assertIsDisplayed()
      .getUnclippedBoundsInRoot()
    assertTrue((adminPinBounds.bottom - adminPinBounds.top) >= 48.dp)

    composeTestRule.onNodeWithTag("pin_ad_card_button_ad_1").performClick()
    assertEquals(1, toggledCount)

    composeTestRule.onNodeWithTag("pin_ad_card_button_ad_2").assertDoesNotExist()
  }

  @Test
  fun adDetailsDialog_invokesPinToggleForAdmin() {
    var toggled = false
    composeTestRule.setContent {
      MatjarHaribTheme {
        AdDetailsDialog(
          ad = sampleAds[0],
          isAdmin = true,
          isPinned = false,
          onTogglePinClick = { toggled = true },
          onDismiss = {},
          onWhatsAppClick = {},
          onChatClick = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pin_ad_details_button_ad_1")
      .assertIsDisplayed()
      .performClick()
    assertTrue(toggled)
  }

  @Test
  fun adminPinnedAdsPanel_rendersQueueAndTriggersMoveAndToggle() {
    var movedId: String? = null
    var toggledAd: AdModel? = null
    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          AdminPinnedAdsPanel(
            pinnedAdIds = listOf("ad_1", "ad_3"),
            availableAds = sampleAds,
            isSaving = false,
            feedback = "تم التحديث",
            feedbackIsError = false,
            onTogglePinAd = { toggledAd = it },
            onMovePinnedAd = { id, _ -> movedId = id },
            onUnpinAd = {},
            onRefresh = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("pinned_queue_item_ad_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pinned_queue_item_ad_3").assertIsDisplayed()
    composeTestRule.onNodeWithText("تم التحديث").assertIsDisplayed()

    composeTestRule.onNodeWithTag("pinned_move_up_ad_3").performScrollTo().performClick()
    assertEquals("ad_3", movedId)

    composeTestRule.onNodeWithTag("admin_toggle_pin_ad_2").performScrollTo().performClick()
    assertEquals("ad_2", toggledAd?.id)
  }
}
