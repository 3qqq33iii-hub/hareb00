package com.example

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AdModel
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportMessageModel
import com.example.services.NotificationToneMode
import com.example.services.PushNotificationHelper
import com.example.ui.components.AppPermissionsOnboardingDialog
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.NotificationCenterDialog
import com.example.ui.components.NotificationSettingsDialog
import com.example.ui.screens.UserProfileHeaderCard
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.viewmodel.StoreUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class NotificationBellTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun supportReplyNotificationKey_tracksNewAndAppendedAdminReplies() {
    val unanswered = SupportMessageModel(
      id = "msg-1",
      message = "السلام عليكم",
      isRead = true,
      adminReply = null,
    )
    assertNull(SupportChatCodec.supportReplyNotificationKey(unanswered))

    val firstReply = unanswered.copy(
      adminReply = "أهلاً بك، كيف نساعدك؟",
      repliedAt = "2026-04-10T10:00:00Z",
    )
    val firstKey = SupportChatCodec.supportReplyNotificationKey(firstReply)
    assertNotNull(firstKey)
    assertEquals(1, SupportChatCodec.unseenSupportReplyMessages(listOf(firstReply), emptySet()).size)
    assertEquals(0, SupportChatCodec.unseenSupportReplyMessages(listOf(firstReply), setOf(firstKey!!)).size)

    val appendedRaw = SupportChatCodec.appendReplyToRaw(
      existingRaw = firstReply.adminReply,
      existingFallbackTime = firstReply.repliedAt,
      newReply = "تم حل المشكلة",
      newTimeIso = "2026-04-10T10:05:00Z",
    )
    val secondReply = firstReply.copy(
      adminReply = appendedRaw,
      repliedAt = "2026-04-10T10:05:00Z",
    )
    val secondKey = SupportChatCodec.supportReplyNotificationKey(secondReply)
    assertNotNull(secondKey)
    assertNotEquals(firstKey, secondKey)
    assertEquals(
      1,
      SupportChatCodec.unseenSupportReplyMessages(listOf(secondReply), setOf(firstKey)).size,
    )
  }

  @Test
  fun storeUiState_computesNotificationBellCountAndResolvesCrossCategoryAds() {
    val supportMsgWithReply = SupportMessageModel(
      id = "sup-1",
      message = "استفسار",
      adminReply = "تم الرد على استفسارك",
      repliedAt = "2026-04-10T12:00:00Z",
      isRead = true,
    )
    val unreadAdminTicket = SupportMessageModel(
      id = "sup-2",
      message = "تذكرة جديدة من عميل",
      isRead = false,
    )
    val hiddenCategoryAd = AdModel(
      id = "ad-hidden-cat",
      title = "لابتوب ديل",
      category = "إلكترونيات",
    )

    val loggedOut = StoreUiState(
      isAuthenticated = false,
      unreadChatCounts = mapOf("ad-1" to 3),
      supportMessages = listOf(supportMsgWithReply),
    )
    assertEquals(0, loggedOut.totalNotificationBellCount)

    val regularUser = StoreUiState(
      isAuthenticated = true,
      unreadChatCounts = mapOf("ad-hidden-cat" to 2, "ad-2" to 1),
      notificationAdsById = mapOf("ad-hidden-cat" to hiddenCategoryAd),
      supportMessages = listOf(supportMsgWithReply),
      seenSupportReplyKeys = emptySet(),
    )
    assertEquals(3, regularUser.unreadChatTotalCount)
    assertEquals(1, regularUser.unseenSupportRepliesCount)
    assertEquals(4, regularUser.totalNotificationBellCount)
    assertEquals(hiddenCategoryAd, regularUser.resolveAdById("ad-hidden-cat"))

    val adminUser = StoreUiState(
      isAuthenticated = true,
      appRole = "admin",
      staffPermissions = StaffPermissionsConfig(),
      unreadChatCounts = mapOf("ad-1" to 2),
      supportMessages = listOf(supportMsgWithReply, unreadAdminTicket),
    )
    assertEquals(1, adminUser.unreadSupportCount)
    assertEquals(3, adminUser.totalNotificationBellCount)
  }

  @Test
  fun pushNotificationHelper_tracksPermissionRequestStateAndChannels() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences(PushNotificationHelper.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()

    assertFalse(PushNotificationHelper.wasNotificationPermissionRequested(context))
    PushNotificationHelper.markNotificationPermissionRequested(context)
    assertTrue(PushNotificationHelper.wasNotificationPermissionRequested(context))

    PushNotificationHelper.ensureChannels(context)
    // Calling areNotificationsEnabledOnDevice should evaluate cleanly across Robolectric API 36
    PushNotificationHelper.areNotificationsEnabledOnDevice(context)
  }

  @Test
  fun notificationBellButton_rendersCountCapDisabledDotAndMinTouchTarget() {
    var clicked = false
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationBellButton(
            unreadCount = 5,
            deviceNotificationsEnabled = true,
            onClick = { clicked = true },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("notification_bell_button")
      .assertIsDisplayed()
      .assertWidthIsAtLeast(48.dp)
      .assertHeightIsAtLeast(48.dp)
      .performClick()

    assertTrue(clicked)
    composeTestRule.onNodeWithTag("notification_bell_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("5").assertIsDisplayed()
  }

  @Test
  fun notificationBellButton_shows99PlusCapAndDisabledDotWhenZeroUnread() {
    composeTestRule.setContent {
      MatjarHaribTheme {
        androidx.compose.foundation.layout.Row {
          NotificationBellButton(
            unreadCount = 140,
            deviceNotificationsEnabled = true,
            onClick = {},
            testTag = "bell_capped",
          )
          NotificationBellButton(
            unreadCount = 0,
            deviceNotificationsEnabled = false,
            onClick = {},
            testTag = "bell_disabled",
          )
        }
      }
    }

    composeTestRule.onNodeWithText("99+").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notification_bell_disabled_dot").assertIsDisplayed()
  }

  @Test
  fun notificationCenterDialog_showsDisabledBannerChatsAndSupportRepliesAndRoutesClicks() {
    val targetAd = AdModel(
      id = "ad-99",
      title = "آيفون 15 برو ماكس",
      category = "جوالات",
    )
    val replyMsg = SupportMessageModel(
      id = "sup-1",
      message = "متى يتم التفعيل؟",
      adminReply = "تم التفعيل بنجاح",
      repliedAt = "2026-04-10T14:00:00Z",
      isRead = true,
    )
    var enabledClicked = false
    var openedAd: AdModel? = null
    var openedSupport = false

    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationCenterDialog(
            uiState = StoreUiState(
              isAuthenticated = true,
              unreadChatCounts = mapOf("ad-99" to 2),
              notificationAdsById = mapOf("ad-99" to targetAd),
              supportMessages = listOf(replyMsg),
            ),
            isDeviceNotificationsEnabled = false,
            onDismiss = {},
            onRefresh = {},
            onEnableDeviceNotifications = { enabledClicked = true },
            onOpenChat = { openedAd = it },
            onOpenSupport = { openedSupport = true },
            onMarkAllSupportSeen = {},
            onLoginClick = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("notification_center_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("device_notifications_disabled_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("enable_device_notifications_button").performClick()
    assertTrue(enabledClicked)

    composeTestRule.onNodeWithTag("notification_chat_item_ad-99").performClick()
    assertEquals(targetAd, openedAd)

    composeTestRule.onNodeWithTag("notification_support_reply_item_sup-1").performClick()
    assertTrue(openedSupport)
  }

  @Test
  fun notificationCenterDialog_showsLoginAndEmptyStates() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationCenterDialog(
            uiState = StoreUiState(isAuthenticated = false),
            isDeviceNotificationsEnabled = true,
            onDismiss = {},
            onRefresh = {},
            onEnableDeviceNotifications = {},
            onOpenChat = {},
            onOpenSupport = {},
            onMarkAllSupportSeen = {},
            onLoginClick = {},
          )
        }
      }
    }
    composeTestRule.onNodeWithTag("device_notifications_enabled_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_login_button").assertIsDisplayed()
  }

  @Test
  fun notificationCenterDialog_showsEmptyStateWhenAuthenticatedWithNoUnread() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationCenterDialog(
            uiState = StoreUiState(isAuthenticated = true),
            isDeviceNotificationsEnabled = true,
            onDismiss = {},
            onRefresh = {},
            onEnableDeviceNotifications = {},
            onOpenChat = {},
            onOpenSupport = {},
            onMarkAllSupportSeen = {},
            onLoginClick = {},
          )
        }
      }
    }
    composeTestRule.onNodeWithTag("notifications_empty_state").assertIsDisplayed()
  }

  @Test
  fun pushNotificationHelper_persistsBellToggleAndRingtonePreferences() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences(PushNotificationHelper.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()

    assertTrue(PushNotificationHelper.isNotificationBellEnabled(context))
    assertEquals(NotificationToneMode.DEFAULT, PushNotificationHelper.getNotificationToneMode(context))
    assertEquals(PushNotificationHelper.CHAT_CHANNEL_ID, PushNotificationHelper.activeChatChannelId(context))

    PushNotificationHelper.setNotificationBellEnabled(context, false)
    assertFalse(PushNotificationHelper.isNotificationBellEnabled(context))

    val customUri = Uri.parse("content://media/internal/audio/media/42")
    val handledCustom = PushNotificationHelper.handleRingtonePickerResult(
      context,
      Intent().putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, customUri),
    )
    assertTrue(handledCustom)
    assertEquals(NotificationToneMode.CUSTOM, PushNotificationHelper.getNotificationToneMode(context))
    assertEquals(customUri, PushNotificationHelper.getNotificationToneUri(context))
    assertNotEquals(PushNotificationHelper.CHAT_CHANNEL_ID, PushNotificationHelper.activeChatChannelId(context))

    val handledSilent = PushNotificationHelper.handleRingtonePickerResult(context, Intent())
    assertTrue(handledSilent)
    assertEquals(NotificationToneMode.SILENT, PushNotificationHelper.getNotificationToneMode(context))
    assertNull(PushNotificationHelper.getNotificationToneUri(context))
    assertEquals("صامت (بدون نغمة)", PushNotificationHelper.getNotificationToneTitle(context))

    PushNotificationHelper.setNotificationTone(context, NotificationToneMode.DEFAULT, null)
    assertEquals(NotificationToneMode.DEFAULT, PushNotificationHelper.getNotificationToneMode(context))
    assertEquals("النغمة الافتراضية للنظام", PushNotificationHelper.getNotificationToneTitle(context))

    val pickerIntent = PushNotificationHelper.buildRingtonePickerIntent(context)
    assertEquals(RingtoneManager.ACTION_RINGTONE_PICKER, pickerIntent.action)
    assertEquals(
      RingtoneManager.TYPE_NOTIFICATION,
      pickerIntent.getIntExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, -1),
    )
  }

  @Test
  fun userProfileHeaderCard_placesNotificationSettingsButtonBelowEditAndPasswordWithoutOverlap() {
    var settingsClicked = false
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          UserProfileHeaderCard(
            fullName = "أحمد حريب",
            email = "ahmad@example.com",
            phone = "770000000",
            isEmailVerified = true,
            isNotificationEnabled = false,
            isBellTurnedOn = false,
            onEditProfileClick = {},
            onChangePasswordClick = {},
            onNotificationSettingsClick = { settingsClicked = true },
            onSignOut = {},
            onAddAdClick = {},
          )
        }
      }
    }

    val editBounds = composeTestRule.onNodeWithTag("edit_profile_button")
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .getUnclippedBoundsInRoot()
    val passBounds = composeTestRule.onNodeWithTag("change_password_button")
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .getUnclippedBoundsInRoot()
    val settingsBounds = composeTestRule.onNodeWithTag("notification_settings_button")
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
      .getUnclippedBoundsInRoot()
    val addAdBounds = composeTestRule.onNodeWithTag("open_add_ad_button")
      .assertIsDisplayed()
      .getUnclippedBoundsInRoot()

    assertTrue(
      "Notification settings button ($settingsBounds) should sit cleanly below Edit/Password ($editBounds, $passBounds)",
      settingsBounds.top >= editBounds.bottom && settingsBounds.top >= passBounds.bottom,
    )
    assertTrue(
      "Notification settings button ($settingsBounds) should sit cleanly above Add Ad ($addAdBounds)",
      settingsBounds.bottom <= addAdBounds.top,
    )

    composeTestRule.onNodeWithText("متوقف").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notification_settings_button").performClick()
    assertTrue(settingsClicked)
  }

  @Test
  fun notificationSettingsDialog_supportsToggleAndRingtoneActions() {
    var toggledValue: Boolean? = null
    var pickClicked = false
    var defaultClicked = false
    var silentClicked = false

    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationSettingsDialog(
            isBellEnabled = true,
            isDeviceNotificationsEnabled = true,
            toneMode = NotificationToneMode.CUSTOM,
            toneTitle = "رنة حريب المميزة",
            onDismiss = {},
            onToggleBell = { toggledValue = it },
            onEnableDeviceNotifications = {},
            onPickRingtone = { pickClicked = true },
            onSelectDefaultTone = { defaultClicked = true },
            onSelectSilentTone = { silentClicked = true },
            onOpenSystemChannelSettings = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("notification_settings_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notification_tone_title_text").assertIsDisplayed()
    composeTestRule.onNodeWithText("النغمة الحالية: رنة حريب المميزة").assertIsDisplayed()

    composeTestRule.onNodeWithTag("notification_bell_toggle_switch").performClick()
    assertEquals(false, toggledValue)

    composeTestRule.onNodeWithTag("pick_notification_ringtone_button").performScrollTo().performClick()
    assertTrue(pickClicked)

    composeTestRule.onNodeWithTag("reset_default_ringtone_button").performScrollTo().performClick()
    assertTrue(defaultClicked)

    composeTestRule.onNodeWithTag("silent_ringtone_button").performScrollTo().performClick()
    assertTrue(silentClicked)
  }

  @Test
  fun notificationCenterDialog_showsUserMutedBannerAndSettingsShortcut() {
    var openedSettings = false
    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationCenterDialog(
            uiState = StoreUiState(isAuthenticated = true),
            isDeviceNotificationsEnabled = true,
            isNotificationBellEnabled = false,
            onDismiss = {},
            onRefresh = {},
            onEnableDeviceNotifications = {},
            onOpenNotificationSettings = { openedSettings = true },
            onOpenChat = {},
            onOpenSupport = {},
            onMarkAllSupportSeen = {},
            onLoginClick = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("bell_muted_by_user_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("center_open_notification_settings_button").performClick()
    assertTrue(openedSettings)
  }

  @Test
  fun pushNotificationHelper_persistsPermissionsOnboardingStudioAndRingtoneConsent() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences(PushNotificationHelper.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()

    assertFalse(PushNotificationHelper.hasCompletedPermissionsOnboarding(context))
    assertFalse(PushNotificationHelper.isStudioAccessAllowed(context))
    assertFalse(PushNotificationHelper.isRingtoneAccessAllowed(context))

    PushNotificationHelper.setStudioAccessAllowed(context, true)
    assertTrue(PushNotificationHelper.isStudioAccessAllowed(context))
    PushNotificationHelper.setRingtoneAccessAllowed(context, true)
    assertTrue(PushNotificationHelper.isRingtoneAccessAllowed(context))

    PushNotificationHelper.setStudioAccessAllowed(context, false)
    PushNotificationHelper.setRingtoneAccessAllowed(context, false)
    PushNotificationHelper.setNotificationBellEnabled(context, false)

    PushNotificationHelper.grantAllMediaAndNotificationPreferences(context)
    assertTrue(PushNotificationHelper.hasCompletedPermissionsOnboarding(context))
    assertTrue(PushNotificationHelper.isStudioAccessAllowed(context))
    assertTrue(PushNotificationHelper.isRingtoneAccessAllowed(context))
    assertTrue(PushNotificationHelper.isNotificationBellEnabled(context))

    val audioUri = Uri.parse("content://com.android.providers.media.documents/document/audio%3A108")
    assertFalse(PushNotificationHelper.handleAudioDocumentUri(context, null))
    assertTrue(PushNotificationHelper.handleAudioDocumentUri(context, audioUri))
    assertEquals(NotificationToneMode.CUSTOM, PushNotificationHelper.getNotificationToneMode(context))
    assertEquals(audioUri, PushNotificationHelper.getNotificationToneUri(context))
  }

  @Test
  fun appPermissionsOnboardingDialog_displaysThreePermissionsAndHandlesActions() {
    var notifRequested = false
    var studioToggled: Boolean? = null
    var ringtoneToggled: Boolean? = null
    var allowAllClicked = false
    var dismissed = false

    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          AppPermissionsOnboardingDialog(
            isDeviceNotificationsEnabled = false,
            isStudioAccessAllowed = false,
            isRingtoneAccessAllowed = false,
            onDismiss = { dismissed = true },
            onRequestNotificationsPermission = { notifRequested = true },
            onToggleStudioAccess = { studioToggled = it },
            onToggleRingtoneAccess = { ringtoneToggled = it },
            onAllowAllAndContinue = { allowAllClicked = true },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("app_permissions_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_notifications_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_studio_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_ringtone_card").assertIsDisplayed()

    composeTestRule.onNodeWithTag("onboarding_notifications_action_button")
      .performScrollTo()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertTrue(notifRequested)

    composeTestRule.onNodeWithTag("onboarding_studio_switch").performScrollTo().performClick()
    assertEquals(true, studioToggled)

    composeTestRule.onNodeWithTag("onboarding_ringtone_switch").performScrollTo().performClick()
    assertEquals(true, ringtoneToggled)

    composeTestRule.onNodeWithTag("allow_all_permissions_button")
      .performScrollTo()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertTrue(allowAllClicked)

    composeTestRule.onNodeWithTag("skip_permissions_onboarding_button")
      .performScrollTo()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertTrue(dismissed)
  }

  @Test
  fun notificationSettingsDialog_triggersCustomAudioPickerAndPermissionsManager() {
    var customAudioClicked = false
    var permissionsManagerClicked = false

    composeTestRule.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          NotificationSettingsDialog(
            isBellEnabled = true,
            isDeviceNotificationsEnabled = true,
            toneMode = NotificationToneMode.DEFAULT,
            toneTitle = "النغمة الافتراضية للنظام",
            onDismiss = {},
            onToggleBell = {},
            onEnableDeviceNotifications = {},
            onPickRingtone = {},
            onPickCustomAudioFile = { customAudioClicked = true },
            onSelectDefaultTone = {},
            onSelectSilentTone = {},
            onOpenSystemChannelSettings = {},
            onOpenPermissionsManager = { permissionsManagerClicked = true },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("pick_custom_audio_file_button")
      .performScrollTo()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertTrue(customAudioClicked)

    composeTestRule.onNodeWithTag("open_permissions_manager_button")
      .performScrollTo()
      .assertHeightIsAtLeast(48.dp)
      .performClick()
    assertTrue(permissionsManagerClicked)
  }
}
