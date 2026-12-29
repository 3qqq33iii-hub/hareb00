package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp

enum class StoreCategory(val title: String) {
  ALL("الكل"),
  FOOD("مواد غذائية"),
  CLOTHING("ملابس"),
  BEAUTY("عطور وتجميل"),
  ACCESSORIES("إكسسوارات"),
  PHONES("جوالات"),
  HOMEWARE("أواني منزلية"),
  FURNISHINGS("مفروشات"),
  HOME_APPLIANCES("أجهزة منزلية"),
  ELECTRONICS("إلكترونيات"),
  BOOKS("مكتبة"),
  TOYS("ألعاب"),
  RESTAURANTS("مطاعم"),
  LIVESTOCK("المواشي"),
  MEAT("اللحوم"),
  VEGETABLES("الخضروات"),
  ELECTRICITY("الكهرباء"),
  PLUMBING("السباكة"),
  CRAFTS("حرف وصناعة"),
  CARS("السيارات"),
  EQUIPMENT("المعدات"),
  OTHER("أخرى");

  companion object {
    val publishableCategories: List<StoreCategory>
      get() = entries.filterNot { it == ALL }

    fun fromCategoryTitle(raw: String?): StoreCategory? {
      val clean = raw?.trim().orEmpty()
      if (clean.isEmpty()) return null
      return entries.firstOrNull { it.title == clean } ?: when (clean) {
        "كهرباء وسباكة" -> ELECTRICITY
        "سيارات ومعدات" -> CARS
        else -> null
      }
    }
  }
}

data class AppDisplaySettings(
  val marqueeText: String = "مرحباً بكم في متجر حريب",
  val marqueeFontSize: Float = 14f,
  val marqueeTextColor: String = "#FFFFFF",
  val marqueeBackgroundColor: String = "#1B4D46",
  val marqueeBorderColor: String = "#D4AF37",
  val marqueeBorderWidth: Float = 0f,
  val marqueeSpeed: Float = 60f,
  val headerBackgroundColor: String = "#F7F1E3",
  val headerBackgroundImageUrl: String? = null,
  val adCardBackgroundColor: String = "#1B4D46",
  val adCardBorderEnabled: Boolean = false,
  val adCardBorderColor: String = "#39FF14",
  val adCardBorderWidth: Float = 2.5f,
  val adCardDoubleBorderEnabled: Boolean = false,
  val adCardInnerBorderColor: String = "#00E5FF",
  val adCardInnerBorderWidth: Float = 2f,
)

data class CategoryFrameSetting(
  val categoryKey: String,
  val imageUrl: String?,
  val backgroundColor: String = "#FFF1D1",
  val frameWidthDp: Int = 174,
  val frameHeightDp: Int = 136,
  val textColor: String = "#2E3A45",
  val textSizeSp: Int = 14,
  val textShadowColor: String = "#000000",
  val textShadowSize: Float = 4f,
)

fun resolveCategoryFrameSetting(
  category: StoreCategory,
  frameSettings: List<CategoryFrameSetting>,
): CategoryFrameSetting? {
  // Matjar Harib uses a single unified frame design across all categories (GLOBAL/ALL).
  // Legacy per-category rows in the database are intentionally ignored to ensure visual consistency.
  return frameSettings.firstOrNull { it.categoryKey == "GLOBAL" }
    ?: frameSettings.firstOrNull { it.categoryKey == "ALL" }
}

data class CategoryIconModel(
  val categoryKey: String = "",
  val imageUrl: String = "",
)

