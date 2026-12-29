package com.example.services

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.remote.SupabaseAdsClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MatjarFirebaseMessagingService : FirebaseMessagingService() {

  private val serviceJob = SupervisorJob()
  private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

  @Suppress("OVERRIDE_DEPRECATION")
  override fun onNewToken(token: String) {
    super.onNewToken(token)
    val cleanToken = token.trim()
    if (cleanToken.isEmpty()) return
    PushNotificationHelper.saveLocalToken(applicationContext, cleanToken)

    serviceScope.launch {
      val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return@launch
      runCatching {
        SupabaseAdsClient.registerFcmToken(
          user = user,
          tokenStr = cleanToken,
          deviceInfo = PushNotificationHelper.buildDeviceInfo(),
        )
      }.onFailure { err ->
        Log.w(TAG, "Failed to sync refreshed FCM token: ${err.message}")
      }
    }
  }

  override fun onMessageReceived(remoteMessage: RemoteMessage) {
    super.onMessageReceived(remoteMessage)
    if (!PushNotificationHelper.hasNotificationPermission(applicationContext)) return
    if (!PushNotificationHelper.isNotificationBellEnabled(applicationContext)) return

    val currentUserId = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    val data = remoteMessage.data
    val spec = PushNotificationHelper.buildNotificationSpec(
      data = data,
      currentUserId = currentUserId,
      fallbackMessageId = remoteMessage.messageId,
    ) ?: return

    val prefs = applicationContext.getSharedPreferences(PushNotificationHelper.PREFS_NAME, Context.MODE_PRIVATE)
    val dedupeKey = spec.dedupeKey.trim()
    if (dedupeKey.isNotEmpty()) {
      synchronized(dedupeLock) {
        if (dedupeKey in inFlightKeys || PushNotificationHelper.isEventAlreadyDisplayed(prefs, dedupeKey)) {
          return
        }
        inFlightKeys.add(dedupeKey)
      }
    }

    try {
      val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      PushNotificationHelper.ensureChannels(applicationContext)
      val channelId = if (spec.type == "support") {
        PushNotificationHelper.activeSupportChannelId(applicationContext)
      } else {
        PushNotificationHelper.activeChatChannelId(applicationContext)
      }
      val toneMode = PushNotificationHelper.getNotificationToneMode(applicationContext)
      val toneUri = PushNotificationHelper.getNotificationToneUri(applicationContext)

      val intent = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(PushNotificationHelper.EXTRA_NOTIFICATION_TYPE, spec.type)
        putExtra(PushNotificationHelper.EXTRA_AD_ID, spec.adId)
        putExtra(PushNotificationHelper.EXTRA_SENDER_UID, spec.senderUid)
        putExtra(PushNotificationHelper.EXTRA_SUPPORT_MESSAGE_ID, spec.supportMessageId)
        putExtra(PushNotificationHelper.EXTRA_EVENT_ID, spec.eventId)
      }

      val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      } else {
        PendingIntent.FLAG_UPDATE_CURRENT
      }

      val pendingIntent = PendingIntent.getActivity(
        this,
        spec.notificationId,
        intent,
        pendingIntentFlags,
      )

      val notificationBuilder = NotificationCompat.Builder(this, channelId)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(spec.title)
        .setContentText(spec.body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(spec.body))
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setContentIntent(pendingIntent)

      when (toneMode) {
        NotificationToneMode.SILENT -> {
          notificationBuilder
            .setSound(null)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_VIBRATE)
        }
        NotificationToneMode.CUSTOM -> {
          if (toneUri != null) {
            notificationBuilder.setSound(toneUri)
          }
          notificationBuilder.setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_VIBRATE)
        }
        NotificationToneMode.DEFAULT -> {
          notificationBuilder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }
      }

      val delivered = runCatching {
        notificationManager.notify(spec.notificationId, notificationBuilder.build())
      }.onFailure { err ->
        Log.w(TAG, "Failed to display notification: ${err.message}")
      }.isSuccess

      if (delivered && dedupeKey.isNotEmpty()) {
        PushNotificationHelper.recordDisplayedEvent(prefs, dedupeKey)
      }
    } finally {
      if (dedupeKey.isNotEmpty()) {
        synchronized(dedupeLock) {
          inFlightKeys.remove(dedupeKey)
        }
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    serviceJob.cancel()
  }

  private companion object {
    private const val TAG = "MatjarFCM"
    private val dedupeLock = Any()
    private val inFlightKeys = HashSet<String>()
  }
}
