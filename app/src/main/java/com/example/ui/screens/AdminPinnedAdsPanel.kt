package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AdModel
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText

@Composable
internal fun AdminPinnedAdsPanel(
  pinnedAdIds: List<String>,
  availableAds: List<AdModel>,
  isSaving: Boolean,
  feedback: String?,
  feedbackIsError: Boolean,
  onTogglePinAd: (AdModel) -> Unit,
  onMovePinnedAd: (String, Boolean) -> Unit,
  onUnpinAd: (String) -> Unit,
  onRefresh: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val adsById = remember(availableAds) { availableAds.associateBy { it.id } }

  val filteredAds = remember(availableAds, searchQuery, pinnedAdIds) {
    val q = searchQuery.trim().lowercase()
    val matching = if (q.isBlank()) {
      availableAds
    } else {
      availableAds.filter { ad ->
        ad.title.lowercase().contains(q) ||
          ad.sellerName.lowercase().contains(q) ||
          ad.category.lowercase().contains(q) ||
          ad.id.lowercase().contains(q)
      }
    }
    matching.take(30)
  }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("admin_pinned_ads_panel"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "تثبيت البطاقات الإعلانية في الأعلى",
          color = DarkPetrolGreen,
          fontSize = 16.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = "اختر أي بطاقة إعلانية ليتم تثبيتها في مقدمة الصفحة الرئيسية لجميع المستخدمين",
          color = DarkTextOnGold,
          fontSize = 12.sp,
        )
      }
      IconButton(
        onClick = onRefresh,
        modifier = Modifier.size(48.dp).testTag("refresh_pinned_ads_button"),
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = "تحديث الإعلانات المثبتة", tint = DarkPetrolGreen)
      }
    }

    if (isSaving) {
      LinearProgressIndicator(
        color = DarkPetrolGreen,
        trackColor = DarkPetrolGreen.copy(alpha = 0.15f),
        modifier = Modifier.fillMaxWidth(),
      )
    }

    if (!feedback.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (feedbackIsError) SoftErrorRed.copy(alpha = 0.1f) else WhatsAppGreen.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, if (feedbackIsError) SoftErrorRed else WhatsAppGreen),
        modifier = Modifier.fillMaxWidth().testTag("pinned_ads_feedback_banner"),
      ) {
        Text(
          text = feedback,
          color = if (feedbackIsError) SoftErrorRed else DarkPetrolGreen,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(10.dp),
        )
      }
    }

    // Current pinned queue in priority order
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = PureWhite,
      border = BorderStroke(1.dp, HeroGoldTitle.copy(alpha = 0.7f)),
      modifier = Modifier.fillMaxWidth().testTag("pinned_ads_current_list"),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "البطاقات المثبتة حالياً (${pinnedAdIds.size})",
          color = DarkPetrolGreen,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
        )
        if (pinnedAdIds.isEmpty()) {
          Text(
            text = "لا توجد بطاقات مثبتة حالياً. يمكنك تثبيت أي بطاقة من القائمة أدناه أو مباشرة من الصفحة الرئيسية.",
            color = DarkTextOnGold,
            fontSize = 12.sp,
          )
        } else {
          pinnedAdIds.forEachIndexed { idx, adId ->
            val ad = adsById[adId]
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CreamGoldSelected.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.18f)),
              modifier = Modifier.fillMaxWidth().testTag("pinned_queue_item_$adId"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = DarkPetrolGreen,
                ) {
                  Text(
                    text = "#${idx + 1}",
                    color = WhiteText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                Box(
                  modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(PureWhite),
                  contentAlignment = Alignment.Center,
                ) {
                  val thumb = ad?.gallery?.firstOrNull()
                  if (!thumb.isNullOrBlank()) {
                    AsyncImage(
                      model = thumb,
                      contentDescription = ad.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(20.dp))
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = ad?.title ?: "إعلان ($adId)",
                    color = DarkPetrolGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = if (ad != null) "${ad.sellerName} • ${ad.formattedPrice}" else "محفوظ في الأعلى",
                    color = DarkTextOnGold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = { onMovePinnedAd(adId, true) },
                  enabled = !isSaving && idx > 0,
                  modifier = Modifier.size(48.dp).testTag("pinned_move_up_$adId"),
                ) {
                  Icon(
                    Icons.Filled.ArrowUpward,
                    contentDescription = "رفع للأعلى",
                    tint = if (idx > 0) DarkPetrolGreen else Color.Gray,
                  )
                }
                IconButton(
                  onClick = { onMovePinnedAd(adId, false) },
                  enabled = !isSaving && idx < pinnedAdIds.lastIndex,
                  modifier = Modifier.size(48.dp).testTag("pinned_move_down_$adId"),
                ) {
                  Icon(
                    Icons.Filled.ArrowDownward,
                    contentDescription = "إنزال للأسفل",
                    tint = if (idx < pinnedAdIds.lastIndex) DarkPetrolGreen else Color.Gray,
                  )
                }
                IconButton(
                  onClick = { onUnpinAd(adId) },
                  enabled = !isSaving,
                  modifier = Modifier.size(48.dp).testTag("pinned_remove_$adId"),
                ) {
                  Icon(
                    Icons.Filled.Close,
                    contentDescription = "إلغاء التثبيت",
                    tint = SoftErrorRed,
                  )
                }
              }
            }
          }
        }
      }
    }

    HorizontalDivider(color = DarkPetrolGreen.copy(alpha = 0.16f))

    // Browse & toggle any ad card
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      label = { Text("ابحث عن إعلان أو معلن للتثبيت") },
      leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DarkPetrolGreen) },
      singleLine = true,
      colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = DarkPetrolGreen,
        unfocusedBorderColor = DarkPetrolGreen.copy(alpha = 0.45f),
        focusedTextColor = DarkTextOnGold,
        unfocusedTextColor = DarkTextOnGold,
      ),
      modifier = Modifier.fillMaxWidth().testTag("pinned_ads_search_input"),
    )

    if (filteredAds.isEmpty()) {
      Text(
        text = "لا توجد إعلانات مطابقة للبحث حالياً.",
        color = DarkTextOnGold,
        fontSize = 12.sp,
      )
    } else {
      filteredAds.forEach { ad ->
        val isPinned = ad.id in pinnedAdIds
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = PureWhite,
          border = BorderStroke(1.dp, if (isPinned) HeroGoldTitle else DarkPetrolGreen.copy(alpha = 0.15f)),
          modifier = Modifier.fillMaxWidth().testTag("pinned_candidate_row_${ad.id}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(CreamGoldSelected),
              contentAlignment = Alignment.Center,
            ) {
              val thumb = ad.gallery.firstOrNull()
              if (!thumb.isNullOrBlank()) {
                AsyncImage(
                  model = thumb,
                  contentDescription = ad.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Icon(Icons.Filled.Image, contentDescription = null, tint = DarkPetrolGreen)
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = ad.title,
                color = DarkPetrolGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${ad.sellerName} • ${ad.category}",
                color = DarkTextOnGold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = ad.formattedPrice,
                color = WhatsAppGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
            }
            if (isPinned) {
              OutlinedButton(
                onClick = { onTogglePinAd(ad) },
                enabled = !isSaving,
                border = BorderStroke(1.dp, SoftErrorRed),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_toggle_pin_${ad.id}"),
              ) {
                Icon(Icons.Filled.PushPin, contentDescription = null, tint = SoftErrorRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("إلغاء التثبيت", color = SoftErrorRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            } else {
              Button(
                onClick = { onTogglePinAd(ad) },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_toggle_pin_${ad.id}"),
              ) {
                Icon(Icons.Filled.PushPin, contentDescription = null, tint = WhiteText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("تثبيت في الأعلى", color = WhiteText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}