@Keep
data class AdModel(
  val id: String = "",
  val userId: String = "",
  val profileId: String = "",
  val title: String = "",
  val price: Double = 0.0,
  val category: String = "",
  val sellerName: String = "",
  val whatsappNumber: String = "",
  val imageUrl: String = "",
  val imageUrls: List<String> = emptyList(),
  val size: String? = null,
  val color: String? = null,
  val description: String? = null,
  val contactMethod: String = "whatsapp",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  val gallery: List<String>
    get() = imageUrls.ifEmpty { listOf(imageUrl).filter { it.isNotBlank() } }

  val formattedPrice: String
    get() {
      val cleanPrice =
        if (price % 1.0 == 0.0) price.toLong().toString() else price.toString()
      return "$cleanPrice ريال"
    }

  fun isOwnedBy(currentUserId: String?, currentProfileId: String? = null): Boolean {
    val normalizedUid = currentUserId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    val normalizedPid = currentProfileId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    val adUid = userId.trim().takeIf { it.isNotBlank() && it != "null" }
    val adPid = profileId.trim().takeIf { it.isNotBlank() && it != "null" }
    if (normalizedUid != null && (adUid == normalizedUid || adPid == normalizedUid)) return true
    if (normalizedPid != null && (adPid == normalizedPid || adUid == normalizedPid)) return true
    return false
  }
}

@Keep
data class ChatMessage(
  val id: String = "",
  val adId: String = "",
  val senderId: String = "",
  val recipientId: String = "",
  val participants: List<String> = emptyList(),
  val body: String = "",
  val senderName: String = "مستخدم",
  val read: Boolean = false,
  val createdAt: Timestamp? = null,
  val readAt: Timestamp? = null,
)

enum class TopAdDisplayEffect(
  val key: String,
  val label: String,
  val description: String,
) {
  ANIMATED_MEDIA(
    key = "animated_media",
    label = "صورة متحركة (GIF / WebP)",
    description = "عرض صور GIF أو WebP المتحركة مباشرة بكامل المساحة",
  ),
  FADE(
    key = "fade",
    label = "المتلاشي",
    description = "انتقال وظهور متلاشي ناعم للبطاقة الإعلانية",
  ),
  ROTATE(
    key = "rotate",
    label = "الدوار",
    description = "حركة دخول دوّارة تستقر لتملأ المساحة بالكامل",
  ),
  PULSE(
    key = "pulse",
    label = "النابض",
    description = "تأثير نبض مستمر يجذب الانتباه داخل المساحة",
  ),
  FOUR_QUADRANTS(
    key = "quadrants",
    label = "أربعة أقسام تتجمع وتكبر",
    description = "أربعة أجزاء صغيرة تتجمع وتكبر حتى تملأ المساحة وتكوّن صورة كاملة",
  ),
  KEN_BURNS(
    key = "ken_burns",
    label = "زوم سينمائي",
    description = "تقريب هادئ وتنقل لطيف داخل حدود الصورة طوال مدة العرض",
  ),
  GLASS_SHINE(
    key = "glass_shine",
    label = "وميض زجاجي",
    description = "بريق زجاجي مائل يعبر فوق الصورة بنعومة دون حجب المحتوى",
  ),
  CURTAIN_REVEAL(
    key = "curtain_reveal",
    label = "ستارة كشف",
    description = "كشف تدريجي للصورة كستارة تنسحب إلى خارج الإطار",
  ),
  SCAN_REVEAL(
    key = "scan_reveal",
    label = "مسح ضوئي",
    description = "خط ضوئي ذهبي يمسح الصورة ليكشفها كاملة داخل الإطار",
  ),
  PERSPECTIVE_FOLD(
    key = "perspective_fold",
    label = "طي ثلاثي الأبعاد",
    description = "دخول بطاقة بزاوية ثلاثية الأبعاد تستقر مسطحة بوضوح تام",
  ),
  SHUTTER_BLINDS(
    key = "shutter_blinds",
    label = "شرائح ضوئية",
    description = "ست شرائح أفقية تُفتح تباعاً لتكشف الصورة الأصلية كاملة",
  ),
  CENTER_SPLIT(
    key = "center_split",
    label = "تقسيم من المنتصف",
    description = "انفراج نصفي الصورة من المنتصف نحو الخارج على مرحلتين",
  );

  val supportsAutoRepeatReveal: Boolean
    get() = this == CURTAIN_REVEAL || this == SCAN_REVEAL

  val requiredPhaseCount: Int
    get() = when (this) {
      SHUTTER_BLINDS -> 6
      CENTER_SPLIT -> 2
      else -> 1
    }

  companion object {
    fun fromKey(raw: String?): TopAdDisplayEffect =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: FADE
  }
}

