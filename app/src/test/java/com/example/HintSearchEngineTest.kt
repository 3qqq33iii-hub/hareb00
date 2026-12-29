package com.example

import com.example.ui.components.ArabicSearchNormalizer
import com.example.ui.components.SearchHintEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HintSearchEngineTest {

    private data class SampleAd(
        val id: String,
        val title: String,
        val category: String = "",
        val description: String? = null
    )

    @Test
    fun normalize_removesDiacriticsAndUnifiesArabicLetters() {
        assertEquals("احمد", ArabicSearchNormalizer.normalize("أَحْمَدُ"))
        assertEquals("ابراهيم", ArabicSearchNormalizer.normalize("إِبْرَاهِيم"))
        assertEquals("ايفون برو", ArabicSearchNormalizer.normalize("آيفون   بْرو"))
        assertEquals("هديه سلمي", ArabicSearchNormalizer.normalize("هَدِيَّةُ سَلْمَى"))
        assertEquals("مسوول", ArabicSearchNormalizer.normalize("مَسْؤُول"))
        assertEquals("قايد", ArabicSearchNormalizer.normalize("قَائِد"))
    }

    @Test
    fun scoreQuery_exactArabicMatchReturns1000() {
        val result = SearchHintEngine.scoreQuery(
            query = "جوال سامسونج",
            candidates = listOf("جوال سامسونج", "إلكترونيات")
        )
        assertNotNull(result)
        assertEquals(1000, result!!.first)
        assertEquals("جوال سامسونج", result.second)
    }

    @Test
    fun scoreQuery_ignoresDiacriticsAndMatchesNormalizedAlefAndTaMarbutaAndYa() {
        val diacriticResult = SearchHintEngine.scoreQuery(
            query = "سياره جديده",
            candidates = listOf("سَيَّارَةٌ جَدِيدَةٌ")
        )
        assertNotNull(diacriticResult)
        assertEquals(1000, diacriticResult!!.first)
        assertEquals("سَيَّارَةٌ جَدِيدَةٌ", diacriticResult.second)

        val alefResult = SearchHintEngine.scoreQuery(
            query = "آيفون",
            candidates = listOf("ايفون", "إيفون", "أيفون")
        )
        assertNotNull(alefResult)
        assertEquals(1000, alefResult!!.first)

        val yaResult = SearchHintEngine.scoreQuery(
            query = "مقاهي",
            candidates = listOf("مقاهى")
        )
        assertNotNull(yaResult)
        assertEquals(1000, yaResult!!.first)
    }

    @Test
    fun rankClosest_ordersExactBeforeStartsWithBeforeWordPrefixBeforeSubstringBeforeFuzzy() {
        val items = listOf(
            SampleAd("fuzzy", "جويل"),
            SampleAd("substring", "متجر لبيع الجوالات"),
            SampleAd("word_prefix", "أفضل جوالات حريب"),
            SampleAd("starts_with", "جوال ايفون 15 برو"),
            SampleAd("exact", "جوال")
        )

        val ranked = SearchHintEngine.rankClosest(
            query = "جوال",
            items = items,
            limit = 6
        ) { listOf(it.title) }

        assertEquals(
            listOf("exact", "starts_with", "word_prefix", "substring", "fuzzy"),
            ranked.map { it.item.id }
        )
        assertTrue(ranked[0].score > ranked[1].score)
        assertTrue(ranked[1].score > ranked[2].score)
        assertTrue(ranked[2].score > ranked[3].score)
        assertTrue(ranked[3].score > ranked[4].score)
    }

    @Test
    fun scoreQuery_matchesWordPrefixAndSubstring() {
        val prefix = SearchHintEngine.scoreQuery(
            query = "حريب",
            candidates = listOf("عسل حريب الأصلي")
        )
        assertNotNull(prefix)
        assertEquals(750, prefix!!.first)

        val substring = SearchHintEngine.scoreQuery(
            query = "صل",
            candidates = listOf("عسل أصلي")
        )
        assertNotNull(substring)
        assertTrue(substring!!.first in 500..600)
    }

    @Test
    fun scoreQuery_supportsMinorTyposViaLevenshteinAndRejectsUnrelatedText() {
        val typo = SearchHintEngine.scoreQuery(
            query = "سمسونج",
            candidates = listOf("سامسونج")
        )
        assertNotNull(typo)
        assertTrue(typo!!.first in 200..450)

        val unrelated = SearchHintEngine.scoreQuery(
            query = "ثلاجة منزلية",
            candidates = listOf("سيارة تويوتا")
        )
        assertNull(unrelated)
    }

    @Test
    fun rankClosest_returnsEmptyForBlankQueryOrNonPositiveLimitAndRespectsLimit() {
        val items = (1..10).map { SampleAd("$it", "جوال رقم $it", "جوالات") }

        assertTrue(
            SearchHintEngine.rankClosest("   ", items) { listOf(it.title) }.isEmpty()
        )
        assertTrue(
            SearchHintEngine.rankClosest("جوال", items, limit = 0) { listOf(it.title) }.isEmpty()
        )
        val limited = SearchHintEngine.rankClosest("جوال", items, limit = 3) { listOf(it.title) }
        assertEquals(3, limited.size)
    }
}
