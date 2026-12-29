package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdModel
import com.example.data.model.ChatIsolation
import com.example.data.model.ChatMessage
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(
  ad: AdModel,
  uiState: StoreUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onOpenConversation: (String) -> Unit,
  onSend: (String, String, String) -> Unit,
  initialParticipantId: String? = null,
) {
  val currentUserId = uiState.currentUserId ?: uiState.currentUser?.resolvedUid.orEmpty()
  val currentProfileId = uiState.currentProfileId
  val isAdOwner = ad.isOwnedBy(currentUserId, currentProfileId)
  val allowedInitialParticipant = remember(ad.id, currentUserId, currentProfileId, initialParticipantId) {
    val cleanInit = ChatIsolation.cleanId(initialParticipantId)
    if (cleanInit.isEmpty()) {
      null
    } else {
      ChatIsolation.resolveAllowedRecipient(
        ad = ad,
        currentUserId = currentUserId,
        requestedRecipientId = cleanInit,
        currentProfileId = currentProfileId,
      )
    }
  }
  var selectedParticipantId by remember(ad.id, currentUserId, allowedInitialParticipant) {
    mutableStateOf(allowedInitialParticipant)
  }
  BackHandler(onBack = {
    if (selectedParticipantId != null) selectedParticipantId = null else onBack()
  })

  LaunchedEffect(ad.id, uiState.isAuthenticated, currentUserId) {
    if (uiState.isAuthenticated && currentUserId.isNotBlank()) {
      while (true) {
        onRefresh()
        delay(5000)
      }
    }
  }

  val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

  // Ignore any stale messages from another ad still in transit
  val scopedMessages = remember(uiState.chatMessages, uiState.activeChatAdId, ad.id) {
    if (uiState.activeChatAdId != null && uiState.activeChatAdId != ad.id) {
      emptyList()
    } else {
      uiState.chatMessages
    }
  }

  val conversations =
    remember(scopedMessages, ad, currentUserId, currentProfileId) {
      ChatIsolation.buildConversations(
        messages = scopedMessages,
        ad = ad,
        currentUserId = currentUserId,
        currentProfileId = currentProfileId,
      )
    }

  val selectedMessages =
    remember(scopedMessages, ad, selectedParticipantId, currentUserId, currentProfileId) {
      val participant = selectedParticipantId
      if (participant == null) {
        emptyList()
      } else {
        ChatIsolation.filterThreadMessages(
          messages = scopedMessages,
          ad = ad,
          currentUserId = currentUserId,
          participantId = participant,
          currentProfileId = currentProfileId,
        )
      }
    }

  // Mark messages read only when this open thread actually has unread messages addressed to me
  val hasUnreadInOpenThread = remember(selectedMessages, currentUserId, currentProfileId) {
    val meUid = ChatIsolation.cleanId(currentUserId)
    val mePid = ChatIsolation.cleanId(currentProfileId)
    selectedMessages.any { msg ->
      val recipient = ChatIsolation.cleanId(msg.recipientId)
      val sender = ChatIsolation.cleanId(msg.senderId)
      val isToMe = recipient == meUid || (mePid.isNotEmpty() && recipient == mePid)
      val isFromMe = sender == meUid || (mePid.isNotEmpty() && sender == mePid)
      isToMe && !isFromMe && !msg.read
    }
  }
  LaunchedEffect(ad.id, selectedParticipantId, hasUnreadInOpenThread, uiState.isAuthenticated) {
    val participant = selectedParticipantId
    if (uiState.isAuthenticated && participant != null && hasUnreadInOpenThread) {
      onOpenConversation(participant)
    }
  }

  var message by remember { mutableStateOf("") }
  Column(Modifier.fillMaxSize().background(SandGoldBackground)) {
    Row(
      Modifier.fillMaxWidth().background(DarkPetrolGreen).statusBarsPadding().padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = { if (selectedParticipantId != null) selectedParticipantId = null else onBack() }
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = WhiteText)
      }
      Column(Modifier.weight(1f)) {
        Text(
          selectedParticipantId?.let { id ->
            conversations.firstOrNull { it.participantId == id }?.displayName
          } ?: "رسائل الإعلان",
          color = WhiteText,
          fontWeight = FontWeight.Bold,
        )
        Text("بخصوص: ${ad.title}", color = WhiteText.copy(alpha = .8f), fontSize = 12.sp)
      }
      TextButton(onClick = onRefresh) { Text("تحديث", color = WhiteText) }
    }

    if (!uiState.isAuthenticated) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("يرجى تسجيل الدخول لاستخدام الدردشة الخاصة", color = DarkTextOnGold)
      }
    } else if (selectedParticipantId == null) {
      if (conversations.isEmpty() && !isAdOwner) {
        val ownerRecipient = ChatIsolation.resolveAllowedRecipient(
          ad = ad,
          currentUserId = currentUserId,
          requestedRecipientId = ad.userId,
          currentProfileId = currentProfileId,
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Surface(
            modifier =
              Modifier.fillMaxWidth().padding(20.dp).clickable(enabled = ownerRecipient != null) {
                if (ownerRecipient != null) {
                  selectedParticipantId = ownerRecipient
                }
              },
            color = PureWhite,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 2.dp,
          ) {
            Column(
              Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                ad.sellerName,
                color = DarkPetrolGreen,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
              )
              Text(
                "ابدأ محادثة مع المعلن",
                color = DarkTextOnGold,
                modifier = Modifier.padding(top = 8.dp),
              )
            }
          }
        }
      } else if (conversations.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("لا توجد محادثات لهذا الإعلان حتى الآن", color = DarkTextOnGold)
        }
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(conversations, key = { it.participantId }) { conversation ->
            Surface(
              modifier =
                Modifier.fillMaxWidth().clickable {
                  selectedParticipantId = conversation.participantId
                  if (conversation.unreadCount > 0) {
                    onOpenConversation(conversation.participantId)
                  }
                }
                  .testTag("chat_conversation_${conversation.participantId}"),
              color = PureWhite,
              shape = RoundedCornerShape(18.dp),
              shadowElevation = 2.dp,
            ) {
              Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  Modifier.size(46.dp).clip(CircleShape).background(CreamGoldSelected),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    conversation.displayName.take(1),
                    color = DarkPetrolGreen,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                  )
                }
                Column(Modifier.weight(1f)) {
                  Text(
                    conversation.displayName,
                    color = DarkPetrolGreen,
                    fontWeight = FontWeight.ExtraBold,
                  )
                  Text(
                    conversation.lastMessage.body,
                    color = DarkTextOnGold,
                    maxLines = 1,
                    fontSize = 13.sp,
                  )
                }
                if (conversation.unreadCount > 0) {
                  Box(
                    Modifier.sizeIn(minWidth = 22.dp, minHeight = 22.dp)
                      .clip(CircleShape)
                      .background(Color(0xFFE53935))
                      .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      conversation.unreadCount.toString(),
                      color = Color.White,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }
            }
          }
        }
      }
    } else {
      val messagesListState = rememberLazyListState()
      val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
      val sendChatMessageAction = {
        val participant = selectedParticipantId
        val allowedRecipient = if (participant != null) {
          ChatIsolation.resolveAllowedRecipient(
            ad = ad,
            currentUserId = currentUserId,
            requestedRecipientId = participant,
            currentProfileId = currentProfileId,
          )
        } else {
          null
        }
        if (allowedRecipient != null && message.isNotBlank() && !uiState.isSendingChat) {
          onSend(ad.id, allowedRecipient, message)
          message = ""
        }
      }

      LaunchedEffect(selectedParticipantId, selectedMessages.size, selectedMessages.lastOrNull()?.id) {
        if (selectedMessages.isNotEmpty()) {
          messagesListState.animateScrollToItem(selectedMessages.lastIndex)
        }
      }

      LaunchedEffect(imeBottomPx) {
        if (imeBottomPx > 0 && selectedMessages.isNotEmpty()) {
          delay(60)
          messagesListState.animateScrollToItem(selectedMessages.lastIndex)
        }
      }

      LazyColumn(
        state = messagesListState,
        modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(selectedMessages, key = { ChatIsolation.messageStableKey(it) }) { item ->
          val meUid = ChatIsolation.cleanId(currentUserId)
          val mePid = ChatIsolation.cleanId(currentProfileId)
          val sender = ChatIsolation.cleanId(item.senderId)
          val mine = sender == meUid || (mePid.isNotEmpty() && sender == mePid)
          Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (mine) Arrangement.Start else Arrangement.End,
          ) {
            Surface(
              color = if (mine) CreamGoldSelected else PureWhite,
              shape = RoundedCornerShape(14.dp),
              shadowElevation = 1.dp,
            ) {
              Column(Modifier.widthIn(max = 300.dp).padding(12.dp)) {
                Text(item.body, color = DarkTextOnGold)
                val ts = item.createdAt ?: Timestamp.now()
                Text(
                  dateFormatter.format(ts.toDate()),
                  color = DarkTextOnGold.copy(alpha = .55f),
                  fontSize = 10.sp,
                )
              }
            }
          }
        }
      }
      val messagingBlockMessage = when {
        uiState.isDeletedAccount -> "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكنه إرسال الرسائل."
        uiState.isRestricted || uiState.restrictMessaging -> "تم تقييد حسابك ومنعك من المراسلة من قبل الإدارة."
        uiState.currentUser == null -> "ملف حسابك غير مكتمل أو غير موجود؛ أكمل ملفك أو أعد تسجيل الدخول للمراسلة."
        !uiState.moderationVerificationError.isNullOrBlank() -> uiState.moderationVerificationError
        else -> null
      }
      val bottomInsetsModifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
      if (messagingBlockMessage != null) {
        Surface(
          modifier = Modifier.fillMaxWidth().then(bottomInsetsModifier),
          color = CreamGoldSelected,
        ) {
          Text(
            text = messagingBlockMessage,
            color = com.example.ui.theme.SoftErrorRed,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        Surface(
          color = PureWhite,
          shadowElevation = 6.dp,
          modifier = Modifier.fillMaxWidth().testTag("chat_input_bar"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .then(bottomInsetsModifier)
              .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = message,
              onValueChange = { message = it },
              modifier = Modifier.weight(1f).testTag("chat_message_input"),
              placeholder = { Text("اكتب رسالتك...") },
              maxLines = 4,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
              keyboardActions = KeyboardActions(onSend = { sendChatMessageAction() }),
              shape = RoundedCornerShape(24.dp),
            )
            IconButton(
              enabled = message.isNotBlank() && !uiState.isSendingChat,
              onClick = sendChatMessageAction,
              modifier = Modifier.testTag("chat_send_button"),
            ) {
              if (uiState.isSendingChat) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
              } else {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = DarkPetrolGreen)
              }
            }
          }
        }
      }
    }
  }
}
