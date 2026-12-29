package com.example.data.model

import org.json.JSONArray

const val PINNED_ADS_SETTINGS_ID = "pinned_ads"

object PinnedAdsCodec {
  private const val MAX_PINNED_ADS = 100

  fun parsePinnedIds(raw: String?): List<String> {
    val clean = raw?.trim().orEmpty()
    if (clean.isBlank() || clean == "null" || !clean.startsWith("[")) return emptyList()
    return runCatching {
      val array = JSONArray(clean)
      buildList {
        val seen = hashSetOf<String>()
        for (i in 0 until array.length()) {
          val id = array.optString(i).trim()
          if (id.isNotBlank() && id != "null" && seen.add(id)) {
            add(id)
            if (size >= MAX_PINNED_ADS) break
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  fun encodePinnedIds(ids: List<String>): String {
    val normalized = normalizeIds(ids)
    return JSONArray().apply {
      normalized.forEach { put(it) }
    }.toString()
  }

  fun normalizeIds(ids: List<String>): List<String> =
    ids.asSequence()
      .map { it.trim() }
      .filter { it.isNotBlank() && it != "null" }
      .distinct()
      .take(MAX_PINNED_ADS)
      .toList()

  fun sortAdsWithPinnedFirst(
    ads: List<AdModel>,
    pinnedIds: List<String>,
  ): List<AdModel> {
    if (ads.isEmpty() || pinnedIds.isEmpty()) return ads
    val rankById = pinnedIds.withIndex().associate { it.value to it.index }
    val pinned = mutableListOf<AdModel>()
    val regular = mutableListOf<AdModel>()
    ads.forEach { ad ->
      if (rankById.containsKey(ad.id)) {
        pinned.add(ad)
      } else {
        regular.add(ad)
      }
    }
    if (pinned.isEmpty()) return ads
    pinned.sortBy { rankById[it.id] ?: Int.MAX_VALUE }
    return pinned + regular
  }

  fun togglePin(current: List<String>, adId: String): List<String> {
    val cleanId = adId.trim()
    if (cleanId.isBlank() || cleanId == "null") return current
    val cleanList = normalizeIds(current)
    return if (cleanId in cleanList) {
      cleanList.filterNot { it == cleanId }
    } else {
      (listOf(cleanId) + cleanList).take(MAX_PINNED_ADS)
    }
  }

  fun movePinned(current: List<String>, adId: String, moveUp: Boolean): List<String> {
    val cleanList = normalizeIds(current).toMutableList()
    val index = cleanList.indexOf(adId.trim())
    if (index < 0) return cleanList
    val targetIndex = if (moveUp) index - 1 else index + 1
    if (targetIndex !in cleanList.indices) return cleanList
    val item = cleanList.removeAt(index)
    cleanList.add(targetIndex, item)
    return cleanList
  }
}
