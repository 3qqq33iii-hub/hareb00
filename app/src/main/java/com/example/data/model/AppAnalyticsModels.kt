package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AppClickEventType(val key: String, val arabicLabel: String) {
  AD_OPEN("ad_open", "فتح تفاصيل الإعلانات"),
  AD_WHATSAPP("ad_whatsapp", "التواصل عبر واتساب"),
  AD_CHAT("ad_chat", "الدردشة الخاصة"),
  AD_SHARE("ad_share", "مشاركة الإعلانات"),
  SELLER_OPEN("seller_open", "فتح صفحة معلن"),
  CATEGORY_CLICK("category_click", "اختيار الأقسام"),
  BANNER_CLICK("banner_click", "الإعلان العلوي المميز"),
  STATUS_OPEN("status_open", "مشاهدة الحالات"),
  CREATE_AD_CLICK("create_ad_click", "زر إنشاء إعلان"),
  NAV_CLICK("nav_click", "التنقل بين التبويبات"),
  BELL_CLICK("bell_click", "جرس الإشعارات");

  companion object {
    fun labelFor(key: String): String =
      entries.firstOrNull { it.key == key }?.arabicLabel ?: key
  }
}

data class DailyAnalyticsPoint(
  val dateIso: String,
  val newUsersCount: Int,
  val clicksCount: Int,
)

data class RawClickEventRecord(
  val eventType: String,
  val createdAt: String,
)

data class LocalClickSnapshot(
  val clicksToday: Int = 0,
  val clicksThisMonth: Int = 0,
  val clicksTotal: Int = 0,
  val clicksByTypeToday: Map<String, Int> = emptyMap(),
  val clicksByTypeMonth: Map<String, Int> = emptyMap(),
)

data class AdminAnalyticsSummary(
  val newUsersToday: Int = 0,
  val newUsersYesterday: Int = 0,
  val newUsersThisMonth: Int = 0,
  val totalUsers: Int = 0,
  val clicksToday: Int = 0,
  val clicksYesterday: Int = 0,
  val clicksThisMonth: Int = 0,
  val clicksTotal: Int = 0,
  val clicksByTypeToday: Map<String, Int> = emptyMap(),
  val clicksByTypeMonth: Map<String, Int> = emptyMap(),
  val dailySeries: List<DailyAnalyticsPoint> = emptyList(),
  val clicksBackendReady: Boolean = true,
  val localClicksToday: Int = 0,
  val localClicksThisMonth: Int = 0,
  val localClicksByTypeToday: Map<String, Int> = emptyMap(),
  val localClicksByTypeMonth: Map<String, Int> = emptyMap(),
  val activeDateLabel: String = "",
  val activeMonthLabel: String = "",
  val generatedAtIso: String = "",
)

object AnalyticsAggregator {
  private val arabicLocale = Locale("ar")
  private val dayLabelFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd", arabicLocale)
  private val monthLabelFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", arabicLocale)

  fun parseInstantOrNull(raw: String?): Instant? {
    val clean = raw?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
    return runCatching { OffsetDateTime.parse(clean).toInstant() }
      .getOrElse { runCatching { Instant.parse(clean) }.getOrNull() }
  }

  fun periodBoundaries(
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): PeriodBoundaries {
    val today = now.atZone(zoneId).toLocalDate()
    val yesterday = today.minusDays(1)
    val monthStart = today.withDayOfMonth(1)
    return PeriodBoundaries(
      today = today,
      yesterday = yesterday,
      monthStart = monthStart,
      dayStartInstant = today.atStartOfDay(zoneId).toInstant(),
      yesterdayStartInstant = yesterday.atStartOfDay(zoneId).toInstant(),
      monthStartInstant = monthStart.atStartOfDay(zoneId).toInstant(),
      activeDateLabel = today.format(dayLabelFormatter),
      activeMonthLabel = today.format(monthLabelFormatter),
    )
  }

  data class PeriodBoundaries(
    val today: LocalDate,
    val yesterday: LocalDate,
    val monthStart: LocalDate,
    val dayStartInstant: Instant,
    val yesterdayStartInstant: Instant,
    val monthStartInstant: Instant,
    val activeDateLabel: String,
    val activeMonthLabel: String,
  )

