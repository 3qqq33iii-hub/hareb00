package com.example.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray

enum class NotificationToneMode(val storageValue: String) {
  DEFAULT("default"),
  CUSTOM("custom"),
  SILENT("silent");

  companion object {
    fun fromStorage(raw: String?): NotificationToneMode =
      entries.firstOrNull { it.storageValue == raw?.trim()?.lowercase() } ?: DEFAULT
  }
}

internal data class PushNotificationSpec(
  val type: String,
  val channelId: String,
  val title: String,
  val body: String,
  val adId: String,
  val senderUid: String,
  val supportMessageId: String,
  val eventId: String,
  val dedupeKey: String,
  val notificationId: Int,
)

internal object PushNotificationHelper {
  const val PREFS_NAME = "matjar_prefs"
  const val KEY_FCM_TOKEN = "fcm_token"
  private const val KEY_PERMISSION_REQUESTED = "fcm_permission_requested"
  private const val KEY_RECENT_EVENTS = "fcm_recent_event_keys"
  private const val KEY_BELL_ENABLED = "notification_bell_enabled"
  private const val KEY_TONE_MODE = "notification_tone_mode"
  private const val KEY_TONE_URI = "notification_tone_uri"
  private const val KEY_CHANNEL_VERSION = "notification_channel_version"
  private const val KEY_PERMISSIONS_ONBOARDING_DONE = "app_permissions_onboarding_done"
  private const val KEY_STUDIO_ACCESS_ALLOWED = "studio_access_allowed"
  private const val KEY_RINGTONE_ACCESS_ALLOWED = "ringtone_access_allowed"
  private const val MAX_RECENT_EVENTS = 50

  const val CHAT_CHANNEL_ID = "chat_messages_channel"
  const val SUPPORT_CHANNEL_ID = "support_replies_channel"

  const val EXTRA_NOTIFICATION_TYPE = "notification_type"
  const val EXTRA_AD_ID = "ad_id"
  const val EXTRA_SENDER_UID = "sender_uid"
  const val EXTRA_SUPPORT_MESSAGE_ID = "support_message_id"
  const val EXTRA_EVENT_ID = "event_id"

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun hasCompletedPermissionsOnboarding(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PERMISSIONS_ONBOARDING_DONE, false)

  fun markPermissionsOnboardingCompleted(context: Context) {
    prefs(context).edit().putBoolean(KEY_PERMISSIONS_ONBOARDING_DONE, true).apply()
  }

  fun isStudioAccessAllowed(context: Context): Boolean =
    prefs(context).getBoolean(KEY_STUDIO_ACCESS_ALLOWED, false)

  fun setStudioAccessAllowed(context: Context, allowed: Boolean) {
    prefs(context).edit().putBoolean(KEY_STUDIO_ACCESS_ALLOWED, allowed).apply()
  }

  fun isRingtoneAccessAllowed(context: Context): Boolean =
    prefs(context).getBoolean(KEY_RINGTONE_ACCESS_ALLOWED, false)

  fun setRingtoneAccessAllowed(context: Context, allowed: Boolean) {
    prefs(context).edit().putBoolean(KEY_RINGTONE_ACCESS_ALLOWED, allowed).apply()
  }

  fun grantAllMediaAndNotificationPreferences(context: Context) {
    prefs(context).edit().apply {
      putBoolean(KEY_STUDIO_ACCESS_ALLOWED, true)
      putBoolean(KEY_RINGTONE_ACCESS_ALLOWED, true)
      putBoolean(KEY_BELL_ENABLED, true)
      putBoolean(KEY_PERMISSIONS_ONBOARDING_DONE, true)
    }.apply()
  }

  fun isNotificationBellEnabled(context: Context): Boolean =
    prefs(context).getBoolean(KEY_BELL_ENABLED, true)

