package com.example

import com.example.data.demo.DemoAdsProvider
import com.example.data.model.StoreCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoAdsProviderTest {

  @Test
  fun totalCountAndCategoryDistributionMatchSpec() {
    val all = DemoAdsProvider.allDemoAds()
    assertEquals(100, all.size)

    assertEquals(16, DemoAdsProvider.adsForCategory(StoreCategory.PHONES).size)
    assertEquals(14, DemoAdsProvider.adsForCategory(StoreCategory.ACCESSORIES).size)
    assertEquals(28, DemoAdsProvider.adsForCategory(StoreCategory.CLOTHING).size)
    assertEquals(15, DemoAdsProvider.adsForCategory(StoreCategory.FOOD).size)
    assertEquals(14, DemoAdsProvider.adsForCategory(StoreCategory.ELECTRONICS).size)
    assertEquals(13, DemoAdsProvider.adsForCategory(StoreCategory.RESTAURANTS).size)
    assertEquals(100, DemoAdsProvider.adsForCategory(StoreCategory.ALL).size)

    // Other categories must not receive demo ads
    assertTrue(DemoAdsProvider.adsForCategory(StoreCategory.CARS).isEmpty())
  }

  @Test
  fun clothingCategoryHasEqualSplitOf7PerSubgroup() {
    val clothing = DemoAdsProvider.adsForCategory(StoreCategory.CLOTHING)
    assertEquals(28, clothing.size)
    assertEquals(7, clothing.count { it.title.contains("بناتي") })
    assertEquals(7, clothing.count { it.title.contains("ولادي") })
    assertEquals(7, clothing.count { it.title.contains("نسائي") })
    assertEquals(7, clothing.count { it.title.contains("رجالي") })
  }

  @Test
  fun everyDemoAdMatchesRequiredFieldsAndHasValidGallery() {
    val all = DemoAdsProvider.allDemoAds()
    val ids = all.map { it.id }.toSet()
    assertEquals("All 100 demo IDs must be unique", 100, ids.size)

    val expectedIds = (1..100).map { "demo_%03d".format(it) }.toSet()
    assertEquals(expectedIds, ids)

    all.forEach { ad ->
      assertTrue("${ad.id} userId must start with demo_", ad.userId.startsWith("demo_seller_harib_"))
      assertEquals("${ad.id} profileId should match userId", ad.userId, ad.profileId)
      assertTrue("${ad.id} title must include (تجريبي)", ad.title.contains("(تجريبي)"))
      assertTrue("${ad.id} sellerName must include (تجريبي)", ad.sellerName.contains("(تجريبي)"))
      assertTrue(
        "${ad.id} description must mention مأرب - حريب",
        ad.description.orEmpty().contains("مأرب - حريب"),
      )
      assertTrue("${ad.id} price must be > 0", ad.price > 0.0)
      assertEquals("${ad.id} contactMethod", "whatsapp", ad.contactMethod)
      assertEquals("${ad.id} whatsappNumber", "967770000000", ad.whatsappNumber)
      assertTrue("${ad.id} must have 3..4 gallery images", ad.imageUrls.size in 3..4)
      assertEquals(
        "${ad.id} gallery images must be distinct",
        ad.imageUrls.size,
        ad.imageUrls.toSet().size,
      )
      assertTrue(
        "${ad.id} all images must be https://",
        ad.imageUrls.all { it.startsWith("https://") },
      )
      assertEquals("${ad.id} imageUrl must equal imageUrls.first()", ad.imageUrls.first(), ad.imageUrl)
      assertEquals("${ad.id} gallery accessor size", ad.imageUrls.size, ad.gallery.size)
    }
  }
}
