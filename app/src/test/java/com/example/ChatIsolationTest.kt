package com.example

import com.example.data.model.AdModel
import com.example.data.model.ChatIsolation
import com.example.data.model.ChatMessage
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportMessageModel
import com.example.data.model.SupportReplyEntry
import com.example.data.remote.SupabaseAdsClient
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChatIsolationTest {

  private val ad1 = AdModel(
    id = "ad-1",
    userId = "owner-uid",
    profileId = "owner-profile",
    title = "سيارة كامري",
    sellerName = "معرض حريب",
  )

  private val ad2 = AdModel(
    id = "ad-2",
    userId = "owner-uid",
    profileId = "owner-profile",
    title = "جوال آيفون",
    sellerName = "معرض حريب",
  )

  private fun msg(
    id: String,
    adId: String,
    sender: String,
    recipient: String,
    body: String,
    senderName: String = "مستخدم",
    sec: Long = 100L,
    read: Boolean = false,
  ) = ChatMessage(
    id = id,
    adId = adId,
    senderId = sender,
    recipientId = recipient,
    participants = listOf(sender, recipient),
    body = body,
    senderName = senderName,
    read = read,
    createdAt = Timestamp(sec, 0),
  )

  @Test
  fun buyer_seesOnlyOwnThreadWithAdOwner_neverOtherBuyersOrOtherAdsOrThirdParties() {
    val mixedServerRows = listOf(
      msg("m1", "ad-1", "buyer-a", "owner-uid", "رسالة المشتري أ", "أحمد", 10),
      msg("m2", "ad-1", "owner-uid", "buyer-a", "رد المعلن للمشتري أ", "معرض حريب", 20),
      msg("m3", "ad-1", "buyer-b", "owner-uid", "سؤال المشتري ب الخاص", "بدر", 30),
      msg("m4", "ad-1", "owner-uid", "buyer-b", "رد خاص للمشتري ب", "معرض حريب", 40),
      msg("m5", "ad-2", "buyer-b", "owner-uid", "رسالة إعلان آخر", "بدر", 50),
      msg("m6", "ad-1", "stranger-1", "stranger-2", "رسالة طرف ثالث", "غريب", 60),
      msg("m7", "ad-1", "buyer-b", "buyer-b", "رسالة للنفس", "بدر", 70),
    )

    val visibleForBuyerB = ChatIsolation.filterVisibleMessagesForUser(
      messages = mixedServerRows,
      ad = ad1,
      currentUserId = "buyer-b",
    )

    assertEquals(listOf("m3", "m4"), visibleForBuyerB.map { it.id })

    val convs = ChatIsolation.buildConversations(mixedServerRows, ad1, "buyer-b")
    assertEquals(1, convs.size)
    assertEquals("owner-uid", convs.first().participantId)
    assertEquals("معرض حريب", convs.first().displayName)
    assertEquals(1, convs.first().unreadCount)

    // Buyer B cannot open Buyer A's thread even if passed directly
    val forbiddenThread = ChatIsolation.filterThreadMessages(
      messages = mixedServerRows,
      ad = ad1,
      currentUserId = "buyer-b",
      participantId = "buyer-a",
    )
    assertTrue(forbiddenThread.isEmpty())
  }

  @Test
  fun adOwner_seesEachBuyerInStrictlySeparateConversationThread() {
    val ownerMessages = listOf(
      msg("m1", "ad-1", "buyer-a", "owner-uid", "كم السعر النهائي؟", "أحمد", 10, read = false),
      msg("m2", "ad-1", "buyer-b", "owner-uid", "هل السيارة موجودة؟", "بدر", 20, read = false),
      msg("m3", "ad-1", "owner-uid", "buyer-a", "السعر قابل للتفاوض", "معرض حريب", 30, read = true),
      msg("m4", "ad-2", "buyer-c", "owner-uid", "رسالة على إعلان ثانٍ", "خالد", 40, read = false),
    )

    val convs = ChatIsolation.buildConversations(ownerMessages, ad1, "owner-uid", "owner-profile")
    assertEquals(listOf("buyer-a", "buyer-b"), convs.map { it.participantId })
    assertEquals("أحمد", convs[0].displayName)
    assertEquals("بدر", convs[1].displayName)
    assertEquals(1, convs[0].unreadCount)
    assertEquals(1, convs[1].unreadCount)

    val threadA = ChatIsolation.filterThreadMessages(ownerMessages, ad1, "owner-uid", "buyer-a", "owner-profile")
    val threadB = ChatIsolation.filterThreadMessages(ownerMessages, ad1, "owner-uid", "buyer-b", "owner-profile")
    assertEquals(listOf("m1", "m3"), threadA.map { it.id })
    assertEquals(listOf("m2"), threadB.map { it.id })
  }

  @Test
  fun buyer_normalizesOwnerProfileIdAndFirebaseUidIntoSingleThread() {
    val messages = listOf(
      msg("m1", "ad-1", "buyer-a", "owner-uid", "مرحباً", "أحمد", 10),
      msg("m2", "ad-1", "owner-profile", "buyer-a", "أهلاً بك", "معرض حريب", 20),
    )
    val convs = ChatIsolation.buildConversations(messages, ad1, "buyer-a")
    assertEquals(1, convs.size)
    assertEquals("owner-uid", convs.first().participantId)
    assertEquals("معرض حريب", convs.first().displayName)

    val thread = ChatIsolation.filterThreadMessages(messages, ad1, "buyer-a", "owner-uid")
    assertEquals(listOf("m1", "m2"), thread.map { it.id })
  }

  @Test
  fun resolveAllowedRecipient_locksBuyerToAdOwnerAndBlocksSelfMessaging() {
    // Buyer trying to pass another buyer gets redirected strictly to ad owner
    assertEquals(
      "owner-uid",
      ChatIsolation.resolveAllowedRecipient(ad1, currentUserId = "buyer-b", requestedRecipientId = "buyer-a"),
    )
    // Owner replying to valid buyer is allowed
    assertEquals(
      "buyer-a",
      ChatIsolation.resolveAllowedRecipient(ad1, currentUserId = "owner-uid", requestedRecipientId = "buyer-a", currentProfileId = "owner-profile"),
    )
    // Owner cannot message self
    assertNull(
      ChatIsolation.resolveAllowedRecipient(ad1, currentUserId = "owner-uid", requestedRecipientId = "owner-uid", currentProfileId = "owner-profile"),
    )
    assertNull(
      ChatIsolation.resolveAllowedRecipient(ad1, currentUserId = "owner-uid", requestedRecipientId = "owner-profile", currentProfileId = "owner-profile"),
    )
  }

  @Test
  fun parseChatMessages_rejectsWrongAdWrongUserSelfAndNullLiteralRows() {
    val rows = JSONArray()
      .put(
        JSONObject()
          .put("id", "valid-1")
          .put("ad_id", "ad-1")
          .put("sender_uid", "buyer-a")
          .put("recipient_uid", "owner-uid")
          .put("body", "مرحبا")
          .put("sender_name", "أحمد")
          .put("created_at", "2026-12-25T10:00:00Z")
      )
      .put(
        JSONObject()
          .put("id", "wrong-ad")
          .put("ad_id", "ad-2")
          .put("sender_uid", "buyer-a")
          .put("recipient_uid", "owner-uid")
          .put("body", "إعلان مختلف")
      )
      .put(
        JSONObject()
          .put("id", "wrong-user")
          .put("ad_id", "ad-1")
          .put("sender_uid", "buyer-c")
          .put("recipient_uid", "owner-uid")
          .put("body", "مستخدم آخر")
      )
      .put(
        JSONObject()
          .put("id", "self-msg")
          .put("ad_id", "ad-1")
          .put("sender_uid", "buyer-a")
          .put("recipient_uid", "buyer-a")
          .put("body", "للنفس")
      )
      .put(
        JSONObject()
          .put("id", "null-recipient")
          .put("ad_id", "ad-1")
          .put("sender_uid", "buyer-a")
          .put("recipient_uid", JSONObject.NULL)
          .put("body", "فارغ")
      )

    val parsed = SupabaseAdsClient.parseChatMessages(rows, expectedAdId = "ad-1", currentUid = "buyer-a")
    assertEquals(listOf("valid-1"), parsed.map { it.id })
  }

  @Test
  fun parseChatMessages_andFilterThread_interleavePostgrestOffsetTimestampsChronologically() {
    val rows = JSONArray()
      .put(
        JSONObject()
          .put("id", "zzz-first")
          .put("ad_id", "ad-1")
          .put("sender_uid", "buyer-a")
          .put("recipient_uid", "owner-uid")
          .put("body", "أول رسالة")
          .put("sender_name", "أحمد")
          .put("created_at", "2026-12-29T10:00:00.100000+00:00")
      )
      .put(
        JSONObject()
          .put("id", "aaa-fourth")
          .put("ad_id", "ad-1")
          .put("sender_uid", "owner-uid")
          .put("recipient_uid", "buyer-a")
          .put("body", "رابع رسالة")
          .put("sender_name", "المعلن")
          .put("created_at", "2026-12-29T10:03:00.500000+00:00")
      )
      .put(
        JSONObject()
          .put("id", "mmm-second")
          .put("ad_id", "ad-1")
          .put("sender_uid", "owner-uid")
          .put("recipient_uid", "buyer-a")
          .put("body", "ثاني رسالة")
          .put("sender_name", "المعلن")
          .put("created_at", "2026-12-29T10:01:00.200000+00:00")
      )
      .put(
        JSONObject()
          .put("id", "bbb-third")
          .put("ad_id", "ad-1")
          .put("sender_uid", "buyer-a")
          .put("recipient_uid", "owner-uid")
          .put("body", "ثالث رسالة")
          .put("sender_name", "أحمد")
          .put("created_at", "2026-12-29T10:01:00.900000+00:00")
      )

    val parsed = SupabaseAdsClient.parseChatMessages(rows, expectedAdId = "ad-1", currentUid = "buyer-a")
    val thread = ChatIsolation.filterThreadMessages(parsed, ad1, "buyer-a", "owner-uid")

    assertEquals(
      listOf("zzz-first", "mmm-second", "bbb-third", "aaa-fourth"),
      thread.map { it.id },
    )
    assertEquals("aaa-fourth", thread.last().id)
  }

  @Test
  fun buildSupportChatItems_interleavesOffsetUserMessagesAndZRepliesChronologically() {
    val encodedReplies = SupportChatCodec.encodeSupportReplies(
      listOf(
        SupportReplyEntry(text = "رد الإدارة الأول", repliedAtIso = "2026-12-29T10:01:00Z"),
        SupportReplyEntry(text = "رد الإدارة الثاني", repliedAtIso = "2026-12-29T10:04:00Z"),
      )
    )
    val messages = listOf(
      SupportMessageModel(
        id = "t-2",
        userId = "buyer-a",
        senderName = "أحمد",
        message = "رسالة المستخدم الثانية",
        createdAt = "2026-12-29T10:02:00.250000+00:00",
        adminReply = "رد الإدارة الثالث",
        repliedAt = "2026-12-29T10:05:00.100000+00:00",
      ),
      SupportMessageModel(
        id = "t-1",
        userId = "buyer-a",
        senderName = "أحمد",
        message = "رسالة المستخدم الأولى",
        createdAt = "2026-12-29T10:00:00.100000+00:00",
        adminReply = encodedReplies,
        repliedAt = "2026-12-29T10:04:00.000000+00:00",
      ),
    )

    val items = SupportChatCodec.buildSupportChatItems(messages)

    assertEquals(
      listOf(
        "رسالة المستخدم الأولى",
        "رد الإدارة الأول",
        "رسالة المستخدم الثانية",
        "رد الإدارة الثاني",
        "رد الإدارة الثالث",
      ),
      items.map { it.text },
    )
  }
}
