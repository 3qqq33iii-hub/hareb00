package com.example.ui.components

import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.AdModel
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportUserConversation
import com.example.services.NotificationToneMode
import com.example.services.PushNotificationHelper
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState

@Composable
fun NotificationBellButton(
  unreadCount: Int,
  deviceNotificationsEnabled: Boolean = true,
  bellEnabled: Boolean = true,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "notification_bell_button",
) {
  val hasUnread = unreadCount > 0
  val effectiveEnabled = deviceNotificationsEnabled && bellEnabled
  Box(
    modifier = modifier.size(48.dp),
    contentAlignment = Alignment.Center,
  ) {
    IconButton(
      onClick = onClick,
      modifier = Modifier
        .size(48.dp)
        .testTag(testTag),
    ) {
      Surface(
        shape = CircleShape,
        color = DarkPetrolGreen.copy(alpha = 0.92f),
        border = BorderStroke(
          width = 1.5.dp,
          color = when {
            hasUnread -> HeroGoldTitle
            !effectiveEnabled -> Color(0xFFFFB300)
            else -> Color.White.copy(alpha = 0.78f)
          },
        ),
        shadowElevation = 4.dp,
        modifier = Modifier.size(38.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = when {
              !bellEnabled -> Icons.Filled.NotificationsOff
              hasUnread -> Icons.Filled.NotificationsActive
              else -> Icons.Outlined.Notifications
            },
            contentDescription = when {
              !bellEnabled -> "جرس الإشعارات متوقف"
              hasUnread -> "جرس الإشعارات: لديك $unreadCount إشعار غير مقروء"
              else -> "جرس الإشعارات"
            },
            tint = when {
              !bellEnabled -> Color(0xFFFFCC80)
              hasUnread -> Color(0xFFFFD54F)
              else -> WhiteText
            },
            modifier = Modifier.size(21.dp),
          )
        }
      }
    }

    if (hasUnread) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 1.dp, end = 1.dp)
          .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
          .clip(CircleShape)
          .background(SoftErrorRed)
          .border(1.5.dp, WhiteText, CircleShape)
          .padding(horizontal = 4.dp)
          .testTag("notification_bell_badge"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (unreadCount > 99) "99+" else unreadCount.toString(),
          color = WhiteText,
          fontSize = 9.sp,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          softWrap = false,
        )
      }
    } else if (!effectiveEnabled) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 4.dp, end = 4.dp)
          .size(11.dp)
          .clip(CircleShape)
          .background(Color(0xFFFFB300))
          .border(1.5.dp, WhiteText, CircleShape)
          .testTag("notification_bell_disabled_dot"),
      )
    }
  }
}

