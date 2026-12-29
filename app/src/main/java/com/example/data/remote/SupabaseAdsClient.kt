package com.example.data.remote

import android.net.Uri
import android.util.Log
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.AnalyticsAggregator
import com.example.data.model.AppClickEventType
import com.example.data.model.AppDisplaySettings
import com.example.data.model.LocalClickSnapshot
import com.example.data.model.RawClickEventRecord
import com.example.data.model.UserProfile
import com.example.data.model.ChatMessage
import com.example.data.model.BannerModel
import com.example.data.model.AdModel
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.CategoryIconModel
import com.example.data.model.PINNED_ADS_SETTINGS_ID
import com.example.data.model.PinnedAdsCodec
import com.example.data.model.StaffPermissionKey
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.StoreCategory
import com.example.data.model.StoreStatusModel
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportMessageModel
import com.example.data.model.TopAdDisplayEffect
import com.example.data.model.TopAdsSettings
import com.example.data.model.normalizeExternalAdUrl
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Date
import java.util.UUID

/**
 * Ads and ad images live in Supabase. Firebase remains the identity provider.
 * The Firebase ID token is sent as the Supabase bearer token; never put a
 * Supabase service-role key in this Android application.
 */
internal class SupabaseHttpException(
  val httpCode: Int,
  val errorCode: String?,
  val detail: String,
  message: String = "Supabase HTTP $httpCode: ${detail.ifBlank { "طلب غير ناجح" }}",
) : IOException(message)

internal fun isMissingTableError(error: Throwable, extraMissingColumnCodes: Set<String> = emptySet()): Boolean {
  if (error is SupabaseHttpException) {
    if (error.httpCode == 401 || error.httpCode == 403) return false
    val code = error.errorCode?.trim()?.uppercase().orEmpty()
    if (code == "42501") return false
    if (code == "PGRST205" || code == "42P01" || (code.isNotEmpty() && code in extraMissingColumnCodes)) {
      return true
    }
    return error.httpCode == 404
  }
  val msg = error.message.orEmpty()
  if (msg.contains("HTTP 401") || msg.contains("HTTP 403") || msg.contains("permission denied", ignoreCase = true) || msg.contains("42501")) {
    return false
  }
  return msg.contains("HTTP 404") ||
    msg.contains("PGRST205") ||
    msg.contains("42P01") ||
    extraMissingColumnCodes.any { msg.contains(it, ignoreCase = true) }
}

internal fun isMissingTopAdsSettingsTableError(error: Throwable): Boolean =
  isMissingTableError(error)

internal fun isMissingColumnError(error: Throwable, columnHints: Set<String> = emptySet()): Boolean {
  if (error is SupabaseHttpException) {
    if (error.httpCode == 401 || error.httpCode == 403) return false
    val code = error.errorCode?.trim()?.uppercase().orEmpty()
    if (code == "42501") return false
    return code == "42703" || code == "PGRST204"
  }
  val msg = error.message.orEmpty()
  if (msg.contains("HTTP 401") || msg.contains("HTTP 403") || msg.contains("permission denied", ignoreCase = true) || msg.contains("42501")) {
    return false
  }
  return msg.contains("42703") ||
    msg.contains("PGRST204") ||
    (columnHints.any { msg.contains(it, ignoreCase = true) } && msg.contains("does not exist", ignoreCase = true))
}

data class AppStaffMember(
  val email: String,
  val role: String,
  val active: Boolean,
)

data class UserModerationStatus(
  val isRestricted: Boolean = false,
  val restrictPosting: Boolean = false,
  val restrictMessaging: Boolean = false,
  val isDeleted: Boolean = false,
  val profileExists: Boolean = true,
)

data class UserDeletionOutcome(
  val firebaseAuthDeleted: Boolean,
  val softBlockedFallback: Boolean,
  val detailMessage: String? = null,
  val fallbackReason: String? = null,
)

data class RegisteredUserProfile(
  val id: String,
  val firebaseUid: String,
  val fullName: String,
  val email: String,
  val phone: String,
  val createdAt: String,
  val staffRole: String? = null,
  val isRestricted: Boolean = false,
  val restrictPosting: Boolean = false,
  val restrictMessaging: Boolean = false,
  val verifiedBadge: Boolean = false,
)

internal object SupabaseAdsClient {
  private const val BASE_URL = "https://niitdwgaeqnlgutnpxda.supabase.co"
  private const val PUBLISHABLE_KEY = "sb_publishable_nM7w2TrKcOCNwpS6RWQg3Q_asOIZObN"
  private const val BUCKET = "ads-images"
  private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024

  suspend fun fetchAppDisplaySettings(user: FirebaseUser?): AppDisplaySettings {
    val rows = JSONArray(
      request(
        "GET",
        "/rest/v1/app_display_settings?select=id,marquee_text,marquee_font_size,marquee_text_color,marquee_background_color,marquee_border_color,marquee_border_width,marquee_speed,header_background_color,header_background_image_url,ad_card_background_color,ad_card_border_enabled,ad_card_border_color,ad_card_border_width,ad_card_double_border_enabled,ad_card_inner_border_color,ad_card_inner_border_width,updated_at&id=eq.global",
        firebaseToken(user),
      )
    )
    if (rows.length() == 0) return AppDisplaySettings()
    val row = rows.getJSONObject(0)
    fun safeHex(key: String, fallback: String): String =
      row.optString(key).takeIf { it.isNotBlank() && it != "null" } ?: fallback
    fun safeFloat(key: String, fallback: Double): Float {
      val v = row.optDouble(key, fallback)
      return (if (v.isNaN()) fallback else v).toFloat()
    }
    return AppDisplaySettings(
      marqueeText = safeHex("marquee_text", "مرحباً بكم في متجر حريب"),
      marqueeFontSize = safeFloat("marquee_font_size", 14.0),
      marqueeTextColor = safeHex("marquee_text_color", "#FFFFFF"),
      marqueeBackgroundColor = safeHex("marquee_background_color", "#1B4D46"),
      marqueeBorderColor = safeHex("marquee_border_color", "#D4AF37"),
      marqueeBorderWidth = safeFloat("marquee_border_width", 0.0),
      marqueeSpeed = safeFloat("marquee_speed", 60.0),
      headerBackgroundColor = safeHex("header_background_color", "#F7F1E3"),
      headerBackgroundImageUrl = row.optString("header_background_image_url").takeIf { it.isNotBlank() && it != "null" },
      adCardBackgroundColor = safeHex("ad_card_background_color", "#1B4D46"),
      adCardBorderEnabled = row.optBoolean("ad_card_border_enabled", false),
      adCardBorderColor = safeHex("ad_card_border_color", "#39FF14"),
      adCardBorderWidth = safeFloat("ad_card_border_width", 2.5).coerceIn(0f, 12f),
      adCardDoubleBorderEnabled = row.optBoolean("ad_card_double_border_enabled", false),
      adCardInnerBorderColor = safeHex("ad_card_inner_border_color", "#00E5FF"),
      adCardInnerBorderWidth = safeFloat("ad_card_inner_border_width", 2.0).coerceIn(0f, 12f),
    )
  }

  suspend fun fetchStaffPermissionsConfig(user: FirebaseUser?): StaffPermissionsConfig {
    val rows = JSONArray(
      request(
        "GET",
        "/rest/v1/app_display_settings?select=marquee_text&id=eq.staff_permissions",
        firebaseToken(user),
      )
    )
    if (rows.length() == 0) return StaffPermissionsConfig()
    val raw = rows.getJSONObject(0).optString("marquee_text").takeIf { it.isNotBlank() && it != "null" }
    return StaffPermissionsConfig.fromJsonString(raw)
  }

  internal fun buildStaffPermissionsPayload(config: StaffPermissionsConfig): JSONObject =
    JSONObject()
      .put("id", "staff_permissions")
      .put("marquee_text", config.toJsonString())

