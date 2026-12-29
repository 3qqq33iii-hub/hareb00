package com.example

import com.example.data.model.BannerModel
import com.example.data.model.TopAdDisplayEffect
import com.example.data.model.distributeTopAdPhaseDurationsMs
import com.example.data.model.resolveTopAdPhaseCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopAdsEffectsTest {

  @Test
  fun fromKey_supportsAllFiveLegacyAndSevenNewEffects() {
    val expected = mapOf(
      "animated_media" to TopAdDisplayEffect.ANIMATED_MEDIA,
      "fade" to TopAdDisplayEffect.FADE,
      "rotate" to TopAdDisplayEffect.ROTATE,
      "pulse" to TopAdDisplayEffect.PULSE,
      "quadrants" to TopAdDisplayEffect.FOUR_QUADRANTS,
      "ken_burns" to TopAdDisplayEffect.KEN_BURNS,
      "glass_shine" to TopAdDisplayEffect.GLASS_SHINE,
      "curtain_reveal" to TopAdDisplayEffect.CURTAIN_REVEAL,
      "scan_reveal" to TopAdDisplayEffect.SCAN_REVEAL,
      "perspective_fold" to TopAdDisplayEffect.PERSPECTIVE_FOLD,
      "shutter_blinds" to TopAdDisplayEffect.SHUTTER_BLINDS,
      "center_split" to TopAdDisplayEffect.CENTER_SPLIT,
    )
    assertEquals(12, TopAdDisplayEffect.entries.size)
    expected.forEach { (key, effect) ->
      assertEquals(effect, TopAdDisplayEffect.fromKey(key))
      assertEquals(effect, TopAdDisplayEffect.fromKey(key.uppercase()))
      assertEquals(effect, TopAdDisplayEffect.fromKey("  $key  "))
      assertEquals(key, effect.key)
    }
  }

  @Test
  fun fromKey_fallsBackToFadeForUnknownOrNull() {
    assertEquals(TopAdDisplayEffect.FADE, TopAdDisplayEffect.fromKey(null))
    assertEquals(TopAdDisplayEffect.FADE, TopAdDisplayEffect.fromKey(""))
    assertEquals(TopAdDisplayEffect.FADE, TopAdDisplayEffect.fromKey("   "))
    assertEquals(TopAdDisplayEffect.FADE, TopAdDisplayEffect.fromKey("unknown_effect_xyz"))
  }

  @Test
  fun supportsAutoRepeatReveal_onlyForCurtainAndScanReveal() {
    TopAdDisplayEffect.entries.forEach { effect ->
      val expected = effect == TopAdDisplayEffect.CURTAIN_REVEAL || effect == TopAdDisplayEffect.SCAN_REVEAL
      assertEquals("Unexpected autoRepeat support for ${effect.key}", expected, effect.supportsAutoRepeatReveal)
    }
  }

  @Test
  fun resolveTopAdPhaseCount_matchesSpecification() {
    TopAdDisplayEffect.entries.forEach { effect ->
      val withoutRepeat = resolveTopAdPhaseCount(effect, autoRepeatReveal = false)
      val withRepeat = resolveTopAdPhaseCount(effect, autoRepeatReveal = true)
      when (effect) {
        TopAdDisplayEffect.SHUTTER_BLINDS -> {
          assertEquals(6, withoutRepeat)
          assertEquals(6, withRepeat)
        }
        TopAdDisplayEffect.CENTER_SPLIT -> {
          assertEquals(2, withoutRepeat)
          assertEquals(2, withRepeat)
        }
        TopAdDisplayEffect.CURTAIN_REVEAL,
        TopAdDisplayEffect.SCAN_REVEAL -> {
          assertEquals(1, withoutRepeat)
          assertEquals(2, withRepeat)
        }
        else -> {
          assertEquals(1, withoutRepeat)
          assertEquals(1, withRepeat)
        }
      }
    }
  }

  @Test
  fun distributeTopAdPhaseDurationsMs_sumsExactlyAcrossDurationsAndPhases() {
    val durationsSeconds = listOf(1, 3, 5, 30, 120)
    val phaseCounts = listOf(1, 2, 6)
    durationsSeconds.forEach { seconds ->
      val totalMs = seconds * 1000L
      phaseCounts.forEach { count ->
        val distributed = distributeTopAdPhaseDurationsMs(totalMs, count)
        assertEquals(count, distributed.size)
        assertEquals(
          "Duration mismatch for ${seconds}s / $count phases",
          totalMs,
          distributed.sum(),
        )
        assertTrue(distributed.all { it > 0L })
      }
    }
  }

  @Test
  fun bannerModel_defaultsAutoRepeatRevealToFalse() {
    val banner = BannerModel(id = "b1", imageUrl = "https://example.com/a.jpg")
    assertFalse(banner.autoRepeatReveal)
    assertEquals(TopAdDisplayEffect.FADE, banner.displayEffect)
    assertEquals(5, banner.durationSeconds)
  }
}
