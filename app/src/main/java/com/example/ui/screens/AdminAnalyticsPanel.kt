package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.AppClickEventType
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText

private enum class AnalyticsPeriodFilter {
  DAY,
  MONTH,
}

@Composable
internal fun AdminAnalyticsPanel(
  summary: AdminAnalyticsSummary?,
  isLoading: Boolean,
  errorMessage: String?,
  onRefresh: () -> Unit,
) {
  var selectedPeriod by remember { mutableStateOf(AnalyticsPeriodFilter.DAY) }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("admin_analytics_panel"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "إحصائيات المستخدمين والنقرات",
          color = DarkPetrolGreen,
          fontSize = 16.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = "أرقام فعلية مباشرة من قاعدة البيانات دون أي تخمين",
          color = DarkTextOnGold,
          fontSize = 12.sp,
        )
      }
      IconButton(
        onClick = onRefresh,
        modifier = Modifier.size(48.dp).testTag("analytics_refresh_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "تحديث الإحصائيات",
          tint = DarkPetrolGreen,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PeriodToggleButton(
        label = "إحصائيات اليوم",
        icon = Icons.Filled.Today,
        selected = selectedPeriod == AnalyticsPeriodFilter.DAY,
        testTag = "analytics_tab_day",
        onClick = { selectedPeriod = AnalyticsPeriodFilter.DAY },
        modifier = Modifier.weight(1f),
      )
      PeriodToggleButton(
        label = "إحصائيات الشهر",
        icon = Icons.Filled.CalendarMonth,
        selected = selectedPeriod == AnalyticsPeriodFilter.MONTH,
        testTag = "analytics_tab_month",
        onClick = { selectedPeriod = AnalyticsPeriodFilter.MONTH },
        modifier = Modifier.weight(1f),
      )
    }

    if (isLoading && summary == null) {
      Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = DarkPetrolGreen)
      }
      return
    }

    if (!errorMessage.isNullOrBlank()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, SoftErrorRed.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("analytics_error_banner"),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = errorMessage,
            color = SoftErrorRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
          OutlinedButton(
            onClick = onRefresh,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("إعادة التحميل", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    val active = summary ?: return

    if (isLoading) {
      LinearProgressIndicator(
        color = DarkPetrolGreen,
        trackColor = DarkPetrolGreen.copy(alpha = 0.15f),
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // 2x2 Exact KPI Cards
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AnalyticsKpiCard(
        title = "المستخدمون الجدد اليوم",
        value = active.newUsersToday.toString(),
        subtitle = "أمس: ${active.newUsersYesterday} • الإجمالي: ${active.totalUsers}",
        icon = Icons.Filled.GroupAdd,
        accentColor = DarkPetrolGreen,
        highlighted = selectedPeriod == AnalyticsPeriodFilter.DAY,
        testTag = "analytics_users_today_card",
        modifier = Modifier.weight(1f),
      )
      AnalyticsKpiCard(
        title = "المستخدمون الجدد بالشهر",
        value = active.newUsersThisMonth.toString(),
        subtitle = active.activeMonthLabel.ifBlank { "الشهر الحالي" },
        icon = Icons.Filled.CalendarMonth,
        accentColor = Color(0xFF0B6E4F),
        highlighted = selectedPeriod == AnalyticsPeriodFilter.MONTH,
        testTag = "analytics_users_month_card",
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AnalyticsKpiCard(
        title = "نقرات التطبيق اليوم",
        value = if (active.clicksBackendReady) active.clicksToday.toString() else "—",
        subtitle = if (active.clicksBackendReady) {
          "أمس: ${active.clicksYesterday} • الإجمالي: ${active.clicksTotal}"
        } else {
          "نقرات هذا الجهاز اليوم: ${active.localClicksToday}"
        },
        icon = Icons.Filled.TouchApp,
        accentColor = Color(0xFF1565C0),
        highlighted = selectedPeriod == AnalyticsPeriodFilter.DAY,
        testTag = "analytics_clicks_today_card",
        modifier = Modifier.weight(1f),
      )
      AnalyticsKpiCard(
        title = "نقرات التطبيق بالشهر",
        value = if (active.clicksBackendReady) active.clicksThisMonth.toString() else "—",
        subtitle = if (active.clicksBackendReady) {
          active.activeMonthLabel.ifBlank { "الشهر الحالي" }
        } else {
          "نقرات هذا الجهاز بالشهر: ${active.localClicksThisMonth}"
        },
        icon = Icons.Filled.Analytics,
        accentColor = Color(0xFFB45309),
        highlighted = selectedPeriod == AnalyticsPeriodFilter.MONTH,
        testTag = "analytics_clicks_month_card",
        modifier = Modifier.weight(1f),
      )
    }

    if (!active.clicksBackendReady) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, HeroGoldTitle.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth().testTag("analytics_migration_notice"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = "تنبيه تفعيل تتبع النقرات",
            tint = Color(0xFFB45309),
            modifier = Modifier.size(20.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "أعداد المستخدمين الجدد حقيقية 100% ومحدّثة مباشرة من جدول الحسابات.",
              color = DarkPetrolGreen,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "لتجميع نقرات جميع المستخدمين عبر الأجهزة بدقة في قاعدة البيانات، نفّذ ملف الترحيل: supabase/migrations/20261226060000_app_analytics_clicks.sql (ولن يتم عرض أي أرقام نقرات تخمينية قبل تفعيله).",
              color = DarkTextOnGold,
              fontSize = 12.sp,
              lineHeight = 18.sp,
            )
          }
        }
      }
    }

    // Breakdown by interaction type for the selected period
    val breakdownMap = when {
      active.clicksBackendReady && selectedPeriod == AnalyticsPeriodFilter.DAY -> active.clicksByTypeToday
      active.clicksBackendReady && selectedPeriod == AnalyticsPeriodFilter.MONTH -> active.clicksByTypeMonth
      selectedPeriod == AnalyticsPeriodFilter.DAY -> active.localClicksByTypeToday
      else -> active.localClicksByTypeMonth
    }
    val breakdownHeader = when {
      active.clicksBackendReady && selectedPeriod == AnalyticsPeriodFilter.DAY ->
        "توزيع النقرات اليوم (${active.activeDateLabel})"
      active.clicksBackendReady ->
        "توزيع النقرات خلال الشهر (${active.activeMonthLabel})"
      selectedPeriod == AnalyticsPeriodFilter.DAY ->
        "نقرات هذا الجهاز اليوم (بانتظار تفعيل جدول النقرات)"
      else ->
        "نقرات هذا الجهاز هذا الشهر (بانتظار تفعيل جدول النقرات)"
    }

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = PureWhite,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
      modifier = Modifier.fillMaxWidth().testTag("analytics_breakdown_card"),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = breakdownHeader,
          color = DarkPetrolGreen,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
        )
        if (breakdownMap.isEmpty()) {
          Text(
            text = "لا توجد نقرات مسجلة في هذه الفترة حتى الآن.",
            color = DarkTextOnGold,
            fontSize = 12.sp,
          )
        } else {
          val maxCount = breakdownMap.values.maxOrNull()?.coerceAtLeast(1) ?: 1
          breakdownMap.entries.forEach { (typeKey, count) ->
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = AppClickEventType.labelFor(typeKey),
                  color = DarkTextOnGold,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = count.toString(),
                  color = DarkPetrolGreen,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.ExtraBold,
                )
              }
              LinearProgressIndicator(
                progress = { (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f) },
                color = DarkPetrolGreen,
                trackColor = CreamGoldSelected,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
              )
            }
          }
        }
      }
    }

    // Daily log table for the current month (exact daily numbers)
    val rowsToShow = remember(active.dailySeries, selectedPeriod) {
      if (selectedPeriod == AnalyticsPeriodFilter.DAY) {
        active.dailySeries.takeLast(7).reversed()
      } else {
        active.dailySeries.reversed()
      }
    }

    Surface(
      shape = RoundedCornerShape(14.dp),
      color = PureWhite,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
      modifier = Modifier.fillMaxWidth().testTag("analytics_daily_table"),
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = if (selectedPeriod == AnalyticsPeriodFilter.DAY) {
            "السجل اليومي (آخر 7 أيام)"
          } else {
            "السجل اليومي الكامل لشهر ${active.activeMonthLabel}"
          },
          color = DarkPetrolGreen,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
        )
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("التاريخ", color = DarkTextOnGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
          Text("مستخدمون جدد", color = DarkPetrolGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
          Text("النقرات", color = Color(0xFF1565C0), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
        }
        HorizontalDivider(color = DarkPetrolGreen.copy(alpha = 0.15f))
        if (rowsToShow.isEmpty()) {
          Text("لا توجد بيانات يومية متاحة.", color = DarkTextOnGold, fontSize = 12.sp)
        } else {
          rowsToShow.forEachIndexed { idx, point ->
            val highlightToday = idx == 0
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (highlightToday) CreamGoldSelected.copy(alpha = 0.65f) else Color.Transparent)
                .padding(horizontal = 6.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (highlightToday) "${point.dateIso} (اليوم)" else point.dateIso,
                color = DarkTextOnGold,
                fontSize = 12.sp,
                fontWeight = if (highlightToday) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1.3f),
              )
              Text(
                text = point.newUsersCount.toString(),
                color = if (point.newUsersCount > 0) WhatsAppGreen else DarkTextOnGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = if (active.clicksBackendReady) point.clicksCount.toString() else "—",
                color = if (point.clicksCount > 0) Color(0xFF1565C0) else DarkTextOnGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.9f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PeriodToggleButton(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (selected) {
    Button(
      onClick = onClick,
      colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      shape = RoundedCornerShape(12.dp),
      modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
    ) {
      Icon(icon, contentDescription = null, tint = WhiteText, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(label, color = WhiteText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
  } else {
    OutlinedButton(
      onClick = onClick,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.35f)),
      shape = RoundedCornerShape(12.dp),
      modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
    ) {
      Icon(icon, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(label, color = DarkPetrolGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun AnalyticsKpiCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  highlighted: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = PureWhite,
    border = BorderStroke(if (highlighted) 1.6.dp else 1.dp, if (highlighted) accentColor else accentColor.copy(alpha = 0.25f)),
    shadowElevation = if (highlighted) 3.dp else 1.dp,
    modifier = modifier.testTag(testTag),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(18.dp))
        Text(
          text = title,
          color = DarkTextOnGold,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
        )
      }
      Text(
        text = value,
        color = accentColor,
        fontSize = 24.sp,
        fontWeight = FontWeight.ExtraBold,
      )
      Text(
        text = subtitle,
        color = DarkTextOnGold.copy(alpha = 0.85f),
        fontSize = 11.sp,
        lineHeight = 15.sp,
      )
    }
  }
}
