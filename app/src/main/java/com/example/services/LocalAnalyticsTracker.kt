package com.example.services

import android.content.Context
import com.example.data.model.AnalyticsAggregator
import com.example.data.model.AppClickEventType
import com.example.data.model.LocalClickSnapshot
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

object LocalAnalyticsTracker {
  private const val PREFS_NAME = "matjar_app_analytics_prefs"
  private const val KEY_DEVICE_KEY = "device_analytics_key"
  private const val KEY_CLICK_LOG = "click_event_log_v1"
  private const val RETENTION_MS = 95L * 24L * 60L * 60L * 1000L
  private const val MAX_STORED_RECORDS = 5000

  private val lock = Any()

  fun getOrCreateDeviceKey(context: Context): String = synchronized(lock) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val existing = prefs.getString(KEY_DEVICE_KEY, null)?.trim()
    if (!existing.isNullOrBlank()) return@synchronized existing
    val generated = UUID.randomUUID().toString()
    prefs.edit().putString(KEY_DEVICE_KEY, generated).apply()
    generated
  }

  fun recordClick(
    context: Context,
    eventType: AppClickEventType,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    synchronized(lock) {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val cutoff = nowEpochMs - RETENTION_MS
      val retained = readEntriesLocked(prefs.getString(KEY_CLICK_LOG, null).orEmpty())
        .filter { it.first >= cutoff }
        .toMutableList()
      retained.add(nowEpochMs to eventType.key)
      val trimmed = if (retained.size > MAX_STORED_RECORDS) {
        retained.takeLast(MAX_STORED_RECORDS)
      } else {
        retained
      }
      val serialized = trimmed.joinToString("\n") { "${it.first}|${it.second}" }
      prefs.edit().putString(KEY_CLICK_LOG, serialized).apply()
    }
  }

  fun snapshot(
    context: Context,
    zoneId: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
  ): LocalClickSnapshot = synchronized(lock) {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val entries = readEntriesLocked(prefs.getString(KEY_CLICK_LOG, null).orEmpty())
    val bounds = AnalyticsAggregator.periodBoundaries(now = now, zoneId = zoneId)
    val currentMonth = YearMonth.from(bounds.today)

    var todayCount = 0
    var monthCount = 0
    val byTypeToday = mutableMapOf<String, Int>()
    val byTypeMonth = mutableMapOf<String, Int>()

    entries.forEach { (epochMs, typeKey) ->
      val date = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
      if (date == bounds.today) {
        todayCount += 1
        byTypeToday[typeKey] = (byTypeToday[typeKey] ?: 0) + 1
      }
      if (YearMonth.from(date) == currentMonth && !date.isAfter(bounds.today)) {
        monthCount += 1
        byTypeMonth[typeKey] = (byTypeMonth[typeKey] ?: 0) + 1
      }
    }

    LocalClickSnapshot(
      clicksToday = todayCount,
      clicksThisMonth = monthCount,
      clicksTotal = entries.size,
      clicksByTypeToday = byTypeToday.entries.sortedByDescending { it.value }.associate { it.key to it.value },
      clicksByTypeMonth = byTypeMonth.entries.sortedByDescending { it.value }.associate { it.key to it.value },
    )
  }

  fun clearForTests(context: Context) {
    synchronized(lock) {
      context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
    }
  }

  private fun readEntriesLocked(raw: String): List<Pair<Long, String>> {
    if (raw.isBlank()) return emptyList()
    return raw.lineSequence().mapNotNull { line ->
      val idx = line.indexOf('|')
      if (idx <= 0 || idx >= line.lastIndex) return@mapNotNull null
      val ts = line.substring(0, idx).toLongOrNull() ?: return@mapNotNull null
      val key = line.substring(idx + 1).trim()
      if (key.isEmpty()) null else ts to key
    }.toList()
  }
}