@Composable
fun NotificationCenterDialog(
  uiState: StoreUiState,
  isDeviceNotificationsEnabled: Boolean,
  isNotificationBellEnabled: Boolean = true,
  onDismiss: () -> Unit,
  onRefresh: () -> Unit,
  onEnableDeviceNotifications: () -> Unit,
  onOpenNotificationSettings: (() -> Unit)? = null,
  onOpenChat: (AdModel) -> Unit,
  onOpenAdByIdFallback: (String) -> Unit = {},
  onOpenSupport: () -> Unit,
  onOpenSupportConversation: (SupportUserConversation) -> Unit = { onOpenSupport() },
  onMarkAllSupportSeen: () -> Unit,
  onLoginClick: () -> Unit,
) {
  val unreadChatEntries = remember(uiState.unreadChatCounts) {
    uiState.unreadChatCounts.entries
      .filter { it.key.isNotBlank() && it.value > 0 }
      .sortedByDescending { it.value }
  }
  val unreadSupportConversations = remember(
    uiState.canManageSupportInbox,
    uiState.supportMessages,
    uiState.registeredUsers,
  ) {
    if (uiState.canManageSupportInbox) {
      SupportChatCodec.groupSupportConversations(uiState.supportMessages, uiState.registeredUsers)
        .filter { it.unreadCount > 0 }
    } else {
      emptyList()
    }
  }
  val unseenSupportReplies = uiState.unseenSupportReplyMessages
  val totalUnread = uiState.totalNotificationBellCount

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
        .widthIn(max = 580.dp)
        .testTag("notification_center_dialog"),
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
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "جرس الإشعارات",
              color = WhiteText,
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = if (totalUnread > 0) {
                "لديك $totalUnread تنبيه غير مقروء"
              } else {
                "لا توجد تنبيهات غير مقروءة"
              },
              color = if (totalUnread > 0) Color(0xFFFFD54F) else WhiteText.copy(alpha = 0.85f),
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
            )
          }
          if (onOpenNotificationSettings != null) {
            IconButton(
              onClick = onOpenNotificationSettings,
              modifier = Modifier.size(48.dp).testTag("open_notification_settings_from_center_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "إعدادات الإشعارات والنغمة",
                tint = WhiteText,
              )
            }
          }
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.size(48.dp).testTag("notifications_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "تحديث الإشعارات",
              tint = WhiteText,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("notifications_close_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق مركز الإشعارات",
              tint = WhiteText,
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Device / In-App Notification Status Banner
          if (!isNotificationBellEnabled) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFFFFF8E1),
              border = BorderStroke(1.dp, Color(0xFFD97706)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("bell_muted_by_user_card"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.NotificationsOff,
                    contentDescription = null,
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(22.dp),
                  )
                  Text(
                    text = "تم إيقاف جرس الإشعارات من إعدادات حسابك",
                    color = Color(0xFF7C2D12),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
                Text(
                  text = "لن تصلك التنبيهات المنبثقة حتى تعيد تشغيل جرس الإشعارات من الإعدادات.",
                  color = DarkTextOnGold,
                  fontSize = 12.sp,
                )
                if (onOpenNotificationSettings != null) {
                  Button(
                    onClick = onOpenNotificationSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .testTag("center_open_notification_settings_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Settings,
                      contentDescription = null,
                      tint = Color(0xFFFFD54F),
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = "إعدادات الإشعارات وتشغيل الجرس",
                      color = WhiteText,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          } else if (!isDeviceNotificationsEnabled) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFFFFF8E1),
              border = BorderStroke(1.dp, Color(0xFFD97706)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("device_notifications_disabled_card"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.NotificationsOff,
                    contentDescription = null,
                    tint = Color(0xFFD97706),
                    modifier = Modifier.size(22.dp),
                  )
                  Text(
                    text = "إشعارات الهاتف متوقفة حالياً",
                    color = Color(0xFF7C2D12),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
                Text(
                  text = "فعّل إشعارات الجهاز لتصلك تنبيهات رسائل الإعلانات وردود الدعم فوراً أعلى الشاشة حتى عند إغلاق التطبيق.",
                  color = DarkTextOnGold,
                  fontSize = 12.sp,
                )
                Button(
                  onClick = onEnableDeviceNotifications,
                  colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("enable_device_notifications_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = Color(0xFFFFD54F),
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "تفعيل جرس إشعارات الهاتف",
                    color = WhiteText,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          } else {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = DarkPetrolGreen.copy(alpha = 0.09f),
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("device_notifications_enabled_badge"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.NotificationsActive,
                  contentDescription = null,
                  tint = WhatsAppGreen,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "جرس الإشعارات وإشعارات الهاتف الفورية مفعّلة",
                  color = DarkPetrolGreen,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          if (!uiState.isAuthenticated) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = PureWhite,
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.18f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "سجّل الدخول لعرض إشعارات محادثات الإعلانات وردود الدعم والمساعدة",
                  color = DarkTextOnGold,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Medium,
                  textAlign = TextAlign.Center,
                )
                Button(
                  onClick = onLoginClick,
                  colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("notifications_login_button"),
                ) {
                  Text("تسجيل الدخول", color = WhiteText, fontWeight = FontWeight.Bold)
                }
              }
            }
          } else if (unreadChatEntries.isEmpty() && unreadSupportConversations.isEmpty() && unseenSupportReplies.isEmpty()) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = PureWhite,
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.15f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("notifications_empty_state"),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Notifications,
                  contentDescription = null,
                  tint = DarkPetrolGreen.copy(alpha = 0.45f),
                  modifier = Modifier.size(44.dp),
                )
                Text(
                  text = "لا توجد إشعارات جديدة حالياً",
                  color = DarkPetrolGreen,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "ستصلك التنبيهات هنا فور وصول رسالة جديدة حول إعلاناتك أو رد من فريق الدعم.",
                  color = DarkTextOnGold.copy(alpha = 0.78f),
                  fontSize = 12.5.sp,
                  textAlign = TextAlign.Center,
                )
                if (uiState.supportMessages.isNotEmpty() || uiState.canManageSupportInbox) {
                  OutlinedButton(
                    onClick = onOpenSupport,
                    border = BorderStroke(1.dp, DarkPetrolGreen),
                    modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.SupportAgent,
                      contentDescription = null,
                      tint = DarkPetrolGreen,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("الانتقال إلى الدعم والمساعدة", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          } else {
            // Unread Ad Chat Notifications
            if (unreadChatEntries.isNotEmpty()) {
              Text(
                text = "رسائل محادثات الإعلانات (${uiState.unreadChatTotalCount})",
                color = DarkPetrolGreen,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
              )
              unreadChatEntries.forEach { (adId, count) ->
                val resolvedAd = uiState.resolveAdById(adId)
                Surface(
                  onClick = {
                    if (resolvedAd != null) {
                      onOpenChat(resolvedAd)
                    } else {
                      onOpenAdByIdFallback(adId)
                    }
                  },
                  shape = RoundedCornerShape(14.dp),
                  color = PureWhite,
                  border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.22f)),
                  shadowElevation = 2.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .testTag("notification_chat_item_$adId"),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    val thumb = resolvedAd?.gallery?.firstOrNull()
                    if (!thumb.isNullOrBlank()) {
                      AsyncImage(
                        model = thumb,
                        contentDescription = resolvedAd.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                          .size(46.dp)
                          .clip(RoundedCornerShape(10.dp)),
                      )
                    } else {
                      Box(
                        modifier = Modifier
                          .size(46.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(DarkPetrolGreen.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.Chat,
                          contentDescription = null,
                          tint = DarkPetrolGreen,
                          modifier = Modifier.size(22.dp),
                        )
                      }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = resolvedAd?.title ?: "رسالة على إعلان",
                        color = DarkPetrolGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = "اضغط لفتح المحادثة والرد على الرسائل",
                        color = DarkTextOnGold.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    Surface(
                      shape = RoundedCornerShape(50),
                      color = SoftErrorRed,
                    ) {
                      Text(
                        text = "$count جديد",
                        color = WhiteText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }

            // Admin Unread Support Inbox Notifications
            if (uiState.canManageSupportInbox && unreadSupportConversations.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "بريد الدعم والمساعدة (${uiState.unreadSupportCount})",
                  color = DarkPetrolGreen,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.ExtraBold,
                )
                TextButton(
                  onClick = onMarkAllSupportSeen,
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text("تحديد الكل كمقروء", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }

              unreadSupportConversations.forEach { conv ->
                Surface(
                  onClick = { onOpenSupportConversation(conv) },
                  shape = RoundedCornerShape(14.dp),
                  color = PureWhite,
                  border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.22f)),
                  shadowElevation = 2.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .testTag("notification_admin_support_item_${conv.threadKey}"),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(DarkPetrolGreen.copy(alpha = 0.12f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = DarkPetrolGreen,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = conv.displayName,
                        color = DarkPetrolGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = conv.lastMessagePreview,
                        color = DarkTextOnGold.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Surface(shape = RoundedCornerShape(50), color = SoftErrorRed) {
                      Text(
                        text = "${conv.unreadCount}",
                        color = WhiteText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }

            // Regular User Unseen Support Replies
            if (!uiState.canManageSupportInbox && unseenSupportReplies.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "ردود الدعم والمساعدة (${unseenSupportReplies.size})",
                  color = DarkPetrolGreen,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.ExtraBold,
                )
                TextButton(
                  onClick = onMarkAllSupportSeen,
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text("تحديد كمقروء", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }

              unseenSupportReplies.forEach { msg ->
                val latestReplyText = SupportChatCodec.parseSupportReplies(msg.adminReply, msg.repliedAt)
                  .lastOrNull()?.text.orEmpty()
                Surface(
                  onClick = onOpenSupport,
                  shape = RoundedCornerShape(14.dp),
                  color = PureWhite,
                  border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.22f)),
                  shadowElevation = 2.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .testTag("notification_support_reply_item_${msg.id}"),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(DarkPetrolGreen.copy(alpha = 0.12f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = null,
                        tint = DarkPetrolGreen,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "لديك رد جديد من الدعم والمساعدة",
                        color = DarkPetrolGreen,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                      )
                      if (latestReplyText.isNotBlank()) {
                        Text(
                          text = latestReplyText,
                          color = DarkTextOnGold.copy(alpha = 0.8f),
                          fontSize = 12.sp,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                    Surface(shape = RoundedCornerShape(50), color = WhatsAppGreen) {
                      Text(
                        text = "جديد",
                        color = WhiteText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun NotificationSettingsDialog(
  isBellEnabled: Boolean,
  isDeviceNotificationsEnabled: Boolean,
  toneMode: NotificationToneMode,
  toneTitle: String,
  onDismiss: () -> Unit,
  onToggleBell: (Boolean) -> Unit,
  onEnableDeviceNotifications: () -> Unit,
  onPickRingtone: () -> Unit,
  onPickCustomAudioFile: (() -> Unit)? = null,
  onSelectDefaultTone: () -> Unit,
  onSelectSilentTone: () -> Unit,
  onOpenSystemChannelSettings: () -> Unit,
  onOpenPermissionsManager: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  var activePreviewRingtone by remember { mutableStateOf<Ringtone?>(null) }

  val stopPreview: () -> Unit = {
    runCatching { activePreviewRingtone?.stop() }
    activePreviewRingtone = null
  }

  DisposableEffect(Unit) {
    onDispose { stopPreview() }
  }

  Dialog(
    onDismissRequest = {
      stopPreview()
      onDismiss()
    },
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
        .testTag("notification_settings_dialog"),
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
                imageVector = if (isBellEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                contentDescription = null,
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "إعدادات الإشعارات",
              color = WhiteText,
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = "التحكم في جرس الإشعارات ونغمة التنبيه",
              color = WhiteText.copy(alpha = 0.84f),
              fontSize = 12.sp,
            )
          }
          IconButton(
            onClick = {
              stopPreview()
              onDismiss()
            },
            modifier = Modifier.size(48.dp).testTag("notification_settings_close_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "إغلاق إعدادات الإشعارات",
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
          // 1. Toggle Bell On / Off
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    stopPreview()
                    onToggleBell(!isBellEnabled)
                  },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                      if (isBellEnabled) WhatsAppGreen.copy(alpha = 0.14f)
                      else SoftErrorRed.copy(alpha = 0.12f)
                    ),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = if (isBellEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                    contentDescription = null,
                    tint = if (isBellEnabled) WhatsAppGreen else SoftErrorRed,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "تشغيل جرس الإشعارات",
                    color = DarkPetrolGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                  Text(
                    text = if (isBellEnabled) {
                      "مفعّل: تصلك تنبيهات رسائل الإعلانات وردود الدعم"
                    } else {
                      "متوقف: لن تصلك تنبيهات منبثقة من التطبيق"
                    },
                    color = DarkTextOnGold.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                  )
                }
                Switch(
                  checked = isBellEnabled,
                  onCheckedChange = { checked ->
                    stopPreview()
                    onToggleBell(checked)
                  },
                  colors = SwitchDefaults.colors(
                    checkedThumbColor = WhiteText,
                    checkedTrackColor = WhatsAppGreen,
                    uncheckedThumbColor = WhiteText,
                    uncheckedTrackColor = DarkPetrolGreen.copy(alpha = 0.35f),
                  ),
                  modifier = Modifier.testTag("notification_bell_toggle_switch"),
                )
              }

              if (isBellEnabled && !isDeviceNotificationsEnabled) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFFFFF8E1),
                  border = BorderStroke(1.dp, Color(0xFFD97706)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_system_permission_warning"),
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = "إشعارات النظام لهذا التطبيق محظورة في إعدادات الهاتف؛ فعّلها لتعمل التنبيهات.",
                      color = Color(0xFF7C2D12),
                      fontSize = 12.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Button(
                      onClick = onEnableDeviceNotifications,
                      colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                      shape = RoundedCornerShape(10.dp),
                      modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_enable_system_notifications_button"),
                    ) {
                      Text("تفعيل إذن إشعارات الهاتف", color = WhiteText, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }

          // 2. Notification Tone / Ringtone Selection
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(DarkPetrolGreen.copy(alpha = 0.12f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = if (toneMode == NotificationToneMode.SILENT) {
                      Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                      Icons.Filled.MusicNote
                    },
                    contentDescription = null,
                    tint = DarkPetrolGreen,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "نغمة جرس الإشعارات",
                    color = DarkPetrolGreen,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                  Text(
                    text = "النغمة الحالية: $toneTitle",
                    color = DarkTextOnGold.copy(alpha = 0.82f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("notification_tone_title_text"),
                  )
                }
              }

              Button(
                onClick = {
                  stopPreview()
                  onPickRingtone()
                },
                colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("pick_notification_ringtone_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                  contentDescription = null,
                  tint = Color(0xFFFFD54F),
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "تغيير النغمة من نغمات الهاتف",
                  color = WhiteText,
                  fontWeight = FontWeight.Bold,
                )
              }

              if (onPickCustomAudioFile != null) {
                OutlinedButton(
                  onClick = {
                    stopPreview()
                    onPickCustomAudioFile()
                  },
                  border = BorderStroke(1.dp, DarkPetrolGreen),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("pick_custom_audio_file_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AudioFile,
                    contentDescription = null,
                    tint = DarkPetrolGreen,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "اختيار ملف نغمة صوتية من الجهاز",
                    color = DarkPetrolGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = {
                    stopPreview()
                    onSelectDefaultTone()
                  },
                  border = BorderStroke(
                    width = if (toneMode == NotificationToneMode.DEFAULT) 1.5.dp else 1.dp,
                    color = if (toneMode == NotificationToneMode.DEFAULT) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.35f),
                  ),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("reset_default_ringtone_button"),
                ) {
                  Text(
                    text = "الافتراضية",
                    color = DarkPetrolGreen,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                  )
                }

                OutlinedButton(
                  onClick = {
                    stopPreview()
                    onSelectSilentTone()
                  },
                  border = BorderStroke(
                    width = if (toneMode == NotificationToneMode.SILENT) 1.5.dp else 1.dp,
                    color = if (toneMode == NotificationToneMode.SILENT) SoftErrorRed else DarkPetrolGreen.copy(alpha = 0.35f),
                  ),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("silent_ringtone_button"),
                ) {
                  Text(
                    text = "صامت",
                    color = if (toneMode == NotificationToneMode.SILENT) SoftErrorRed else DarkPetrolGreen,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                  )
                }
              }

              if (toneMode != NotificationToneMode.SILENT) {
                OutlinedButton(
                  onClick = {
                    stopPreview()
                    val previewUri = PushNotificationHelper.getNotificationToneUri(context)
                    if (previewUri != null) {
                      runCatching {
                        val r = RingtoneManager.getRingtone(context, previewUri)
                        activePreviewRingtone = r
                        r?.play()
                      }
                    }
                  },
                  border = BorderStroke(1.dp, WhatsAppGreen),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("preview_notification_ringtone_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = WhatsAppGreen,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "تجربة النغمة الحالية",
                    color = DarkPetrolGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                  )
                }
              }

              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                HorizontalDivider(color = DarkPetrolGreen.copy(alpha = 0.12f))
                TextButton(
                  onClick = {
                    stopPreview()
                    onOpenSystemChannelSettings()
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_system_channel_settings_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = DarkPetrolGreen,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = "إعدادات الصوت المتقدمة في النظام",
                    color = DarkPetrolGreen,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }

          if (onOpenPermissionsManager != null) {
            OutlinedButton(
              onClick = {
                stopPreview()
                onOpenPermissionsManager()
              },
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.55f)),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_permissions_manager_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = DarkPetrolGreen,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "أذونات التطبيق (الإشعارات والاستديو والنغمات)",
                color = DarkPetrolGreen,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Button(
            onClick = {
              stopPreview()
              onDismiss()
            },
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
            shape = RoundedCornerShape(50),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("notification_settings_done_button"),
          ) {
            Text(
              text = "حفظ وإغلاق",
              color = WhiteText,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}
