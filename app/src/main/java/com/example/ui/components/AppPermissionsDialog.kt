package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText

@Composable
fun AppPermissionsOnboardingDialog(
  isDeviceNotificationsEnabled: Boolean,
  isStudioAccessAllowed: Boolean,
  isRingtoneAccessAllowed: Boolean,
  onDismiss: () -> Unit,
  onRequestNotificationsPermission: () -> Unit,
  onToggleStudioAccess: (Boolean) -> Unit,
  onToggleRingtoneAccess: (Boolean) -> Unit,
  onAllowAllAndContinue: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = CreamGoldSelected,
      shadowElevation = 18.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 24.dp)
        .widthIn(max = 560.dp)
        .testTag("app_permissions_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(DarkPetrolGreen)
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            modifier = Modifier.size(38.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "أذونات التطبيق والوصول",
              color = WhiteText,
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = "السماح بالإشعارات والاستديو والنغمات",
              color = WhiteText.copy(alpha = 0.85f),
              fontSize = 12.sp,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("permissions_dialog_close_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق نافذة الأذونات",
              tint = WhiteText,
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 540.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "مرحباً بك في متجر حريب! لتشغيل التنبيهات وإضافة صور الإعلانات والحالات وتخصيص نغمات الجرس، يرجى منح الأذونات التالية:",
            color = DarkTextOnGold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
          )

          // 1. Notifications permission card
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth().testTag("onboarding_notifications_card"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              PermissionHeaderRow(
                icon = Icons.Filled.NotificationsActive,
                title = "إذن الإشعارات",
                description = "استقبال تنبيهات الرسائل الفورية وردود الدعم على الهاتف.",
                isGranted = isDeviceNotificationsEnabled,
                grantedText = "مفعّل",
                pendingText = "مطلوب السماح",
              )
              if (!isDeviceNotificationsEnabled) {
                Button(
                  onClick = onRequestNotificationsPermission,
                  colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_notifications_action_button"),
                ) {
                  Text("السماح بإذن الإشعارات", color = WhiteText, fontWeight = FontWeight.Bold)
                }
              }
            }
          }

          // 2. Studio / Gallery permission card
          PermissionToggleCard(
            icon = Icons.Filled.PhotoLibrary,
            title = "إذن الاستديو والصور",
            description = "السماح بفتح الاستديو لاختيار صور الإعلانات والحالات بأمان عبر منتقي النظام.",
            isAllowed = isStudioAccessAllowed,
            onToggle = onToggleStudioAccess,
            cardTag = "onboarding_studio_card",
            switchTag = "onboarding_studio_switch",
          )

          // 3. Ringtones / Audio permission card
          PermissionToggleCard(
            icon = Icons.Filled.MusicNote,
            title = "إذن النغمات والأصوات",
            description = "السماح باختيار نغمات الإشعارات من نغمات الهاتف أو ملفات الصوت.",
            isAllowed = isRingtoneAccessAllowed,
            onToggle = onToggleRingtoneAccess,
            cardTag = "onboarding_ringtone_card",
            switchTag = "onboarding_ringtone_switch",
          )

          Button(
            onClick = onAllowAllAndContinue,
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("allow_all_permissions_button"),
          ) {
            Text(
              text = "السماح بالكل والمتابعة",
              color = WhiteText,
              fontSize = 15.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          }

          OutlinedButton(
            onClick = onDismiss,
            border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("skip_permissions_onboarding_button"),
          ) {
            Text(
              text = "حفظ الإعدادات الحالية والمتابعة",
              color = DarkPetrolGreen,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionHeaderRow(
  icon: ImageVector,
  title: String,
  description: String,
  isGranted: Boolean,
  grantedText: String,
  pendingText: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(
          if (isGranted) WhatsAppGreen.copy(alpha = 0.14f) else Color(0xFFFFF3E0),
        ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (isGranted) WhatsAppGreen else Color(0xFFD97706),
        modifier = Modifier.size(22.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = title,
          color = DarkPetrolGreen,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.weight(1f, fill = false),
        )
        Surface(
          shape = RoundedCornerShape(50),
          color = if (isGranted) WhatsAppGreen else Color(0xFFD97706),
        ) {
          Text(
            text = if (isGranted) grantedText else pendingText,
            color = WhiteText,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
      }
      Text(
        text = description,
        color = DarkTextOnGold.copy(alpha = 0.8f),
        fontSize = 12.sp,
      )
    }
  }
}

@Composable
private fun PermissionToggleCard(
  icon: ImageVector,
  title: String,
  description: String,
  isAllowed: Boolean,
  onToggle: (Boolean) -> Unit,
  cardTag: String,
  switchTag: String,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = PureWhite,
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.2f)),
    modifier = Modifier.fillMaxWidth().testTag(cardTag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .clickable { onToggle(!isAllowed) }
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(
            if (isAllowed) WhatsAppGreen.copy(alpha = 0.14f) else Color(0xFFFFF3E0),
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (isAllowed) WhatsAppGreen else Color(0xFFD97706),
          modifier = Modifier.size(22.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = title,
            color = DarkPetrolGreen,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            shape = RoundedCornerShape(50),
            color = if (isAllowed) WhatsAppGreen else Color(0xFFD97706),
          ) {
            Text(
              text = if (isAllowed) "مسموح" else "بانتظار السماح",
              color = WhiteText,
              fontSize = 10.sp,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = description,
          color = DarkTextOnGold.copy(alpha = 0.8f),
          fontSize = 12.sp,
        )
      }
      Switch(
        checked = isAllowed,
        onCheckedChange = onToggle,
        colors = SwitchDefaults.colors(
          checkedThumbColor = WhiteText,
          checkedTrackColor = WhatsAppGreen,
          uncheckedThumbColor = WhiteText,
          uncheckedTrackColor = DarkPetrolGreen.copy(alpha = 0.35f),
        ),
        modifier = Modifier.testTag(switchTag),
      )
    }
  }
}
