package com.example.data.model

data class ChatConversationSummary(
  val participantId: String,
  val displayName: String,
  val lastMessage: ChatMessage,
  val unreadCount: Int,
)

/**
 * Strict client-side isolation rules for private ad chats:
 * - Messages never leak across ads or across unrelated users.
 * - Messages where sender == recipient or IDs are blank/"null" are rejected.
 * - A buyer (non-owner) can only see and message the ad owner on an ad card.
 * - An ad owner sees each buyer in a strictly isolated conversation thread.
 */
object ChatIsolation {

  fun cleanId(raw: String?): String =
    raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }.orEmpty()

  fun isAdOwnerParticipant(participantId: String, ad: AdModel): Boolean {
    val clean = cleanId(participantId)
    if (clean.isEmpty()) return false
    val adUid = cleanId(ad.userId)
    val adPid = cleanId(ad.profileId)
    return (adUid.isNotEmpty() && clean == adUid) || (adPid.isNotEmpty() && clean == adPid)
  }

  fun otherParticipantId(
    message: ChatMessage,
    currentUserId: String,
    currentProfileId: String? = null,
  ): String {
    val meUid = cleanId(currentUserId)
    if (meUid.isEmpty()) return ""
    val mePid = cleanId(currentProfileId)
    val sender = cleanId(message.senderId)
    val recipient = cleanId(message.recipientId)
    if (sender.isEmpty() || recipient.isEmpty() || sender == recipient) return ""
    val iAmSender = sender == meUid || (mePid.isNotEmpty() && sender == mePid)
    val iAmRecipient = recipient == meUid || (mePid.isNotEmpty() && recipient == mePid)
    if (iAmSender == iAmRecipient) return ""
    return if (iAmSender) recipient else sender
  }

  fun filterVisibleMessagesForUser(
    messages: List<ChatMessage>,
    ad: AdModel,
    currentUserId: String,
    currentProfileId: String? = null,
  ): List<ChatMessage> {
    val meUid = cleanId(currentUserId)
    val adId = cleanId(ad.id)
    if (meUid.isEmpty() || adId.isEmpty()) return emptyList()
    val viewerIsOwner = ad.isOwnedBy(meUid, currentProfileId)
    return messages
      .filter { msg ->
        if (cleanId(msg.adId) != adId) return@filter false
        val other = otherParticipantId(msg, meUid, currentProfileId)
        if (other.isEmpty()) return@filter false
        if (!viewerIsOwner) isAdOwnerParticipant(other, ad) else true
      }
      .distinctBy { msg ->
        cleanId(msg.id).ifBlank {
          "${cleanId(msg.adId)}|${cleanId(msg.senderId)}|${cleanId(msg.recipientId)}|" +
            "${msg.createdAt?.seconds ?: 0L}|${msg.createdAt?.nanoseconds ?: 0}|${msg.body}"
        }
      }
      .sortedWith(
        compareBy<ChatMessage>(
          { it.createdAt?.seconds ?: Long.MAX_VALUE },
          { it.createdAt?.nanoseconds ?: Int.MAX_VALUE },
          { it.id },
        )
      )
  }

  fun buildConversations(
    messages: List<ChatMessage>,
    ad: AdModel,
    currentUserId: String,
    currentProfileId: String? = null,
  ): List<ChatConversationSummary> {
    val meUid = cleanId(currentUserId)
    val mePid = cleanId(currentProfileId)
    val viewerIsOwner = ad.isOwnedBy(meUid, mePid)
    val visible = filterVisibleMessagesForUser(messages, ad, meUid, mePid)
    return visible
      .groupBy { msg ->
        val rawOther = otherParticipantId(msg, meUid, mePid)
        if (!viewerIsOwner && isAdOwnerParticipant(rawOther, ad)) {
          cleanId(ad.userId).ifBlank { rawOther }
        } else {
          rawOther
        }
      }
      .mapNotNull { (participantId, threadMessages) ->
        if (participantId.isBlank()) return@mapNotNull null
        val latest = threadMessages.lastOrNull() ?: return@mapNotNull null
        val latestFromOther = threadMessages.lastOrNull { msg ->
          val sender = cleanId(msg.senderId)
          sender != meUid && (mePid.isEmpty() || sender != mePid)
        }
        val name = if (isAdOwnerParticipant(participantId, ad)) {
          ad.sellerName.trim().ifBlank { "المعلن" }
        } else {
          latestFromOther?.senderName?.trim()?.takeIf { it.isNotBlank() && it != "مستخدم" } ?: "مستخدم"
        }
        val unread = threadMessages.count { msg ->
          val recipient = cleanId(msg.recipientId)
          val sender = cleanId(msg.senderId)
          val isToMe = recipient == meUid || (mePid.isNotEmpty() && recipient == mePid)
          val isFromMe = sender == meUid || (mePid.isNotEmpty() && sender == mePid)
          isToMe && !isFromMe && !msg.read
        }
        ChatConversationSummary(participantId, name, latest, unread)
      }
      .sortedWith(
        compareByDescending<ChatConversationSummary> { it.lastMessage.createdAt?.seconds ?: 0L }
          .thenByDescending { it.lastMessage.createdAt?.nanoseconds ?: 0 }
      )
  }

  fun filterThreadMessages(
    messages: List<ChatMessage>,
    ad: AdModel,
    currentUserId: String,
    participantId: String,
    currentProfileId: String? = null,
  ): List<ChatMessage> {
    val meUid = cleanId(currentUserId)
    val mePid = cleanId(currentProfileId)
    val target = cleanId(participantId)
    if (meUid.isEmpty() || target.isEmpty()) return emptyList()
    val viewerIsOwner = ad.isOwnedBy(meUid, mePid)
    if (!viewerIsOwner && !isAdOwnerParticipant(target, ad)) return emptyList()
    val visible = filterVisibleMessagesForUser(messages, ad, meUid, mePid)
    return visible.filter { msg ->
      val other = otherParticipantId(msg, meUid, mePid)
      if (!viewerIsOwner && isAdOwnerParticipant(target, ad)) {
        isAdOwnerParticipant(other, ad)
      } else {
        other == target
      }
    }
  }

  /**
   * Returns the only permitted recipient ID for sending a message on [ad]:
   * - Non-owners may only message the ad owner.
   * - Owners may reply to any distinct buyer UID (never themselves).
   */
  fun resolveAllowedRecipient(
    ad: AdModel,
    currentUserId: String,
    requestedRecipientId: String,
    currentProfileId: String? = null,
  ): String? {
    val meUid = cleanId(currentUserId)
    val mePid = cleanId(currentProfileId)
    if (meUid.isEmpty()) return null
    val viewerIsOwner = ad.isOwnedBy(meUid, mePid)
    return if (!viewerIsOwner) {
      val ownerUid = cleanId(ad.userId)
      if (ownerUid.isEmpty() || ownerUid == meUid || (mePid.isNotEmpty() && ownerUid == mePid)) {
        null
      } else {
        ownerUid
      }
    } else {
      val requested = cleanId(requestedRecipientId)
      if (requested.isEmpty() || requested == meUid || (mePid.isNotEmpty() && requested == mePid)) {
        null
      } else {
        requested
      }
    }
  }

  fun messageStableKey(msg: ChatMessage): String =
    cleanId(msg.id).ifBlank {
      "${cleanId(msg.adId)}|${cleanId(msg.senderId)}|${cleanId(msg.recipientId)}|" +
        "${msg.createdAt?.seconds ?: 0L}|${msg.createdAt?.nanoseconds ?: 0}|${msg.body.hashCode()}"
    }
}