  fun buildSummaryFromRaw(
    userCreatedAtList: List<String>,
    clickEvents: List<RawClickEventRecord>,
    clicksBackendReady: Boolean,
    localSnapshot: LocalClickSnapshot = LocalClickSnapshot(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
  ): AdminAnalyticsSummary {
    val bounds = periodBoundaries(now = now, zoneId = zoneId)
    val currentMonth = YearMonth.from(bounds.today)

    var usersToday = 0
    var usersYesterday = 0
    var usersThisMonth = 0
    var usersTotal = 0
    val usersByDay = mutableMapOf<LocalDate, Int>()

    userCreatedAtList.forEach { raw ->
      usersTotal += 1
      val instant = parseInstantOrNull(raw) ?: return@forEach
      val date = instant.atZone(zoneId).toLocalDate()
      if (date == bounds.today) usersToday += 1
      if (date == bounds.yesterday) usersYesterday += 1
      if (YearMonth.from(date) == currentMonth && !date.isAfter(bounds.today)) {
        usersThisMonth += 1
        usersByDay[date] = (usersByDay[date] ?: 0) + 1
      }
    }

    var clicksToday = 0
    var clicksYesterday = 0
    var clicksThisMonth = 0
    var clicksTotal = 0
    val clicksByDay = mutableMapOf<LocalDate, Int>()
    val byTypeToday = mutableMapOf<String, Int>()
    val byTypeMonth = mutableMapOf<String, Int>()

    if (clicksBackendReady) {
      clickEvents.forEach { event ->
        clicksTotal += 1
        val instant = parseInstantOrNull(event.createdAt) ?: return@forEach
        val date = instant.atZone(zoneId).toLocalDate()
        val type = event.eventType.trim()
        if (date == bounds.today) {
          clicksToday += 1
          if (type.isNotEmpty()) {
            byTypeToday[type] = (byTypeToday[type] ?: 0) + 1
          }
        }
        if (date == bounds.yesterday) {
          clicksYesterday += 1
        }
        if (YearMonth.from(date) == currentMonth && !date.isAfter(bounds.today)) {
          clicksThisMonth += 1
          clicksByDay[date] = (clicksByDay[date] ?: 0) + 1
          if (type.isNotEmpty()) {
            byTypeMonth[type] = (byTypeMonth[type] ?: 0) + 1
          }
        }
      }
    }

    val series = buildDailySeries(
      monthStart = bounds.monthStart,
      today = bounds.today,
      usersByDay = usersByDay,
      clicksByDay = clicksByDay,
    )

    return AdminAnalyticsSummary(
      newUsersToday = usersToday,
      newUsersYesterday = usersYesterday,
      newUsersThisMonth = usersThisMonth,
      totalUsers = usersTotal,
      clicksToday = clicksToday,
      clicksYesterday = clicksYesterday,
      clicksThisMonth = clicksThisMonth,
      clicksTotal = clicksTotal,
      clicksByTypeToday = byTypeToday.toSortedMap(),
      clicksByTypeMonth = byTypeMonth.toSortedMap(),
      dailySeries = series,
      clicksBackendReady = clicksBackendReady,
      localClicksToday = localSnapshot.clicksToday,
      localClicksThisMonth = localSnapshot.clicksThisMonth,
      localClicksByTypeToday = localSnapshot.clicksByTypeToday,
      localClicksByTypeMonth = localSnapshot.clicksByTypeMonth,
      activeDateLabel = bounds.activeDateLabel,
      activeMonthLabel = bounds.activeMonthLabel,
      generatedAtIso = now.toString(),
    )
  }

  fun fromServerJson(
    json: JSONObject,
    localSnapshot: LocalClickSnapshot = LocalClickSnapshot(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
  ): AdminAnalyticsSummary {
    val bounds = periodBoundaries(now = now, zoneId = zoneId)
    val dailyMap = mutableMapOf<String, DailyAnalyticsPoint>()
    val seriesArray = json.optJSONArray("daily_series") ?: JSONArray()
    for (i in 0 until seriesArray.length()) {
      val item = seriesArray.optJSONObject(i) ?: continue
      val dateStr = item.optString("date").trim()
      if (dateStr.isNotBlank() && dateStr != "null") {
        dailyMap[dateStr] = DailyAnalyticsPoint(
          dateIso = dateStr,
          newUsersCount = item.optInt("users_count", 0),
          clicksCount = item.optInt("clicks_count", 0),
        )
      }
    }

    val filledSeries = mutableListOf<DailyAnalyticsPoint>()
    var cursor = bounds.monthStart
    while (!cursor.isAfter(bounds.today)) {
      val iso = cursor.toString()
      filledSeries += dailyMap[iso] ?: DailyAnalyticsPoint(
        dateIso = iso,
        newUsersCount = 0,
        clicksCount = 0,
      )
      cursor = cursor.plusDays(1)
    }

    return AdminAnalyticsSummary(
      newUsersToday = json.optInt("users_today", 0),
      newUsersYesterday = json.optInt("users_yesterday", 0),
      newUsersThisMonth = json.optInt("users_month", 0),
      totalUsers = json.optInt("users_total", 0),
      clicksToday = json.optInt("clicks_today", 0),
      clicksYesterday = json.optInt("clicks_yesterday", 0),
      clicksThisMonth = json.optInt("clicks_month", 0),
      clicksTotal = json.optInt("clicks_total", 0),
      clicksByTypeToday = parseCountMap(json.optJSONObject("clicks_by_type_today")),
      clicksByTypeMonth = parseCountMap(json.optJSONObject("clicks_by_type_month")),
      dailySeries = filledSeries,
      clicksBackendReady = true,
      localClicksToday = localSnapshot.clicksToday,
      localClicksThisMonth = localSnapshot.clicksThisMonth,
      localClicksByTypeToday = localSnapshot.clicksByTypeToday,
      localClicksByTypeMonth = localSnapshot.clicksByTypeMonth,
      activeDateLabel = bounds.activeDateLabel,
      activeMonthLabel = bounds.activeMonthLabel,
      generatedAtIso = json.optString("generated_at").takeIf { it.isNotBlank() && it != "null" }
        ?: now.toString(),
    )
  }

  private fun parseCountMap(obj: JSONObject?): Map<String, Int> {
    if (obj == null) return emptyMap()
    val result = linkedMapOf<String, Int>()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val v = obj.optInt(k, 0)
      if (v > 0) result[k] = v
    }
    return result.entries.sortedByDescending { it.value }.associate { it.key to it.value }
  }

  private fun buildDailySeries(
    monthStart: LocalDate,
    today: LocalDate,
    usersByDay: Map<LocalDate, Int>,
    clicksByDay: Map<LocalDate, Int>,
  ): List<DailyAnalyticsPoint> {
    val list = mutableListOf<DailyAnalyticsPoint>()
    var cursor = monthStart
    while (!cursor.isAfter(today)) {
      list += DailyAnalyticsPoint(
        dateIso = cursor.toString(),
        newUsersCount = usersByDay[cursor] ?: 0,
        clicksCount = clicksByDay[cursor] ?: 0,
      )
      cursor = cursor.plusDays(1)
    }
    return list
  }
}
