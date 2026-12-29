package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.BannerModel
import com.example.data.model.TopAdDisplayEffect
import com.example.data.remote.SupabaseAdsClient
import com.example.ui.components.TOP_AD_BANNER_ASPECT_RATIO
import com.example.ui.components.TopAdsSpaceBanner
import com.example.ui.screens.TopAdsAdminPanel
import com.example.ui.theme.MatjarHaribTheme
import org.json.JSONObject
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
class TopAdsIntegrationRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun parseBannerRow_readsAllTwelveEffectsAndAutoRepeatRevealSafely() {
    TopAdDisplayEffect.entries.forEach { effect ->
      val rowTrue = JSONObject()
        .put("id", "id-${effect.key}")
        .put("image_url", "https://example.com/${effect.key}.webp")
        .put("title", "إعلان ${effect.key}")
        .put("link_url", "https://example.com")
        .put("duration_seconds", 8)
        .put("display_effect", effect.key)
        .put("sort_order", 2)
        .put("is_active", true)
        .put("auto_repeat_reveal", true)

      val parsed = SupabaseAdsClient.parseBannerRow(rowTrue)
      assertEquals(effect, parsed.displayEffect)
      assertEquals(8, parsed.durationSeconds)
      assertTrue(parsed.autoRepeatReveal)

      val rowNull = JSONObject(rowTrue.toString()).put("auto_repeat_reveal", JSONObject.NULL)
      assertFalse(SupabaseAdsClient.parseBannerRow(rowNull).autoRepeatReveal)

      val rowMissing = JSONObject(rowTrue.toString()).apply { remove("auto_repeat_reveal") }
      assertFalse(SupabaseAdsClient.parseBannerRow(rowMissing).autoRepeatReveal)
    }