fun resolveTopAdPhaseCount(
  effect: TopAdDisplayEffect,
  autoRepeatReveal: Boolean = false,
): Int = when (effect) {
  TopAdDisplayEffect.SHUTTER_BLINDS -> 6
  TopAdDisplayEffect.CENTER_SPLIT -> 2
  TopAdDisplayEffect.CURTAIN_REVEAL,
  TopAdDisplayEffect.SCAN_REVEAL -> if (autoRepeatReveal) 2 else 1
  else -> 1
}

fun distributeTopAdPhaseDurationsMs(
  totalDurationMs: Long,
  phaseCount: Int,
): List<Long> {
  val safeCount = phaseCount.coerceAtLeast(1)
  val safeTotal = totalDurationMs.coerceAtLeast(1L)
  val base = safeTotal / safeCount
  val remainder = safeTotal % safeCount
  return List(safeCount) { index ->
    base + if (index < remainder) 1L else 0L
  }
}

data class TopAdsSettings(
  val isVisible: Boolean = true,
)

@Keep
data class BannerModel(
  val id: String = "",
  val imageUrl: String = "",
  val title: String? = null,
  val linkUrl: String? = null,
  val durationSeconds: Int = 5,
  val displayEffect: TopAdDisplayEffect = TopAdDisplayEffect.FADE,
  val sortOrder: Long = 0L,
  val isActive: Boolean = true,
  val autoRepeatReveal: Boolean = false,
) {
  val effectiveDurationMillis: Long
    get() = durationSeconds.coerceIn(1, 120) * 1000L
}

fun normalizeExternalAdUrl(raw: String?): String? {
  val clean = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) } ?: return null
  if (clean.length > 1000) return null
  if (clean.any { it.isISOControl() || it.isWhitespace() }) return null
  val lower = clean.lowercase()
  if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") || lower.startsWith("content:")) {
    return null
  }
  val hasScheme = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.*").matches(clean)
  if (hasScheme) {
    val scheme = clean.substringBefore(':').lowercase()
    if (scheme !in setOf("http", "https", "whatsapp", "tel", "mailto", "geo")) {
      return null
    }
    if (scheme == "http" || scheme == "https") {
      val afterScheme = clean.substringAfter("://", missingDelimiterValue = "")
      val host = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
      if (host.isBlank() || host.contains('@') || !host.contains('.') && !host.equals("localhost", ignoreCase = true)) {
        return null
      }
    }
    return clean
  }
  val withoutLeadingSlashes = clean.trimStart('/')
  if (withoutLeadingSlashes.isBlank()) return null
  val host = withoutLeadingSlashes.substringBefore('/').substringBefore('?').substringBefore('#')
  if (host.isBlank() || !host.contains('.')) return null
  return "https://$withoutLeadingSlashes".take(1000)
}

fun nextTopAdIndex(currentIndex: Int, totalCount: Int): Int {
  if (totalCount <= 0) return 0
  return (currentIndex.coerceAtLeast(0) + 1) % totalCount
}

data class StoreStatusModel(
  val id: String = "",
  val userId: String = "",
  val authorName: String = "معلن",
  val caption: String = "",
  val imageUrl: String? = null,
  val backgroundColor: String = "#1B4D46",
  val createdAt: String = "",
  val expiresAt: String = "",
  val viewsCount: Int = 0,
  val isSeen: Boolean = false,
)

data class SupportMessageModel(
  val id: String = "",
  val senderName: String = "",
  val phoneOrEmail: String = "",
  val message: String = "",
  val userId: String? = null,
  val isRead: Boolean = false,
  val adminReply: String? = null,
  val createdAt: String = "",
  val repliedAt: String? = null,
)


