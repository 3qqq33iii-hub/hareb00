package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.services.PushNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PushNotificationHelperTest {

  @Test
  fun chatSpec_matchesExactArabicFormat_andNeverLeaksPrivateBody() {
    val spec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "chat",
        "event_id" to "evt-100",
        "ad_id" to "ad-42",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-9",
        "sender_name" to "أحمد",
        "ad_title" to "سيارة كامري",
        "body" to "نص رسالة سرية خاصة لا يجب ظهوره",
      ),
      currentUserId = "owner-9",
    )

    assertNotNull(spec)
    assertEquals("chat", spec!!.type)
    assertEquals(PushNotificationHelper.CHAT_CHANNEL_ID, spec.channelId)
    assertEquals("رسالة جديدة", spec.title)
    assertEquals("رسالة جديدة من أحمد حول إعلان: سيارة كامري", spec.body)
    assertFalse(spec.body.contains("سرية"))
    assertEquals("ad-42", spec.adId)
    assertEquals("buyer-1", spec.senderUid)
  }

  @Test
  fun supportSpec_matchesExactArabicFormat() {
    val spec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "support",
        "event_id" to "evt-support-1",
        "recipient_uid" to "user-5",
        "support_message_id" to "msg-77",
      ),
      currentUserId = "user-5",
    )

    assertNotNull(spec)
    assertEquals("support", spec!!.type)
    assertEquals(PushNotificationHelper.SUPPORT_CHANNEL_ID, spec.channelId)
    assertEquals("لديك رد جديد من الدعم والمساعدة", spec.body)
    assertEquals("msg-77", spec.supportMessageId)
  }

  @Test
  fun selfNotificationAndWrongRecipient_areBlocked() {
    val selfSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf("type" to "chat", "sender_uid" to "user-1", "ad_id" to "ad-1"),
      currentUserId = "user-1",
    )
    assertNull(selfSpec)

    val wrongUserSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf("type" to "chat", "sender_uid" to "buyer-1", "recipient_uid" to "owner-2"),
      currentUserId = "stranger-3",
    )
    assertNull(wrongUserSpec)
  }

  @Test
  fun deduplication_blocksRepeatedEventId_andAllowsNewEventId() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("test_fcm_dedupe", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    assertTrue(PushNotificationHelper.shouldDisplayAndRecordEvent(prefs, "chat:evt-1"))
    assertFalse(PushNotificationHelper.shouldDisplayAndRecordEvent(prefs, "chat:evt-1"))
    assertTrue(PushNotificationHelper.shouldDisplayAndRecordEvent(prefs, "chat:evt-2"))
  }

  @Test
  fun stableNotificationId_isDeterministicForSameEvent() {
    val id1 = PushNotificationHelper.stableNotificationId("chat:evt-abc")
    val id2 = PushNotificationHelper.stableNotificationId("chat:evt-abc")
    assertEquals(id1, id2)
    assertTrue(id1 > 0)
  }

  @Test
  fun targetedNotification_whenSignedOut_isBlocked() {
    val chatSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "chat",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-2",
      ),
      currentUserId = null,
    )
    assertNull(chatSpec)

    val supportSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "support",
        "recipient_uid" to "user-5",
        "support_message_id" to "msg-77",
      ),
      currentUserId = "",
    )
    assertNull(supportSpec)
  }

  @Test
  fun chatSpec_truncatesOversizedSenderNameAndAdTitle() {
    val longSender = "أ".repeat(200)
    val longTitle = "ب".repeat(300)
    val spec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "chat",
        "event_id" to "evt-long",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-9",
        "sender_name" to longSender,
        "ad_title" to longTitle,
      ),
      currentUserId = "owner-9",
    )
    assertNotNull(spec)
    assertEquals("رسالة جديدة من ${"أ".repeat(80)} حول إعلان: ${"ب".repeat(120)}", spec!!.body)
  }

  @Test
  fun unknownOrBlankType_isRejectedInsteadOfDefaultingToChat() {
    val blankTypeSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "",
        "event_id" to "evt-1",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-9",
      ),
      currentUserId = "owner-9",
    )
    assertNull(blankTypeSpec)

    val unknownTypeSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "marketing_broadcast",
        "event_id" to "evt-2",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-9",
      ),
      currentUserId = "owner-9",
    )
    assertNull(unknownTypeSpec)
  }

  @Test
  fun missingRecipientUid_isAlwaysBlockedEvenWhenSignedIn() {
    val missingRecipientSpec = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "chat",
        "event_id" to "evt-missing-recipient",
        "sender_uid" to "buyer-1",
        "ad_id" to "ad-1",
      ),
      currentUserId = "owner-9",
    )
    assertNull(missingRecipientSpec)
  }

  @Test
  fun missingEventId_doesNotPermanentlyBlockSubsequentMessagesFromSameSender() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("test_fcm_missing_event_id", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    val spec1 = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "chat",
        "ad_id" to "ad-42",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-9",
      ),
      currentUserId = "owner-9",
    )
    val spec2 = PushNotificationHelper.buildNotificationSpec(
      data = mapOf(
        "type" to "chat",
        "ad_id" to "ad-42",
        "sender_uid" to "buyer-1",
        "recipient_uid" to "owner-9",
      ),
      currentUserId = "owner-9",
    )

    assertNotNull(spec1)
    assertNotNull(spec2)
    assertEquals("", spec1!!.dedupeKey)
    assertTrue(PushNotificationHelper.shouldDisplayAndRecordEvent(prefs, spec1.dedupeKey))
    assertTrue(PushNotificationHelper.shouldDisplayAndRecordEvent(prefs, spec2!!.dedupeKey))
  }

  @Test
  fun splitDedupeCheckAndRecord_allowsRetryIfNotifyNeverCompleted() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("test_fcm_split_dedupe", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()

    assertFalse(PushNotificationHelper.isEventAlreadyDisplayed(prefs, "chat:evt-retry-1"))
    // Simulate notify() failure: recordDisplayedEvent is not called yet, so retry is allowed.
    assertFalse(PushNotificationHelper.isEventAlreadyDisplayed(prefs, "chat:evt-retry-1"))
    // Simulate notify() success: recordDisplayedEvent is called afterwards.
    PushNotificationHelper.recordDisplayedEvent(prefs, "chat:evt-retry-1")
    assertTrue(PushNotificationHelper.isEventAlreadyDisplayed(prefs, "chat:evt-retry-1"))
  }
}