  fun setNotificationBellEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit().putBoolean(KEY_BELL_ENABLED, enabled).apply()
  }

  fun getNotificationToneMode(context: Context): NotificationToneMode =
    NotificationToneMode.fromStorage(prefs(context).getString(KEY_TONE_MODE, null))

  fun getNotificationToneUri(context: Context): Uri? =
    when (getNotificationToneMode(context)) {
      NotificationToneMode.SILENT -> null
      NotificationToneMode.CUSTOM -> {
        val raw = prefs(context).getString(KEY_TONE_URI, null)?.trim()
        if (raw.isNullOrEmpty()) {
          RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
          runCatching { Uri.parse(raw) }.getOrNull()
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
      }
      NotificationToneMode.DEFAULT ->
        runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
    }

  fun getNotificationToneTitle(context: Context): String =
    when (getNotificationToneMode(context)) {
      NotificationToneMode.SILENT -> "صامت (بدون نغمة)"
      NotificationToneMode.DEFAULT -> "النغمة الافتراضية للنظام"
      NotificationToneMode.CUSTOM -> {
        val uri = getNotificationToneUri(context)
        val ringtoneTitle = if (uri != null) {
          runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
        } else {
          null
        }
        val cleanRingtoneTitle = ringtoneTitle
          ?.trim()
          ?.takeIf { it.isNotEmpty() && !it.equals("Unknown", ignoreCase = true) }
        val displayName = cleanRingtoneTitle ?: if (uri != null) {
          runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
              if (cursor.moveToFirst()) {
                val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (col >= 0) cursor.getString(col) else null
              } else {
                null
              }
            }
          }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        } else {
          null
        }
        displayName ?: "نغمة مخصصة"
      }
    }

  private fun getChannelVersion(context: Context): Int =
    prefs(context).getInt(KEY_CHANNEL_VERSION, 0).coerceAtLeast(0)

  fun activeChatChannelId(context: Context): String {
    val version = getChannelVersion(context)
    return if (version == 0) CHAT_CHANNEL_ID else "${CHAT_CHANNEL_ID}_v$version"
  }

  fun activeSupportChannelId(context: Context): String {
    val version = getChannelVersion(context)
    return if (version == 0) SUPPORT_CHANNEL_ID else "${SUPPORT_CHANNEL_ID}_v$version"
  }

  fun setNotificationTone(context: Context, mode: NotificationToneMode, uri: Uri?) {
    val oldVersion = getChannelVersion(context)
    val effectiveMode = if (mode == NotificationToneMode.CUSTOM && uri == null) {
      NotificationToneMode.DEFAULT
    } else {
      mode
    }
    val nextVersion = oldVersion + 1
    prefs(context).edit().apply {
      putString(KEY_TONE_MODE, effectiveMode.storageValue)
      if (effectiveMode == NotificationToneMode.CUSTOM && uri != null) {
        putString(KEY_TONE_URI, uri.toString())
      } else {
        remove(KEY_TONE_URI)
      }
      putInt(KEY_CHANNEL_VERSION, nextVersion)
    }.apply()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      runCatching {
        if (oldVersion == 0) {
          manager?.deleteNotificationChannel(CHAT_CHANNEL_ID)
          manager?.deleteNotificationChannel(SUPPORT_CHANNEL_ID)
        } else {
          manager?.deleteNotificationChannel("${CHAT_CHANNEL_ID}_v$oldVersion")
          manager?.deleteNotificationChannel("${SUPPORT_CHANNEL_ID}_v$oldVersion")
        }
      }
    }
    ensureChannels(context)
  }

  fun buildRingtonePickerIntent(context: Context): Intent {
    val currentUri = getNotificationToneUri(context)
    val defaultUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
    return Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
      putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
      putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "اختر نغمة الإشعارات")
      putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
      putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
      if (defaultUri != null) {
        putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, defaultUri)
      }
      putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
    }
  }

  fun handleRingtonePickerResult(context: Context, resultIntent: Intent?): Boolean {
    if (resultIntent == null) return false
    val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      resultIntent.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
    } else {
      @Suppress("DEPRECATION")
      resultIntent.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
    }
    val defaultUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) }.getOrNull()
    when {
      pickedUri == null -> setNotificationTone(context, NotificationToneMode.SILENT, null)
      defaultUri != null && pickedUri == defaultUri ->
        setNotificationTone(context, NotificationToneMode.DEFAULT, null)
      else -> setNotificationTone(context, NotificationToneMode.CUSTOM, pickedUri)
    }
    setRingtoneAccessAllowed(context, true)
    return true
  }

  fun handleAudioDocumentUri(context: Context, uri: Uri?): Boolean {
    if (uri == null) return false
    runCatching {
      context.contentResolver.takePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION,
      )
    }
    setRingtoneAccessAllowed(context, true)
    setNotificationTone(context, NotificationToneMode.CUSTOM, uri)
    return true
  }

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

    val chatId = activeChatChannelId(context)
    val supportId = activeSupportChannelId(context)
    val toneMode = getNotificationToneMode(context)
    val toneUri = getNotificationToneUri(context)
    val soundAttributes = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_NOTIFICATION)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()

    fun configureChannel(channelId: String, name: String, desc: String): NotificationChannel =
      NotificationChannel(
        channelId,
        name,
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = desc
        enableVibration(true)
        setShowBadge(true)
        lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        when (toneMode) {
          NotificationToneMode.SILENT -> setSound(null, null)
          NotificationToneMode.CUSTOM -> if (toneUri != null) setSound(toneUri, soundAttributes)
          NotificationToneMode.DEFAULT -> Unit
        }
      }

    manager.createNotificationChannel(
      configureChannel(chatId, "محادثات الإعلانات", "إشعارات الرسائل الفورية للإعلانات")
    )
    manager.createNotificationChannel(
      configureChannel(supportId, "ردود الدعم والمساعدة", "إشعارات ردود الإدارة على رسائل الدعم والمساعدة")
    )
  }

  fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun areNotificationsEnabledOnDevice(context: Context): Boolean {
    if (!hasNotificationPermission(context)) return false
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      if (manager != null) {
        val chatBlocked = manager.getNotificationChannel(activeChatChannelId(context))?.importance == NotificationManager.IMPORTANCE_NONE
        val supportBlocked = manager.getNotificationChannel(activeSupportChannelId(context))?.importance == NotificationManager.IMPORTANCE_NONE
        if (chatBlocked && supportBlocked) return false
      }
    }
    return true
  }

  fun wasNotificationPermissionRequested(context: Context): Boolean =
    prefs(context).getBoolean(KEY_PERMISSION_REQUESTED, false)

  fun markNotificationPermissionRequested(context: Context) {
    prefs(context).edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
  }

  fun openNotificationSettings(context: Context) {
    val appSettingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
      }
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
      }
    }
    appSettingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching {
      context.startActivity(appSettingsIntent)
    }.onFailure {
      val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      runCatching { context.startActivity(fallback) }
    }
  }

  fun openChannelNotificationSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      ensureChannels(context)
      val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        putExtra(Settings.EXTRA_CHANNEL_ID, activeChatChannelId(context))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      runCatching {
        context.startActivity(channelIntent)
        return
      }
    }
    openNotificationSettings(context)
  }

  fun buildDeviceInfo(): String {
    val raw = "android ${Build.MANUFACTURER.orEmpty().trim()} ${Build.MODEL.orEmpty().trim()} (SDK ${Build.VERSION.SDK_INT})"
    return raw.replace(Regex("\\s+"), " ").trim().take(120)
  }

  fun saveLocalToken(context: Context, token: String) {
    val clean = token.trim()
    if (clean.isEmpty()) return
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_FCM_TOKEN, clean)
      .apply()
  }

  fun getSavedLocalToken(context: Context): String? =
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .getString(KEY_FCM_TOKEN, null)
      ?.trim()
      ?.takeIf { it.isNotEmpty() }

  fun buildNotificationSpec(
    data: Map<String, String>,
    currentUserId: String?,
    fallbackMessageId: String? = null,
  ): PushNotificationSpec? {
    val rawType = data["type"]?.trim()?.lowercase().orEmpty()
    val type = when (rawType) {
      "support", "support_reply" -> "support"
      "chat", "chat_message" -> "chat"
      else -> return null
    }

    val adId = data["ad_id"].orEmpty().trim()
    val senderUid = data["sender_uid"].orEmpty().trim()
    val recipientUid = data["recipient_uid"].orEmpty().trim()
    val supportMessageId = data["support_message_id"].orEmpty().trim()
    val eventId = data["event_id"].orEmpty().trim()
      .ifBlank { data["message_id"].orEmpty().trim() }
      .ifBlank { fallbackMessageId?.trim().orEmpty() }

    val cleanCurrentUid = currentUserId?.trim().orEmpty()

    // Never notify the sender of their own message.
    if (cleanCurrentUid.isNotEmpty() && senderUid.isNotEmpty() && cleanCurrentUid == senderUid) {
      return null
    }
    // Always require a signed-in user matching an explicit recipient_uid.
    if (cleanCurrentUid.isEmpty() || recipientUid.isEmpty() || cleanCurrentUid != recipientUid) {
      return null
    }

    val title: String
    val body: String
    val channelId: String
    val dedupeKey: String

    if (type == "support") {
      channelId = SUPPORT_CHANNEL_ID
      title = "متجر حريب - الدعم والمساعدة"
      body = "لديك رد جديد من الدعم والمساعدة"
      dedupeKey = if (eventId.isNotEmpty()) "support:$eventId" else ""
    } else {
      val senderName = (data["sender_name"]?.trim()?.takeIf { it.isNotEmpty() } ?: "مستخدم").take(80)
      val adTitle = (data["ad_title"]?.trim()?.takeIf { it.isNotEmpty() } ?: "إعلان").take(120)
      channelId = CHAT_CHANNEL_ID
      title = "رسالة جديدة"
      body = "رسالة جديدة من $senderName حول إعلان: $adTitle"
      dedupeKey = if (eventId.isNotEmpty()) "chat:$eventId" else ""
    }

    val notificationId = if (dedupeKey.isNotEmpty()) {
      stableNotificationId(dedupeKey)
    } else {
      stableNotificationId("$type:$adId:$senderUid:$supportMessageId:${System.nanoTime()}")
    }
    return PushNotificationSpec(
      type = type,
      channelId = channelId,
      title = title,
      body = body,
      adId = adId,
      senderUid = senderUid,
      supportMessageId = supportMessageId,
      eventId = eventId,
      dedupeKey = dedupeKey,
      notificationId = notificationId,
    )
  }

  private fun readRecentEventKeys(prefs: SharedPreferences): MutableList<String> {
    val raw = prefs.getString(KEY_RECENT_EVENTS, null)
    val existing = mutableListOf<String>()
    if (!raw.isNullOrBlank()) {
      runCatching {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
          arr.optString(i).takeIf { it.isNotBlank() }?.let(existing::add)
        }
      }
    }
    return existing
  }

  @Synchronized
  fun isEventAlreadyDisplayed(prefs: SharedPreferences, dedupeKey: String): Boolean {
    val cleanKey = dedupeKey.trim()
    if (cleanKey.isEmpty()) return false
    return readRecentEventKeys(prefs).contains(cleanKey)
  }

  @Synchronized
  fun recordDisplayedEvent(prefs: SharedPreferences, dedupeKey: String) {
    val cleanKey = dedupeKey.trim()
    if (cleanKey.isEmpty()) return
    val existing = readRecentEventKeys(prefs)
    if (existing.contains(cleanKey)) return
    existing.add(cleanKey)
    val trimmed = if (existing.size > MAX_RECENT_EVENTS) {
      existing.takeLast(MAX_RECENT_EVENTS)
    } else {
      existing
    }
    val out = JSONArray()
    trimmed.forEach { out.put(it) }
    prefs.edit().putString(KEY_RECENT_EVENTS, out.toString()).apply()
  }

  /**
   * Returns true if this event key has not been displayed recently, and records it.
   * Caps stored keys at [MAX_RECENT_EVENTS] to bound SharedPreferences size.
   */
  @Synchronized
  fun shouldDisplayAndRecordEvent(prefs: SharedPreferences, dedupeKey: String): Boolean {
    val cleanKey = dedupeKey.trim()
    if (cleanKey.isEmpty()) return true
    if (isEventAlreadyDisplayed(prefs, cleanKey)) return false
    recordDisplayedEvent(prefs, cleanKey)
    return true
  }

  fun stableNotificationId(key: String): Int {
    val hash = key.hashCode()
    return if (hash == Int.MIN_VALUE) 1 else kotlin.math.abs(hash).coerceAtLeast(1)
  }
}