    val unknownRow = JSONObject()
      .put("id", "legacy-1")
      .put("image_url", "https://example.com/a.jpg")
      .put("display_effect", "future_unknown_effect")
    val parsedUnknown = SupabaseAdsClient.parseBannerRow(unknownRow)
    assertEquals(TopAdDisplayEffect.FADE, parsedUnknown.displayEffect)
    assertFalse(parsedUnknown.autoRepeatReveal)
  }

  @Test
  fun buildTopAdCardPayload_enforcesAutoRepeatRevealOnlyForCurtainAndScan() {
    TopAdDisplayEffect.entries.forEach { effect ->
      val payload = SupabaseAdsClient.buildTopAdCardPayload(
        cleanTitle = "اختبار",
        normalizedLink = "https://example.com",
        clampedDuration = 5,
        displayEffect = effect,
        sortOrder = 1L,
        isActive = true,
        uploadedUrl = "https://example.com/img.webp",
        autoRepeatReveal = true,
      )
      assertEquals(effect.key, payload.getString("display_effect"))
      assertTrue(payload.has("auto_repeat_reveal"))
      assertEquals(
        "auto_repeat_reveal mismatch for ${effect.key}",
        effect.supportsAutoRepeatReveal,
        payload.getBoolean("auto_repeat_reveal"),
      )
    }
  }

  @Test
  fun buildTopAdBannerMutationTarget_includesAutoRepeatRevealForPostAndPatch() {
    assertTrue(SupabaseAdsClient.TOP_AD_BANNERS_RETURN_COLUMNS.contains("auto_repeat_reveal"))
    val (postMethod, postPath) = SupabaseAdsClient.buildTopAdBannerMutationTarget(null)
    assertEquals("POST", postMethod)
    assertTrue(postPath.contains("auto_repeat_reveal"))

    val (patchMethod, patchPath) = SupabaseAdsClient.buildTopAdBannerMutationTarget("abc-123")
    assertEquals("PATCH", patchMethod)
    assertTrue(patchPath.contains("auto_repeat_reveal"))
    assertTrue(patchPath.contains("id=eq.abc-123"))
  }

  @Test
  fun topAdsSpaceBanner_rendersFrameSixByFiveAndFooterOutsideImage() {
    val banners = listOf(
      BannerModel(
        id = "b1",
        imageUrl = "https://example.com/1.webp",
        title = "بطاقة 1",
        linkUrl = "https://example.com",
        durationSeconds = 5,
        displayEffect = TopAdDisplayEffect.KEN_BURNS,
      ),
      BannerModel(
        id = "b2",
        imageUrl = "https://example.com/2.webp",
        title = "بطاقة 2",
        durationSeconds = 5,
        displayEffect = TopAdDisplayEffect.SHUTTER_BLINDS,
      ),
    )

    composeTestRule.setContent {
      MatjarHaribTheme {
        TopAdsSpaceBanner(banners = banners, isPaused = true)
      }
    }
    composeTestRule.waitForIdle()

    val frameBounds = composeTestRule
      .onNodeWithTag("top_ad_image_frame", useUnmergedTree = true)
      .getUnclippedBoundsInRoot()
    val controlsBounds = composeTestRule
      .onNodeWithTag("top_ad_controls_bar", useUnmergedTree = true)
      .getUnclippedBoundsInRoot()
    val widthDp = frameBounds.right - frameBounds.left
    val heightDp = frameBounds.bottom - frameBounds.top
    assertTrue("Expected positive banner width", widthDp > 0.dp)
    assertTrue("Expected positive banner height", heightDp > 0.dp)
    val ratio = widthDp.value / heightDp.value
    assertEquals(TOP_AD_BANNER_ASPECT_RATIO, ratio, 0.05f)
    assertTrue(
      "Expected footer bar strictly below image frame",
      controlsBounds.top >= frameBounds.bottom,
    )
    composeTestRule.onNodeWithTag("top_ad_dots_row", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("top_ad_link_badge", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("top_ad_effect_ken_burns", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun topAdsSpaceBanner_composesAllTwelveEffectsWithoutCrashing() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MatjarHaribTheme {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
          TopAdDisplayEffect.entries.forEach { effect ->
            TopAdsSpaceBanner(
              banners = listOf(
                BannerModel(
                  id = "card-${effect.key}",
                  imageUrl = "https://example.com/${effect.key}.webp",
                  title = effect.label,
                  durationSeconds = 5,
                  displayEffect = effect,
                  autoRepeatReveal = effect.supportsAutoRepeatReveal,
                )
              ),
              isPaused = true,
            )
          }
        }
      }
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()

    TopAdDisplayEffect.entries.forEach { effect ->
      composeTestRule.onNodeWithTag("top_ad_effect_${effect.key}").assertExists()
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w412dp-h3200dp-xxhdpi")
  fun topAdsAdminPanel_showsAutoRepeatCheckboxOnlyForCurtainAndScanAndSavesSelectedState() {
    var savedEffect: TopAdDisplayEffect? = null
    var savedAutoRepeat: Boolean? = null

    val existingBanner = BannerModel(
      id = "edit-1",
      imageUrl = "https://example.com/edit.webp",
      title = "بطاقة تجريبية",
      durationSeconds = 5,
      displayEffect = TopAdDisplayEffect.FADE,
      sortOrder = 1L,
      isActive = true,
      autoRepeatReveal = false,
    )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MatjarHaribTheme {
        TopAdsAdminPanel(
          isTopAdsVisible = true,
          banners = listOf(existingBanner),
          isSaving = false,
          feedback = null,
          onToggleVisibility = {},
          onSaveCard = { _, _, _, _, _, _, effect, _, _, autoRepeat, _ ->
            savedEffect = effect
            savedAutoRepeat = autoRepeat
          },
          onDeleteCard = {},
          onMoveCard = { _, _ -> },
          onRefresh = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // All 12 effect options must be present
    TopAdDisplayEffect.entries.forEach { effect ->
      composeTestRule.onNodeWithTag("top_ads_effect_option_${effect.key}").assertExists()
    }

    // Toggle through all 12 effects and verify checkbox presence strictly matches supportsAutoRepeatReveal
    TopAdDisplayEffect.entries.forEach { effect ->
      composeTestRule.onNodeWithTag("top_ads_effect_option_${effect.key}").performClick()
      composeTestRule.mainClock.advanceTimeByFrame()

      if (effect.supportsAutoRepeatReveal) {
        composeTestRule.onNodeWithTag("top_ads_auto_repeat_reveal_checkbox").assertExists()
      } else {
        composeTestRule.onNodeWithTag("top_ads_auto_repeat_reveal_checkbox").assertDoesNotExist()
      }
    }

    // Edit existing card, switch to curtain_reveal, enable autoRepeat, and click Save
    composeTestRule.onNodeWithText("تعديل").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("top_ads_effect_option_curtain_reveal").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("top_ads_auto_repeat_reveal_checkbox").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("top_ads_save_card_button").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()

    assertEquals(TopAdDisplayEffect.CURTAIN_REVEAL, savedEffect)
    assertEquals(true, savedAutoRepeat)

    // Switch to unsupported effect (shutter_blinds) while checkbox was previously enabled -> must save false
    composeTestRule.onNodeWithTag("top_ads_effect_option_shutter_blinds").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("top_ads_auto_repeat_reveal_checkbox").assertDoesNotExist()
    composeTestRule.onNodeWithTag("top_ads_save_card_button").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()

    assertEquals(TopAdDisplayEffect.SHUTTER_BLINDS, savedEffect)
    assertEquals(false, savedAutoRepeat)
  }
}
