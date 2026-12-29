package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AdModel
import com.example.data.model.AppClickEventType
import com.example.data.model.ManagedUserTarget
import com.example.data.repository.StoreRepository
import com.example.services.NotificationToneMode
import com.example.services.PushNotificationHelper
import com.example.ui.components.AppPermissionsOnboardingDialog
import com.example.ui.components.NotificationCenterDialog
import com.example.ui.components.NotificationSettingsDialog
import com.example.ui.screens.AddAdScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ContactScreen
import com.example.ui.screens.Hareb3DGalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PasswordUpdateDialog
import com.example.ui.screens.ProfileCompletionDialog
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SellerAdsScreen
import com.example.ui.screens.StatusesScreen
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.MatjarHaribTheme
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreViewModel
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch

private enum class AppTab {
  HOME,
  STATUSES,
  CONTACT,
  PROFILE,
}

private data class SellerAdsTarget(
  val userId: String,
  val sellerName: String,
  val profileId: String? = null,
)

class MainActivity : ComponentActivity() {
  private var latestNotificationIntent by mutableStateOf<Intent?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    PushNotificationHelper.ensureChannels(this)
    latestNotificationIntent = intent
    enableEdgeToEdge()
    setContent {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatjarHaribTheme {
          MatjarHaribApp(initialIntent = latestNotificationIntent)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    latestNotificationIntent = intent
  }
}

@Composable
private fun MatjarHaribApp(
  initialIntent: android.content.Intent? = null,
  viewModel: StoreViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        StoreViewModel(StoreRepository(app))
      }
    }
  ),
) {
  val activityContext = androidx.compose.ui.platform.LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
  var show3DGallery by rememberSaveable { mutableStateOf(false) }
  var sharedHomeSearchQuery by rememberSaveable { mutableStateOf("") }
  var galleryFavoritesOnly by rememberSaveable { mutableStateOf(false) }
  var homeScrollToTopTrigger by rememberSaveable { mutableIntStateOf(0) }
  var isAddingAd by rememberSaveable { mutableStateOf(false) }
  var editingAdId by rememberSaveable { mutableStateOf<String?>(null) }
  var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
  var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
  var chatAd by remember { mutableStateOf<AdModel?>(null) }
  var chatInitialParticipantId by remember { mutableStateOf<String?>(null) }
  var handledNotificationKey by rememberSaveable { mutableStateOf<String?>(null) }
  var selectedSeller by remember { mutableStateOf<SellerAdsTarget?>(null) }
  var pendingManagedUserTarget by remember { mutableStateOf<ManagedUserTarget?>(null) }
  var pendingAdminSupportThreadKey by rememberSaveable { mutableStateOf<String?>(null) }
  var showNotificationsDialog by rememberSaveable { mutableStateOf(false) }
  var showNotificationSettingsDialog by rememberSaveable { mutableStateOf(false) }
  var showPermissionsDialog by rememberSaveable {
    mutableStateOf(!PushNotificationHelper.hasCompletedPermissionsOnboarding(activityContext))
  }
  var pendingRingtoneActionAfterAllow by rememberSaveable { mutableStateOf<String?>(null) }
  var isDeviceNotificationsEnabled by remember {
    mutableStateOf(PushNotificationHelper.areNotificationsEnabledOnDevice(activityContext))
  }
  var isNotificationBellEnabled by remember {
    mutableStateOf(PushNotificationHelper.isNotificationBellEnabled(activityContext))
  }
  var notificationToneMode by remember {
    mutableStateOf(PushNotificationHelper.getNotificationToneMode(activityContext))
  }
  var notificationToneTitle by remember {
    mutableStateOf(PushNotificationHelper.getNotificationToneTitle(activityContext))
  }
  var isStudioAccessAllowed by remember {
    mutableStateOf(PushNotificationHelper.isStudioAccessAllowed(activityContext))
  }
  var isRingtoneAccessAllowed by remember {
    mutableStateOf(PushNotificationHelper.isRingtoneAccessAllowed(activityContext))
  }
  var pendingPermissionPromptFromUser by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val lifecycleOwner = LocalLifecycleOwner.current

  val refreshLocalNotificationPrefs: () -> Unit = {
    PushNotificationHelper.ensureChannels(activityContext)
    isDeviceNotificationsEnabled = PushNotificationHelper.areNotificationsEnabledOnDevice(activityContext)
    isNotificationBellEnabled = PushNotificationHelper.isNotificationBellEnabled(activityContext)
    notificationToneMode = PushNotificationHelper.getNotificationToneMode(activityContext)
    notificationToneTitle = PushNotificationHelper.getNotificationToneTitle(activityContext)
    isStudioAccessAllowed = PushNotificationHelper.isStudioAccessAllowed(activityContext)
    isRingtoneAccessAllowed = PushNotificationHelper.isRingtoneAccessAllowed(activityContext)
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshLocalNotificationPrefs()
        viewModel.loadUnreadChatCounts()
        viewModel.loadSupportMessages(silent = true)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  // Handle incoming notification intent (foreground, background, and cold start after ads load)
  LaunchedEffect(
    initialIntent,
    uiState.isAuthenticated,
    uiState.ads,
    uiState.userAds,
    uiState.notificationAdsById,
  ) {
    val intent = initialIntent ?: return@LaunchedEffect
    val type = intent.getStringExtra(PushNotificationHelper.EXTRA_NOTIFICATION_TYPE)
      ?: intent.getStringExtra("type")
      ?: return@LaunchedEffect
    val adId = intent.getStringExtra(PushNotificationHelper.EXTRA_AD_ID).orEmpty()
    val senderUid = intent.getStringExtra(PushNotificationHelper.EXTRA_SENDER_UID).orEmpty()
    val supportMessageId = intent.getStringExtra(PushNotificationHelper.EXTRA_SUPPORT_MESSAGE_ID).orEmpty()
    val eventId = intent.getStringExtra(PushNotificationHelper.EXTRA_EVENT_ID).orEmpty()
    val key = "$type|$eventId|$adId|$senderUid|$supportMessageId"
    if (handledNotificationKey == key) return@LaunchedEffect
    if (type == "support" || type == "support_reply") {
      handledNotificationKey = key
      currentTab = AppTab.CONTACT
      viewModel.loadSupportMessages()
      if (!uiState.canManageSupportInbox) {
        viewModel.markSupportRepliesSeen()
      }
      intent.removeExtra(PushNotificationHelper.EXTRA_NOTIFICATION_TYPE)
      intent.removeExtra("type")
      intent.removeExtra(PushNotificationHelper.EXTRA_EVENT_ID)
      intent.removeExtra(PushNotificationHelper.EXTRA_SUPPORT_MESSAGE_ID)
    } else if ((type == "chat" || type == "chat_message") && adId.isNotBlank() && uiState.isAuthenticated) {
      val found = uiState.resolveAdById(adId)
      if (found != null) {
        handledNotificationKey = key
        chatInitialParticipantId = senderUid.takeIf { it.isNotBlank() }
        chatAd = found
        viewModel.openChatForAd(found.id)
        intent.removeExtra(PushNotificationHelper.EXTRA_NOTIFICATION_TYPE)
        intent.removeExtra("type")
        intent.removeExtra(PushNotificationHelper.EXTRA_EVENT_ID)
        intent.removeExtra(PushNotificationHelper.EXTRA_AD_ID)
        intent.removeExtra(PushNotificationHelper.EXTRA_SENDER_UID)
      } else {
        viewModel.ensureAdLoadedForNotification(adId)
      }
    }
  }

  val syncFcmToken: () -> Unit = {
    FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
      if (!token.isNullOrBlank()) {
        PushNotificationHelper.saveLocalToken(activityContext, token)
        viewModel.registerFcmToken(token)
      }
    }
  }

  val ringtonePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK &&
      PushNotificationHelper.handleRingtonePickerResult(activityContext, result.data)
    ) {
      refreshLocalNotificationPrefs()
      val updatedTitle = PushNotificationHelper.getNotificationToneTitle(activityContext)
      scope.launch {
        snackbarHostState.showSnackbar("تم تحديث نغمة الإشعارات: $updatedTitle")
      }
    }
  }

  val audioFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (PushNotificationHelper.handleAudioDocumentUri(activityContext, uri)) {
      refreshLocalNotificationPrefs()
      val updatedTitle = PushNotificationHelper.getNotificationToneTitle(activityContext)
      scope.launch {
        snackbarHostState.showSnackbar("تم تحديث نغمة الإشعارات: $updatedTitle")
      }
    }
  }

  val launchSystemRingtonePicker: () -> Unit = {
    runCatching {
      ringtonePickerLauncher.launch(PushNotificationHelper.buildRingtonePickerIntent(activityContext))
    }.onFailure {
      PushNotificationHelper.openChannelNotificationSettings(activityContext)
    }
  }

  val launchCustomAudioPicker: () -> Unit = {
    runCatching {
      audioFilePickerLauncher.launch(arrayOf("audio/*"))
    }.onFailure {
      scope.launch {
        snackbarHostState.showSnackbar("تعذر فتح منتقي الملفات الصوتية على هذا الجهاز")
      }
    }
  }

  // Request POST_NOTIFICATIONS permission on Android 13+
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    refreshLocalNotificationPrefs()
    syncFcmToken()
    val fromUser = pendingPermissionPromptFromUser
    pendingPermissionPromptFromUser = false
    if (fromUser) {
      if (granted && isDeviceNotificationsEnabled) {
        scope.launch {
          snackbarHostState.showSnackbar("تم تفعيل جرس إشعارات الهاتف بنجاح")
        }
      } else {
        PushNotificationHelper.openNotificationSettings(activityContext)
      }
    }
  }

  LaunchedEffect(Unit) {
    PushNotificationHelper.ensureChannels(activityContext)
    if (PushNotificationHelper.hasCompletedPermissionsOnboarding(activityContext) &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
      if (ContextCompat.checkSelfPermission(activityContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
        !PushNotificationHelper.wasNotificationPermissionRequested(activityContext)
      ) {
        PushNotificationHelper.markNotificationPermissionRequested(activityContext)
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
    refreshLocalNotificationPrefs()
    syncFcmToken()
  }

  val activateDeviceNotifications: () -> Unit = {
    PushNotificationHelper.ensureChannels(activityContext)
    syncFcmToken()
    isDeviceNotificationsEnabled = PushNotificationHelper.areNotificationsEnabledOnDevice(activityContext)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !PushNotificationHelper.hasNotificationPermission(activityContext)) {
      val act = activityContext.findActivity()
      val shouldAsk = act != null && (
        ActivityCompat.shouldShowRequestPermissionRationale(act, Manifest.permission.POST_NOTIFICATIONS) ||
          !PushNotificationHelper.wasNotificationPermissionRequested(activityContext)
        )
      if (shouldAsk) {
        pendingPermissionPromptFromUser = true
        PushNotificationHelper.markNotificationPermissionRequested(activityContext)
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        PushNotificationHelper.openNotificationSettings(activityContext)
      }
    } else if (!isDeviceNotificationsEnabled) {
      PushNotificationHelper.openNotificationSettings(activityContext)
    } else {
      scope.launch {
        snackbarHostState.showSnackbar("جرس الإشعارات وإشعارات الهاتف مفعّلة بالفعل")
      }
    }
  }

  val editingAd = remember(
    editingAdId,
    uiState.isAuthenticated,
    uiState.isDeletedAccount,
    uiState.currentUserId,
    uiState.currentProfileId,
    uiState.userAds,
    uiState.ads,
    uiState.selectedSellerAds,
  ) {
    if (!uiState.isAuthenticated || uiState.isDeletedAccount) {
      null
    } else {
      editingAdId?.let { id ->
        (uiState.userAds + uiState.ads + uiState.selectedSellerAds)
          .firstOrNull { it.id == id && uiState.isAdOwner(it) }
      }
    }
  }
  val isComposerOpen = isAddingAd || editingAd != null

  LaunchedEffect(uiState.isAuthenticated, uiState.isDeletedAccount, editingAdId, editingAd) {
    if (!uiState.isAuthenticated || uiState.isDeletedAccount) {
      isAddingAd = false
      editingAdId = null
    } else if (editingAdId != null && editingAd == null) {
      editingAdId = null
    }
  }

  val startEditingAd: (AdModel) -> Unit = { ad ->
    if (!uiState.isAuthenticated) {
      currentTab = AppTab.PROFILE
      scope.launch {
        snackbarHostState.showSnackbar("سجّل الدخول أولاً لتعديل الإعلان")
      }
    } else if (uiState.isDeletedAccount) {
      scope.launch {
        snackbarHostState.showSnackbar("تم حذف هذا الحساب نهائياً من قبل الإدارة")
      }
    } else if (!uiState.isAdOwner(ad)) {
      scope.launch {
        snackbarHostState.showSnackbar("لا تملك صلاحية تعديل هذا الإعلان")
      }
    } else if (uiState.isRestricted || uiState.restrictPosting) {
      scope.launch {
        snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من تعديل الإعلانات من قبل الإدارة")
      }
    } else {
      editingAdId = ad.id
    }
  }

  val openChatWithChecks: (AdModel) -> Unit = { ad ->
    if (!uiState.isAuthenticated) {
      currentTab = AppTab.PROFILE
      scope.launch {
        snackbarHostState.showSnackbar("سجّل الدخول لاستخدام الدردشة الخاصة")
      }
    } else if (uiState.isDeletedAccount) {
      scope.launch {
        snackbarHostState.showSnackbar("تم حذف هذا الحساب نهائياً من قبل الإدارة")
      }
    } else if (uiState.isRestricted || uiState.restrictMessaging) {
      scope.launch {
        snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من المراسلة من قبل الإدارة")
      }
    } else if (!uiState.moderationVerificationError.isNullOrBlank()) {
      scope.launch {
        snackbarHostState.showSnackbar(uiState.moderationVerificationError!!)
      }
    } else {
      chatInitialParticipantId = null
      chatAd = ad
      viewModel.openChatForAd(ad.id)
    }
  }

  val onNotificationBellClick: () -> Unit = {
    viewModel.trackClick(AppClickEventType.BELL_CLICK, null)
    isDeviceNotificationsEnabled = PushNotificationHelper.areNotificationsEnabledOnDevice(activityContext)
    showNotificationsDialog = true
    viewModel.refreshNotifications()
  }

  LaunchedEffect(uiState.actionFeedback) {
    val msg = uiState.actionFeedback
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearActionFeedback()
    }
  }

  LaunchedEffect(uiState.smartBrowse3dEnabled) {
    if (!uiState.smartBrowse3dEnabled && show3DGallery) {
      show3DGallery = false
    }
  }

  if (!isComposerOpen && chatAd == null && selectedSeller != null) {
    BackHandler { selectedSeller = null }
  } else if (!isComposerOpen && chatAd == null && currentTab != AppTab.HOME) {
    BackHandler { currentTab = AppTab.HOME }
  }

  val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
  val hideBottomBarForContactIme = currentTab == AppTab.CONTACT && isImeVisible

  Scaffold(
    containerColor = SandGoldBackground,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      if (!isComposerOpen && chatAd == null && selectedSeller == null && !hideBottomBarForContactIme && !(currentTab == AppTab.HOME && show3DGallery && uiState.smartBrowse3dEnabled)) {
        MatjarBottomNavigationBar(
          currentTab = currentTab,
          isAdmin = uiState.canManageSupportInbox,
          unreadSupportCount = uiState.unreadSupportCount,
          unreadUserSupportRepliesCount = if (uiState.canManageSupportInbox) 0 else uiState.unseenSupportRepliesCount,
          onSelectTab = { tab ->
            viewModel.trackClick(AppClickEventType.NAV_CLICK, tab.name)
            if (tab == AppTab.HOME) {
              show3DGallery = false
              homeScrollToTopTrigger += 1
            }
            currentTab = tab
            if (tab == AppTab.STATUSES) {
              viewModel.loadStatuses()
            } else if (tab == AppTab.CONTACT) {
              viewModel.loadSupportMessages()
              if (!uiState.canManageSupportInbox) {
                viewModel.markSupportRepliesSeen()
              }
              if (uiState.canViewRegisteredUsers) {
                viewModel.loadRegisteredUsers()
              }
            }
          },
        )
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding)) {
      if (isComposerOpen) {
        val wasEditing = editingAd != null
        AddAdScreen(
          uiState = uiState,
          editingAd = editingAd,
          onBack = {
            isAddingAd = false
            editingAdId = null
          },
          onPublishAd = viewModel::publishAd,
          onUpdateAd = viewModel::updateAd,
          onPublishSuccessConsumed = {
            viewModel.consumePublishSuccess()
            if (!wasEditing) {
              currentTab = AppTab.HOME
            }
          },
        )
      } else if (selectedSeller != null) {
        val seller = selectedSeller!!
        SellerAdsScreen(
          sellerName = seller.sellerName,
          ads = uiState.selectedSellerAds,
          isLoading = uiState.isLoadingSellerAds,
          errorMessage = uiState.sellerAdsError,
          onBack = { selectedSeller = null },
          onRefresh = { viewModel.loadSellerAds(seller.userId, seller.profileId) },
          displaySettings = uiState.appDisplaySettings,
          isAuthenticated = uiState.isAuthenticated && !uiState.isDeletedAccount,
          currentUserId = uiState.currentUserId ?: uiState.currentUser?.resolvedUid,
          currentProfileId = uiState.currentProfileId,
          isAdmin = uiState.canDeleteAnyAd,
          canPinAds = uiState.canPinAdsToTop,
          pinnedAdIds = uiState.pinnedAdIds,
          onEditAd = startEditingAd,
          onDeleteAd = viewModel::deleteAd,
          onTogglePinAd = viewModel::togglePinAdToTop,
        )
      } else if (chatAd != null) {
        val selectedAd = chatAd!!
        ChatScreen(
          ad = selectedAd,
          uiState = uiState,
          onBack = {
            chatAd = null
            chatInitialParticipantId = null
            viewModel.closeChat()
          },
          onRefresh = { viewModel.loadChatMessages(selectedAd.id) },
          onOpenConversation = { participantId ->
            viewModel.markChatMessagesRead(selectedAd.id, participantId)
          },
          onSend = viewModel::sendChatMessage,
          initialParticipantId = chatInitialParticipantId,
        )
      } else {
        when (currentTab) {
          AppTab.HOME ->
            if (show3DGallery && uiState.smartBrowse3dEnabled) {
              Hareb3DGalleryScreen(
                uiState = uiState,
                searchQuery = sharedHomeSearchQuery,
                onSearchQueryChange = { sharedHomeSearchQuery = it },
                favoritesOnly = galleryFavoritesOnly,
                onToggleFavoritesOnly = { galleryFavoritesOnly = !galleryFavoritesOnly },
                onSelectCategory = viewModel::selectCategory,
                onToggleFavorite = viewModel::toggleFavoriteAd,
                onBackToNormal = { show3DGallery = false },
                onChatClick = openChatWithChecks,
                onEditAd = startEditingAd,
                onDeleteAd = viewModel::deleteAd,
                isAdmin = uiState.canPinAdsToTop,
                pinnedAdIds = uiState.pinnedAdIds,
                onTogglePinAd = viewModel::togglePinAdToTop,
                onTrackClick = viewModel::trackClick,
              )
            } else {
              HomeScreen(
                uiState = uiState,
                onSellerClick = { userId, sellerName ->
                  selectedSeller = SellerAdsTarget(userId = userId, sellerName = sellerName)
                  viewModel.loadSellerAds(userId)
                },
                onSelectCategory = viewModel::selectCategory,
                onRefresh = viewModel::refreshHome,
                onCreateAdClick = {
                  if (!uiState.isAuthenticated) {
                    currentTab = AppTab.PROFILE
                    scope.launch {
                      snackbarHostState.showSnackbar("سجّل الدخول أولاً لإنشاء إعلان")
                    }
                  } else if (uiState.isRestricted || uiState.restrictPosting) {
                    scope.launch {
                      snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة")
                    }
                  } else {
                    editingAdId = null
                    isAddingAd = true
                  }
                },
                onChatClick = openChatWithChecks,
                unreadChatCounts = uiState.unreadChatCounts,
                isAuthenticated = uiState.isAuthenticated,
                onLoginClick = { currentTab = AppTab.PROFILE },
                onEditAd = startEditingAd,
                onDeleteAd = viewModel::deleteAd,
                isAdmin = uiState.canPinAdsToTop,
                pinnedAdIds = uiState.pinnedAdIds,
                onTogglePinAd = viewModel::togglePinAdToTop,
                onTrackClick = viewModel::trackClick,
                scrollToTopTrigger = homeScrollToTopTrigger,
                notificationBellCount = uiState.totalNotificationBellCount,
                isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
                isNotificationBellEnabled = isNotificationBellEnabled,
                onNotificationBellClick = onNotificationBellClick,
                searchQuery = sharedHomeSearchQuery,
                onSearchQueryChange = { sharedHomeSearchQuery = it },
                onOpen3DGallery = { show3DGallery = true },
              )
            }
          AppTab.STATUSES ->
            StatusesScreen(
              uiState = uiState,
              onRefresh = viewModel::loadStatuses,
              onPublishStatus = viewModel::publishStatus,
              onDeleteStatus = viewModel::deleteStatus,
              onViewStatus = viewModel::markStatusViewed,
              onRequireLogin = {
                currentTab = AppTab.PROFILE
                scope.launch {
                  snackbarHostState.showSnackbar("سجّل الدخول أولاً لنشر حالة")
                }
              },
              onTrackClick = viewModel::trackClick,
              notificationBellCount = uiState.totalNotificationBellCount,
              isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
              isNotificationBellEnabled = isNotificationBellEnabled,
              onNotificationBellClick = onNotificationBellClick,
            )
          AppTab.CONTACT ->
            ContactScreen(
              uiState = uiState,
              onSendMessage = viewModel::sendContactMessage,
              onContactSuccessConsumed = viewModel::consumeContactSuccess,
              onRefreshSupportMessages = { viewModel.loadSupportMessages(silent = false) },
              onAutoRefreshSupportMessages = { viewModel.loadSupportMessages(silent = true) },
              onMarkSupportMessageRead = viewModel::markSupportMessageRead,
              onMarkSupportMessagesRead = viewModel::markSupportMessagesRead,
              onMarkAllSupportMessagesRead = viewModel::markAllSupportMessagesRead,
              onReplySupportMessage = viewModel::replySupportMessage,
              onReplySupportThread = viewModel::sendAdminSupportThreadReply,
              onDeleteSupportMessage = viewModel::deleteSupportMessage,
              onRefreshRegisteredUsers = viewModel::loadRegisteredUsers,
              onOpenUserInUsersList = { target ->
                if (uiState.canViewRegisteredUsers) {
                  viewModel.loadRegisteredUsers()
                  pendingManagedUserTarget = target
                  currentTab = AppTab.PROFILE
                } else {
                  scope.launch {
                    snackbarHostState.showSnackbar("لا تملك صلاحية عرض قائمة المستخدمين")
                  }
                }
              },
              initialAdminThreadKey = pendingAdminSupportThreadKey,
              onInitialAdminThreadConsumed = { pendingAdminSupportThreadKey = null },
              onMarkSupportRepliesSeen = viewModel::markSupportRepliesSeen,
            )
          AppTab.PROFILE ->
            ProfileScreen(
              uiState = uiState,
              onSignIn = viewModel::signIn,
              onSignUp = viewModel::signUp,
              onForgotPassword = viewModel::sendPasswordReset,
              onGoogleIdTokenReceived = viewModel::onGoogleIdTokenReceived,
              onGoogleAuthError = viewModel::reportGoogleSignInError,
              onResendVerification = viewModel::resendEmailVerification,
              onRefreshVerification = viewModel::refreshVerificationStatus,
              onEditProfileClick = { showEditProfileDialog = true },
              onChangePasswordClick = { showPasswordDialog = true },
              onSignOut = viewModel::signOut,
              onAddAdClick = {
                if (uiState.isRestricted || uiState.restrictPosting) {
                  scope.launch {
                    snackbarHostState.showSnackbar("تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة")
                  }
                } else {
                  editingAdId = null
                  isAddingAd = true
                }
              },
              onEditAd = startEditingAd,
              onDeleteAd = viewModel::deleteAd,
              onClearAuthMessage = viewModel::clearAuthMessage,
              onSaveStaffMember = viewModel::saveStaffMember,
              onRemoveStaffMember = viewModel::removeStaffMember,
              onRefreshStaffMembers = viewModel::refreshStaffMembers,
              registeredUsers = uiState.registeredUsers,
              isLoadingRegisteredUsers = uiState.isLoadingRegisteredUsers,
              registeredUsersError = uiState.registeredUsersError,
              onRefreshRegisteredUsers = viewModel::loadRegisteredUsers,
              onAssignUserRole = viewModel::assignUserRole,
              onUpdateUserRestrictions = viewModel::updateUserRestrictions,
              onDeleteUser = viewModel::deleteUserAccount,
              onClearUserManagementFeedback = viewModel::clearUserManagementFeedback,
              onSetUserVerifiedBadge = viewModel::setUserVerifiedBadge,
              categoryFrameSettings = uiState.categoryFrameSettings,
              isSavingCategoryFrame = uiState.isSavingCategoryFrame,
              categoryFrameFeedback = uiState.categoryFrameFeedback,
              onSaveCategoryFrame = viewModel::saveCategoryFrame,
              onResetCategoryFrame = viewModel::resetCategoryFrame,
              displaySettings = uiState.appDisplaySettings,
              isSavingDisplaySettings = uiState.isSavingDisplaySettings,
              displaySettingsFeedback = uiState.displaySettingsFeedback,
              onSaveDisplaySettings = viewModel::saveAppDisplaySettings,
              onSaveHeaderBackground = viewModel::saveHeaderBackground,
              onSaveStaffPermissions = viewModel::saveStaffPermissionsConfig,
              onSaveSupportWhatsAppNumber = viewModel::saveSupportWhatsAppNumber,
              onRefreshSupportWhatsAppNumber = viewModel::loadSupportWhatsAppNumber,
              onRefreshAdminAccess = viewModel::refreshAdminAccess,
              pendingManagedUserTarget = pendingManagedUserTarget,
              onConsumePendingManagedUser = { pendingManagedUserTarget = null },
              onNotifyMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
              },
              onOpenUserAds = { firebaseUid, profileId, displayName ->
                val resolvedUserId = firebaseUid.ifBlank { profileId }
                val cleanProfileId = profileId.ifBlank { null }
                if (resolvedUserId.isNotBlank()) {
                  selectedSeller = SellerAdsTarget(
                    userId = resolvedUserId,
                    sellerName = displayName,
                    profileId = cleanProfileId,
                  )
                  viewModel.loadSellerAds(resolvedUserId, cleanProfileId)
                }
              },
              onToggleTopAdsVisibility = viewModel::toggleTopAdsVisibility,
              onSaveTopAdCard = viewModel::saveTopAdCard,
              onDeleteTopAdCard = viewModel::deleteTopAdCard,
              onMoveTopAdCard = viewModel::moveTopAdCard,
              onRefreshTopAds = viewModel::loadAdminTopAds,
              onRefreshAdminAnalytics = viewModel::loadAdminAnalytics,
              onTogglePinAd = viewModel::togglePinAdToTop,
              onMovePinnedAd = viewModel::movePinnedAd,
              onUnpinAd = viewModel::unpinAdFromTop,
              onRefreshPinnedAds = {
                viewModel.clearPinnedAdsFeedback()
                viewModel.loadPinnedAdIds()
              },
              onSetSmartBrowse3dEnabled = viewModel::setSmartBrowse3dEnabled,
              onRefreshSmartBrowse3d = {
                viewModel.clearSmartBrowse3dFeedback()
                viewModel.loadSmartBrowse3dEnabled()
              },
              notificationBellCount = uiState.totalNotificationBellCount,
              isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
              isNotificationBellEnabled = isNotificationBellEnabled,
              onNotificationBellClick = onNotificationBellClick,
              onNotificationSettingsClick = {
                refreshLocalNotificationPrefs()
                showNotificationSettingsDialog = true
              },
            )
        }
      }

      if (showNotificationsDialog) {
        NotificationCenterDialog(
          uiState = uiState,
          isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
          isNotificationBellEnabled = isNotificationBellEnabled,
          onDismiss = { showNotificationsDialog = false },
          onRefresh = {
            refreshLocalNotificationPrefs()
            viewModel.refreshNotifications()
          },
          onEnableDeviceNotifications = activateDeviceNotifications,
          onOpenNotificationSettings = {
            showNotificationsDialog = false
            refreshLocalNotificationPrefs()
            showNotificationSettingsDialog = true
          },
          onOpenChat = { ad ->
            showNotificationsDialog = false
            openChatWithChecks(ad)
          },
          onOpenAdByIdFallback = { adId ->
            viewModel.ensureAdLoadedForNotification(adId)
            viewModel.refreshNotifications()
          },
          onOpenSupport = {
            showNotificationsDialog = false
            currentTab = AppTab.CONTACT
            viewModel.loadSupportMessages()
            if (!uiState.canManageSupportInbox) {
              viewModel.markSupportRepliesSeen()
            }
          },
          onOpenSupportConversation = { conv ->
            showNotificationsDialog = false
            pendingAdminSupportThreadKey = conv.threadKey
            currentTab = AppTab.CONTACT
            if (conv.unreadMessageIds.isNotEmpty()) {
              viewModel.markSupportMessagesRead(conv.unreadMessageIds)
            }
            viewModel.loadSupportMessages()
          },
          onMarkAllSupportSeen = {
            if (uiState.canManageSupportInbox) {
              viewModel.markAllSupportMessagesRead()
            } else {
              viewModel.markSupportRepliesSeen()
            }
          },
          onLoginClick = {
            showNotificationsDialog = false
            currentTab = AppTab.PROFILE
          },
        )
      }

      if (showNotificationSettingsDialog) {
        NotificationSettingsDialog(
          isBellEnabled = isNotificationBellEnabled,
          isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
          toneMode = notificationToneMode,
          toneTitle = notificationToneTitle,
          onDismiss = { showNotificationSettingsDialog = false },
          onToggleBell = { enabled ->
            PushNotificationHelper.setNotificationBellEnabled(activityContext, enabled)
            refreshLocalNotificationPrefs()
            if (enabled) {
              syncFcmToken()
              if (!isDeviceNotificationsEnabled) {
                activateDeviceNotifications()
              } else {
                scope.launch {
                  snackbarHostState.showSnackbar("تم تشغيل جرس الإشعارات")
                }
              }
            } else {
              scope.launch {
                snackbarHostState.showSnackbar("تم إيقاف جرس الإشعارات")
              }
            }
          },
          onEnableDeviceNotifications = activateDeviceNotifications,
          onPickRingtone = {
            if (!isRingtoneAccessAllowed) {
              pendingRingtoneActionAfterAllow = "system"
            } else {
              launchSystemRingtonePicker()
            }
          },
          onPickCustomAudioFile = {
            if (!isRingtoneAccessAllowed) {
              pendingRingtoneActionAfterAllow = "audio_file"
            } else {
              launchCustomAudioPicker()
            }
          },
          onSelectDefaultTone = {
            PushNotificationHelper.setNotificationTone(activityContext, NotificationToneMode.DEFAULT, null)
            refreshLocalNotificationPrefs()
            scope.launch {
              snackbarHostState.showSnackbar("تم اختيار النغمة الافتراضية للنظام")
            }
          },
          onSelectSilentTone = {
            PushNotificationHelper.setNotificationTone(activityContext, NotificationToneMode.SILENT, null)
            refreshLocalNotificationPrefs()
            scope.launch {
              snackbarHostState.showSnackbar("تم ضبط الإشعارات على الوضع الصامت")
            }
          },
          onOpenSystemChannelSettings = {
            PushNotificationHelper.openChannelNotificationSettings(activityContext)
          },
          onOpenPermissionsManager = {
            showNotificationSettingsDialog = false
            refreshLocalNotificationPrefs()
            showPermissionsDialog = true
          },
        )
      }

      if (pendingRingtoneActionAfterAllow != null) {
        AlertDialog(
          onDismissRequest = { pendingRingtoneActionAfterAllow = null },
          title = {
            Text(
              text = "إذن الوصول إلى النغمات والأصوات",
              fontWeight = FontWeight.ExtraBold,
              color = DarkPetrolGreen,
            )
          },
          text = {
            Text(
              text = "يحتاج متجر حريب إلى موافقتك للوصول إلى نغمات الهاتف أو الملفات الصوتية لتخصيص نغمة جرس الإشعارات.",
              color = DarkTextOnGold,
            )
          },
          confirmButton = {
            Button(
              onClick = {
                val action = pendingRingtoneActionAfterAllow
                pendingRingtoneActionAfterAllow = null
                PushNotificationHelper.setRingtoneAccessAllowed(activityContext, true)
                refreshLocalNotificationPrefs()
                if (action == "audio_file") {
                  launchCustomAudioPicker()
                } else {
                  launchSystemRingtonePicker()
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
              modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_ringtone_permission_button"),
            ) {
              Text("السماح وفتح النغمات", color = WhiteText, fontWeight = FontWeight.Bold)
            }
          },
          dismissButton = {
            TextButton(
              onClick = { pendingRingtoneActionAfterAllow = null },
              modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_ringtone_permission_button"),
            ) {
              Text("إلغاء", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
            }
          },
        )
      }

      if (showPermissionsDialog) {
        AppPermissionsOnboardingDialog(
          isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
          isStudioAccessAllowed = isStudioAccessAllowed,
          isRingtoneAccessAllowed = isRingtoneAccessAllowed,
          onDismiss = {
            PushNotificationHelper.markPermissionsOnboardingCompleted(activityContext)
            showPermissionsDialog = false
            refreshLocalNotificationPrefs()
          },
          onRequestNotificationsPermission = activateDeviceNotifications,
          onToggleStudioAccess = { allowed ->
            PushNotificationHelper.setStudioAccessAllowed(activityContext, allowed)
            refreshLocalNotificationPrefs()
          },
          onToggleRingtoneAccess = { allowed ->
            PushNotificationHelper.setRingtoneAccessAllowed(activityContext, allowed)
            refreshLocalNotificationPrefs()
          },
          onAllowAllAndContinue = {
            PushNotificationHelper.grantAllMediaAndNotificationPreferences(activityContext)
            refreshLocalNotificationPrefs()
            showPermissionsDialog = false
            syncFcmToken()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              !PushNotificationHelper.hasNotificationPermission(activityContext)
            ) {
              pendingPermissionPromptFromUser = true
              PushNotificationHelper.markNotificationPermissionRequested(activityContext)
              notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (!isDeviceNotificationsEnabled) {
              PushNotificationHelper.openNotificationSettings(activityContext)
            } else {
              scope.launch {
                snackbarHostState.showSnackbar("تم السماح بأذونات الإشعارات والاستديو والنغمات")
              }
            }
          },
        )
      }

      if (uiState.isAuthenticated && (uiState.needsProfileCompletion || showEditProfileDialog)) {
        val isMandatory = uiState.needsProfileCompletion
        ProfileCompletionDialog(
          isLoading = uiState.isLoadingAuth,
          initialFullName = uiState.currentUser?.fullName.orEmpty(),
          isDismissible = !isMandatory,
          onDismiss = { showEditProfileDialog = false },
          onSave = { name ->
            viewModel.saveProfile(name) {
              showEditProfileDialog = false
            }
          },
        )
      }

      if (uiState.isAuthenticated && showPasswordDialog) {
        PasswordUpdateDialog(
          isLoading = uiState.isLoadingAuth,
          isDismissible = true,
          onDismiss = { showPasswordDialog = false },
          onSave = { newPassword ->
            viewModel.updatePassword(newPassword) {
              showPasswordDialog = false
            }
          },
        )
      }
    }
  }
}

@Composable
private fun MatjarBottomNavigationBar(
  currentTab: AppTab,
  isAdmin: Boolean,
  unreadSupportCount: Int,
  unreadUserSupportRepliesCount: Int,
  onSelectTab: (AppTab) -> Unit,
) {
  Surface(
    color = SandGoldBackground,
    shadowElevation = 10.dp,
    modifier = Modifier.fillMaxWidth().testTag("bottom_nav_bar"),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .height(82.dp)
          .padding(horizontal = 4.dp, vertical = 2.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BottomNavDrawableIcon(
        drawableRes = R.drawable.ic_home_nav,
        label = stringResource(R.string.nav_home),
        isSelected = currentTab == AppTab.HOME,
        testTag = "nav_home",
        onClick = { onSelectTab(AppTab.HOME) },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      BottomNavDrawableIcon(
        drawableRes = R.drawable.ic_statuses_nav,
        label = stringResource(R.string.nav_statuses),
        isSelected = currentTab == AppTab.STATUSES,
        testTag = "nav_statuses",
        onClick = { onSelectTab(AppTab.STATUSES) },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      if (isAdmin) {
        AdminSupportNavIcon(
          unreadCount = unreadSupportCount,
          isSelected = currentTab == AppTab.CONTACT,
          testTag = "nav_contact",
          onClick = { onSelectTab(AppTab.CONTACT) },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      } else {
        BottomNavDrawableIcon(
          drawableRes = R.drawable.ic_support_nav,
          label = stringResource(R.string.nav_support),
          isSelected = currentTab == AppTab.CONTACT,
          testTag = "nav_contact",
          badgeCount = unreadUserSupportRepliesCount,
          onClick = { onSelectTab(AppTab.CONTACT) },
          modifier = Modifier.weight(1f).fillMaxHeight(),
        )
      }
      BottomNavDrawableIcon(
        drawableRes = R.drawable.ic_profile_nav,
        label = stringResource(R.string.nav_profile),
        isSelected = currentTab == AppTab.PROFILE,
        testTag = "nav_profile",
        onClick = { onSelectTab(AppTab.PROFILE) },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
    }
  }
}

@Composable
private fun AdminSupportNavIcon(
  unreadCount: Int,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasUnread = unreadCount > 0
  val containerColor = when {
    isSelected -> DarkPetrolGreen
    hasUnread -> DarkPetrolGreen.copy(alpha = 0.92f)
    else -> DarkPetrolGreen.copy(alpha = 0.16f)
  }
  val borderColor = if (hasUnread) Color(0xFFD4AF37) else DarkPetrolGreen.copy(alpha = 0.5f)
  val labelColor = if (isSelected || hasUnread) WhiteText else DarkPetrolGreen

  Surface(
    color = containerColor,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(if (hasUnread) 1.5.dp else 1.dp, borderColor),
    shadowElevation = if (hasUnread) 4.dp else 0.dp,
    modifier =
      modifier
        .padding(horizontal = 2.dp, vertical = 2.dp)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_support_nav),
          contentDescription = "بريد الدعم للإدارة",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
        Icon(
          imageVector = if (hasUnread) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
          contentDescription = if (hasUnread) "إشعارات دعم جديدة" else "تنبيهات الدعم",
          tint = if (hasUnread) Color(0xFFFFD54F) else DarkPetrolGreen,
          modifier = Modifier
            .align(Alignment.TopStart)
            .size(16.dp)
            .testTag("admin_support_bell"),
        )
        if (hasUnread) {
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
              .clip(CircleShape)
              .background(SoftErrorRed)
              .border(1.dp, WhiteText, CircleShape)
              .padding(horizontal = 4.dp)
              .testTag("admin_support_unread_badge"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (unreadCount > 99) "99+" else "$unreadCount",
              color = WhiteText,
              fontSize = 9.sp,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(1.dp))
      Text(
        text = if (hasUnread) "بريد الدعم ($unreadCount)" else "بريد الدعم",
        color = labelColor,
        fontSize = 10.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun BottomNavDrawableIcon(
  drawableRes: Int,
  label: String,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  badgeCount: Int = 0,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier =
      modifier
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .testTag(testTag),
  ) {
    Box(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(if (isSelected) Color.White.copy(alpha = 0.25f) else Color.Transparent),
      contentAlignment = Alignment.Center,
    ) {
      Image(
        painter = painterResource(id = drawableRes),
        contentDescription = label,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
      )
      if (badgeCount > 0) {
        Icon(
          imageVector = Icons.Filled.NotificationsActive,
          contentDescription = "رد دعم جديد",
          tint = Color(0xFFFFD54F),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(top = 2.dp, start = 2.dp)
            .size(15.dp)
            .testTag("${testTag}_bell"),
        )
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
            .clip(CircleShape)
            .background(SoftErrorRed)
            .border(1.dp, WhiteText, CircleShape)
            .padding(horizontal = 4.dp)
            .testTag("${testTag}_unread_badge"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
            color = WhiteText,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
          )
        }
      }
    }
    Spacer(modifier = Modifier.height(1.dp))
    Text(
      text = label,
      color = if (isSelected) DarkPetrolGreen else DarkTextOnGold,
      fontSize = 11.sp,
      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
      maxLines = 1,
    )
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