  suspend fun saveStaffPermissionsConfig(user: FirebaseUser?, config: StaffPermissionsConfig) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الأدمن")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الأدمن")
    require(fetchCurrentStaffRole(signedIn) == "admin") { "تحديد صلاحيات الإداريين متاح للأدمن العام فقط" }
    val payload = buildStaffPermissionsPayload(config)
    request(
      "POST",
      "/rest/v1/app_display_settings?on_conflict=id",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      "resolution=merge-duplicates,return=minimal",
    )
  }

  const val SUPPORT_WHATSAPP_SETTINGS_ID = "support_whatsapp"

  suspend fun fetchSupportWhatsAppNumber(user: FirebaseUser?): String {
    val rows = JSONArray(
      request(
        "GET",
        "/rest/v1/app_display_settings?select=marquee_text&id=eq.$SUPPORT_WHATSAPP_SETTINGS_ID",
        firebaseToken(user),
      )
    )
    if (rows.length() == 0) return ""
    val raw = rows.getJSONObject(0).optString("marquee_text")
      .takeIf { it.isNotBlank() && it != "null" }
      .orEmpty()
    val normalized = com.example.data.model.SupportChatCodec.normalizeWhatsAppDigits(raw)
    return if (normalized.length in 8..15) normalized else ""
  }

  internal fun buildSupportWhatsAppPayload(normalizedDigits: String): JSONObject =
    JSONObject()
      .put("id", SUPPORT_WHATSAPP_SETTINGS_ID)
      .put("marquee_text", normalizedDigits)

  suspend fun saveSupportWhatsAppNumber(user: FirebaseUser?, rawPhone: String): String {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الأدمن")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الأدمن")
    require(fetchCurrentStaffRole(signedIn, forceRefreshToken = true) == "admin") {
      "تحديد رقم الدعم والتواصل متاح للأدمن العام فقط"
    }
    val normalized = com.example.data.model.SupportChatCodec.normalizeWhatsAppDigits(rawPhone)
    require(normalized.length in 8..15) {
      "يرجى إدخال رقم واتساب صحيح (مثال: 967771234567 أو 771234567)"
    }
    val payload = buildSupportWhatsAppPayload(normalized)
    request(
      "POST",
      "/rest/v1/app_display_settings?on_conflict=id",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      "resolution=merge-duplicates,return=minimal",
    )
    return normalized
  }

  suspend fun fetchPinnedAdIds(user: FirebaseUser?): List<String> {
    val rows = JSONArray(
      request(
        "GET",
        "/rest/v1/app_display_settings?select=marquee_text&id=eq.$PINNED_ADS_SETTINGS_ID",
        firebaseToken(user),
      )
    )
    if (rows.length() == 0) return emptyList()
    val raw = rows.getJSONObject(0).optString("marquee_text")
      .takeIf { it.isNotBlank() && it != "null" }
    return PinnedAdsCodec.parsePinnedIds(raw)
  }

  internal fun buildPinnedAdsPayload(pinnedIds: List<String>): JSONObject =
    JSONObject()
      .put("id", PINNED_ADS_SETTINGS_ID)
      .put("marquee_text", PinnedAdsCodec.encodePinnedIds(pinnedIds))

  suspend fun savePinnedAdIds(user: FirebaseUser?, pinnedIds: List<String>): List<String> {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الأدمن")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الأدمن")
    require(fetchCurrentStaffRole(signedIn, forceRefreshToken = true) == "admin") {
      "تثبيت البطاقات الإعلانية في الأعلى متاح للأدمن العام فقط"
    }
    val cleanIds = PinnedAdsCodec.normalizeIds(pinnedIds)
    val payload = buildPinnedAdsPayload(cleanIds)
    request(
      "POST",
      "/rest/v1/app_display_settings?on_conflict=id",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      "resolution=merge-duplicates,return=minimal",
    )
    return cleanIds
  }

  const val SMART_BROWSE_3D_SETTINGS_ID = "smart_browse_3d"

  internal fun parseSmartBrowse3dEnabled(raw: String?): Boolean {
    val clean = raw?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "null" } ?: return true
    return when (clean) {
      "false", "0", "off", "disabled" -> false
      else -> true
    }
  }

  internal fun buildSmartBrowse3dPayload(enabled: Boolean): JSONObject =
    JSONObject()
      .put("id", SMART_BROWSE_3D_SETTINGS_ID)
      .put("marquee_text", if (enabled) "true" else "false")

  suspend fun fetchSmartBrowse3dEnabled(user: FirebaseUser?): Boolean {
    val rows = JSONArray(
      request(
        "GET",
        "/rest/v1/app_display_settings?select=marquee_text&id=eq.$SMART_BROWSE_3D_SETTINGS_ID",
        firebaseToken(user),
      )
    )
    if (rows.length() == 0) return true
    val raw = rows.getJSONObject(0).optString("marquee_text")
    return parseSmartBrowse3dEnabled(raw)
  }

  suspend fun saveSmartBrowse3dEnabled(user: FirebaseUser?, enabled: Boolean): Boolean {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الأدمن")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الأدمن")
    require(fetchCurrentStaffRole(signedIn, forceRefreshToken = true) == "admin") {
      "تغيير حالة مشاهدة التصفح الذكي متاح للأدمن العام فقط"
    }
    val payload = buildSmartBrowse3dPayload(enabled)
    request(
      "POST",
      "/rest/v1/app_display_settings?on_conflict=id",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      "resolution=merge-duplicates,return=minimal",
    )
    return enabled
  }

  private suspend fun hasStaffPermission(user: FirebaseUser, key: StaffPermissionKey): Boolean {
    val role = fetchCurrentStaffRole(user) ?: return false
    if (role == "admin") return true
    if (role !in setOf("supervisor", "monitor", "assistant")) return false
    val config = runCatching { fetchStaffPermissionsConfig(user) }.getOrDefault(StaffPermissionsConfig())
    return config.hasRolePermission(role, key)
  }

  private suspend fun requireStaffPermission(
    user: FirebaseUser,
    key: StaffPermissionKey,
    errorMessage: String,
  ) {
    require(hasStaffPermission(user, key)) { errorMessage }
  }

  internal fun buildAppDisplaySettingsPayload(settings: AppDisplaySettings): JSONObject {
    fun cleanColor(value: String): String {
      val color = value.trim().uppercase()
      require(color.matches(Regex("^#[0-9A-F]{6}$"))) { "استخدم صيغة اللون #RRGGBB" }
      return color
    }
    require(settings.marqueeText.length <= 500) { "نص الشريط طويل جداً" }
    require(settings.marqueeFontSize in 8f..48f) { "حجم الخط يجب أن يكون بين 8 و48" }
    require(settings.marqueeBorderWidth in 0f..12f) { "سماكة الإطار يجب أن تكون بين 0 و12" }
    require(settings.marqueeSpeed in 20f..180f) { "سرعة الشريط يجب أن تكون بين 20 و180" }
    require(settings.adCardBorderWidth in 0f..12f) { "سماكة الإطار الخارجي للبطاقة يجب أن تكون بين 0 و12" }
    require(settings.adCardInnerBorderWidth in 0f..12f) { "سماكة الإطار الداخلي للبطاقة يجب أن تكون بين 0 و12" }
    return JSONObject()
      .put("id", "global")
      .put("marquee_text", settings.marqueeText.trim())
      .put("marquee_font_size", settings.marqueeFontSize.toDouble())
      .put("marquee_text_color", cleanColor(settings.marqueeTextColor))
      .put("marquee_background_color", cleanColor(settings.marqueeBackgroundColor))
      .put("marquee_border_color", cleanColor(settings.marqueeBorderColor))
      .put("marquee_border_width", settings.marqueeBorderWidth.toDouble())
      .put("marquee_speed", settings.marqueeSpeed.toDouble())
      .put("header_background_color", cleanColor(settings.headerBackgroundColor))
      .put("header_background_image_url", settings.headerBackgroundImageUrl?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
      .put("ad_card_background_color", cleanColor(settings.adCardBackgroundColor))
      .put("ad_card_border_enabled", settings.adCardBorderEnabled)
      .put("ad_card_border_color", cleanColor(settings.adCardBorderColor))
      .put("ad_card_border_width", settings.adCardBorderWidth.toDouble())
      .put("ad_card_double_border_enabled", settings.adCardDoubleBorderEnabled)
      .put("ad_card_inner_border_color", cleanColor(settings.adCardInnerBorderColor))
      .put("ad_card_inner_border_width", settings.adCardInnerBorderWidth.toDouble())
  }

  suspend fun saveAppDisplaySettings(user: FirebaseUser?, settings: AppDisplaySettings) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val payload = buildAppDisplaySettingsPayload(settings)
    request("POST", "/rest/v1/app_display_settings?on_conflict=id", token,
      payload.toString().toByteArray(Charsets.UTF_8), "application/json",
      "resolution=merge-duplicates,return=minimal")
  }

  internal fun buildHeaderBackgroundPayload(cleanColor: String, imageUrl: String?): JSONObject =
    JSONObject()
      .put("id", "global")
      .put("header_background_color", cleanColor)
      .put("header_background_image_url", imageUrl ?: JSONObject.NULL)

  suspend fun saveHeaderBackground(
    user: FirebaseUser?,
    imageBytes: ByteArray?,
    headerBackgroundColor: String,
    removeImage: Boolean = false,
  ) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val cleanColor = headerBackgroundColor.trim().uppercase()
    require(cleanColor.matches(Regex("^#[0-9A-F]{6}$"))) { "استخدم صيغة اللون #RRGGBB" }

    val existingRows = JSONArray(
      request(
        "GET",
        "/rest/v1/app_display_settings?select=header_background_image_url&id=eq.global",
        token,
      )
    )
    val oldImageUrl = if (existingRows.length() > 0) {
      existingRows.getJSONObject(0).optString("header_background_image_url")
        .takeIf { it.isNotBlank() && it != "null" }
    } else null
    var imageUrl = oldImageUrl

    var uploadedPath: String? = null
    try {
      if (imageBytes != null) {
        require(imageBytes.isNotEmpty() && imageBytes.size <= 8 * 1024 * 1024) {
          "حجم صورة الترويسة بعد التنسيق يجب ألا يتجاوز 8 ميغابايت"
        }
        val fileName = "header-${UUID.randomUUID()}.jpg"
        uploadedPath = "header-backgrounds/$fileName"
        request(
          "POST",
          "/storage/v1/object/$BUCKET/header-backgrounds/${Uri.encode(fileName)}",
          token,
          imageBytes,
          "image/jpeg",
          extraHeaders = mapOf("x-upsert" to "false"),
        )
        imageUrl = "$BASE_URL/storage/v1/object/public/$BUCKET/header-backgrounds/${Uri.encode(fileName)}"
      } else if (removeImage) {
        imageUrl = null
      }

      val payload = buildHeaderBackgroundPayload(cleanColor, imageUrl)
      request(
        "POST",
        "/rest/v1/app_display_settings?on_conflict=id",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "resolution=merge-duplicates,return=minimal",
      )
      if (!oldImageUrl.isNullOrBlank() && oldImageUrl != imageUrl) {
        deleteStorageObjectByPublicUrl(oldImageUrl, token)
      }
    } catch (error: Exception) {
      if (uploadedPath != null) {
        runCatching {
          request(
            "DELETE",
            "/storage/v1/object/$BUCKET",
            token,
            JSONObject().put("prefixes", JSONArray().put(uploadedPath))
              .toString().toByteArray(Charsets.UTF_8),
            "application/json",
          )
        }
      }
      throw error
    }
  }

  private fun isMissingCategoryShadowColumnError(error: Throwable): Boolean {
    val msg = error.message.orEmpty()
    return msg.contains("text_shadow_color", ignoreCase = true) ||
      msg.contains("text_shadow_size", ignoreCase = true) ||
      msg.contains("42703") ||
      msg.contains("PGRST204")
  }

  suspend fun fetchCategoryFrameSettings(user: FirebaseUser?): List<CategoryFrameSetting> {
    val token = firebaseToken(user)
    val rows = try {
      JSONArray(request(
        "GET",
        "/rest/v1/category_frame_settings?select=category_key,image_url,background_color,frame_width_dp,frame_height_dp,text_color,text_size_sp,text_shadow_color,text_shadow_size",
        token,
      ))
    } catch (error: Exception) {
      if (!isMissingCategoryShadowColumnError(error)) throw error
      JSONArray(request(
        "GET",
        "/rest/v1/category_frame_settings?select=category_key,image_url,background_color,frame_width_dp,frame_height_dp,text_color,text_size_sp",
        token,
      ))
    }
    return (0 until rows.length()).map { index ->
      val row = rows.getJSONObject(index)
      val rawShadowColor = row.optString("text_shadow_color", "#000000").trim().uppercase()
      val safeShadowColor = if (rawShadowColor.matches(Regex("^#[0-9A-F]{6}$"))) rawShadowColor else "#000000"
      val rawShadowSize = if (row.has("text_shadow_size") && !row.isNull("text_shadow_size")) {
        row.optDouble("text_shadow_size", 4.0)
      } else {
        4.0
      }
      val safeShadowSize = if (rawShadowSize.isNaN() || rawShadowSize.isInfinite()) 4f else rawShadowSize.toFloat().coerceIn(0f, 20f)
      CategoryFrameSetting(
        categoryKey = row.optString("category_key"),
        imageUrl = row.optString("image_url").takeIf { it.isNotBlank() && it != "null" },
        backgroundColor = row.optString("background_color", "#FFF1D1").ifBlank { "#FFF1D1" },
        frameWidthDp = row.optInt("frame_width_dp", 174).coerceIn(100, 260),
        frameHeightDp = row.optInt("frame_height_dp", 136).coerceIn(80, 220),
        textColor = row.optString("text_color", "#2E3A45").ifBlank { "#2E3A45" },
        textSizeSp = row.optInt("text_size_sp", 14).coerceIn(10, 24),
        textShadowColor = safeShadowColor,
        textShadowSize = safeShadowSize,
      )
    }
  }

  suspend fun saveCategoryFrameSetting(
    user: FirebaseUser?,
    categoryKey: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
    frameWidthDp: Int,
    frameHeightDp: Int,
    textColor: String,
    textSizeSp: Int,
    textShadowColor: String = "#000000",
    textShadowSize: Float = 4f,
  ) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val effectiveKey = "GLOBAL"
    val cleanColor = backgroundColor.trim().uppercase()
    require(cleanColor.matches(Regex("^#[0-9A-F]{6}$"))) { "اكتب لوناً صحيحاً بصيغة #RRGGBB" }
    val cleanTextColor = textColor.trim().uppercase()
    require(cleanTextColor.matches(Regex("^#[0-9A-F]{6}$"))) { "اكتب لوناً صحيحاً لنص القسم بصيغة #RRGGBB" }
    val cleanShadowColor = textShadowColor.trim().uppercase()
    require(cleanShadowColor.matches(Regex("^#[0-9A-F]{6}$"))) { "اكتب لوناً صحيحاً لظل القسم بصيغة #RRGGBB" }
    require(frameWidthDp in 100..260) { "عرض الإطار يجب أن يكون بين 100 و260 نقطة" }
    require(frameHeightDp in 80..220) { "ارتفاع الإطار يجب أن يكون بين 80 و220 نقطة" }
    require(textSizeSp in 10..24) { "حجم خط اسم القسم يجب أن يكون بين 10 و 24 sp" }
    require(!textShadowSize.isNaN() && !textShadowSize.isInfinite() && textShadowSize in 0f..20f) {
      "حجم ظل اسم القسم يجب أن يكون بين 0 و 20"
    }

    val existingRows = JSONArray(request(
      "GET",
      "/rest/v1/category_frame_settings?select=image_url&category_key=eq.${Uri.encode(effectiveKey)}",
      token,
    ))
    val hasExistingRow = existingRows.length() > 0
    val oldImageUrl = if (hasExistingRow) {
      existingRows.getJSONObject(0).optString("image_url").takeIf { it.isNotBlank() && it != "null" }
    } else null

    var uploadedPath: String? = null
    try {
      if (imageBytes != null) {
        require(imageBytes.isNotEmpty() && imageBytes.size <= 8 * 1024 * 1024) {
          "حجم الإطار بعد المعالجة يجب ألا يتجاوز 8 ميغابايت"
        }
        val fileName = "${effectiveKey}-${UUID.randomUUID()}.png"
        uploadedPath = "category-frames/$fileName"
        request(
          "POST",
          "/storage/v1/object/$BUCKET/category-frames/${Uri.encode(fileName)}",
          token,
          imageBytes,
          "image/png",
          extraHeaders = mapOf("x-upsert" to "false"),
        )
        val imageUrl = "$BASE_URL/storage/v1/object/public/$BUCKET/category-frames/${Uri.encode(fileName)}"
        val payload = buildCategoryFramePayload(
          categoryKey = effectiveKey,
          includeImageUrl = true,
          imageUrl = imageUrl,
          cleanColor = cleanColor,
          frameWidthDp = frameWidthDp,
          frameHeightDp = frameHeightDp,
          cleanTextColor = cleanTextColor,
          textSizeSp = textSizeSp,
          cleanShadowColor = cleanShadowColor,
          textShadowSize = textShadowSize,
        )
        request(
          "POST",
          "/rest/v1/category_frame_settings?on_conflict=category_key",
          token,
          payload.toString().toByteArray(Charsets.UTF_8),
          "application/json",
          "resolution=merge-duplicates,return=minimal",
        )
        if (!oldImageUrl.isNullOrBlank() && oldImageUrl != imageUrl) {
          deleteStorageObjectByPublicUrl(oldImageUrl, token)
        }
      } else if (hasExistingRow) {
        val patchPayload = buildCategoryFramePayload(
          categoryKey = null,
          includeImageUrl = false,
          imageUrl = null,
          cleanColor = cleanColor,
          frameWidthDp = frameWidthDp,
          frameHeightDp = frameHeightDp,
          cleanTextColor = cleanTextColor,
          textSizeSp = textSizeSp,
          cleanShadowColor = cleanShadowColor,
          textShadowSize = textShadowSize,
        )
        request(
          "PATCH",
          "/rest/v1/category_frame_settings?category_key=eq.${Uri.encode(effectiveKey)}",
          token,
          patchPayload.toString().toByteArray(Charsets.UTF_8),
          "application/json",
          "return=minimal",
        )
      } else {
        val payload = buildCategoryFramePayload(
          categoryKey = effectiveKey,
          includeImageUrl = true,
          imageUrl = null,
          cleanColor = cleanColor,
          frameWidthDp = frameWidthDp,
          frameHeightDp = frameHeightDp,
          cleanTextColor = cleanTextColor,
          textSizeSp = textSizeSp,
          cleanShadowColor = cleanShadowColor,
          textShadowSize = textShadowSize,
        )
        request(
          "POST",
          "/rest/v1/category_frame_settings?on_conflict=category_key",
          token,
          payload.toString().toByteArray(Charsets.UTF_8),
          "application/json",
          "resolution=merge-duplicates,return=minimal",
        )
      }
    } catch (error: Exception) {
      if (uploadedPath != null) {
        runCatching {
          request(
            "DELETE",
            "/storage/v1/object/$BUCKET",
            token,
            JSONObject().put("prefixes", JSONArray().put(uploadedPath))
              .toString().toByteArray(Charsets.UTF_8),
            "application/json",
          )
        }
      }
      if (isMissingCategoryShadowColumnError(error)) {
        throw IllegalStateException("يلزم تطبيق الترحيل 20261221155426_add_category_text_shadow.sql على قاعدة البيانات لحفظ إعدادات ظل أسماء الأقسام")
      }
      throw error
    }
  }

  internal fun buildCategoryFramePayload(
    categoryKey: String?,
    includeImageUrl: Boolean,
    imageUrl: String?,
    cleanColor: String,
    frameWidthDp: Int,
    frameHeightDp: Int,
    cleanTextColor: String,
    textSizeSp: Int,
    cleanShadowColor: String,
    textShadowSize: Float,
  ): JSONObject {
    val payload = JSONObject()
    if (categoryKey != null) {
      payload.put("category_key", categoryKey)
    }
    if (includeImageUrl) {
      payload.put("image_url", imageUrl ?: JSONObject.NULL)
    }
    return payload
      .put("background_color", cleanColor)
      .put("frame_width_dp", frameWidthDp)
      .put("frame_height_dp", frameHeightDp)
      .put("text_color", cleanTextColor)
      .put("text_size_sp", textSizeSp)
      .put("text_shadow_color", cleanShadowColor)
      .put("text_shadow_size", textShadowSize.toDouble())
  }

  internal fun buildResetCategoryFrameBasePayload(): JSONObject =
    JSONObject()
      .put("category_key", "GLOBAL")
      .put("image_url", JSONObject.NULL)
      .put("background_color", "#FFF1D1")
      .put("frame_width_dp", 174)
      .put("frame_height_dp", 136)
      .put("text_color", "#2E3A45")
      .put("text_size_sp", 14)

  suspend fun resetCategoryFrameSetting(user: FirebaseUser?, categoryKey: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val effectiveKey = "GLOBAL"

    val existingRows = runCatching {
      JSONArray(
        request(
          "GET",
          "/rest/v1/category_frame_settings?select=image_url&category_key=eq.${Uri.encode(effectiveKey)}",
          token,
        )
      )
    }.getOrNull()
    val oldImageUrl = if (existingRows != null && existingRows.length() > 0) {
      existingRows.getJSONObject(0).optString("image_url").takeIf { it.isNotBlank() && it != "null" }
    } else null

    val basePayload = buildResetCategoryFrameBasePayload()
    val fullPayload = JSONObject(basePayload.toString())
      .put("text_shadow_color", "#000000")
      .put("text_shadow_size", 4.0)
    try {
      request(
        "POST",
        "/rest/v1/category_frame_settings?on_conflict=category_key",
        token,
        fullPayload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "resolution=merge-duplicates,return=minimal",
      )
    } catch (error: Exception) {
      if (!isMissingCategoryShadowColumnError(error)) throw error
      request(
        "POST",
        "/rest/v1/category_frame_settings?on_conflict=category_key",
        token,
        basePayload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "resolution=merge-duplicates,return=minimal",
      )
    }
    deleteStorageObjectByPublicUrl(oldImageUrl, token)
  }

  suspend fun fetchCategoryIcons(user: FirebaseUser?): List<CategoryIconModel> {
    val token = firebaseToken(user)
    val raw = request("GET", "/rest/v1/category_icons?select=category_key,image_url", token)
    val rows = JSONArray(raw)
    return (0 until rows.length()).map { i ->
      val r = rows.getJSONObject(i)
      CategoryIconModel(
        categoryKey = r.optString("category_key"),
        imageUrl = r.optString("image_url"),
      )
    }
  }

  suspend fun saveCategoryIcon(
    user: FirebaseUser?,
    categoryKey: String,
    imageBytes: ByteArray,
  ) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    require(imageBytes.isNotEmpty() && imageBytes.size <= 10 * 1024 * 1024) { "حجم الصورة يتجاوز الحد المسموح" }

    val existingRows = runCatching {
      JSONArray(
        request(
          "GET",
          "/rest/v1/category_icons?select=image_url&category_key=eq.${Uri.encode(categoryKey)}",
          token,
        )
      )
    }.getOrNull()
    val oldImageUrl = if (existingRows != null && existingRows.length() > 0) {
      existingRows.getJSONObject(0).optString("image_url").takeIf { it.isNotBlank() && it != "null" }
    } else null

    val fileName = "cat-${categoryKey.lowercase()}-${UUID.randomUUID()}.png"
    val uploadedPath = "category-icons/$fileName"
    try {
      request(
        "POST",
        "/storage/v1/object/$BUCKET/category-icons/${Uri.encode(fileName)}",
        token,
        imageBytes,
        "image/png",
        extraHeaders = mapOf("x-upsert" to "false"),
      )
      val imageUrl = "$BASE_URL/storage/v1/object/public/$BUCKET/category-icons/${Uri.encode(fileName)}"

      val payload = JSONObject()
        .put("category_key", categoryKey)
        .put("image_url", imageUrl)
        .put("updated_at", java.time.Instant.now().toString())
      request(
        "POST",
        "/rest/v1/category_icons?on_conflict=category_key",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "resolution=merge-duplicates,return=minimal",
      )
      if (!oldImageUrl.isNullOrBlank() && oldImageUrl != imageUrl) {
        deleteStorageObjectByPublicUrl(oldImageUrl, token)
      }
    } catch (error: Exception) {
      runCatching {
        request(
          "DELETE",
          "/storage/v1/object/$BUCKET",
          token,
          JSONObject().put("prefixes", JSONArray().put(uploadedPath))
            .toString().toByteArray(Charsets.UTF_8),
          "application/json",
        )
      }
      throw error
    }
  }

  suspend fun removeCategoryIcon(user: FirebaseUser?, categoryKey: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")

    val existingRows = runCatching {
      JSONArray(
        request(
          "GET",
          "/rest/v1/category_icons?select=image_url&category_key=eq.${Uri.encode(categoryKey)}",
          token,
        )
      )
    }.getOrNull()
    val oldImageUrl = if (existingRows != null && existingRows.length() > 0) {
      existingRows.getJSONObject(0).optString("image_url").takeIf { it.isNotBlank() && it != "null" }
    } else null

    val deletedRaw = request(
      "DELETE",
      "/rest/v1/category_icons?select=category_key&category_key=eq.${Uri.encode(categoryKey)}",
      token,
      prefer = "return=representation",
    )
    val deletedRows = runCatching { JSONArray(deletedRaw) }.getOrNull()
    if (deletedRows != null && deletedRows.length() > 0) {
      deleteStorageObjectByPublicUrl(oldImageUrl, token)
    }
  }

  suspend fun fetchCurrentStaffRole(
    user: FirebaseUser?,
    forceRefreshToken: Boolean = false,
  ): String? {
    val signedIn = user ?: return null
    val resolvedEmail = (signedIn.email ?: signedIn.providerData.firstNotNullOfOrNull { it.email })
      .orEmpty()
      .trim()
      .lowercase()
    if (resolvedEmail.isBlank() || !signedIn.isEmailVerified) return null
    val token = firebaseToken(signedIn, forceRefreshToken) ?: return null
    val email = Uri.encode(resolvedEmail)
    val rows = JSONArray(request(
      "GET",
      "/rest/v1/app_staff?select=email,role,active&email=eq.$email&active=eq.true",
      token,
    ))
    if (rows.length() == 0) return null
    return rows.getJSONObject(0).optString("role")
      .takeIf { it in setOf("admin", "supervisor", "monitor", "assistant") }
  }

  suspend fun fetchStaffMembers(user: FirebaseUser?): List<AppStaffMember> {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val role = fetchCurrentStaffRole(signedIn)
    require(role == "admin" || hasStaffPermission(signedIn, StaffPermissionKey.MANAGE_ROLES)) {
      "لا تملك صلاحية عرض قائمة طاقم الإدارة"
    }
    val rows = JSONArray(request(
      "GET",
      "/rest/v1/app_staff?select=email,role,active&order=created_at.desc",
      token,
    ))
    return (0 until rows.length()).map { index ->
      val row = rows.getJSONObject(index)
      AppStaffMember(
        email = row.optString("email"),
        role = row.optString("role"),
        active = row.optBoolean("active"),
      )
    }
  }

  suspend fun saveStaffMember(user: FirebaseUser?, email: String, role: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    require(signedIn.isEmailVerified) { "يجب توثيق البريد أولاً" }
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_ROLES, "لا تملك صلاحية تعيين رتب الإداريين")
    require(role in setOf("supervisor", "monitor", "assistant")) { "الدور المطلوب غير مسموح" }
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val cleanEmail = email.trim().lowercase()
    require(cleanEmail != "harib1store@gmail.com") { "لا يمكن تغيير صلاحية الأدمن الأساسي" }
    require(cleanEmail.matches(Regex("^[A-Za-z0-9.!#$%&'*+/=?^`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$"))) {
      "أدخل بريداً إلكترونياً صحيحاً"
    }
    val payload = JSONObject()
      .put("email", cleanEmail)
      .put("role", role)
      .put("active", true)
      .put("created_by_email", signedIn.email?.trim()?.lowercase().orEmpty())
      .put("updated_at", java.time.Instant.now().toString())
    request(
      "POST",
      "/rest/v1/app_staff?on_conflict=email",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      "resolution=merge-duplicates,return=minimal",
    )
  }

  suspend fun removeStaffMember(user: FirebaseUser?, email: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_ROLES, "لا تملك صلاحية تعيين رتب الإداريين")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val cleanRaw = email.trim().lowercase()
    require(cleanRaw != "harib1store@gmail.com") { "لا يمكن إلغاء صلاحية الأدمن الأساسي" }
    val cleanEmail = Uri.encode(cleanRaw)
    request("DELETE", "/rest/v1/app_staff?email=eq.$cleanEmail", token)
  }

  suspend fun fetchRegisteredUsers(user: FirebaseUser?): List<RegisteredUserProfile> {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val role = fetchCurrentStaffRole(signedIn)
    require(role in setOf("admin", "supervisor", "monitor", "assistant")) {
      "هذه الصلاحية متاحة لفريق الإدارة فقط"
    }
    requireStaffPermission(signedIn, StaffPermissionKey.VIEW_USERS, "لا تملك صلاحية عرض قائمة المستخدمين")
    // Paginate explicit profile columns to avoid missing users past PostgREST's 1000-row default limit.
    val allRows = mutableListOf<JSONObject>()
    val pageSize = 1000
    var offset = 0
    var supportsExtendedColumns = true
    for (page in 0 until 50) {
      val selectCols = if (supportsExtendedColumns) {
        "id,firebase_uid,full_name,phone,email,created_at,is_restricted,restrict_posting,restrict_messaging,verified_badge,is_deleted"
      } else {
        "id,firebase_uid,full_name,phone,email,created_at,is_restricted,restrict_posting,restrict_messaging"
      }
      val pageResponse = try {
        request(
          "GET",
          "/rest/v1/profiles?select=$selectCols&order=created_at.asc&limit=$pageSize&offset=$offset",
          token,
        )
      } catch (e: IOException) {
        if (supportsExtendedColumns && isMissingColumnError(e, setOf("verified_badge", "is_deleted"))) {
          supportsExtendedColumns = false
          request(
            "GET",
            "/rest/v1/profiles?select=id,firebase_uid,full_name,phone,email,created_at,is_restricted,restrict_posting,restrict_messaging&order=created_at.asc&limit=$pageSize&offset=$offset",
            token,
          )
        } else {
          throw e
        }
      }
      val pageRows = JSONArray(pageResponse)
      for (i in 0 until pageRows.length()) {
        allRows += pageRows.getJSONObject(i)
      }
      if (pageRows.length() < pageSize) break
      offset += pageSize
    }

    val testTokenRegex = Regex("(^|[^a-z0-9])(test|dummy)([^a-z0-9]|$)")
    val staffRoleByEmail =
      if (role == "admin" || hasStaffPermission(signedIn, StaffPermissionKey.MANAGE_ROLES)) {
        runCatching {
          fetchStaffMembers(signedIn)
            .filter { it.active }
            .associate { it.email.trim().lowercase() to it.role }
        }.getOrDefault(emptyMap())
      } else {
        emptyMap()
      }
    return allRows.mapNotNull { row ->
      if (row.optBoolean("is_deleted", false)) return@mapNotNull null
      val userEmail = row.optString("email").takeIf { it != "null" }.orEmpty()
      val fullName = row.optString("full_name").takeIf { it != "null" }.orEmpty()
      val normalizedEmail = userEmail.trim().lowercase()
      val normalizedName = fullName.trim().lowercase()
      val isExampleDomain = normalizedEmail.endsWith("@example.com") ||
        normalizedEmail.endsWith("@example.org") ||
        normalizedEmail.endsWith("@example.net")
      val isObviousTestAccount =
        (isExampleDomain && !normalizedEmail.contains("harib")) ||
          testTokenRegex.containsMatchIn(normalizedEmail) ||
          testTokenRegex.containsMatchIn(normalizedName)
      if (isObviousTestAccount) {
        return@mapNotNull null
      }
      val resolvedStaffRole =
        if (normalizedEmail == "harib1store@gmail.com") "admin"
        else staffRoleByEmail[normalizedEmail]
      val id = row.optString("id").takeIf { it != "null" }.orEmpty()
      val firebaseUid = row.optString("firebase_uid").takeIf { it != "null" }.orEmpty()
      val isVerifiedInDb = row.optBoolean("verified_badge", false)
      val isVerified = isVerifiedInDb
      RegisteredUserProfile(
        id = id,
        firebaseUid = firebaseUid,
        fullName = row.optString("full_name").takeIf { it != "null" }.orEmpty(),
        email = userEmail,
        phone = row.optString("phone").takeIf { it != "null" }.orEmpty(),
        createdAt = row.optString("created_at").takeIf { it != "null" }.orEmpty(),
        staffRole = resolvedStaffRole,
        isRestricted = row.optBoolean("is_restricted", false),
        restrictPosting = row.optBoolean("restrict_posting", false),
        restrictMessaging = row.optBoolean("restrict_messaging", false),
        verifiedBadge = isVerified,
      )
    }
  }

  suspend fun fetchCurrentUserRestrictions(user: FirebaseUser?): UserModerationStatus {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val encodedUid = Uri.encode(signedIn.uid)
    val raw = runCatching {
      request(
        "GET",
        "/rest/v1/profiles?select=is_restricted,restrict_posting,restrict_messaging,is_deleted&firebase_uid=eq.$encodedUid",
        token,
      )
    }.recoverCatching { err ->
      val msg = err.message.orEmpty()
      if (msg.contains("is_deleted") || msg.contains("PGRST204") || msg.contains("42703")) {
        request(
          "GET",
          "/rest/v1/profiles?select=is_restricted,restrict_posting,restrict_messaging&firebase_uid=eq.$encodedUid",
          token,
        )
      } else {
        throw err
      }
    }.getOrThrow()
    val rows = JSONArray(raw)
    if (rows.length() == 0) return UserModerationStatus(profileExists = false)
    val row = rows.getJSONObject(0)
    return UserModerationStatus(
      isRestricted = row.optBoolean("is_restricted", false),
      restrictPosting = row.optBoolean("restrict_posting", false),
      restrictMessaging = row.optBoolean("restrict_messaging", false),
      isDeleted = row.optBoolean("is_deleted", false),
      profileExists = true,
    )
  }

  suspend fun updateUserRestrictions(
    user: FirebaseUser?,
    firebaseUid: String,
    profileId: String,
    isRestricted: Boolean,
    restrictPosting: Boolean,
    restrictMessaging: Boolean,
  ) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_RESTRICTIONS, "لا تملك صلاحية تقييد ومنع المستخدمين")
    require(firebaseUid != signedIn.uid) { "لا يمكنك تقييد حسابك الحالي" }
    val targetKey = when {
      profileId.isNotBlank() -> profileId.trim()
      firebaseUid.isNotBlank() -> firebaseUid.trim()
      else -> throw IllegalArgumentException("معرف المستخدم غير صالح")
    }
    val payload = JSONObject()
      .put("p_user_id", targetKey)
      .put("p_is_restricted", isRestricted)
      .put("p_restrict_posting", restrictPosting)
      .put("p_restrict_messaging", restrictMessaging)

    val response = request(
      "POST",
      "/rest/v1/rpc/set_user_restrictions",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
    )
    if (response.isBlank() || response == "null") {
      throw IllegalStateException("استجابة الخادم فارغة أو غير صالحة")
    }
    val json = runCatching { JSONObject(response) }.getOrNull()
    if (json == null || !json.has("success") || !json.optBoolean("success", false)) {
      val err = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "تعذر تنفيذ التقييد بنجاح"
      throw IllegalStateException(err)
    }
  }

  suspend fun deleteRegisteredUser(
    user: FirebaseUser?,
    firebaseUid: String,
    profileId: String,
    email: String,
  ): UserDeletionOutcome {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.DELETE_USERS, "لا تملك صلاحية حذف المستخدمين")
    val cleanEmail = email.trim().lowercase()
    require(cleanEmail != "harib1store@gmail.com") { "لا يمكن حذف حساب الأدمن الأساسي" }
    require(firebaseUid.isNotBlank() && firebaseUid != signedIn.uid) { "معرف المستخدم غير صالح أو لا يمكنك حذف حسابك الحالي" }

    val profileFilter = if (profileId.isNotBlank()) "id=eq.${Uri.encode(profileId)}"
      else "firebase_uid=eq.${Uri.encode(firebaseUid)}"
    val lockPayload = JSONObject()
      .put("is_deleted", true)
      .put("is_restricted", true)
      .put("restrict_posting", true)
      .put("restrict_messaging", true)
      .put("deleted_at", Instant.now().toString())
      .put("deleted_by_email", signedIn.email?.trim()?.lowercase().orEmpty())
    request("PATCH", "/rest/v1/profiles?$profileFilter", token,
      lockPayload.toString().toByteArray(Charsets.UTF_8), "application/json", "return=minimal")

    val payload = JSONObject()
      .put("action", "delete_user")
      .put("uid", firebaseUid)
      .put("email", cleanEmail)
    return try {
      val response = request("POST", "/functions/v1/admin-user-management", token,
        payload.toString().toByteArray(Charsets.UTF_8), "application/json")
      val json = JSONObject(response)
      val authDeleted = json.optBoolean("authAccountDeleted", false)
      if (json.optBoolean("success", false) && authDeleted) {
        UserDeletionOutcome(firebaseAuthDeleted = true, softBlockedFallback = false)
      } else {
        UserDeletionOutcome(
          firebaseAuthDeleted = false,
          softBlockedFallback = true,
          fallbackReason = json.optString("error").ifBlank { "تعذر حذف جلسة Firebase؛ تم قفل الحساب في Supabase" },
        )
      }
    } catch (e: Exception) {
      // The profile is already locked in Supabase; never purge ads, messages or storage here.
      UserDeletionOutcome(
        firebaseAuthDeleted = false,
        softBlockedFallback = true,
        fallbackReason = e.message ?: "تم قفل الحساب في Supabase لكن تعذر حذف حساب Firebase Auth",
      )
    }
  }

  suspend fun syncUserProfile(
    user: FirebaseUser?,
    fullName: String,
    phone: String,
    email: String,
  ) {
    val signedIn = user ?: return
    val token = firebaseToken(signedIn) ?: return
    val uid = signedIn.uid
    val encodedUid = Uri.encode(uid)
    val cleanName = fullName.trim()
      .ifBlank { signedIn.displayName?.trim().orEmpty() }
      .ifBlank { "مستخدم" }
      .take(100)
    val cleanPhone = normalizePhone(phone.ifBlank { signedIn.phoneNumber.orEmpty() }).take(30)
    val cleanEmail = email.trim().ifBlank { signedIn.email.orEmpty().trim() }.lowercase().take(150)

    val lookupRaw = runCatching {
      request(
        "GET",
        "/rest/v1/profiles?select=id,full_name,phone,email,is_deleted&firebase_uid=eq.$encodedUid",
        token,
      )
    }.recoverCatching {
      request(
        "GET",
        "/rest/v1/profiles?select=id,full_name,phone,email&firebase_uid=eq.$encodedUid",
        token,
      )
    }.getOrThrow()
    val lookup = JSONArray(lookupRaw)
    if (lookup.length() > 0) {
      val row = lookup.getJSONObject(0)
      if (row.optBoolean("is_deleted", false)) {
        throw IllegalStateException("تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن استخدامه مجدداً.")
      }
      val existingName = row.optString("full_name").takeIf { it != "null" }.orEmpty()
      val existingPhone = row.optString("phone").takeIf { it != "null" }.orEmpty()
      val existingEmail = row.optString("email").takeIf { it != "null" }.orEmpty()
      val resolvedName =
        if (cleanName.isNotBlank() && (cleanName != "مستخدم" || existingName.isBlank())) cleanName
        else existingName.ifBlank { "مستخدم" }
      val resolvedPhone = cleanPhone.ifBlank { existingPhone }
      val resolvedEmail = cleanEmail.ifBlank { existingEmail }
      val patch = JSONObject()
        .put("full_name", resolvedName)
        .put("phone", resolvedPhone)
        .put("email", resolvedEmail)
      request(
        "PATCH",
        "/rest/v1/profiles?firebase_uid=eq.$encodedUid",
        token,
        patch.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "return=minimal",
      )
    } else {
      val payload = JSONObject()
        .put("firebase_uid", uid)
        .put("full_name", cleanName)
        .put("phone", cleanPhone)
        .put("email", cleanEmail)
      try {
        request(
          "POST",
          "/rest/v1/profiles",
          token,
          payload.toString().toByteArray(Charsets.UTF_8),
          "application/json",
          "return=minimal",
        )
      } catch (e: Exception) {
        val retry = JSONArray(
          request("GET", "/rest/v1/profiles?select=id&firebase_uid=eq.$encodedUid", token)
        )
        if (retry.length() > 0) {
          val patch = JSONObject()
            .put("full_name", cleanName)
            .put("phone", cleanPhone)
            .put("email", cleanEmail)
          request(
            "PATCH",
            "/rest/v1/profiles?firebase_uid=eq.$encodedUid",
            token,
            patch.toString().toByteArray(Charsets.UTF_8),
            "application/json",
            "return=minimal",
          )
        } else {
          throw e
        }
      }
    }
  }

  private suspend fun firebaseToken(user: FirebaseUser?, forceRefresh: Boolean = false): String? =
    user?.getIdToken(forceRefresh)?.await()?.token

  private suspend fun firebaseTokenWithTimeout(
    user: FirebaseUser?,
    timeoutMs: Long = 5_000L,
    forceRefresh: Boolean = false,
  ): String? {
    if (user == null) return null
    return withTimeoutOrNull(timeoutMs) {
      try {
        user.getIdToken(forceRefresh).await()?.token
      } catch (ce: CancellationException) {
        throw ce
      } catch (err: Exception) {
        Log.w("SupabaseAdsClient", "Failed to read Firebase ID token: ${err.message}")
        null
      }
    }
  }

  private suspend fun executeRequest(
    method: String,
    path: String,
    token: String?,
    body: ByteArray? = null,
    contentType: String? = null,
    prefer: String? = null,
    extraHeaders: Map<String, String> = emptyMap(),
    connectTimeoutMs: Int = 20_000,
    readTimeoutMs: Int = 60_000,
  ): Pair<String, Instant?> = withContext(Dispatchers.IO) {
    val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
      requestMethod = method
      connectTimeout = connectTimeoutMs
      readTimeout = readTimeoutMs
      setRequestProperty("apikey", PUBLISHABLE_KEY)
      token?.let { setRequestProperty("Authorization", "Bearer $it") }
      setRequestProperty("Accept", "application/json")
      contentType?.let { setRequestProperty("Content-Type", it) }
      prefer?.let { setRequestProperty("Prefer", it) }
      extraHeaders.forEach { (key, value) -> setRequestProperty(key, value) }
      if (body != null) {
        doOutput = true
        outputStream.use { it.write(body) }
      }
    }

    try {
      val code = connection.responseCode
      val serverNow = connection.date.takeIf { it > 0L }?.let(Instant::ofEpochMilli)
      val stream = if (code in 200..299) connection.inputStream else connection.errorStream
      val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
      if (code !in 200..299) {
        val parsed = runCatching { JSONObject(response) }.getOrNull()
        val errorCode = parsed?.optString("code")?.takeIf { it.isNotBlank() && it != "null" }
        val detail = parsed?.optString("message")
          ?.takeIf { it.isNotBlank() && it != "null" }
          ?: parsed?.optString("error")?.takeIf { it.isNotBlank() && it != "null" }
          ?: response.ifBlank { "طلب غير ناجح" }
        throw SupabaseHttpException(
          httpCode = code,
          errorCode = errorCode,
          detail = detail,
          message = "Supabase HTTP $code: $detail",
        )
      }
      response to serverNow
    } finally {
      connection.disconnect()
    }
  }

  private suspend fun request(
    method: String,
    path: String,
    token: String?,
    body: ByteArray? = null,
    contentType: String? = null,
    prefer: String? = null,
    extraHeaders: Map<String, String> = emptyMap(),
    connectTimeoutMs: Int = 20_000,
    readTimeoutMs: Int = 60_000,
  ): String = executeRequest(
    method = method,
    path = path,
    token = token,
    body = body,
    contentType = contentType,
    prefer = prefer,
    extraHeaders = extraHeaders,
    connectTimeoutMs = connectTimeoutMs,
    readTimeoutMs = readTimeoutMs,
  ).first

  suspend fun fetchAds(user: FirebaseUser?, category: StoreCategory): List<AdModel> {
    val token = firebaseToken(user)
    val categoryFilter =
      if (category == StoreCategory.ALL) "" else "&category=eq.${Uri.encode(category.title)}"
    val response = request(
      "GET",
      "/rest/v1/ads?select=*&order=created_at.desc$categoryFilter",
      token,
    )
    return parseAds(JSONArray(response))
  }

  suspend fun fetchAdsByIds(user: FirebaseUser?, adIds: List<String>): List<AdModel> {
    val cleanIds = adIds.map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("demo_") && it != "null" }.distinct()
    if (cleanIds.isEmpty()) return emptyList()
    val token = firebaseToken(user)
    val safeIds = cleanIds.filter { id -> id.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' } }
    if (safeIds.isEmpty()) return emptyList()
    val response = request(
      "GET",
      "/rest/v1/ads?select=*&id=in.(${safeIds.joinToString(",")})",
      token,
    )
    return parseAds(JSONArray(response))
  }

  private val uuidRegex =
    Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

  private fun isUuid(value: String): Boolean = uuidRegex.matches(value.trim())

  private fun cleanNullableValue(raw: String?): String =
    raw?.trim()?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()

  private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
    if (isNull(key)) return fallback
    return cleanNullableValue(optString(key, fallback)).ifBlank { fallback }
  }

  private suspend fun lookupProfileId(uid: String, token: String?): String? {
    val cleanUid = cleanNullableValue(uid)
    if (cleanUid.isBlank() || token.isNullOrBlank()) return null
    val raw = runCatching {
      request(
        "GET",
        "/rest/v1/profiles?select=id&firebase_uid=eq.${Uri.encode(cleanUid)}&limit=1",
        token,
      )
    }.getOrNull() ?: return null
    val rows = JSONArray(raw)
    if (rows.length() == 0) return null
    return rows.getJSONObject(0).optCleanString("id").ifBlank { null }
  }

  suspend fun fetchUserAds(
    user: FirebaseUser?,
    userId: String,
    profileId: String? = null,
  ): List<AdModel> {
    val cleanUserId = cleanNullableValue(userId)
    require(cleanUserId.isNotBlank()) { "معرف المعلن غير صالح" }
    val token = firebaseToken(user)
    var cleanProfileId = cleanNullableValue(profileId).takeIf { isUuid(it) }
    if (cleanProfileId == null && !isUuid(cleanUserId) && user != null && cleanUserId == user.uid) {
      cleanProfileId = lookupProfileId(cleanUserId, token)?.takeIf { isUuid(it) }
    }

    val ownerFilter = when {
      cleanProfileId != null && !isUuid(cleanUserId) ->
        "or=(firebase_uid.eq.${Uri.encode(cleanUserId)},user_id.eq.${Uri.encode(cleanProfileId)})"
      isUuid(cleanUserId) && cleanProfileId != null && cleanProfileId != cleanUserId ->
        "or=(user_id.eq.${Uri.encode(cleanUserId)},user_id.eq.${Uri.encode(cleanProfileId)},firebase_uid.eq.${Uri.encode(cleanUserId)})"
      isUuid(cleanUserId) ->
        "or=(user_id.eq.${Uri.encode(cleanUserId)},firebase_uid.eq.${Uri.encode(cleanUserId)})"
      else ->
        "firebase_uid=eq.${Uri.encode(cleanUserId)}"
    }

    val response = request(
      "GET",
      "/rest/v1/ads?select=*&$ownerFilter&order=created_at.desc",
      token,
    )
    return parseAds(JSONArray(response))
  }

  suspend fun fetchProfile(user: FirebaseUser?, firebaseUid: String): UserProfile? {
    val signedIn = user ?: return null
    require(firebaseUid == signedIn.uid) { "لا يمكن قراءة ملف مستخدم آخر بهذه العملية" }
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val rows = JSONArray(request(
      "GET",
      "/rest/v1/profiles?select=id,firebase_uid,full_name,phone,email,is_restricted,restrict_posting,restrict_messaging,is_deleted,created_at,moderation_updated_at&firebase_uid=eq.${Uri.encode(firebaseUid)}&limit=1",
      token,
    ))
    if (rows.length() == 0) return null
    val row = rows.getJSONObject(0)
    val resolvedUid = row.optCleanString("firebase_uid", firebaseUid)
    val resolvedProfileId = row.optCleanString("id")
    return UserProfile(
      id = resolvedUid,
      userId = resolvedUid,
      profileId = resolvedProfileId,
      fullName = row.optCleanString("full_name"),
      phone = row.optCleanString("phone"),
      email = row.optCleanString("email"),
      emailVerified = signedIn.isEmailVerified,
      isRestricted = row.optBoolean("is_restricted", false),
      restrictPosting = row.optBoolean("restrict_posting", false),
      restrictMessaging = row.optBoolean("restrict_messaging", false),
      isDeleted = row.optBoolean("is_deleted", false),
      createdAt = parseTimestamp(row.optCleanString("created_at")),
      updatedAt = parseTimestamp(row.optCleanString("moderation_updated_at")),
    )
  }

  suspend fun fetchTopAdsSettings(user: FirebaseUser?): TopAdsSettings {
    val raw = try {
      request(
        "GET",
        "/rest/v1/top_ads_settings?select=id,is_visible&id=eq.global",
        firebaseToken(user),
      )
    } catch (e: IOException) {
      if (isMissingTopAdsSettingsTableError(e)) {
        runCatching { Log.w("SupabaseAdsClient", "top_ads_settings table missing; defaulting to visible") }
        return TopAdsSettings(isVisible = true)
      }
      val httpCode = (e as? SupabaseHttpException)?.httpCode
      val errCode = (e as? SupabaseHttpException)?.errorCode
      runCatching {
        Log.w("SupabaseAdsClient", "fetchTopAdsSettings failed (http=$httpCode, code=$errCode)")
      }
      throw e
    }
    val rows = JSONArray(raw)
    if (rows.length() == 0) return TopAdsSettings(isVisible = true)
    return TopAdsSettings(isVisible = rows.getJSONObject(0).optBoolean("is_visible", true))
  }

  internal const val TOP_ADS_VISIBILITY_PATH = "/rest/v1/top_ads_settings?on_conflict=id"
  internal const val TOP_ADS_VISIBILITY_PREFER = "resolution=merge-duplicates,return=minimal"
  internal const val TOP_AD_BANNERS_RETURN_COLUMNS =
    "id,image_url,title,link_url,duration_seconds,display_effect,sort_order,is_active,auto_repeat_reveal"
  internal const val TOP_AD_BANNERS_PREFER = "return=representation"

  internal fun buildTopAdsVisibilityPayload(isVisible: Boolean): JSONObject =
    JSONObject()
      .put("id", "global")
      .put("is_visible", isVisible)

  internal fun buildTopAdCardPayload(
    cleanTitle: String?,
    normalizedLink: String?,
    clampedDuration: Int,
    displayEffect: TopAdDisplayEffect,
    sortOrder: Long,
    isActive: Boolean,
    uploadedUrl: String?,
    autoRepeatReveal: Boolean = false,
  ): JSONObject =
    JSONObject()
      .put("title", cleanTitle ?: JSONObject.NULL)
      .put("link_url", normalizedLink ?: JSONObject.NULL)
      .put("duration_seconds", clampedDuration)
      .put("display_effect", displayEffect.key)
      .put("sort_order", sortOrder.coerceAtLeast(0L))
      .put("is_active", isActive)
      .put("auto_repeat_reveal", autoRepeatReveal && displayEffect.supportsAutoRepeatReveal)
      .apply {
        if (uploadedUrl != null) {
          put("image_url", uploadedUrl)
        }
      }

  internal fun buildTopAdBannerMutationTarget(
    cleanExistingId: String?,
    returnColumns: String = TOP_AD_BANNERS_RETURN_COLUMNS,
  ): Pair<String, String> =
    if (cleanExistingId != null) {
      "PATCH" to "/rest/v1/banners?select=$returnColumns&id=eq.${Uri.encode(cleanExistingId)}"
    } else {
      "POST" to "/rest/v1/banners?select=$returnColumns"
    }

  suspend fun saveTopAdsVisibility(user: FirebaseUser?, isVisible: Boolean) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val payload = buildTopAdsVisibilityPayload(isVisible)
    request(
      "POST",
      TOP_ADS_VISIBILITY_PATH,
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      TOP_ADS_VISIBILITY_PREFER,
    )
  }

  internal fun parseBannerRow(row: JSONObject): BannerModel =
    BannerModel(
      id = row.optCleanString("id"),
      imageUrl = row.optCleanString("image_url"),
      title = row.optCleanString("title").ifBlank { null },
      linkUrl = row.optCleanString("link_url").ifBlank { null },
      durationSeconds = row.optInt("duration_seconds", 5).coerceIn(1, 120),
      displayEffect = TopAdDisplayEffect.fromKey(row.optCleanString("display_effect", "fade")),
      sortOrder = row.optLong("sort_order", 0L),
      isActive = row.optBoolean("is_active", true),
      autoRepeatReveal = !row.isNull("auto_repeat_reveal") && row.optBoolean("auto_repeat_reveal", false),
    )

  suspend fun fetchBanners(user: FirebaseUser?): List<BannerModel> {
    val token = firebaseToken(user)
    val raw = try {
      request(
        "GET",
        "/rest/v1/banners?select=$TOP_AD_BANNERS_RETURN_COLUMNS&is_active=eq.true&order=sort_order.asc,created_at.asc",
        token,
      )
    } catch (e: IOException) {
      if (isMissingColumnError(e, setOf("link_url", "duration_seconds", "display_effect"))) {
        request(
          "GET",
          "/rest/v1/banners?select=id,image_url,title,sort_order,is_active&is_active=eq.true&order=sort_order.asc",
          token,
        )
      } else {
        throw e
      }
    }
    val rows = JSONArray(raw)
    return (0 until rows.length()).map { parseBannerRow(rows.getJSONObject(it)) }
  }

  suspend fun fetchAdminBanners(user: FirebaseUser?): List<BannerModel> {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val raw = try {
      request(
        "GET",
        "/rest/v1/banners?select=$TOP_AD_BANNERS_RETURN_COLUMNS&order=sort_order.asc,created_at.asc",
        token,
      )
    } catch (e: IOException) {
      if (isMissingColumnError(e, setOf("link_url", "duration_seconds", "display_effect"))) {
        request(
          "GET",
          "/rest/v1/banners?select=id,image_url,title,sort_order,is_active&order=sort_order.asc",
          token,
        )
      } else {
        throw e
      }
    }
    val rows = JSONArray(raw)
    return (0 until rows.length()).map { parseBannerRow(rows.getJSONObject(it)) }
  }

  suspend fun saveTopAdCard(
    user: FirebaseUser?,
    existingId: String?,
    imageBytes: ByteArray?,
    imageMimeType: String?,
    title: String?,
    rawLinkUrl: String?,
    durationSeconds: Int,
    displayEffect: TopAdDisplayEffect,
    sortOrder: Long,
    isActive: Boolean,
    autoRepeatReveal: Boolean = false,
  ): BannerModel {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")

    val cleanRawLink = rawLinkUrl?.trim().orEmpty()
    val normalizedLink = if (cleanRawLink.isEmpty()) {
      null
    } else {
      normalizeExternalAdUrl(cleanRawLink)
        ?: throw IllegalArgumentException("الرابط المدخل غير صالح؛ أدخل رابطاً يبدأ بـ https:// أو http://")
    }
    val clampedDuration = durationSeconds.coerceIn(1, 120)
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
    val cleanExistingId = existingId?.trim()?.takeIf { it.isNotEmpty() }

    if (cleanExistingId == null) {
      require(imageBytes != null && imageBytes.isNotEmpty()) { "يرجى اختيار صورة للبطاقة الإعلانية أولاً" }
    }

    var oldImageUrl: String? = null
    if (cleanExistingId != null) {
      val existingRows = runCatching {
        JSONArray(
          request(
            "GET",
            "/rest/v1/banners?select=image_url&id=eq.${Uri.encode(cleanExistingId)}",
            token,
          )
        )
      }.getOrNull()
      if (existingRows != null && existingRows.length() > 0) {
        oldImageUrl = existingRows.getJSONObject(0).optCleanString("image_url").ifBlank { null }
      }
    }

    var uploadedPath: String? = null
    var uploadedUrl: String? = null
    try {
      if (imageBytes != null) {
        require(imageBytes.isNotEmpty() && imageBytes.size <= MAX_IMAGE_BYTES) {
          "حجم الصورة يتجاوز الحد المسموح (10 ميغابايت)"
        }
        val (ext, mime) = when (imageMimeType?.lowercase()) {
          "image/gif" -> "gif" to "image/gif"
          "image/webp" -> "webp" to "image/webp"
          "image/png" -> "png" to "image/png"
          "image/bmp", "image/x-ms-bmp" -> "bmp" to "image/bmp"
          "image/heic" -> "heic" to "image/heic"
          "image/heif" -> "heif" to "image/heif"
          "image/avif" -> "avif" to "image/avif"
          else -> "jpg" to "image/jpeg"
        }
        val fileName = "top-ad-${UUID.randomUUID()}.$ext"
        uploadedPath = "top-ads/$fileName"
        request(
          "POST",
          "/storage/v1/object/$BUCKET/top-ads/${Uri.encode(fileName)}",
          token,
          imageBytes,
          mime,
          extraHeaders = mapOf("x-upsert" to "false"),
        )
        uploadedUrl = "$BASE_URL/storage/v1/object/public/$BUCKET/top-ads/${Uri.encode(fileName)}"
      }

      val effectiveAutoRepeat = autoRepeatReveal && displayEffect.supportsAutoRepeatReveal
      val payload = buildTopAdCardPayload(
        cleanTitle = cleanTitle,
        normalizedLink = normalizedLink,
        clampedDuration = clampedDuration,
        displayEffect = displayEffect,
        sortOrder = sortOrder.coerceAtLeast(0L),
        isActive = isActive,
        uploadedUrl = uploadedUrl,
        autoRepeatReveal = effectiveAutoRepeat,
      )

      val (mutationMethod, mutationPath) = buildTopAdBannerMutationTarget(
        cleanExistingId = cleanExistingId,
        returnColumns = TOP_AD_BANNERS_RETURN_COLUMNS,
      )
      val responseRaw = request(
        mutationMethod,
        mutationPath,
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        TOP_AD_BANNERS_PREFER,
      )

      val savedRows = JSONArray(responseRaw)
      if (savedRows.length() == 0) {
        throw IOException("لم تُرجع قاعدة البيانات بيانات البطاقة بعد الحفظ")
      }
      if (uploadedUrl != null && !oldImageUrl.isNullOrBlank() && oldImageUrl != uploadedUrl) {
        deleteStorageObjectByPublicUrl(oldImageUrl, token)
      }
      return parseBannerRow(savedRows.getJSONObject(0))
    } catch (error: Exception) {
      if (uploadedPath != null) {
        runCatching {
          request(
            "DELETE",
            "/storage/v1/object/$BUCKET",
            token,
            JSONObject().put("prefixes", JSONArray().put(uploadedPath))
              .toString().toByteArray(Charsets.UTF_8),
            "application/json",
          )
        }.onFailure { cleanupError ->
          val httpCode = (cleanupError as? SupabaseHttpException)?.httpCode
          runCatching {
            Log.w("SupabaseAdsClient", "Failed to rollback uploaded top-ad image (http=$httpCode)")
          }
        }
      }
      throw error
    }
  }

  suspend fun deleteTopAdCard(user: FirebaseUser?, bannerId: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من جلسة الإدارة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_APPEARANCE, "لا تملك صلاحية تعديل مظهر التطبيق")
    val cleanId = bannerId.trim()
    require(cleanId.isNotEmpty()) { "معرف البطاقة غير صالح" }

    val existingRows = runCatching {
      JSONArray(
        request(
          "GET",
          "/rest/v1/banners?select=image_url&id=eq.${Uri.encode(cleanId)}",
          token,
        )
      )
    }.getOrNull()
    val oldImageUrl = if (existingRows != null && existingRows.length() > 0) {
      existingRows.getJSONObject(0).optCleanString("image_url").ifBlank { null }
    } else null

    val deletedRaw = request(
      "DELETE",
      "/rest/v1/banners?select=id&id=eq.${Uri.encode(cleanId)}",
      token,
      prefer = "return=representation",
    )
    val deletedRows = JSONArray(deletedRaw)
    if (deletedRows.length() == 0) {
      throw IOException("تعذر حذف البطاقة الإعلانية أو لا تملك صلاحية الحذف")
    }
    deleteStorageObjectByPublicUrl(oldImageUrl, token)
  }

  suspend fun fetchChatMessages(user: FirebaseUser?, adId: String): List<ChatMessage> {
    val signedIn = user ?: return emptyList()
    val cleanAdId = adId.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
      ?: return emptyList()
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val payload = JSONObject().put("p_ad_id", cleanAdId)
    val raw = request("POST", "/rest/v1/rpc/get_my_chat_messages", token,
      payload.toString().toByteArray(Charsets.UTF_8), "application/json")
    return parseChatMessages(JSONArray(raw), expectedAdId = cleanAdId, currentUid = signedIn.uid)
  }

  suspend fun fetchUnreadChatCounts(user: FirebaseUser?): Map<String, Int> {
    val signedIn = user ?: return emptyMap()
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val raw = request("POST", "/rest/v1/rpc/get_my_chat_unread_counts", token,
      "{}".toByteArray(Charsets.UTF_8), "application/json")
    val rows = JSONArray(raw)
    return buildMap {
      for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        val adId = row.optCleanString("ad_id")
        val count = row.optInt("unread_count", 0)
        if (adId.isNotBlank() && count > 0) {
          put(adId, count)
        }
      }
    }
  }

  suspend fun markChatMessagesRead(user: FirebaseUser?, adId: String, otherUserId: String) {
    val signedIn = user ?: throw IllegalStateException("سجّل الدخول لاستخدام الدردشة الخاصة")
    val cleanAdId = adId.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
      ?: return
    val cleanOther = otherUserId.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
      ?: return
    if (cleanOther == signedIn.uid) return
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val payload = JSONObject().put("p_ad_id", cleanAdId).put("p_other_firebase_uid", cleanOther)
    request("POST", "/rest/v1/rpc/mark_my_chat_messages_read", token,
      payload.toString().toByteArray(Charsets.UTF_8), "application/json")
  }

  suspend fun sendChatMessage(
    user: FirebaseUser?, adId: String, recipientUid: String, body: String, senderName: String,
  ) {
    val signedIn = user ?: throw IllegalStateException("سجّل الدخول لاستخدام الدردشة الخاصة")
    val cleanAdId = adId.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
      ?: throw IllegalArgumentException("معرف الإعلان غير صالح")
    val cleanRecipient = recipientUid.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
      ?: throw IllegalArgumentException("المستلم غير صالح")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val restrictions = fetchCurrentUserRestrictions(signedIn)
    require(restrictions.profileExists && !restrictions.isDeleted) { "ملف حسابك غير موجود أو تم حذفه" }
    require(!restrictions.isRestricted && !restrictions.restrictMessaging) { "تم تقييد حسابك ومنعك من المراسلة" }
    require(cleanRecipient != signedIn.uid) { "لا يمكنك مراسلة نفسك" }
    val cleanBody = body.trim()
    require(cleanBody.isNotEmpty() && cleanBody.length <= 4000) { "الرسالة فارغة أو طويلة جداً" }
    val payload = JSONObject()
      .put("p_ad_id", cleanAdId)
      .put("p_recipient_firebase_uid", cleanRecipient)
      .put("p_body", cleanBody)
      .put("p_sender_name", senderName.trim().ifBlank { signedIn.displayName.orEmpty() }.ifBlank { "مستخدم" }.take(100))
    request("POST", "/rest/v1/rpc/send_chat_message", token,
      payload.toString().toByteArray(Charsets.UTF_8), "application/json")
  }

  internal fun parseChatMessages(
    rows: JSONArray,
    expectedAdId: String,
    currentUid: String,
  ): List<ChatMessage> {
    val cleanExpectedAd = expectedAdId.trim()
    val cleanMe = currentUid.trim()
    return (0 until rows.length()).mapNotNull { i ->
      val row = rows.optJSONObject(i) ?: return@mapNotNull null
      val msgAdId = row.optCleanString("ad_id")
      val senderUid = row.optCleanString("sender_uid")
      val recipientUid = row.optCleanString("recipient_uid")
      // Enforce strict per-ad and exact-participant privacy at parse time
      if (cleanExpectedAd.isNotEmpty() && msgAdId != cleanExpectedAd) return@mapNotNull null
      if (senderUid.isBlank() || recipientUid.isBlank() || senderUid == recipientUid) return@mapNotNull null
      if (cleanMe.isNotEmpty() && senderUid != cleanMe && recipientUid != cleanMe) return@mapNotNull null
      val readAt = row.optCleanString("read_at").ifBlank { null }?.let(::parseTimestamp)
      ChatMessage(
        id = row.optCleanString("id"),
        adId = msgAdId,
        senderId = senderUid,
        recipientId = recipientUid,
        participants = listOf(senderUid, recipientUid),
        body = row.optString("body"),
        senderName = row.optCleanString("sender_name").ifBlank { "مستخدم" },
        read = readAt != null,
        createdAt = row.optCleanString("created_at").ifBlank { null }?.let(::parseTimestamp),
        readAt = readAt,
      )
    }
  }

  suspend fun createAd(
    user: FirebaseUser?,
    title: String,
    price: Double,
    category: StoreCategory,
    sellerName: String,
    whatsappNumber: String,
    imageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String?,
  ): AdModel {
    val signedInUser = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً لنشر الإعلان")
    val uid = signedInUser.uid
    val token = firebaseToken(signedInUser)
      ?: throw IllegalStateException("تعذر الحصول على رمز Firebase؛ سجّل الدخول مجدداً")

    val restrictions = try {
      fetchCurrentUserRestrictions(signedInUser)
    } catch (err: Exception) {
      throw IllegalStateException("تعذر التحقق من صلاحية النشر؛ تحقق من اتصالك وأعد المحاولة", err)
    }
    if (restrictions.isDeleted) {
      throw IllegalStateException("تم حذف هذا الحساب نهائياً من قبل الإدارة")
    }
    if (restrictions.isRestricted || restrictions.restrictPosting) {
      throw IllegalStateException("تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة")
    }

    require(imageFiles.isNotEmpty() && imageFiles.size <= 4) { "اختر صورة واحدة إلى أربع صور" }
    require(imageFiles.all { it.first.isNotEmpty() && it.first.size <= MAX_IMAGE_BYTES }) {
      "يجب ألا يتجاوز حجم كل صورة 10 ميغابايت"
    }
    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) { "يرجى كتابة اسم الصنف (حتى 160 حرفاً)" }
    val cleanSeller = sellerName.trim()
    require(cleanSeller.isNotEmpty() && cleanSeller.length <= 100) { "اسم المعلن مطلوب" }
    if (contactMethod == "whatsapp" && normalizePhone(whatsappNumber).length < 8) {
      throw IllegalArgumentException("أدخل رقم واتساب صحيحاً")
    }

    val profileId = getOrCreateProfile(signedInUser, token, cleanSeller)
    val uploadedPaths = mutableListOf<String>()
    return try {
      val imageUrls = imageFiles.map { (bytes, extension) ->
        val ext = extension.lowercase().ifBlank { "jpg" }
          .let { if (it in listOf("jpg", "jpeg", "png", "webp")) it else "jpg" }
        val fileName = "${UUID.randomUUID()}.$ext"
        val objectPath = "$uid/$fileName"
        val mimeType = when (ext) {
          "png" -> "image/png"
          "webp" -> "image/webp"
          else -> "image/jpeg"
        }
        request(
          "POST",
          "/storage/v1/object/$BUCKET/${Uri.encode(uid)}/${Uri.encode(fileName)}",
          token,
          bytes,
          mimeType,
          extraHeaders = mapOf("x-upsert" to "false"),
        )
        uploadedPaths += objectPath
        "$BASE_URL/storage/v1/object/public/$BUCKET/${Uri.encode(uid)}/${Uri.encode(fileName)}"
      }

      val cleanPhone = if (contactMethod == "whatsapp") normalizePhone(whatsappNumber).take(30) else ""
      val payload = JSONObject()
        .put("user_id", profileId)
        .put("firebase_uid", uid)
        .put("title", cleanTitle)
        .put("price", price)
        .put("category", category.title)
        .put("seller_name", cleanSeller)
        .put("whatsapp_number", cleanPhone)
        .put("image_url", imageUrls.first())
        .put("image_urls", JSONArray(imageUrls))
        .put("size", size?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: JSONObject.NULL)
        .put("color", color?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: JSONObject.NULL)
        .put("description", description?.trim()?.takeIf { it.isNotEmpty() }?.take(4000) ?: JSONObject.NULL)
        .put("contact_method", if (contactMethod == "chat") "chat" else "whatsapp")

      val response = request(
        "POST",
        "/rest/v1/ads",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "return=representation",
      )
      val rows = JSONArray(response)
      if (rows.length() == 0) throw IOException("لم تُرجع قاعدة البيانات الإعلان بعد الحفظ")
      parseAd(rows.getJSONObject(0))
    } catch (error: Exception) {
      if (uploadedPaths.isNotEmpty()) {
        runCatching {
          val prefixes = JSONArray(uploadedPaths)
          request(
            "DELETE",
            "/storage/v1/object/$BUCKET",
            token,
            JSONObject().put("prefixes", prefixes).toString().toByteArray(Charsets.UTF_8),
            "application/json",
          )
        }
      }
      throw error
    }
  }

  private suspend fun getOrCreateProfile(
    user: FirebaseUser,
    token: String,
    sellerName: String,
  ): String {
    val uid = user.uid
    val encodedUid = Uri.encode(uid)
    val lookup = request(
      "GET",
      "/rest/v1/profiles?select=id&firebase_uid=eq.$encodedUid",
      token,
    )
    val existing = JSONArray(lookup)
    if (existing.length() > 0) return existing.getJSONObject(0).getString("id")

    val payload = JSONObject()
      .put("firebase_uid", uid)
      .put("full_name", sellerName)
      .put("phone", user.phoneNumber.orEmpty())
      .put("email", user.email.orEmpty().trim().lowercase().take(150))
    return try {
      val created = request(
        "POST",
        "/rest/v1/profiles",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "return=representation",
      )
      val rows = JSONArray(created)
      if (rows.length() == 0) throw IOException("تعذر إنشاء سجل المعلن في Supabase")
      rows.getJSONObject(0).getString("id")
    } catch (error: Exception) {
      // Handle the rare case where two ad submissions create the profile simultaneously.
      val retry = JSONArray(
        request("GET", "/rest/v1/profiles?select=id&firebase_uid=eq.$encodedUid", token)
      )
      if (retry.length() > 0) retry.getJSONObject(0).getString("id") else throw error
    }
  }

  suspend fun updateAd(
    user: FirebaseUser?,
    adId: String,
    title: String,
    price: Double,
    category: StoreCategory,
    sellerName: String,
    whatsappNumber: String,
    keptImageUrls: List<String>,
    newImageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String?,
  ): AdModel {
    val signedInUser = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً لتعديل الإعلان")
    val uid = signedInUser.uid
    val token = firebaseToken(signedInUser)
      ?: throw IllegalStateException("تعذر الحصول على رمز Firebase؛ سجّل الدخول مجدداً")
    require(adId.isNotBlank()) { "معرف الإعلان غير صالح" }
    require(category != StoreCategory.ALL) { "يرجى اختيار قسم صالح للإعلان" }

    val restrictions = try {
      fetchCurrentUserRestrictions(signedInUser)
    } catch (err: Exception) {
      throw IllegalStateException("تعذر التحقق من صلاحية التعديل؛ تحقق من اتصالك وأعد المحاولة", err)
    }
    if (restrictions.isDeleted) {
      throw IllegalStateException("تم حذف هذا الحساب نهائياً من قبل الإدارة")
    }
    if (restrictions.isRestricted || restrictions.restrictPosting) {
      throw IllegalStateException("تم تقييد حسابك ومنعك من تعديل الإعلانات من قبل الإدارة")
    }

    val cleanTitle = title.trim()
    require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) { "يرجى كتابة اسم الصنف (حتى 160 حرفاً)" }
    val cleanSeller = sellerName.trim()
    require(cleanSeller.isNotEmpty() && cleanSeller.length <= 100) { "اسم المعلن مطلوب" }
    require(price >= 0.0) { "يرجى إدخال سعر صحيح" }
    if (contactMethod == "whatsapp" && normalizePhone(whatsappNumber).length < 8) {
      throw IllegalArgumentException("أدخل رقم واتساب صحيحاً")
    }
    require(newImageFiles.all { it.first.isNotEmpty() && it.first.size <= MAX_IMAGE_BYTES }) {
      "يجب ألا يتجاوز حجم كل صورة 10 ميغابايت"
    }

    val encodedId = Uri.encode(adId)
    val encodedUid = Uri.encode(uid)
    val existing = JSONArray(
      request(
        "GET",
        "/rest/v1/ads?select=id,user_id,firebase_uid,image_url,image_urls&id=eq.$encodedId",
        token,
      )
    )
    if (existing.length() == 0) {
      throw IllegalStateException("الإعلان غير موجود")
    }

    val row = existing.getJSONObject(0)
    val rowUid = row.optCleanString("firebase_uid")
    val rowProfileId = row.optCleanString("user_id")
    val myProfileId = if (rowUid == uid) null else lookupProfileId(uid, token)
    val isLegacyOwner = rowUid.isBlank() && myProfileId != null && rowProfileId == myProfileId
    val isOwner = (rowUid == uid) || isLegacyOwner
    if (!isOwner) {
      throw IllegalStateException("لا تملك صلاحية تعديل هذا الإعلان")
    }

    val oldImageUrls = buildList {
      val urls = row.optJSONArray("image_urls") ?: JSONArray()
      for (index in 0 until urls.length()) {
        val u = cleanNullableValue(urls.optString(index))
        if (u.isNotBlank()) add(u)
      }
      val primaryUrl = row.optCleanString("image_url")
      if (primaryUrl.isNotBlank() && primaryUrl !in this) {
        add(0, primaryUrl)
      }
    }
    val oldImageSet = oldImageUrls.toSet()
    val validKeptUrls = keptImageUrls
      .map { it.trim() }
      .filter { it.isNotBlank() && it in oldImageSet }
      .distinct()

    require((validKeptUrls.size + newImageFiles.size) in 1..4) {
      "اختر صورة واحدة إلى أربع صور"
    }

    val uploadedPaths = mutableListOf<String>()
    return try {
      val newImageUrls = newImageFiles.map { (bytes, extension) ->
        val ext = extension.lowercase().ifBlank { "jpg" }
          .let { if (it in listOf("jpg", "jpeg", "png", "webp")) it else "jpg" }
        val fileName = "${UUID.randomUUID()}.$ext"
        val objectPath = "$uid/$fileName"
        val mimeType = when (ext) {
          "png" -> "image/png"
          "webp" -> "image/webp"
          else -> "image/jpeg"
        }
        request(
          "POST",
          "/storage/v1/object/$BUCKET/$encodedUid/${Uri.encode(fileName)}",
          token,
          bytes,
          mimeType,
          extraHeaders = mapOf("x-upsert" to "false"),
        )
        uploadedPaths += objectPath
        "$BASE_URL/storage/v1/object/public/$BUCKET/$encodedUid/${Uri.encode(fileName)}"
      }

      val finalImageUrls = (validKeptUrls + newImageUrls).take(4)
      val cleanPhone = if (contactMethod == "whatsapp") normalizePhone(whatsappNumber).take(30) else ""
      val payload = JSONObject()
        .put("title", cleanTitle)
        .put("price", price)
        .put("category", category.title)
        .put("seller_name", cleanSeller)
        .put("whatsapp_number", cleanPhone)
        .put("image_url", finalImageUrls.first())
        .put("image_urls", JSONArray(finalImageUrls))
        .put("size", size?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: JSONObject.NULL)
        .put("color", color?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: JSONObject.NULL)
        .put("description", description?.trim()?.takeIf { it.isNotEmpty() }?.take(4000) ?: JSONObject.NULL)
        .put("contact_method", if (contactMethod == "chat") "chat" else "whatsapp")
      if (isLegacyOwner) {
        payload.put("firebase_uid", uid)
      }

      val ownershipFilter = if (rowUid == uid) {
        "firebase_uid=eq.$encodedUid"
      } else {
        "user_id=eq.${Uri.encode(myProfileId!!)}"
      }
      val response = request(
        "PATCH",
        "/rest/v1/ads?id=eq.$encodedId&$ownershipFilter",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "return=representation",
      )
      val rows = JSONArray(response)
      if (rows.length() == 0) {
        throw IllegalStateException("لا تملك صلاحية تعديل هذا الإعلان")
      }
      val updatedAd = parseAd(rows.getJSONObject(0))
      val keptSet = finalImageUrls.toSet()
      oldImageUrls.filterNot { it in keptSet }.forEach { removedUrl ->
        deleteStorageObjectByPublicUrl(removedUrl, token)
      }
      updatedAd
    } catch (error: Exception) {
      if (uploadedPaths.isNotEmpty()) {
        runCatching {
          val prefixes = JSONArray(uploadedPaths)
          request(
            "DELETE",
            "/storage/v1/object/$BUCKET",
            token,
            JSONObject().put("prefixes", prefixes).toString().toByteArray(Charsets.UTF_8),
            "application/json",
          )
        }
      }
      throw error
    }
  }

  suspend fun deleteAd(user: FirebaseUser?, adId: String) {
    val signedInUser = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val uid = signedInUser.uid
    val token = firebaseToken(signedInUser)
      ?: throw IllegalStateException("تعذر الحصول على رمز Firebase")
    require(adId.isNotBlank()) { "معرف الإعلان غير صالح" }

    val restrictions = try {
      fetchCurrentUserRestrictions(signedInUser)
    } catch (err: Exception) {
      throw IllegalStateException("تعذر التحقق من صلاحية الحذف؛ تحقق من اتصالك وأعد المحاولة", err)
    }
    if (restrictions.isDeleted) {
      throw IllegalStateException("تم حذف هذا الحساب نهائياً من قبل الإدارة")
    }

    val encodedId = Uri.encode(adId)
    val encodedUid = Uri.encode(uid)
    val existing = JSONArray(
      request(
        "GET",
        "/rest/v1/ads?select=id,user_id,firebase_uid,image_urls,image_url&id=eq.$encodedId",
        token,
      )
    )
    if (existing.length() == 0) throw IllegalStateException("الإعلان غير موجود")

    val row = existing.getJSONObject(0)
    val rowUid = row.optCleanString("firebase_uid")
    val rowProfileId = row.optCleanString("user_id")
    val myProfileId = if (rowUid == uid) null else lookupProfileId(uid, token)
    val isLegacyOwner = rowUid.isBlank() && myProfileId != null && rowProfileId == myProfileId
    val isOwner = (rowUid == uid) || isLegacyOwner
    val canDeleteAsStaff = if (isOwner) {
      false
    } else {
      runCatching { hasStaffPermission(signedInUser, StaffPermissionKey.DELETE_ADS) }.getOrDefault(false)
    }
    if (!isOwner && !canDeleteAsStaff) {
      throw IllegalStateException("لا تملك صلاحية حذف هذا الإعلان")
    }

    val publicUrls = buildSet {
      val primaryUrl = row.optCleanString("image_url")
      if (primaryUrl.isNotBlank()) add(primaryUrl)
      val urls = row.optJSONArray("image_urls") ?: JSONArray()
      for (index in 0 until urls.length()) {
        val u = cleanNullableValue(urls.optString(index))
        if (u.isNotBlank()) add(u)
      }
    }

    val deleteFilter = if (isOwner) {
      val ownershipFilter = if (rowUid == uid) {
        "firebase_uid=eq.$encodedUid"
      } else {
        "user_id=eq.${Uri.encode(myProfileId!!)}"
      }
      "id=eq.$encodedId&$ownershipFilter"
    } else {
      "id=eq.$encodedId"
    }
    val deletedRaw = request(
      "DELETE",
      "/rest/v1/ads?$deleteFilter",
      token,
      prefer = "return=representation",
    )
    val deletedRows = JSONArray(deletedRaw)
    if (deletedRows.length() == 0) {
      throw IllegalStateException("لا تملك صلاحية حذف هذا الإعلان")
    }
    publicUrls.forEach { publicUrl ->
      deleteStorageObjectByPublicUrl(publicUrl, token)
    }
  }

  private suspend fun deleteStorageObjectByPublicUrl(publicUrl: String?, token: String) {
    if (publicUrl.isNullOrBlank() || publicUrl == "null") return
    val marker = "/storage/v1/object/public/$BUCKET/"
    if (!publicUrl.contains(marker)) return
    val rawObjectPath = publicUrl.substringAfter(marker).substringBefore("?").trimStart('/')
    if (rawObjectPath.isBlank()) return
    val encodedPath = rawObjectPath
      .split("/")
      .filter { it.isNotBlank() }
      .joinToString("/") { segment -> Uri.encode(Uri.decode(segment)) }
    if (encodedPath.isBlank()) return
    runCatching {
      request(
        "DELETE",
        "/storage/v1/object/$BUCKET/$encodedPath",
        token,
        prefer = "return=minimal",
      )
    }
  }

  private fun parseAds(rows: JSONArray): List<AdModel> =
    (0 until rows.length()).map { parseAd(rows.getJSONObject(it)) }

  private fun parseAd(row: JSONObject): AdModel {
    val imageUrl = row.optCleanString("image_url")
    val storedImages = row.optJSONArray("image_urls") ?: JSONArray()
    val imageUrls = (0 until storedImages.length())
      .map { cleanNullableValue(storedImages.optString(it)) }
      .filter { it.isNotBlank() }
      .ifEmpty { listOf(imageUrl).filter { it.isNotBlank() } }
    val rawFirebaseUid = row.optCleanString("firebase_uid")
    val rawProfileId = row.optCleanString("user_id")
    return AdModel(
      id = row.optCleanString("id"),
      userId = rawFirebaseUid.ifBlank { rawProfileId },
      profileId = rawProfileId,
      title = row.optCleanString("title"),
      price = row.optDouble("price", 0.0),
      category = row.optCleanString("category"),
      sellerName = row.optCleanString("seller_name"),
      whatsappNumber = row.optCleanString("whatsapp_number"),
      imageUrl = imageUrl,
      imageUrls = imageUrls,
      size = row.optCleanString("size").ifBlank { null },
      color = row.optCleanString("color").ifBlank { null },
      description = row.optCleanString("description").ifBlank { null },
      contactMethod = row.optCleanString("contact_method", "whatsapp"),
      createdAt = parseTimestamp(row.optCleanString("created_at")),
      updatedAt = row.optCleanString("updated_at").ifBlank { null }?.let(::parseTimestamp),
    )
  }

  private fun parseTimestamp(value: String): Timestamp? =
    AnalyticsAggregator.parseInstantOrNull(value)?.let { Timestamp(it.epochSecond, it.nano) }

  internal fun isStatusActiveAt(expiresAt: String, serverNow: Instant): Boolean {
    if (expiresAt.isBlank()) return false
    val expiryInstant = runCatching { OffsetDateTime.parse(expiresAt).toInstant() }
      .getOrElse { return false }
    return expiryInstant.isAfter(serverNow)
  }

  suspend fun fetchStatuses(
    user: FirebaseUser?,
    localSeenIds: Set<String> = emptySet(),
  ): List<StoreStatusModel> {
    val token = firebaseToken(user)
    val (raw, serverNow) = try {
      executeRequest(
        "GET",
        "/rest/v1/store_statuses?select=*&order=created_at.desc&limit=50",
        token,
      )
    } catch (e: IOException) {
      if (isMissingTableError(e)) {
        return emptyList()
      }
      throw e
    }
    val remoteSeenIds = if (user != null && token != null) {
      runCatching {
        val seenRaw = request(
          "GET",
          "/rest/v1/store_status_views?select=status_id&viewer_key=eq.${Uri.encode(user.uid)}",
          token,
        )
        val arr = JSONArray(seenRaw)
        buildSet {
          for (i in 0 until arr.length()) {
            arr.getJSONObject(i).optString("status_id").takeIf { it.isNotBlank() }?.let(::add)
          }
        }
      }.getOrDefault(emptySet())
    } else {
      emptySet()
    }
    val seenIds = localSeenIds + remoteSeenIds
    val rows = JSONArray(raw)
    return (0 until rows.length()).mapNotNull { index ->
      val row = rows.getJSONObject(index)
      val expiresAt = row.optString("expires_at")
      if (serverNow != null && !isStatusActiveAt(expiresAt, serverNow)) {
        return@mapNotNull null
      }
      val id = row.optString("id")
      StoreStatusModel(
        id = id,
        userId = row.optString("firebase_uid"),
        authorName = row.optString("author_name", "معلن").ifBlank { "معلن" },
        caption = row.optString("caption", ""),
        imageUrl = row.optString("image_url").takeIf { it.isNotBlank() && it != "null" },
        backgroundColor = row.optString("background_color", "#1B4D46").ifBlank { "#1B4D46" },
        createdAt = row.optString("created_at"),
        expiresAt = expiresAt,
        viewsCount = row.optInt("views_count", 0).coerceAtLeast(0),
        isSeen = id in seenIds,
      )
    }
  }

  suspend fun recordStatusView(
    user: FirebaseUser?,
    statusId: String,
    deviceKey: String,
  ): Int? {
    if (statusId.isBlank()) return null
    val token = firebaseToken(user)
    val payload = JSONObject()
      .put("p_status_id", statusId)
      .put("p_device_key", deviceKey)
    return try {
      val raw = request(
        "POST",
        "/rest/v1/rpc/record_store_status_view",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
      ).trim()
      raw.toIntOrNull()
    } catch (_: Exception) {
      null
    }
  }

  suspend fun createStatus(
    user: FirebaseUser?,
    authorName: String,
    caption: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
  ): StoreStatusModel {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً لنشر حالة")
    val uid = signedIn.uid
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val restrictions = try {
      fetchCurrentUserRestrictions(signedIn)
    } catch (err: Exception) {
      throw IllegalStateException("تعذر التحقق من صلاحية نشر الحالات؛ تحقق من اتصالك وأعد المحاولة", err)
    }
    if (!restrictions.profileExists) {
      throw IllegalStateException("ملف حسابك غير مكتمل في قاعدة البيانات؛ أعد تسجيل الدخول أو أكمل ملفك أولاً")
    }
    if (restrictions.isDeleted) {
      throw IllegalStateException("تم حذف هذا الحساب نهائياً من قبل الإدارة")
    }
    if (restrictions.isRestricted || restrictions.restrictPosting) {
      throw IllegalStateException("تم تقييد حسابك ومنعك من نشر الحالات أو الإعلانات")
    }
    val cleanCaption = caption.trim().take(400)
    require(cleanCaption.isNotEmpty() || imageBytes != null) { "أضف صورة أو نصاً للحالة" }
    val cleanColor = backgroundColor.trim().uppercase().takeIf { it.matches(Regex("^#[0-9A-F]{6}$")) } ?: "#1B4D46"
    val cleanAuthor = authorName.trim().ifBlank { signedIn.displayName?.trim().orEmpty() }.ifBlank { "معلن" }.take(80)

    var uploadedPath: String? = null
    var imageUrl: String? = null
    return try {
      if (imageBytes != null) {
        require(imageBytes.isNotEmpty() && imageBytes.size <= MAX_IMAGE_BYTES) {
          "يجب ألا يتجاوز حجم الصورة 10 ميغابايت"
        }
        val fileName = "status-${UUID.randomUUID()}.jpg"
        uploadedPath = "$uid/$fileName"
        request(
          "POST",
          "/storage/v1/object/$BUCKET/${Uri.encode(uid)}/${Uri.encode(fileName)}",
          token,
          imageBytes,
          "image/jpeg",
          extraHeaders = mapOf("x-upsert" to "false"),
        )
        imageUrl = "$BASE_URL/storage/v1/object/public/$BUCKET/${Uri.encode(uid)}/${Uri.encode(fileName)}"
      }

      val payload = JSONObject()
        .put("firebase_uid", uid)
        .put("author_name", cleanAuthor)
        .put("caption", cleanCaption)
        .put("image_url", imageUrl ?: JSONObject.NULL)
        .put("background_color", cleanColor)

      val response = request(
        "POST",
        "/rest/v1/store_statuses",
        token,
        payload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        "return=representation",
      )
      val rows = JSONArray(response)
      if (rows.length() == 0) throw IOException("لم يتم حفظ الحالة")
      val row = rows.getJSONObject(0)
      StoreStatusModel(
        id = row.optString("id"),
        userId = row.optString("firebase_uid"),
        authorName = row.optString("author_name", cleanAuthor),
        caption = row.optString("caption", cleanCaption),
        imageUrl = row.optString("image_url").takeIf { it.isNotBlank() && it != "null" },
        backgroundColor = row.optString("background_color", cleanColor),
        createdAt = row.optString("created_at"),
        expiresAt = row.optString("expires_at"),
        viewsCount = row.optInt("views_count", 0).coerceAtLeast(0),
        isSeen = false,
      )
    } catch (error: Exception) {
      if (uploadedPath != null) {
        runCatching {
          request(
            "DELETE",
            "/storage/v1/object/$BUCKET",
            token,
            JSONObject().put("prefixes", JSONArray().put(uploadedPath))
              .toString().toByteArray(Charsets.UTF_8),
            "application/json",
          )
        }
      }
      throw error
    }
  }

  suspend fun deleteStatus(user: FirebaseUser?, statusId: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    require(statusId.isNotBlank()) { "معرف الحالة غير صالح" }
    val canDeleteAnyStatus = runCatching { hasStaffPermission(signedIn, StaffPermissionKey.DELETE_STATUSES) }.getOrDefault(false)
    val filter = if (canDeleteAnyStatus) {
      "id=eq.${Uri.encode(statusId)}"
    } else {
      "id=eq.${Uri.encode(statusId)}&firebase_uid=eq.${Uri.encode(signedIn.uid)}"
    }
    val oldImageUrl = runCatching {
      val rows = JSONArray(request("GET", "/rest/v1/store_statuses?select=image_url&$filter", token))
      if (rows.length() > 0) rows.getJSONObject(0).optString("image_url").takeIf { it.isNotBlank() && it != "null" }
      else null
    }.getOrNull()
    val deletedRaw = request(
      "DELETE",
      "/rest/v1/store_statuses?select=id&$filter",
      token,
      prefer = "return=representation",
    )
    val deletedRows = JSONArray(deletedRaw)
    if (deletedRows.length() == 0) {
      throw IllegalStateException("لا تملك صلاحية حذف هذه الحالة أو لم تعد موجودة")
    }
    deleteStorageObjectByPublicUrl(oldImageUrl, token)
  }

  suspend fun sendSupportMessage(
    user: FirebaseUser?,
    senderName: String,
    contactInfo: String,
    message: String,
  ) {
    val cleanName = senderName.trim().take(100)
    val cleanContact = contactInfo.trim().take(150)
    val cleanMessage = message.trim().take(2000)
    require(cleanName.isNotEmpty() && cleanContact.isNotEmpty() && cleanMessage.isNotEmpty()) {
      "يرجى تعبئة جميع الحقول"
    }
    val token = firebaseToken(user)
    val basePayload = JSONObject()
      .put("sender_name", cleanName)
      .put("phone_or_email", cleanContact)
      .put("message", cleanMessage)
    val fullPayload = JSONObject(basePayload.toString()).apply {
      if (user != null) put("firebase_uid", user.uid)
    }
    try {
      request(
        "POST",
        "/rest/v1/contact_messages",
        token,
        fullPayload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        prefer = "return=minimal",
      )
    } catch (e: IOException) {
      val msg = e.message.orEmpty()
      if (msg.contains("firebase_uid") || msg.contains("PGRST204")) {
        request(
          "POST",
          "/rest/v1/contact_messages",
          token,
          basePayload.toString().toByteArray(Charsets.UTF_8),
          "application/json",
          prefer = "return=minimal",
        )
      } else {
        throw e
      }
    }
  }

  suspend fun fetchSupportMessages(user: FirebaseUser?, isAdmin: Boolean): List<SupportMessageModel> {
    val signedIn = user ?: return emptyList()
    val token = firebaseToken(signedIn) ?: return emptyList()
    val query = if (isAdmin) {
      "/rest/v1/contact_messages?select=*&order=is_read.asc,created_at.desc&limit=200"
    } else {
      "/rest/v1/contact_messages?select=*&firebase_uid=eq.${Uri.encode(signedIn.uid)}&order=created_at.desc&limit=100"
    }
    val raw = try {
      request("GET", query, token)
    } catch (e: IOException) {
      if (isMissingTableError(e, extraMissingColumnCodes = setOf("42703", "PGRST204"))) {
        return emptyList()
      }
      throw e
    }
    val rows = JSONArray(raw)
    return (0 until rows.length()).map { index ->
      val row = rows.getJSONObject(index)
      SupportMessageModel(
        id = row.optString("id"),
        senderName = row.optString("sender_name", "مستخدم"),
        phoneOrEmail = row.optString("phone_or_email", ""),
        message = row.optString("message", ""),
        userId = row.optString("firebase_uid").takeIf { it.isNotBlank() && it != "null" },
        isRead = row.optBoolean("is_read", false),
        adminReply = row.optString("admin_reply").takeIf { it.isNotBlank() && it != "null" },
        createdAt = row.optString("created_at"),
        repliedAt = row.optString("replied_at").takeIf { it.isNotBlank() && it != "null" },
      )
    }
  }

  suspend fun markSupportMessageRead(user: FirebaseUser?, messageId: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_SUPPORT, "لا تملك صلاحية إدارة رسائل الدعم")
    require(messageId.isNotBlank()) { "معرف الرسالة غير صالح" }
    val payload = JSONObject()
      .put("is_read", true)
      .put("read_at", Instant.now().toString())
    request(
      "PATCH",
      "/rest/v1/contact_messages?id=eq.${Uri.encode(messageId)}",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      prefer = "return=minimal",
    )
  }

  suspend fun markSupportMessagesRead(user: FirebaseUser?, messageIds: List<String>) {
    val cleanIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (cleanIds.isEmpty()) return
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_SUPPORT, "لا تملك صلاحية إدارة رسائل الدعم")
    val safeIds = cleanIds.filter { id -> id.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' } }
    if (safeIds.size != cleanIds.size) {
      cleanIds.forEach { id -> markSupportMessageRead(signedIn, id) }
      return
    }
    val nowIso = Instant.now().toString()
    val payload = JSONObject()
      .put("is_read", true)
      .put("read_at", nowIso)
    request(
      "PATCH",
      "/rest/v1/contact_messages?id=in.(${safeIds.joinToString(",")})",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      prefer = "return=minimal",
    )
  }

  suspend fun markAllSupportMessagesRead(user: FirebaseUser?) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_SUPPORT, "لا تملك صلاحية إدارة رسائل الدعم")
    val payload = JSONObject()
      .put("is_read", true)
      .put("read_at", Instant.now().toString())
    request(
      "PATCH",
      "/rest/v1/contact_messages?is_read=eq.false",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      prefer = "return=minimal",
    )
  }

  suspend fun replySupportMessage(user: FirebaseUser?, messageId: String, reply: String): String {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_SUPPORT, "لا تملك صلاحية الرد على رسائل الدعم")
    val cleanReply = reply.trim().take(2000)
    require(messageId.isNotBlank() && cleanReply.isNotEmpty()) { "أدخل نص الرد" }
    val nowIso = Instant.now().toString()
    val payload = JSONObject()
      .put("admin_reply", cleanReply)
      .put("replied_at", nowIso)
      .put("is_read", true)
      .put("read_at", nowIso)
    request(
      "PATCH",
      "/rest/v1/contact_messages?id=eq.${Uri.encode(messageId)}",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      prefer = "return=minimal",
    )
    return nowIso
  }

  suspend fun replySupportThreadMessage(
    user: FirebaseUser?,
    targetMessage: SupportMessageModel,
    newReply: String,
  ): Pair<String, String> {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_SUPPORT, "لا تملك صلاحية الرد على رسائل الدعم")
    val cleanReply = newReply.trim().take(1500)
    require(targetMessage.id.isNotBlank() && cleanReply.isNotEmpty()) { "أدخل نص الرد" }
    val nowIso = Instant.now().toString()
    val encodedReply =
      if (targetMessage.adminReply.isNullOrBlank()) {
        cleanReply
      } else {
        SupportChatCodec.appendReplyToRaw(
          existingRaw = targetMessage.adminReply,
          existingFallbackTime = targetMessage.repliedAt,
          newReply = cleanReply,
          newTimeIso = nowIso,
        )
      }
    val payload = JSONObject()
      .put("admin_reply", encodedReply)
      .put("replied_at", nowIso)
      .put("is_read", true)
      .put("read_at", nowIso)
    request(
      "PATCH",
      "/rest/v1/contact_messages?id=eq.${Uri.encode(targetMessage.id)}",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
      prefer = "return=minimal",
    )
    return encodedReply to nowIso
  }

  suspend fun deleteSupportMessage(user: FirebaseUser?, messageId: String) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    requireStaffPermission(signedIn, StaffPermissionKey.MANAGE_SUPPORT, "لا تملك صلاحية حذف رسائل الدعم")
    require(messageId.isNotBlank()) { "معرف الرسالة غير صالح" }
    request(
      "DELETE",
      "/rest/v1/contact_messages?id=eq.${Uri.encode(messageId)}",
      token,
      prefer = "return=minimal",
    )
  }

  suspend fun setUserVerifiedBadge(user: FirebaseUser?, profileId: String, verified: Boolean) {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول أولاً")
    val token = firebaseToken(signedIn, forceRefresh = true)
      ?: throw IllegalStateException("تعذر التحقق من الجلسة")
    require(fetchCurrentStaffRole(signedIn, forceRefreshToken = true) == "admin") {
      "إدارة شارة التوثيق متاحة للأدمن العام فقط"
    }
    require(profileId.isNotBlank()) { "معرف المستخدم غير صالح" }

    val payload = JSONObject()
      .put("p_user_id", profileId.trim())
      .put("p_verified", verified)
    val response = request(
      "POST",
      "/rest/v1/rpc/set_user_verified_badge",
      token,
      payload.toString().toByteArray(Charsets.UTF_8),
      "application/json",
    )
    if (response.isNotBlank() && response != "null") {
      val json = runCatching { JSONObject(response) }.getOrNull()
      if (json != null && json.has("success") && !json.optBoolean("success", true)) {
        throw IllegalStateException(json.optString("error", "تعذر تحديث شارة التوثيق"))
      }
    }
  }

  suspend fun registerFcmToken(
    user: FirebaseUser?,
    tokenStr: String,
    deviceInfo: String = "android",
  ): Result<Unit> {
    val signedIn = user ?: return Result.failure(IllegalStateException("غير مسجل الدخول"))
    val cleanToken = tokenStr.trim()
    if (cleanToken.isEmpty()) return Result.failure(IllegalArgumentException("رمز FCM فارغ"))
    val cleanDevice = deviceInfo.trim().ifBlank { "android" }.take(120)
    val authToken = firebaseTokenWithTimeout(signedIn, timeoutMs = 8_000L)
      ?: return Result.failure(IllegalStateException("تعذر الحصول على رمز المصادقة"))

    return try {
      val rpcPayload = JSONObject()
        .put("p_fcm_token", cleanToken)
        .put("p_device_info", cleanDevice)
      request(
        method = "POST",
        path = "/rest/v1/rpc/upsert_my_fcm_token",
        token = authToken,
        body = rpcPayload.toString().toByteArray(Charsets.UTF_8),
        contentType = "application/json",
        connectTimeoutMs = 8_000,
        readTimeoutMs = 10_000,
      )
      Result.success(Unit)
    } catch (ce: CancellationException) {
      throw ce
    } catch (err: Exception) {
      Log.w("SupabaseAdsClient", "FCM token registration failed: ${err.message}")
      Result.failure(err)
    }
  }

  suspend fun unregisterFcmToken(
    user: FirebaseUser?,
    tokenStr: String,
  ): Result<Unit> {
    val signedIn = user ?: return Result.success(Unit)
    val cleanToken = tokenStr.trim()
    if (cleanToken.isEmpty()) return Result.success(Unit)
    val authToken = firebaseTokenWithTimeout(signedIn, timeoutMs = 2_500L)
      ?: return Result.success(Unit)

    return try {
      val rpcPayload = JSONObject().put("p_fcm_token", cleanToken)
      request(
        method = "POST",
        path = "/rest/v1/rpc/delete_my_fcm_token",
        token = authToken,
        body = rpcPayload.toString().toByteArray(Charsets.UTF_8),
        contentType = "application/json",
        connectTimeoutMs = 3_000,
        readTimeoutMs = 4_000,
      )
      Result.success(Unit)
    } catch (ce: CancellationException) {
      throw ce
    } catch (err: Exception) {
      Log.w("SupabaseAdsClient", "FCM token removal failed: ${err.message}")
      Result.failure(err)
    }
  }

  @Volatile
  private var clickTrackingSchemaMissing: Boolean = false

  suspend fun recordAppClick(
    user: FirebaseUser?,
    eventType: AppClickEventType,
    targetId: String? = null,
    deviceKey: String? = null,
  ) {
    if (clickTrackingSchemaMissing) return
    val token = user?.let { runCatching { firebaseToken(it) }.getOrNull() }
    val cleanTarget = targetId?.trim()?.takeIf { it.isNotBlank() && it != "null" }?.take(120)
    val cleanDevice = deviceKey?.trim()?.takeIf { it.isNotBlank() && it != "null" }?.take(120)

    val rpcPayload = JSONObject().put("p_event_type", eventType.key)
    if (cleanTarget != null) rpcPayload.put("p_target_id", cleanTarget)
    if (cleanDevice != null) rpcPayload.put("p_device_key", cleanDevice)

    try {
      request(
        "POST",
        "/rest/v1/rpc/record_app_click",
        token,
        rpcPayload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
      )
      return
    } catch (err: Exception) {
      val msg = err.message.orEmpty()
      val isMissingRpc =
        isMissingTableError(err, extraMissingColumnCodes = setOf("PGRST202", "42883")) ||
          msg.contains("record_app_click", ignoreCase = true)
      if (!isMissingRpc) {
        Log.w("SupabaseAdsClient", "record_app_click failed: ${err.message}")
        return
      }
    }

    val rowPayload = JSONObject()
      .put("event_type", eventType.key)
      .apply {
        if (cleanTarget != null) put("target_id", cleanTarget)
        val uid = user?.uid?.trim()?.takeIf { it.isNotBlank() }
        if (token != null && uid != null) put("actor_uid", uid)
        if (cleanDevice != null) put("device_key", cleanDevice)
      }
    try {
      request(
        "POST",
        "/rest/v1/app_click_events",
        token,
        rowPayload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
        prefer = "return=minimal",
      )
    } catch (err: Exception) {
      if (isMissingTableError(err)) {
        clickTrackingSchemaMissing = true
      } else {
        Log.w("SupabaseAdsClient", "app_click_events insert failed: ${err.message}")
      }
    }
  }

  suspend fun fetchAdminAnalytics(
    user: FirebaseUser?,
    localSnapshot: LocalClickSnapshot = LocalClickSnapshot(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): AdminAnalyticsSummary {
    val signedIn = user ?: throw IllegalStateException("يرجى تسجيل الدخول")
    val token = firebaseToken(signedIn) ?: throw IllegalStateException("تعذر التحقق من جلسة الدخول")
    val role = fetchCurrentStaffRole(signedIn)
    require(role in setOf("admin", "supervisor", "monitor", "assistant")) {
      "هذه الصلاحية متاحة لفريق الإدارة فقط"
    }
    if (role != "admin") {
      requireStaffPermission(signedIn, StaffPermissionKey.VIEW_USERS, "لا تملك صلاحية عرض إحصائيات التطبيق")
    }

    val now = Instant.now()
    val bounds = AnalyticsAggregator.periodBoundaries(now = now, zoneId = zoneId)
    val rpcPayload = JSONObject()
      .put("p_day_start", bounds.dayStartInstant.toString())
      .put("p_month_start", bounds.monthStartInstant.toString())
      .put("p_yesterday_start", bounds.yesterdayStartInstant.toString())
      .put("p_tz", zoneId.id)

    try {
      val response = request(
        "POST",
        "/rest/v1/rpc/get_admin_app_analytics",
        token,
        rpcPayload.toString().toByteArray(Charsets.UTF_8),
        "application/json",
      )
      clickTrackingSchemaMissing = false
      val parsed = JSONObject(response)
      return AnalyticsAggregator.fromServerJson(
        json = parsed,
        localSnapshot = localSnapshot,
        zoneId = zoneId,
        now = now,
      )
    } catch (err: Exception) {
      val msg = err.message.orEmpty()
      val isMissingRpc =
        isMissingTableError(err, extraMissingColumnCodes = setOf("PGRST202", "42883")) ||
          msg.contains("get_admin_app_analytics", ignoreCase = true)
      if (!isMissingRpc) {
        throw err
      }
    }

    val createdAtList = fetchAllActiveProfileTimestamps(token)
    var clicksBackendReady = true
    val clickRecords = try {
      val records = fetchAllClickEvents(token)
      clickTrackingSchemaMissing = false
      records
    } catch (err: Exception) {
      if (isMissingTableError(err)) {
        clickTrackingSchemaMissing = true
        clicksBackendReady = false
        emptyList()
      } else {
        throw err
      }
    }

    return AnalyticsAggregator.buildSummaryFromRaw(
      userCreatedAtList = createdAtList,
      clickEvents = clickRecords,
      clicksBackendReady = clicksBackendReady,
      localSnapshot = localSnapshot,
      zoneId = zoneId,
      now = now,
    )
  }

  private suspend fun fetchAllActiveProfileTimestamps(token: String): List<String> {
    val result = mutableListOf<String>()
    var offset = 0
    val pageSize = 1000
    var supportsIsDeleted = true
    for (page in 0 until 50) {
      val selectCols = if (supportsIsDeleted) "created_at,is_deleted" else "created_at"
      val raw = try {
        request(
          "GET",
          "/rest/v1/profiles?select=$selectCols&order=created_at.asc&limit=$pageSize&offset=$offset",
          token,
        )
      } catch (e: IOException) {
        if (supportsIsDeleted && isMissingColumnError(e, setOf("is_deleted"))) {
          supportsIsDeleted = false
          request(
            "GET",
            "/rest/v1/profiles?select=created_at&order=created_at.asc&limit=$pageSize&offset=$offset",
            token,
          )
        } else {
          throw e
        }
      }
      val rows = JSONArray(raw)
      for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        if (supportsIsDeleted && row.optBoolean("is_deleted", false)) continue
        result += row.optString("created_at").takeIf { it != "null" }.orEmpty()
      }
      if (rows.length() < pageSize) break
      offset += pageSize
    }
    return result
  }

  private suspend fun fetchAllClickEvents(token: String): List<RawClickEventRecord> {
    val result = mutableListOf<RawClickEventRecord>()
    var offset = 0
    val pageSize = 1000
    for (page in 0 until 50) {
      val raw = request(
        "GET",
        "/rest/v1/app_click_events?select=event_type,created_at&order=created_at.desc&limit=$pageSize&offset=$offset",
        token,
      )
      val rows = JSONArray(raw)
      for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        result += RawClickEventRecord(
          eventType = row.optString("event_type").takeIf { it != "null" }.orEmpty(),
          createdAt = row.optString("created_at").takeIf { it != "null" }.orEmpty(),
        )
      }
      if (rows.length() < pageSize) break
      offset += pageSize
    }
    return result
  }

  private fun normalizePhone(rawPhone: String): String {
    val digitsOnly = rawPhone.filter { it.isDigit() }
    return when {
      digitsOnly.startsWith("00") -> digitsOnly.drop(2)
      digitsOnly.startsWith("7") && digitsOnly.length == 9 -> "967$digitsOnly"
      else -> digitsOnly
    }
  }
}


