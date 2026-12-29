package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminAnalyticsSummary
import com.example.data.model.AppClickEventType
import com.example.data.model.AppDisplaySettings
import com.example.data.model.AdModel
import com.example.data.model.BannerModel
import com.example.data.model.ChatMessage
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.PinnedAdsCodec
import com.example.data.model.StaffPermissionKey
import com.example.data.model.StaffPermissionsConfig
import com.example.data.model.StoreCategory
import com.example.data.model.StoreStatusModel
import com.example.data.model.SupportChatCodec
import com.example.data.model.SupportMessageModel
import com.example.data.model.TopAdDisplayEffect
import com.example.data.model.UserProfile
import com.example.data.repository.StoreRepository
import com.example.data.remote.AppStaffMember
import com.example.data.remote.RegisteredUserProfile
import com.example.data.remote.SupabaseHttpException
import com.example.data.remote.UserModerationStatus
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StoreUiState(
  val ads: List<AdModel> = emptyList(),
  val userAds: List<AdModel> = emptyList(),
  val selectedSellerAds: List<AdModel> = emptyList(),
  val isLoadingSellerAds: Boolean = false,
  val sellerAdsError: String? = null,
  val banners: List<BannerModel> = emptyList(),
  val topAdsVisible: Boolean = true,
  val adminBanners: List<BannerModel> = emptyList(),
  val isSavingTopAds: Boolean = false,
  val topAdsFeedback: String? = null,
  val topAdsFeedbackIsError: Boolean = false,
  val topAdsError: String? = null,
  val categoryFrameSettings: List<CategoryFrameSetting> = emptyList(),
  val categoryIcons: List<com.example.data.model.CategoryIconModel> = emptyList(),
  val appDisplaySettings: AppDisplaySettings = AppDisplaySettings(),
  val isSavingDisplaySettings: Boolean = false,
  val displaySettingsFeedback: String? = null,
  val isSavingCategoryFrame: Boolean = false,
  val categoryFrameFeedback: String? = null,
  val selectedCategory: StoreCategory = StoreCategory.ALL,
  val isLoadingAds: Boolean = false,
  val isLoadingAuth: Boolean = false,
  val isResendingVerification: Boolean = false,
  val isCheckingVerification: Boolean = false,
  val isPublishingAd: Boolean = false,
  val isSendingMessage: Boolean = false,
  val currentUserId: String? = null,
  val currentUser: UserProfile? = null,
  val currentUserEmail: String? = null,
  val appRole: String? = null,
  val staffRoleError: String? = null,
  val isCheckingStaffRole: Boolean = false,
  val staffMembers: List<AppStaffMember> = emptyList(),
  val isLoadingStaff: Boolean = false,
  val staffPermissions: StaffPermissionsConfig = StaffPermissionsConfig(),
  val isSavingStaffPermissions: Boolean = false,
  val staffPermissionsFeedback: String? = null,
  val supportWhatsAppNumber: String = "",
  val isSavingSupportWhatsApp: Boolean = false,
  val supportWhatsAppFeedback: String? = null,
  val supportWhatsAppFeedbackIsError: Boolean = false,
  val registeredUsers: List<RegisteredUserProfile> = emptyList(),
  val isLoadingRegisteredUsers: Boolean = false,
  val registeredUsersError: String? = null,
  val isManagingUser: Boolean = false,
  val userManagementFeedback: String? = null,
  val adsErrorMessage: String? = null,
  val categoryIconsError: String? = null,
  val isDeletedAccount: Boolean = false,
  val moderationVerificationError: String? = null,
  val isRestricted: Boolean = false,
  val restrictPosting: Boolean = false,
  val restrictMessaging: Boolean = false,
  val isAuthenticated: Boolean = false,
  val isEmailVerified: Boolean = false,
  val needsProfileCompletion: Boolean = false,
  val authMessage: String? = null,
  val authIsError: Boolean = false,
  val actionFeedback: String? = null,
  val adPublishSuccess: Boolean = false,
  val contactSendSuccess: Boolean = false,
  val activeChatAdId: String? = null,
  val chatMessages: List<ChatMessage> = emptyList(),
  val unreadChatCounts: Map<String, Int> = emptyMap(),
  val notificationAdsById: Map<String, AdModel> = emptyMap(),
  val isSendingChat: Boolean = false,
  val statuses: List<StoreStatusModel> = emptyList(),
  val isLoadingStatuses: Boolean = false,
  val isPublishingStatus: Boolean = false,
  val statusError: String? = null,
  val supportMessages: List<SupportMessageModel> = emptyList(),
  val seenSupportReplyKeys: Set<String> = emptySet(),
  val isLoadingSupportMessages: Boolean = false,
  val supportMessagesError: String? = null,
  val adminAnalytics: AdminAnalyticsSummary? = null,
  val isLoadingAdminAnalytics: Boolean = false,
  val adminAnalyticsError: String? = null,
  val pinnedAdIds: List<String> = emptyList(),
  val isSavingPinnedAds: Boolean = false,
  val pinnedAdsFeedback: String? = null,
  val pinnedAdsFeedbackIsError: Boolean = false,
  val favoriteAdIds: Set<String> = emptySet(),
  val smartBrowse3dEnabled: Boolean = true,
  val isSavingSmartBrowse3d: Boolean = false,
  val smartBrowse3dFeedback: String? = null,
  val smartBrowse3dFeedbackIsError: Boolean = false,
) {
  val unreadSupportCount: Int
    get() = supportMessages.count { !it.isRead }

  val unreadChatTotalCount: Int
    get() = unreadChatCounts.values.sum()

  val unseenSupportReplyMessages: List<SupportMessageModel>
    get() = if (canManageSupportInbox) {
      emptyList()
    } else {
      SupportChatCodec.unseenSupportReplyMessages(supportMessages, seenSupportReplyKeys)
    }

  val unseenSupportRepliesCount: Int
    get() = if (canManageSupportInbox) unreadSupportCount else unseenSupportReplyMessages.size

  val totalNotificationBellCount: Int
    get() = if (!isAuthenticated || isDeletedAccount) 0 else unreadChatTotalCount + unseenSupportRepliesCount

  fun resolveAdById(adId: String): AdModel? {
    val cleanId = adId.trim()
    if (cleanId.isEmpty()) return null
    return ads.firstOrNull { it.id == cleanId }
      ?: userAds.firstOrNull { it.id == cleanId }
      ?: selectedSellerAds.firstOrNull { it.id == cleanId }
      ?: notificationAdsById[cleanId]
  }

  val currentProfileId: String?
    get() = currentUser?.profileId?.trim()?.takeIf { it.isNotBlank() && it != "null" }

  val verifiedUserIds: Set<String>
    get() = registeredUsers.filter { it.verifiedBadge }.flatMap { listOf(it.id, it.firebaseUid) }.filter { it.isNotBlank() }.toSet()

  val isAdmin: Boolean
    get() = isAuthenticated && !isDeletedAccount && appRole == "admin"

  val isStaffMember: Boolean
    get() = isAuthenticated && !isDeletedAccount && appRole in setOf("admin", "supervisor", "monitor", "assistant")

  fun hasStaffPermission(key: StaffPermissionKey): Boolean =
    isStaffMember && staffPermissions.hasRolePermission(appRole, key)

  val canViewRegisteredUsers: Boolean
    get() = hasStaffPermission(StaffPermissionKey.VIEW_USERS)

  val canDeleteAnyAd: Boolean
    get() = hasStaffPermission(StaffPermissionKey.DELETE_ADS)

  val canDeleteAnyStatus: Boolean
    get() = hasStaffPermission(StaffPermissionKey.DELETE_STATUSES)

  val canManageUserRestrictions: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_RESTRICTIONS)

  val canManageUserVerifiedBadge: Boolean
    get() = isAdmin

  val canManageSupportInbox: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_SUPPORT)

  val canManageUserRoles: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_ROLES)

  val canDeleteUsers: Boolean
    get() = hasStaffPermission(StaffPermissionKey.DELETE_USERS)

  val canManageAppAppearance: Boolean
    get() = hasStaffPermission(StaffPermissionKey.MANAGE_APPEARANCE)

  val canAccessAdminDashboard: Boolean
    get() = isStaffMember

  val canPinAdsToTop: Boolean
    get() = isAdmin

  val canViewAppAnalytics: Boolean
    get() = isAdmin || canViewRegisteredUsers

  fun isAdPinned(adId: String): Boolean = adId.isNotBlank() && adId in pinnedAdIds

  fun isAdOwner(ad: AdModel): Boolean =
    isAuthenticated &&
      !isDeletedAccount &&
      ad.isOwnedBy(currentUserId ?: currentUser?.resolvedUid, currentProfileId)

  fun canDeleteAd(ad: AdModel): Boolean =
    isAdOwner(ad) || canDeleteAnyAd
}

class StoreViewModel(private val repository: StoreRepository) : ViewModel() {

  private var signupRequestInFlight = false
  private var chatLoadJob: kotlinx.coroutines.Job? = null
  private var chatRequestSeq: Long = 0L

  private val _uiState = MutableStateFlow(StoreUiState())
  val uiState: StateFlow<StoreUiState> = _uiState.asStateFlow()

  init {
    _uiState.update { it.copy(favoriteAdIds = repository.getFavoriteAdIds()) }
    refreshHome()
    observeAuthSession()
    viewModelScope.launch {
      var tick = 0
      while (true) {
        delay(15_000)
        tick += 1
        loadUnreadChatCounts()
        loadSupportMessages(silent = true)
        if (tick % 3 == 0) {
          loadCategoryFrameSettings()
          loadAppDisplaySettings()
          loadCategoryIcons()
          loadTopAdsSettings()
          loadBanners()
          loadSupportWhatsAppNumber()
          loadPinnedAdIds()
          loadSmartBrowse3dEnabled()
        }
      }
    }
  }

  fun toggleFavoriteAd(adId: String) {
    val cleanId = adId.trim()
    if (cleanId.isEmpty()) return
    val current = _uiState.value.favoriteAdIds
    val updated = if (cleanId in current) current - cleanId else current + cleanId
    repository.saveFavoriteAdIds(updated)
    _uiState.update { it.copy(favoriteAdIds = updated) }
  }

  fun refreshHome() {
    loadTopAdsSettings()
    loadBanners()
    loadPinnedAdIds()
    loadCategoryFrameSettings()
    loadCategoryIcons()
    loadAppDisplaySettings()
    loadStaffPermissionsConfig()
    loadSupportWhatsAppNumber()
    loadSmartBrowse3dEnabled()
    loadStatuses()
    loadAds(_uiState.value.selectedCategory)
  }

  fun clearSmartBrowse3dFeedback() {
    _uiState.update { it.copy(smartBrowse3dFeedback = null, smartBrowse3dFeedbackIsError = false) }
  }

  fun loadSmartBrowse3dEnabled() {
    viewModelScope.launch {
      repository.fetchSmartBrowse3dEnabled()
        .onSuccess { enabled ->
          _uiState.update { it.copy(smartBrowse3dEnabled = enabled) }
        }
        // Keep current state on transient network/read errors
    }
  }

  fun setSmartBrowse3dEnabled(enabled: Boolean) {
    if (!_uiState.value.isAdmin || _uiState.value.isSavingSmartBrowse3d) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSavingSmartBrowse3d = true,
          smartBrowse3dFeedback = null,
          smartBrowse3dFeedbackIsError = false,
        )
      }
      repository.saveSmartBrowse3dEnabled(enabled)
        .onSuccess { saved ->
          val verified = repository.fetchSmartBrowse3dEnabled().getOrDefault(saved)
          val msg = if (verified) {
            "تم تشغيل مشاهدة التصفح الذكي (3D) للجميع"
          } else {
            "تم إيقاف مشاهدة التصفح الذكي (3D) عن المستخدمين"
          }
          _uiState.update {
            it.copy(
              smartBrowse3dEnabled = verified,
              isSavingSmartBrowse3d = false,
              smartBrowse3dFeedback = msg,
              smartBrowse3dFeedbackIsError = false,
              actionFeedback = msg,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingSmartBrowse3d = false,
              smartBrowse3dFeedback = err.message ?: "تعذر حفظ إعداد مشاهدة التصفح الذكي",
              smartBrowse3dFeedbackIsError = true,
            )
          }
        }
    }
  }

  fun loadStatuses() {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingStatuses = true, statusError = null) }
      repository.fetchStatuses()
        .onSuccess { list ->
          _uiState.update { it.copy(statuses = list, isLoadingStatuses = false, statusError = null) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingStatuses = false,
              statusError = mapFirebaseError(err, fallback = "تعذر تحميل الحالات"),
            )
          }
        }
    }
  }

  fun publishStatus(
    caption: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
    onSuccess: () -> Unit = {},
  ) {
    val state = _uiState.value
    if (!state.isAuthenticated) {
      _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً لنشر حالة") }
      return
    }
    if (state.isRestricted || state.restrictPosting) {
      _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من نشر الحالات أو الإعلانات") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isPublishingStatus = true) }
      val authorName = state.currentUser?.fullName?.ifBlank { state.currentUserEmail ?: "معلن" }
        ?: state.currentUserEmail ?: "معلن"
      repository.createStatus(authorName, caption, imageBytes, backgroundColor)
        .onSuccess { created ->
          _uiState.update { current ->
            current.copy(
              isPublishingStatus = false,
              statuses = listOf(created) + current.statuses,
              actionFeedback = "تم نشر الحالة بنجاح",
            )
          }
          onSuccess()
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isPublishingStatus = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر نشر الحالة"),
            )
          }
        }
    }
  }

  fun deleteStatus(statusId: String) {
    viewModelScope.launch {
      repository.deleteStatus(statusId)
        .onSuccess {
          _uiState.update { state ->
            state.copy(
              statuses = state.statuses.filterNot { it.id == statusId },
              actionFeedback = "تم حذف الحالة",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر حذف الحالة"))
          }
        }
    }
  }

  fun markStatusViewed(statusId: String) {
    if (statusId.isBlank()) return
    _uiState.update { state ->
      state.copy(
        statuses = state.statuses.map { status ->
          if (status.id == statusId) status.copy(isSeen = true) else status
        }
      )
    }
    viewModelScope.launch {
      repository.recordStatusView(statusId).onSuccess { remoteCount ->
        if (remoteCount != null) {
          _uiState.update { state ->
            state.copy(
              statuses = state.statuses.map { status ->
                if (status.id == statusId) {
                  status.copy(isSeen = true, viewsCount = remoteCount)
                } else {
                  status
                }
              }
            )
          }
        }
      }
    }
  }

  fun selectCategory(category: StoreCategory) {
    if (_uiState.value.selectedCategory == category && _uiState.value.ads.isNotEmpty()) return
    _uiState.update { it.copy(selectedCategory = category) }
    loadAds(category)
  }

  fun loadSellerAds(userId: String, profileId: String? = null) {
    val cleanUserId = userId.trim().takeIf { it.isNotBlank() && it != "null" }
    val cleanProfileId = profileId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    val lookupKey = cleanUserId ?: cleanProfileId ?: return
    val matchingAd = (_uiState.value.ads + _uiState.value.userAds).firstOrNull {
      it.userId == lookupKey || it.profileId == lookupKey ||
        (cleanProfileId != null && (it.userId == cleanProfileId || it.profileId == cleanProfileId))
    }
    val sellerProfileId = cleanProfileId
      ?: matchingAd?.profileId?.takeIf { it.isNotBlank() && it != "null" }
    val sellerFirebaseUid = cleanUserId
      ?: matchingAd?.userId?.takeIf { it.isNotBlank() && it != "null" }
      ?: lookupKey
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingSellerAds = true, sellerAdsError = null, selectedSellerAds = emptyList()) }
      repository.fetchUserAds(sellerFirebaseUid, sellerProfileId)
        .onSuccess { ads ->
          _uiState.update { state ->
            state.copy(
              selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(ads, state.pinnedAdIds),
              isLoadingSellerAds = false,
            )
          }
        }
        .onFailure { error -> _uiState.update { it.copy(isLoadingSellerAds = false, sellerAdsError = mapFirebaseError(error, fallback = "تعذر تحميل إعلانات هذا المعلن")) } }
    }
  }

  fun loadStaffPermissionsConfig() {
    viewModelScope.launch {
      repository.fetchStaffPermissionsConfig().onSuccess { config ->
        _uiState.update { it.copy(staffPermissions = config) }
      }
    }
  }

  fun saveStaffPermissionsConfig(config: StaffPermissionsConfig) {
    if (!_uiState.value.isAdmin) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingStaffPermissions = true, staffPermissionsFeedback = null) }
      repository.saveStaffPermissionsConfig(config)
        .onSuccess {
          val saved = repository.fetchStaffPermissionsConfig().getOrDefault(config)
          _uiState.update {
            it.copy(
              staffPermissions = saved,
              isSavingStaffPermissions = false,
              staffPermissionsFeedback = "تم تحديد وتأكيد صلاحيات الإداريين بنجاح",
              actionFeedback = "تم حفظ صلاحيات الإداريين",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingStaffPermissions = false,
              staffPermissionsFeedback = err.message ?: "تعذر حفظ صلاحيات الإداريين",
            )
          }
        }
    }
  }

  fun loadSupportWhatsAppNumber() {
    viewModelScope.launch {
      repository.fetchSupportWhatsAppNumber().onSuccess { number ->
        _uiState.update { it.copy(supportWhatsAppNumber = number) }
      }
    }
  }

  fun saveSupportWhatsAppNumber(rawPhone: String) {
    if (!_uiState.value.isAdmin || _uiState.value.isSavingSupportWhatsApp) return
    val normalized = com.example.data.model.SupportChatCodec.normalizeWhatsAppDigits(rawPhone)
    if (normalized.length !in 8..15) {
      _uiState.update {
        it.copy(
          supportWhatsAppFeedback = "يرجى إدخال رقم واتساب صحيح (مثال: 967771234567 أو 771234567)",
          supportWhatsAppFeedbackIsError = true,
        )
      }
      return
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSavingSupportWhatsApp = true,
          supportWhatsAppFeedback = null,
          supportWhatsAppFeedbackIsError = false,
        )
      }
      repository.saveSupportWhatsAppNumber(normalized)
        .onSuccess { savedNormalized ->
          val verified = repository.fetchSupportWhatsAppNumber().getOrDefault(savedNormalized)
          _uiState.update {
            it.copy(
              supportWhatsAppNumber = verified,
              isSavingSupportWhatsApp = false,
              supportWhatsAppFeedback = "تم حفظ رقم الدعم والتواصل بنجاح: +$verified",
              supportWhatsAppFeedbackIsError = false,
              actionFeedback = "تم حفظ رقم واتساب الدعم والتواصل",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingSupportWhatsApp = false,
              supportWhatsAppFeedback = err.message ?: "تعذر حفظ رقم الدعم والتواصل",
              supportWhatsAppFeedbackIsError = true,
            )
          }
        }
    }
  }

  fun loadAppDisplaySettings() {
    viewModelScope.launch {
      repository.fetchAppDisplaySettings().onSuccess { settings ->
        _uiState.update { it.copy(appDisplaySettings = settings) }
      }
    }
  }

  fun saveAppDisplaySettings(settings: AppDisplaySettings) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingDisplaySettings = true, displaySettingsFeedback = null) }
      repository.saveAppDisplaySettings(settings)
        .onSuccess {
          repository.fetchAppDisplaySettings().onSuccess { saved ->
            _uiState.update { it.copy(appDisplaySettings = saved, isSavingDisplaySettings = false, displaySettingsFeedback = "تم حفظ إعدادات الشريط والترويسة") }
          }.onFailure { err ->
            _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تم الحفظ لكن تعذر تحديث العرض") }
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تعذر حفظ الإعدادات") }
        }
    }
  }

  fun saveHeaderBackground(imageBytes: ByteArray?, headerBackgroundColor: String, removeImage: Boolean = false) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingDisplaySettings = true, displaySettingsFeedback = null) }
      repository.saveHeaderBackground(imageBytes, headerBackgroundColor, removeImage)
        .onSuccess {
          repository.fetchAppDisplaySettings().onSuccess { saved ->
            val msg = when {
              imageBytes != null -> "تم رفع وتنسيق صورة الترويسة وحفظها بنجاح"
              removeImage -> "تمت إزالة صورة الترويسة والاعتماد على اللون"
              else -> "تم حفظ خلفية الترويسة بنجاح"
            }
            _uiState.update { it.copy(appDisplaySettings = saved, isSavingDisplaySettings = false, displaySettingsFeedback = msg) }
          }.onFailure { err ->
            _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تم الحفظ لكن تعذر تحديث العرض") }
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingDisplaySettings = false, displaySettingsFeedback = err.message ?: "تعذر حفظ خلفية الترويسة") }
        }
    }
  }

  fun loadCategoryIcons() {
    viewModelScope.launch {
      repository.fetchCategoryIcons()
        .onSuccess { icons ->
          _uiState.update { it.copy(categoryIcons = icons, categoryIconsError = null) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(categoryIconsError = mapFirebaseError(err, fallback = "تعذر تحميل أيقونات الأقسام"))
          }
        }
    }
  }

  fun saveCategoryIcon(categoryKey: String, imageBytes: ByteArray) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.saveCategoryIcon(categoryKey, imageBytes)
        .onSuccess {
          repository.fetchCategoryIcons()
            .onSuccess { icons ->
              _uiState.update {
                it.copy(
                  categoryIcons = icons,
                  categoryIconsError = null,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تم رفع وحفظ أيقونة القسم بنجاح",
                )
              }
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = err.message ?: "تم حفظ الأيقونة لكن تعذر تحديث القائمة",
                )
              }
            }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingCategoryFrame = false, categoryFrameFeedback = err.message ?: "تعذر رفع أيقونة القسم") }
        }
    }
  }

  fun removeCategoryIcon(categoryKey: String) {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.removeCategoryIcon(categoryKey)
        .onSuccess {
          repository.fetchCategoryIcons()
            .onSuccess { icons ->
              _uiState.update {
                it.copy(
                  categoryIcons = icons,
                  categoryIconsError = null,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تمت إزالة أيقونة القسم",
                )
              }
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = err.message ?: "تمت الإزالة لكن تعذر تحديث القائمة",
                )
              }
            }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSavingCategoryFrame = false, categoryFrameFeedback = err.message ?: "تعذر إزالة الأيقونة") }
        }
    }
  }

  fun saveCategoryFrame(
    categoryKey: String,
    imageBytes: ByteArray?,
    backgroundColor: String,
    frameWidthDp: Int,
    frameHeightDp: Int,
    textColor: String,
    textSizeSp: Int,
    textShadowColor: String = "#000000",
    textShadowSize: Float = 4f,
  ) {
    if (!_uiState.value.canManageAppAppearance) {
      _uiState.update { it.copy(categoryFrameFeedback = "لا تملك صلاحية تعديل مظهر التطبيق") }
      return
    }
    if (_uiState.value.isSavingCategoryFrame) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.saveCategoryFrameSetting(
        "GLOBAL",
        imageBytes,
        backgroundColor,
        frameWidthDp,
        frameHeightDp,
        textColor,
        textSizeSp,
        textShadowColor,
        textShadowSize,
      )
        .onSuccess {
          repository.fetchCategoryFrameSettings()
            .onSuccess { settings ->
              _uiState.update {
                it.copy(
                  categoryFrameSettings = settings,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تم حفظ وتطبيق الإطار الموحد على جميع الأقسام بنجاح",
                )
              }
            }
            .onFailure { error ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = mapFirebaseError(error, fallback = "تم الحفظ لكن تعذر تحديث العرض"),
                )
              }
            }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isSavingCategoryFrame = false,
              categoryFrameFeedback = mapFirebaseError(error, fallback = "تعذر حفظ إعدادات الإطار"),
            )
          }
        }
    }
  }

  fun resetCategoryFrame(categoryKey: String) {
    if (!_uiState.value.canManageAppAppearance) {
      _uiState.update { it.copy(categoryFrameFeedback = "لا تملك صلاحية تعديل مظهر التطبيق") }
      return
    }
    if (_uiState.value.isSavingCategoryFrame) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSavingCategoryFrame = true, categoryFrameFeedback = null) }
      repository.resetCategoryFrameSetting("GLOBAL")
        .onSuccess {
          repository.fetchCategoryFrameSettings()
            .onSuccess { settings ->
              _uiState.update {
                it.copy(
                  categoryFrameSettings = settings,
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = "تمت إعادة الإطار الموحد لجميع الأقسام إلى الوضع الافتراضي",
                )
              }
            }
            .onFailure { error ->
              _uiState.update {
                it.copy(
                  isSavingCategoryFrame = false,
                  categoryFrameFeedback = mapFirebaseError(error, fallback = "تمت الإعادة لكن تعذر تحديث العرض"),
                )
              }
            }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isSavingCategoryFrame = false,
              categoryFrameFeedback = mapFirebaseError(error, fallback = "تعذر إرجاع الإطار للوضع الافتراضي"),
            )
          }
        }
    }
  }

  private fun loadCategoryFrameSettings() {
    viewModelScope.launch {
      repository.fetchCategoryFrameSettings().onSuccess { settings ->
        _uiState.update { it.copy(categoryFrameSettings = settings) }
      }
    }
  }

  private fun loadTopAdsSettings() {
    viewModelScope.launch {
      repository.fetchTopAdsSettings()
        .onSuccess { settings ->
          _uiState.update { it.copy(topAdsVisible = settings.isVisible, topAdsError = null) }
        }
        .onFailure { err ->
          val msg = mapFirebaseError(err, fallback = "تعذر تحميل إعدادات مساحة الإعلانات العلوية")
          _uiState.update { state ->
            // Do not flip topAdsVisible to false on a network/permission read error
            state.copy(topAdsError = msg)
          }
        }
    }
  }

  private fun loadBanners() {
    viewModelScope.launch {
      repository.fetchBanners().onSuccess { banners ->
        _uiState.update { it.copy(banners = banners.filter { b -> b.isActive }.sortedBy { b -> b.sortOrder }) }
      }
    }
  }

  fun loadAdminTopAds() {
    if (!_uiState.value.canManageAppAppearance) return
    viewModelScope.launch {
      _uiState.update { it.copy(topAdsError = null) }
      repository.fetchTopAdsSettings()
        .onSuccess { settings ->
          _uiState.update { it.copy(topAdsVisible = settings.isVisible, topAdsError = null) }
        }
        .onFailure { err ->
          val msg = mapFirebaseError(err, fallback = "تعذر تحميل إعدادات مساحة الإعلانات العلوية")
          _uiState.update { it.copy(topAdsError = msg) }
        }
      loadBanners()
      repository.fetchAdminBanners()
        .onSuccess { list ->
          _uiState.update { it.copy(adminBanners = list.sortedBy { b -> b.sortOrder }) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              topAdsFeedback = mapFirebaseError(err, fallback = "تعذر تحميل بطاقات الإعلانات العلوية"),
              topAdsFeedbackIsError = true,
            )
          }
        }
    }
  }

  fun clearTopAdsFeedback() {
    _uiState.update { it.copy(topAdsFeedback = null, topAdsFeedbackIsError = false) }
  }

  fun toggleTopAdsVisibility(isVisible: Boolean) {
    if (!_uiState.value.canManageAppAppearance) {
      _uiState.update {
        it.copy(
          topAdsFeedback = "لا تملك صلاحية تعديل مظهر التطبيق",
          topAdsFeedbackIsError = true,
        )
      }
      return
    }
    if (_uiState.value.isSavingTopAds) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isSavingTopAds = true, topAdsFeedback = null, topAdsFeedbackIsError = false)
      }
      repository.saveTopAdsVisibility(isVisible)
        .onSuccess {
          val verifyResult = repository.fetchTopAdsSettings()
          verifyResult
            .onSuccess { verified ->
              if (verified.isVisible == isVisible) {
                _uiState.update {
                  it.copy(
                    topAdsVisible = verified.isVisible,
                    topAdsError = null,
                    isSavingTopAds = false,
                    topAdsFeedbackIsError = false,
                    topAdsFeedback = if (isVisible) {
                      "تم إظهار مساحة الإعلانات العلوية في الواجهة الرئيسية"
                    } else {
                      "تم إخفاء مساحة الإعلانات العلوية من الواجهة الرئيسية"
                    },
                  )
                }
              } else {
                _uiState.update {
                  it.copy(
                    topAdsVisible = verified.isVisible,
                    topAdsError = "تم إرسال الحفظ لكن القيمة المقروءة من قاعدة البيانات لم تتغير",
                    isSavingTopAds = false,
                    topAdsFeedbackIsError = true,
                    topAdsFeedback = "تعذر تأكيد تغيير حالة إظهار المساحة في قاعدة البيانات",
                  )
                }
              }
            }
            .onFailure { verifyErr ->
              val msg = mapFirebaseError(verifyErr, fallback = "تعذر إعادة قراءة إعدادات المساحة بعد الحفظ")
              _uiState.update {
                it.copy(
                  topAdsError = msg,
                  isSavingTopAds = false,
                  topAdsFeedbackIsError = true,
                  topAdsFeedback = "تم إرسال الطلب لكن تعذر التحقق من الحالة المحفوظة: $msg",
                )
              }
            }
        }
        .onFailure { err ->
          val msg = mapFirebaseError(err, fallback = "تعذر تحديث حالة إظهار المساحة")
          _uiState.update {
            it.copy(
              isSavingTopAds = false,
              topAdsError = msg,
              topAdsFeedbackIsError = true,
              topAdsFeedback = msg,
            )
          }
        }
    }
  }

  fun saveTopAdCard(
    existingId: String?,
    imageBytes: ByteArray?,
    imageMimeType: String?,
    title: String?,
    linkUrl: String?,
    durationSeconds: Int,
    displayEffect: TopAdDisplayEffect,
    sortOrder: Long,
    isActive: Boolean,
    autoRepeatReveal: Boolean = false,
    onSaved: () -> Unit = {},
  ) {
    if (!_uiState.value.canManageAppAppearance) {
      _uiState.update {
        it.copy(
          topAdsFeedback = "لا تملك صلاحية تعديل مظهر التطبيق",
          topAdsFeedbackIsError = true,
        )
      }
      return
    }
    if (_uiState.value.isSavingTopAds) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isSavingTopAds = true, topAdsFeedback = null, topAdsFeedbackIsError = false)
      }
      repository.saveTopAdCard(
        existingId = existingId,
        imageBytes = imageBytes,
        imageMimeType = imageMimeType,
        title = title,
        linkUrl = linkUrl,
        durationSeconds = durationSeconds,
        displayEffect = displayEffect,
        sortOrder = sortOrder,
        isActive = isActive,
        autoRepeatReveal = autoRepeatReveal,
      )
        .onSuccess { savedBanner ->
          val adminRes = repository.fetchAdminBanners()
          val publicRes = repository.fetchBanners()
          val refreshWarning = adminRes.exceptionOrNull() ?: publicRes.exceptionOrNull()
          val expectedAutoRepeat = autoRepeatReveal && displayEffect.supportsAutoRepeatReveal
          val persistedBanner = adminRes.getOrNull()?.firstOrNull { it.id == savedBanner.id } ?: savedBanner
          val persistenceMismatch =
            persistedBanner.displayEffect != displayEffect ||
              persistedBanner.autoRepeatReveal != expectedAutoRepeat
          _uiState.update { state ->
            val mergedAdmin = adminRes.getOrElse {
              (state.adminBanners.filterNot { it.id == savedBanner.id } + savedBanner)
                .sortedBy { it.sortOrder }
            }
            val mergedPublic = publicRes.getOrElse {
              val withoutSaved = state.banners.filterNot { it.id == savedBanner.id }
              if (savedBanner.isActive) (withoutSaved + savedBanner).sortedBy { it.sortOrder }
              else withoutSaved.sortedBy { it.sortOrder }
            }
            state.copy(
              adminBanners = mergedAdmin,
              banners = mergedPublic.filter { it.isActive }.sortedBy { it.sortOrder },
              isSavingTopAds = false,
              topAdsFeedbackIsError = refreshWarning != null || persistenceMismatch,
              topAdsFeedback = when {
                persistenceMismatch ->
                  "تم إرسال الحفظ لكن القيم المقروءة من قاعدة البيانات لم تطابق المؤثر أو خيار تكرار الكشف المطلوب"
                refreshWarning != null ->
                  "تم حفظ البطاقة لكن تعذر تحديث القائمة من الخادم: ${mapFirebaseError(refreshWarning, "خطأ في المزامنة")}"
                existingId.isNullOrBlank() ->
                  "تم رفع وحفظ البطاقة الإعلانية بنجاح"
                else ->
                  "تم تحديث البطاقة الإعلانية بنجاح"
              },
            )
          }
          if (!persistenceMismatch) {
            onSaved()
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingTopAds = false,
              topAdsFeedbackIsError = true,
              topAdsFeedback = mapFirebaseError(err, fallback = "تعذر حفظ البطاقة الإعلانية"),
            )
          }
        }
    }
  }

  fun deleteTopAdCard(bannerId: String) {
    if (!_uiState.value.canManageAppAppearance) {
      _uiState.update {
        it.copy(
          topAdsFeedback = "لا تملك صلاحية تعديل مظهر التطبيق",
          topAdsFeedbackIsError = true,
        )
      }
      return
    }
    if (_uiState.value.isSavingTopAds) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(isSavingTopAds = true, topAdsFeedback = null, topAdsFeedbackIsError = false)
      }
      repository.deleteTopAdCard(bannerId)
        .onSuccess {
          val adminRes = repository.fetchAdminBanners()
          val publicRes = repository.fetchBanners()
          val refreshWarning = adminRes.exceptionOrNull() ?: publicRes.exceptionOrNull()
          _uiState.update { state ->
            state.copy(
              adminBanners = adminRes.getOrElse {
                state.adminBanners.filterNot { it.id == bannerId }
              },
              banners = publicRes.getOrElse {
                state.banners.filterNot { it.id == bannerId }
              }.filter { it.isActive }.sortedBy { it.sortOrder },
              isSavingTopAds = false,
              topAdsFeedbackIsError = refreshWarning != null,
              topAdsFeedback = if (refreshWarning != null) {
                "تم حذف البطاقة لكن تعذر تحديث القائمة: ${mapFirebaseError(refreshWarning, "خطأ في المزامنة")}"
              } else {
                "تم حذف البطاقة الإعلانية"
              },
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSavingTopAds = false,
              topAdsFeedbackIsError = true,
              topAdsFeedback = mapFirebaseError(err, fallback = "تعذر حذف البطاقة الإعلانية"),
            )
          }
        }
    }
  }

  fun moveTopAdCard(bannerId: String, moveUp: Boolean) {
    if (!_uiState.value.canManageAppAppearance || _uiState.value.isSavingTopAds) return
    val current = _uiState.value.adminBanners
    val idx = current.indexOfFirst { it.id == bannerId }
    if (idx < 0) return
    val swapIdx = if (moveUp) idx - 1 else idx + 1
    if (swapIdx !in current.indices) return

    val first = current[idx]
    val second = current[swapIdx]
    val distinctOrder = first.sortOrder != second.sortOrder
    val firstTargetOrder = if (distinctOrder) second.sortOrder else swapIdx.toLong()
    val secondTargetOrder = if (distinctOrder) first.sortOrder else idx.toLong()

    viewModelScope.launch {
      _uiState.update {
        it.copy(isSavingTopAds = true, topAdsFeedback = null, topAdsFeedbackIsError = false)
      }
      val firstRes = repository.saveTopAdCard(
        existingId = first.id,
        imageBytes = null,
        imageMimeType = null,
        title = first.title,
        linkUrl = first.linkUrl,
        durationSeconds = first.durationSeconds,
        displayEffect = first.displayEffect,
        sortOrder = firstTargetOrder,
        isActive = first.isActive,
        autoRepeatReveal = first.autoRepeatReveal,
      )
      val secondRes = if (firstRes.isSuccess) {
        repository.saveTopAdCard(
          existingId = second.id,
          imageBytes = null,
          imageMimeType = null,
          title = second.title,
          linkUrl = second.linkUrl,
          durationSeconds = second.durationSeconds,
          displayEffect = second.displayEffect,
          sortOrder = secondTargetOrder,
          isActive = second.isActive,
          autoRepeatReveal = second.autoRepeatReveal,
        )
      } else {
        firstRes
      }
      if (firstRes.isSuccess && secondRes.isSuccess) {
        val adminRes = repository.fetchAdminBanners()
        val publicRes = repository.fetchBanners()
        val refreshWarning = adminRes.exceptionOrNull() ?: publicRes.exceptionOrNull()
        _uiState.update { state ->
          state.copy(
            adminBanners = adminRes.getOrElse { state.adminBanners }.sortedBy { it.sortOrder },
            banners = publicRes.getOrElse { state.banners }.filter { it.isActive }.sortedBy { it.sortOrder },
            isSavingTopAds = false,
            topAdsFeedbackIsError = refreshWarning != null,
            topAdsFeedback = if (refreshWarning != null) {
              "تم تحديث الترتيب لكن تعذر إعادة تحميل القائمة: ${mapFirebaseError(refreshWarning, "خطأ في المزامنة")}"
            } else {
              "تم تحديث ترتيب عرض البطاقات"
            },
          )
        }
      } else {
        if (firstRes.isSuccess && secondRes.isFailure) {
          // Best-effort rollback of first card order to avoid leaving duplicate sortOrder values
          repository.saveTopAdCard(
            existingId = first.id,
            imageBytes = null,
            imageMimeType = null,
            title = first.title,
            linkUrl = first.linkUrl,
            durationSeconds = first.durationSeconds,
            displayEffect = first.displayEffect,
            sortOrder = first.sortOrder,
            isActive = first.isActive,
            autoRepeatReveal = first.autoRepeatReveal,
          )
        }
        val err = secondRes.exceptionOrNull() ?: firstRes.exceptionOrNull()
        _uiState.update {
          it.copy(
            isSavingTopAds = false,
            topAdsFeedbackIsError = true,
            topAdsFeedback = mapFirebaseError(err, fallback = "تعذر تغيير ترتيب البطاقات"),
          )
        }
      }
    }
  }

  fun loadAds(category: StoreCategory = _uiState.value.selectedCategory) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAds = true, adsErrorMessage = null) }
      repository
        .fetchAds(category)
        .onSuccess { list ->
          _uiState.update { state ->
            state.copy(
              ads = PinnedAdsCodec.sortAdsWithPinnedFirst(list, state.pinnedAdIds),
              isLoadingAds = false,
              adsErrorMessage = null,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAds = false,
              adsErrorMessage = mapFirebaseError(error, fallback = "تعذر تحميل الإعلانات من الخادم"),
            )
          }
        }
    }
  }

  fun trackClick(eventType: AppClickEventType, targetId: String? = null) {
    viewModelScope.launch {
      runCatching { repository.recordAppClick(eventType, targetId) }
    }
  }

  fun loadAdminAnalytics() {
    if (!_uiState.value.canViewAppAnalytics) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAdminAnalytics = true, adminAnalyticsError = null) }
      repository.fetchAdminAnalytics()
        .onSuccess { summary ->
          _uiState.update {
            it.copy(
              adminAnalytics = summary,
              isLoadingAdminAnalytics = false,
              adminAnalyticsError = null,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAdminAnalytics = false,
              adminAnalyticsError = mapFirebaseError(error, fallback = "تعذر تحميل إحصائيات التطبيق"),
            )
          }
        }
    }
  }

  fun loadPinnedAdIds() {
    viewModelScope.launch {
      repository.fetchPinnedAdIds()
        .onSuccess { ids ->
          _uiState.update { state ->
            if (state.isSavingPinnedAds) {
              state
            } else {
              state.copy(
                pinnedAdIds = ids,
                ads = PinnedAdsCodec.sortAdsWithPinnedFirst(state.ads, ids),
                selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(state.selectedSellerAds, ids),
              )
            }
          }
        }
    }
  }

  fun clearPinnedAdsFeedback() {
    _uiState.update { it.copy(pinnedAdsFeedback = null, pinnedAdsFeedbackIsError = false) }
  }

  fun togglePinAdToTop(ad: AdModel) {
    if (!_uiState.value.canPinAdsToTop) {
      _uiState.update { it.copy(actionFeedback = "تثبيت البطاقات الإعلانية متاح للأدمن العام فقط") }
      return
    }
    if (_uiState.value.isSavingPinnedAds || ad.id.isBlank()) return
    val previousIds = _uiState.value.pinnedAdIds
    val wasPinned = ad.id in previousIds
    val updatedIds = PinnedAdsCodec.togglePin(previousIds, ad.id)
    val previousAds = _uiState.value.ads
    val previousSellerAds = _uiState.value.selectedSellerAds
    _uiState.update { state ->
      state.copy(
        isSavingPinnedAds = true,
        pinnedAdIds = updatedIds,
        ads = PinnedAdsCodec.sortAdsWithPinnedFirst(state.ads, updatedIds),
        selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(state.selectedSellerAds, updatedIds),
        pinnedAdsFeedback = null,
        pinnedAdsFeedbackIsError = false,
      )
    }
    viewModelScope.launch {
      repository.savePinnedAdIds(updatedIds)
        .onSuccess { savedIds ->
          val msg = if (wasPinned) {
            "تم إلغاء تثبيت الإعلان \"${ad.title}\" من الأعلى"
          } else {
            "تم تثبيت الإعلان \"${ad.title}\" في الأعلى"
          }
          _uiState.update { state ->
            state.copy(
              isSavingPinnedAds = false,
              pinnedAdIds = savedIds,
              ads = PinnedAdsCodec.sortAdsWithPinnedFirst(state.ads, savedIds),
              selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(state.selectedSellerAds, savedIds),
              pinnedAdsFeedback = msg,
              pinnedAdsFeedbackIsError = false,
              actionFeedback = msg,
            )
          }
        }
        .onFailure { err ->
          val errMsg = mapFirebaseError(err, fallback = "تعذر حفظ حالة التثبيت")
          _uiState.update { state ->
            state.copy(
              isSavingPinnedAds = false,
              pinnedAdIds = previousIds,
              ads = PinnedAdsCodec.sortAdsWithPinnedFirst(previousAds, previousIds),
              selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(previousSellerAds, previousIds),
              pinnedAdsFeedback = errMsg,
              pinnedAdsFeedbackIsError = true,
              actionFeedback = errMsg,
            )
          }
        }
    }
  }

  fun movePinnedAd(adId: String, moveUp: Boolean) {
    if (!_uiState.value.canPinAdsToTop || _uiState.value.isSavingPinnedAds) return
    val previousIds = _uiState.value.pinnedAdIds
    val updatedIds = PinnedAdsCodec.movePinned(previousIds, adId, moveUp)
    if (updatedIds == previousIds) return
    val previousAds = _uiState.value.ads
    val previousSellerAds = _uiState.value.selectedSellerAds
    _uiState.update { state ->
      state.copy(
        isSavingPinnedAds = true,
        pinnedAdIds = updatedIds,
        ads = PinnedAdsCodec.sortAdsWithPinnedFirst(state.ads, updatedIds),
        selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(state.selectedSellerAds, updatedIds),
        pinnedAdsFeedback = null,
        pinnedAdsFeedbackIsError = false,
      )
    }
    viewModelScope.launch {
      repository.savePinnedAdIds(updatedIds)
        .onSuccess { savedIds ->
          _uiState.update { state ->
            state.copy(
              isSavingPinnedAds = false,
              pinnedAdIds = savedIds,
              ads = PinnedAdsCodec.sortAdsWithPinnedFirst(state.ads, savedIds),
              selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(state.selectedSellerAds, savedIds),
              pinnedAdsFeedback = "تم تحديث ترتيب البطاقات المثبتة",
              pinnedAdsFeedbackIsError = false,
            )
          }
        }
        .onFailure { err ->
          val errMsg = mapFirebaseError(err, fallback = "تعذر تحديث ترتيب البطاقات المثبتة")
          _uiState.update { state ->
            state.copy(
              isSavingPinnedAds = false,
              pinnedAdIds = previousIds,
              ads = PinnedAdsCodec.sortAdsWithPinnedFirst(previousAds, previousIds),
              selectedSellerAds = PinnedAdsCodec.sortAdsWithPinnedFirst(previousSellerAds, previousIds),
              pinnedAdsFeedback = errMsg,
              pinnedAdsFeedbackIsError = true,
              actionFeedback = errMsg,
            )
          }
        }
    }
  }

  fun unpinAdFromTop(adId: String) {
    val target = (_uiState.value.ads + _uiState.value.userAds + _uiState.value.selectedSellerAds)
      .firstOrNull { it.id == adId }
      ?: AdModel(id = adId, title = "البطاقة الإعلانية")
    if (adId in _uiState.value.pinnedAdIds) {
      togglePinAdToTop(target)
    }
  }

  private data class StaffDashboardBundle(
    val appRole: String? = null,
    val staffPermissions: StaffPermissionsConfig = StaffPermissionsConfig(),
    val staffMembers: List<AppStaffMember> = emptyList(),
    val registeredUsers: List<RegisteredUserProfile> = emptyList(),
    val staffRoleError: String? = null,
    val registeredUsersError: String? = null,
  )

  private suspend fun loadStaffDashboardBundle(
    isEmailVerified: Boolean,
    forceRefreshToken: Boolean = false,
  ): StaffDashboardBundle {
    val staffPermissions = repository.fetchStaffPermissionsConfig().getOrDefault(_uiState.value.staffPermissions)
    if (!isEmailVerified) return StaffDashboardBundle(staffPermissions = staffPermissions)
    var roleResult = repository.fetchCurrentStaffRole(forceRefreshToken)
    if (roleResult.isFailure && !forceRefreshToken) {
      roleResult = repository.fetchCurrentStaffRole(forceRefreshToken = true)
    }
    if (roleResult.isFailure) {
      val msg = mapFirebaseError(
        roleResult.exceptionOrNull(),
        fallback = "تعذر التحقق من صلاحيات الإدارة. تحقق من الإنترنت وأعد المحاولة.",
      )
      return StaffDashboardBundle(staffPermissions = staffPermissions, staffRoleError = msg)
    }
    val role = roleResult.getOrNull()
    var staffError: String? = null
    val staffMembers =
      if (role == "admin" || staffPermissions.hasRolePermission(role, StaffPermissionKey.MANAGE_ROLES)) {
        repository.fetchStaffMembers().getOrElse { err ->
          if (role == "admin") {
            staffError = mapFirebaseError(err, fallback = "تعذر مزامنة قائمة طاقم الإدارة")
          }
          emptyList()
        }
      } else {
        emptyList()
      }
    var usersError: String? = null
    val registeredUsers =
      if (role in setOf("admin", "supervisor", "monitor", "assistant") &&
        staffPermissions.hasRolePermission(role, StaffPermissionKey.VIEW_USERS)
      ) {
        repository.fetchRegisteredUsers().getOrElse { err ->
          usersError = mapFirebaseError(err, fallback = "تعذر تحميل قائمة المستخدمين المسجلين")
          emptyList()
        }
      } else {
        emptyList()
      }
    return StaffDashboardBundle(
      appRole = role,
      staffPermissions = staffPermissions,
      staffMembers = staffMembers,
      registeredUsers = registeredUsers,
      staffRoleError = staffError,
      registeredUsersError = usersError,
    )
  }

  fun registerFcmToken(token: String) {
    viewModelScope.launch {
      repository.registerFcmToken(token)
    }
  }

  private fun observeAuthSession() {
    viewModelScope.launch {
      repository.authStateFlow.collect { firebaseUser ->
        if (firebaseUser != null) {
          if (repository.currentUserId() != firebaseUser.uid) return@collect
          val ensureOutcome = runCatching { repository.ensureUserProfile(firebaseUser) }
          if (repository.currentUserId() != firebaseUser.uid) return@collect
          val restrictionsResult = repository.fetchCurrentUserRestrictions()
          val restrictions = restrictionsResult.getOrNull()
          val verificationErr = restrictionsResult.exceptionOrNull()?.let {
            mapFirebaseError(it, fallback = "تعذر التحقق من صلاحية الحساب للمراسلة والنشر")
          }
          val deletedMessage =
            if (restrictions?.isDeleted == true ||
              ensureOutcome.exceptionOrNull()?.message?.contains("حذف هذا الحساب") == true
            ) {
              ensureOutcome.exceptionOrNull()?.message
                ?: "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به."
            } else null
          if (deletedMessage != null) {
            withContext(NonCancellable) {
              runCatching { repository.unregisterCurrentDeviceFcmToken() }
              repository.signOut()
            }
            _uiState.update {
              it.copy(
                isAuthenticated = false,
                currentUserId = null,
                currentUser = null,
                currentUserEmail = null,
                appRole = null,
                isDeletedAccount = true,
                moderationVerificationError = null,
                isRestricted = true,
                userAds = emptyList(),
                authMessage = deletedMessage,
                authIsError = true,
                actionFeedback = deletedMessage,
              )
            }
            return@collect
          }
          runCatching {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
              if (repository.currentUserId() == firebaseUser.uid) {
                registerFcmToken(token)
              }
            }
          }
          val profile =
            ensureOutcome.getOrNull()
              ?: repository.fetchProfile(firebaseUser.uid).getOrNull()
          var adsSyncError: String? = null
          val userAds = repository.fetchUserAds(firebaseUser.uid, profile?.profileId).getOrElse { err ->
            adsSyncError = mapFirebaseError(err, fallback = "تعذر جلب إعلاناتك الحالية")
            emptyList()
          }
          val bundle = loadStaffDashboardBundle(isEmailVerified = firebaseUser.isEmailVerified)
          if (repository.currentUserId() != firebaseUser.uid) return@collect
          val cachedSeenSupportKeys = repository.getSeenSupportReplyKeys(firebaseUser.uid)
          _uiState.update {
            it.copy(
              isAuthenticated = true,
              currentUserId = firebaseUser.uid,
              currentUser = profile,
              currentUserEmail = firebaseUser.email ?: profile?.email,
              isEmailVerified = firebaseUser.isEmailVerified,
              isDeletedAccount = false,
              moderationVerificationError = verificationErr,
              isRestricted = restrictions?.isRestricted == true,
              restrictPosting = restrictions?.restrictPosting == true,
              restrictMessaging = restrictions?.restrictMessaging == true,
              userAds = userAds,
              seenSupportReplyKeys = cachedSeenSupportKeys,
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              needsProfileCompletion = profileNeedsCompletion(profile),
              actionFeedback = adsSyncError ?: it.actionFeedback,
            )
          }
          loadUnreadChatCounts()
          loadSupportMessages(silent = true)
          if (bundle.appRole == "admin" || bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.MANAGE_APPEARANCE)) {
            loadAdminTopAds()
          }
          if (bundle.appRole == "admin" || bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.VIEW_USERS)) {
            loadAdminAnalytics()
          }
        } else {
          _uiState.update {
            it.copy(
              isAuthenticated = false,
              currentUserId = null,
              currentUser = null,
              currentUserEmail = null,
              appRole = null,
              staffRoleError = null,
              isCheckingStaffRole = false,
              staffMembers = emptyList(),
              isLoadingStaff = false,
              isSavingStaffPermissions = false,
              staffPermissionsFeedback = null,
              registeredUsers = emptyList(),
              isLoadingRegisteredUsers = false,
              registeredUsersError = null,
              isManagingUser = false,
              userManagementFeedback = null,
              adminBanners = emptyList(),
              isSavingTopAds = false,
              topAdsFeedback = null,
              topAdsFeedbackIsError = false,
              topAdsError = null,
              adminAnalytics = null,
              isLoadingAdminAnalytics = false,
              adminAnalyticsError = null,
              isSavingPinnedAds = false,
              pinnedAdsFeedback = null,
              pinnedAdsFeedbackIsError = false,
              isDeletedAccount = false,
              moderationVerificationError = null,
              isRestricted = false,
              restrictPosting = false,
              restrictMessaging = false,
              isEmailVerified = false,
              userAds = emptyList(),
              unreadChatCounts = emptyMap(),
              notificationAdsById = emptyMap(),
              activeChatAdId = null,
              chatMessages = emptyList(),
              supportMessages = emptyList(),
              seenSupportReplyKeys = emptySet(),
              isLoadingSupportMessages = false,
              supportMessagesError = null,
              needsProfileCompletion = false,
            )
          }
        }
      }
    }
  }

  fun signIn(email: String, password: String) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || password.isBlank()) {
      _uiState.update {
        it.copy(authMessage = "يرجى إدخال البريد الإلكتروني وكلمة المرور", authIsError = true)
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
      repository
        .signIn(cleanEmail, password)
        .onSuccess { profile ->
          val uid = repository.currentUserId().orEmpty()
          var userAdsError: String? = null
          val userAds =
            if (uid.isNotBlank()) repository.fetchUserAds(uid, profile?.profileId).getOrElse { err ->
              userAdsError = mapFirebaseError(err, fallback = "تعذر جلب إعلاناتك الحالية")
              emptyList()
            }
            else emptyList()
          val verified = repository.isEmailVerified()
          val restrictionsResult = repository.fetchCurrentUserRestrictions()
          val restrictions = restrictionsResult.getOrNull()
          val verificationErr = restrictionsResult.exceptionOrNull()?.let {
            mapFirebaseError(it, fallback = "تعذر التحقق من صلاحية الحساب للمراسلة والنشر")
          }
          if (restrictions?.isDeleted == true) {
            withContext(NonCancellable) {
              runCatching { repository.unregisterCurrentDeviceFcmToken() }
              repository.signOut()
            }
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                isAuthenticated = false,
                isDeletedAccount = true,
                authMessage = "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به.",
                authIsError = true,
              )
            }
            return@onSuccess
          }
          if (uid.isBlank() || repository.currentUserId() != uid) {
            _uiState.update { it.copy(isLoadingAuth = false) }
            return@onSuccess
          }
          val bundle = loadStaffDashboardBundle(isEmailVerified = verified)
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              isAuthenticated = true,
              currentUserId = uid.ifBlank { profile?.resolvedUid },
              currentUser = profile,
              currentUserEmail = repository.currentUserEmail() ?: cleanEmail,
              isEmailVerified = verified,
              isDeletedAccount = false,
              moderationVerificationError = verificationErr,
              isRestricted = restrictions?.isRestricted == true,
              restrictPosting = restrictions?.restrictPosting == true,
              restrictMessaging = restrictions?.restrictMessaging == true,
              userAds = userAds,
              seenSupportReplyKeys = repository.getSeenSupportReplyKeys(uid),
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              needsProfileCompletion = profileNeedsCompletion(profile),
              authMessage = if (verified) {
                "تم تسجيل الدخول بنجاح"
              } else {
                "تم تسجيل الدخول. يرجى تأكيد بريدك الإلكتروني عبر الرابط المرسل إليك."
              },
              authIsError = false,
              actionFeedback = userAdsError ?: it.actionFeedback,
            )
          }
          loadUnreadChatCounts()
          loadSupportMessages(silent = true)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = mapFirebaseError(err, fallback = "تعذر تسجيل الدخول"),
              authIsError = true,
            )
          }
        }
    }
  }

  fun signUp(email: String, password: String) {
    if (signupRequestInFlight) return
    val cleanEmail = email.trim()
    when {
      cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
        _uiState.update { it.copy(authMessage = "يرجى إدخال بريد إلكتروني صحيح", authIsError = true) }
        return
      }
      password.length < 6 -> {
        _uiState.update { it.copy(authMessage = "يجب ألا تقل كلمة المرور عن 6 أحرف", authIsError = true) }
        return
      }
    }
    signupRequestInFlight = true
    viewModelScope.launch {
      try {
        _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
        repository
          .signUp(cleanEmail, password)
          .onSuccess { outcome ->
            val msg =
              if (outcome.verificationEmailSent) {
                "تم إنشاء الحساب وإرسال رسالة التحقق إلى $cleanEmail. افتح بريدك واضغط رابط التفعيل."
              } else {
                val warn = mapFirebaseError(outcome.verificationError, fallback = "تعذر إرسال رسالة التحقق حالياً")
                "تم إنشاء الحساب، ولكن $warn. يمكنك إعادة المحاولة من صفحة حسابك."
              }
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                isAuthenticated = true,
                currentUserId = outcome.profile.resolvedUid,
                currentUser = outcome.profile,
                currentUserEmail = cleanEmail,
                userAds = emptyList(),
                isEmailVerified = false,
                needsProfileCompletion = profileNeedsCompletion(outcome.profile),
                authMessage = msg,
                authIsError = !outcome.verificationEmailSent,
                actionFeedback = if (outcome.verificationEmailSent) {
                  "تم إرسال رسالة التحقق إلى بريدك الإلكتروني"
                } else {
                  null
                },
              )
            }
          }
          .onFailure { err ->
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                authMessage = mapFirebaseError(err, fallback = "تعذر إنشاء الحساب"),
                authIsError = true,
              )
            }
          }
      } finally {
        signupRequestInFlight = false
      }
    }
  }

  fun resendEmailVerification() {
    if (_uiState.value.isResendingVerification) return
    viewModelScope.launch {
      _uiState.update { it.copy(isResendingVerification = true) }
      repository
        .resendEmailVerification()
        .onSuccess {
          val email = _uiState.value.currentUserEmail.orEmpty()
          _uiState.update {
            it.copy(
              isResendingVerification = false,
              actionFeedback = if (email.isNotBlank()) {
                "أعدنا إرسال رسالة التحقق إلى $email"
              } else {
                "أعدنا إرسال رسالة التحقق إلى بريدك الإلكتروني"
              },
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isResendingVerification = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر إعادة إرسال رسالة التحقق"),
            )
          }
        }
    }
  }

  fun refreshVerificationStatus() {
    if (_uiState.value.isCheckingVerification) return
    viewModelScope.launch {
      _uiState.update { it.copy(isCheckingVerification = true) }
      repository
        .reloadCurrentUserAndSyncVerification()
        .onSuccess { verified ->
          val bundle = if (verified) {
            loadStaffDashboardBundle(isEmailVerified = true, forceRefreshToken = true)
          } else {
            StaffDashboardBundle()
          }
          _uiState.update { state ->
            state.copy(
              isCheckingVerification = false,
              isEmailVerified = verified,
              currentUser = state.currentUser?.copy(emailVerified = verified),
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              actionFeedback = if (verified) {
                "تم تأكيد بريدك الإلكتروني بنجاح!"
              } else {
                "لم يتم تأكيد البريد الإلكتروني بعد؛ افتح رابط التفعيل في بريدك ثم حاول مجدداً."
              },
            )
          }
          if (bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.MANAGE_SUPPORT)) {
            loadSupportMessages(silent = true)
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isCheckingVerification = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر تحديث حالة التحقق"),
            )
          }
        }
    }
  }

  fun refreshAdminAccess() {
    if (!_uiState.value.isAuthenticated || _uiState.value.isCheckingStaffRole) return
    viewModelScope.launch {
      _uiState.update { it.copy(isCheckingStaffRole = true, staffRoleError = null) }
      val verified = repository.reloadCurrentUserAndSyncVerification().getOrDefault(_uiState.value.isEmailVerified)
      val bundle = loadStaffDashboardBundle(isEmailVerified = verified, forceRefreshToken = true)
      _uiState.update { state ->
        state.copy(
          isCheckingStaffRole = false,
          isEmailVerified = verified,
          currentUser = state.currentUser?.copy(emailVerified = verified),
          appRole = bundle.appRole,
          staffPermissions = bundle.staffPermissions,
          staffRoleError = bundle.staffRoleError,
          staffMembers = bundle.staffMembers,
          registeredUsers = bundle.registeredUsers,
          registeredUsersError = bundle.registeredUsersError,
        )
      }
      if (bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.MANAGE_SUPPORT)) {
        loadSupportMessages(silent = true)
      }
      if (bundle.appRole == "admin" || bundle.staffPermissions.hasRolePermission(bundle.appRole, StaffPermissionKey.VIEW_USERS)) {
        loadAdminAnalytics()
      }
    }
  }

  fun onGoogleIdTokenReceived(idToken: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
      repository
        .signInWithGoogleIdToken(idToken)
        .onSuccess { profile ->
          val uid = repository.currentUserId().orEmpty()
          var userAdsError: String? = null
          val userAds =
            if (uid.isNotBlank()) repository.fetchUserAds(uid, profile?.profileId).getOrElse { err ->
              userAdsError = mapFirebaseError(err, fallback = "تعذر جلب إعلاناتك الحالية")
              emptyList()
            }
            else emptyList()
          val verified = repository.isEmailVerified()
          val restrictionsResult = repository.fetchCurrentUserRestrictions()
          val restrictions = restrictionsResult.getOrNull()
          val verificationErr = restrictionsResult.exceptionOrNull()?.let {
            mapFirebaseError(it, fallback = "تعذر التحقق من صلاحية الحساب للمراسلة والنشر")
          }
          if (restrictions?.isDeleted == true) {
            withContext(NonCancellable) {
              runCatching { repository.unregisterCurrentDeviceFcmToken() }
              repository.signOut()
            }
            _uiState.update {
              it.copy(
                isLoadingAuth = false,
                isAuthenticated = false,
                isDeletedAccount = true,
                authMessage = "تم حذف هذا الحساب نهائياً من قبل الإدارة ولا يمكن تسجيل الدخول به.",
                authIsError = true,
              )
            }
            return@onSuccess
          }
          if (uid.isBlank() || repository.currentUserId() != uid) {
            _uiState.update { it.copy(isLoadingAuth = false) }
            return@onSuccess
          }
          val bundle = loadStaffDashboardBundle(isEmailVerified = verified)
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              isAuthenticated = true,
              currentUserId = uid.ifBlank { profile?.resolvedUid },
              currentUser = profile,
              currentUserEmail = repository.currentUserEmail() ?: profile?.email,
              isEmailVerified = verified,
              isDeletedAccount = false,
              moderationVerificationError = verificationErr,
              isRestricted = restrictions?.isRestricted == true,
              restrictPosting = restrictions?.restrictPosting == true,
              restrictMessaging = restrictions?.restrictMessaging == true,
              userAds = userAds,
              seenSupportReplyKeys = repository.getSeenSupportReplyKeys(uid),
              appRole = bundle.appRole,
              staffPermissions = bundle.staffPermissions,
              staffRoleError = bundle.staffRoleError,
              staffMembers = bundle.staffMembers,
              registeredUsers = bundle.registeredUsers,
              registeredUsersError = bundle.registeredUsersError,
              needsProfileCompletion = profileNeedsCompletion(profile),
              authMessage = "تم تسجيل الدخول عبر Google بنجاح",
              authIsError = false,
              actionFeedback = userAdsError ?: it.actionFeedback,
            )
          }
          loadUnreadChatCounts()
          loadSupportMessages(silent = true)
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = mapFirebaseError(error, fallback = "تعذر تسجيل الدخول عبر Google"),
              authIsError = true,
            )
          }
        }
    }
  }

  fun reportGoogleSignInError(message: String) {
    _uiState.update {
      it.copy(
        isLoadingAuth = false,
        authMessage = message,
        authIsError = true,
      )
    }
  }

  fun sendPasswordReset(email: String) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
      _uiState.update {
        it.copy(authMessage = "أدخل بريدك الإلكتروني أولاً لاستعادة كلمة المرور", authIsError = true)
      }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true, authMessage = null, authIsError = false) }
      repository
        .sendPasswordReset(cleanEmail)
        .onSuccess {
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = "أرسلنا رابط إعادة تعيين كلمة المرور إلى $cleanEmail. افتح بريدك واتبع التعليمات.",
              authIsError = false,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              authMessage = mapFirebaseError(error, fallback = "تعذر إرسال رابط استعادة كلمة المرور"),
              authIsError = true,
            )
          }
        }
    }
  }

  fun updatePassword(newPassword: String, onSuccess: () -> Unit) {
    if (newPassword.length < 6) {
      _uiState.update { it.copy(actionFeedback = "يجب ألا تقل كلمة المرور عن 6 أحرف") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true) }
      repository
        .updatePassword(newPassword)
        .onSuccess {
          _uiState.update {
            it.copy(isLoadingAuth = false, actionFeedback = "تم تحديث كلمة المرور بنجاح")
          }
          onSuccess()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر تحديث كلمة المرور"),
            )
          }
        }
    }
  }

  fun saveProfile(fullName: String, onSuccess: () -> Unit = {}) {
    if (fullName.trim().length < 2) {
      _uiState.update { it.copy(actionFeedback = "اكتب اسماً صحيحاً من حرفين على الأقل") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingAuth = true) }
      repository
        .saveProfile(fullName)
        .onSuccess { profile ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              currentUser = profile,
              needsProfileCompletion = false,
              actionFeedback = "تم حفظ بيانات الحساب",
            )
          }
          if (_uiState.value.canViewRegisteredUsers) {
            loadRegisteredUsers()
          }
          onSuccess()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingAuth = false,
              actionFeedback = mapFirebaseError(error, fallback = "تعذر حفظ بيانات الحساب"),
            )
          }
        }
    }
  }

  fun loadRegisteredUsers() {
    if (!_uiState.value.canViewRegisteredUsers) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingRegisteredUsers = true, registeredUsersError = null) }
      repository.fetchRegisteredUsers()
        .onSuccess { users ->
          _uiState.update {
            it.copy(
              registeredUsers = users,
              isLoadingRegisteredUsers = false,
              registeredUsersError = null,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingRegisteredUsers = false,
              registeredUsersError = error.message ?: "تعذر تحميل قائمة المستخدمين",
            )
          }
        }
    }
  }

  fun clearUserManagementFeedback() {
    _uiState.update { it.copy(userManagementFeedback = null) }
  }

  fun assignUserRole(email: String, role: String?) {
    if (!_uiState.value.canManageUserRoles) return
    if (!role.isNullOrBlank() && role !in setOf("supervisor", "monitor", "assistant")) return
    val cleanEmail = email.trim().lowercase()
    if (cleanEmail.isBlank() || cleanEmail == "harib1store@gmail.com") return
    viewModelScope.launch {
      _uiState.update { it.copy(isManagingUser = true, userManagementFeedback = null) }
      val result =
        if (role.isNullOrBlank()) repository.removeStaffMember(cleanEmail)
        else repository.saveStaffMember(cleanEmail, role)
      result
        .onSuccess {
          val usersResult = repository.fetchRegisteredUsers()
          val membersResult = repository.fetchStaffMembers()
          val users = usersResult.getOrElse { _uiState.value.registeredUsers }
          val members = membersResult.getOrElse { _uiState.value.staffMembers }
          val syncErr = usersResult.exceptionOrNull()?.message ?: membersResult.exceptionOrNull()?.message
          val roleLabel = when (role) {
            "supervisor" -> "مشرف"
            "monitor" -> "مراقب"
            "assistant" -> "مساعد"
            else -> "مستخدم عادي"
          }
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = users,
              staffMembers = members,
              registeredUsersError = syncErr,
              userManagementFeedback = syncErr ?: "تم تحديث الصلاحية إلى: $roleLabel",
              actionFeedback = syncErr ?: "تم تحديث صلاحية المستخدم إلى $roleLabel",
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر تحديث صلاحية المستخدم",
            )
          }
        }
    }
  }

  fun setUserVerifiedBadge(profileId: String, verified: Boolean) {
    if (!_uiState.value.canManageUserVerifiedBadge || _uiState.value.isManagingUser) return
    viewModelScope.launch {
      _uiState.update { state ->
        state.copy(
          isManagingUser = true,
          userManagementFeedback = null,
        )
      }
      repository.setUserVerifiedBadge(profileId, verified)
        .onSuccess {
          val usersResult = repository.fetchRegisteredUsers()
          val users = usersResult.getOrElse { _uiState.value.registeredUsers }
          val merged = users.map { u ->
            if (u.id == profileId || u.firebaseUid == profileId) {
              u.copy(verifiedBadge = verified)
            } else u
          }
          val syncErr = usersResult.exceptionOrNull()?.message
          val successMsg = if (verified) "تم منح شارة التوثيق الزرقاء للمستخدم بنجاح" else "تم إزالة شارة التوثيق من المستخدم"
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = merged,
              registeredUsersError = syncErr,
              userManagementFeedback = syncErr ?: successMsg,
              actionFeedback = syncErr ?: successMsg,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر تحديث شارة التوثيق",
            )
          }
        }
    }
  }

  fun updateUserRestrictions(
    firebaseUid: String,
    profileId: String,
    isRestricted: Boolean,
    restrictPosting: Boolean,
    restrictMessaging: Boolean,
  ) {
    if (!_uiState.value.canManageUserRestrictions || _uiState.value.isManagingUser) return
    viewModelScope.launch {
      _uiState.update { it.copy(isManagingUser = true, userManagementFeedback = null) }
      repository.updateUserRestrictions(
        firebaseUid = firebaseUid,
        profileId = profileId,
        isRestricted = isRestricted,
        restrictPosting = restrictPosting,
        restrictMessaging = restrictMessaging,
      )
        .onSuccess {
          val usersResult = repository.fetchRegisteredUsers()
          val users = usersResult.getOrElse { _uiState.value.registeredUsers }
          val syncErr = usersResult.exceptionOrNull()?.message
          val ownUpdated = firebaseUid.isNotBlank() && firebaseUid == _uiState.value.currentUserId
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = users,
              registeredUsersError = syncErr,
              isRestricted = if (ownUpdated) isRestricted else it.isRestricted,
              restrictPosting = if (ownUpdated) restrictPosting else it.restrictPosting,
              restrictMessaging = if (ownUpdated) restrictMessaging else it.restrictMessaging,
              userManagementFeedback = syncErr ?: "تم حفظ إعدادات التقييد والمنع بنجاح",
              actionFeedback = syncErr ?: "تم تحديث قيود المستخدم",
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر تحديث حالة التقييد",
            )
          }
        }
    }
  }

  fun deleteUserAccount(
    firebaseUid: String,
    profileId: String,
    email: String,
    onDeleted: () -> Unit,
  ) {
    if (!_uiState.value.canDeleteUsers) return
    viewModelScope.launch {
      _uiState.update { it.copy(isManagingUser = true, userManagementFeedback = null) }
      repository.deleteRegisteredUser(firebaseUid = firebaseUid, profileId = profileId, email = email)
        .onSuccess { outcome ->
          val usersResult = repository.fetchRegisteredUsers()
          val users = usersResult.getOrElse {
            _uiState.value.registeredUsers.filterNot {
              (profileId.isNotBlank() && it.id == profileId) ||
                (firebaseUid.isNotBlank() && it.firebaseUid == firebaseUid)
            }
          }
          val msg = if (outcome.firebaseAuthDeleted) {
            "تم حذف حساب الدخول من Firebase وتعطيل الحساب، مع الحفاظ على بياناته وإعلاناته وصوره ورسائله في Supabase."
          } else {
            val reasonSuffix = outcome.fallbackReason?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "تم تقييد الحساب في Supabase مع الحفاظ على بياناته وإعلاناته وصوره ورسائله$reasonSuffix"
          }
          _uiState.update {
            it.copy(
              isManagingUser = false,
              registeredUsers = users,
              registeredUsersError = usersResult.exceptionOrNull()?.message,
              userManagementFeedback = msg,
              actionFeedback = msg,
            )
          }
          loadAds(_uiState.value.selectedCategory)
          onDeleted()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isManagingUser = false,
              userManagementFeedback = error.message ?: "تعذر حذف المستخدم",
            )
          }
        }
    }
  }

  fun refreshStaffMembers() {
    if (!_uiState.value.isAdmin && !_uiState.value.canManageUserRoles) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingStaff = true, actionFeedback = null) }
      repository.fetchStaffMembers()
        .onSuccess { members -> _uiState.update { it.copy(staffMembers = members, isLoadingStaff = false) } }
        .onFailure { error -> _uiState.update { it.copy(isLoadingStaff = false, actionFeedback = error.message ?: "تعذر تحميل قائمة المشرفين") } }
    }
  }

  fun saveStaffMember(email: String, role: String) {
    assignUserRole(email, role)
  }

  fun removeStaffMember(email: String) {
    assignUserRole(email, null)
  }

  private fun profileNeedsCompletion(profile: UserProfile?): Boolean =
    profile == null ||
      profile.fullName.isBlank() ||
      profile.fullName.trim() == "مستخدم"

  fun signOut() {
    viewModelScope.launch {
      withContext(NonCancellable) {
        runCatching { repository.unregisterCurrentDeviceFcmToken() }
        repository.signOut()
      }
      _uiState.update {
        it.copy(
          isAuthenticated = false,
          currentUserId = null,
          currentUser = null,
          currentUserEmail = null,
          appRole = null,
          staffRoleError = null,
          isCheckingStaffRole = false,
          staffMembers = emptyList(),
          isLoadingStaff = false,
          isSavingStaffPermissions = false,
          staffPermissionsFeedback = null,
          registeredUsers = emptyList(),
          isLoadingRegisteredUsers = false,
          registeredUsersError = null,
          isManagingUser = false,
          userManagementFeedback = null,
          isDeletedAccount = false,
          moderationVerificationError = null,
          isRestricted = false,
          restrictPosting = false,
          restrictMessaging = false,
          isEmailVerified = false,
          userAds = emptyList(),
          unreadChatCounts = emptyMap(),
          notificationAdsById = emptyMap(),
          activeChatAdId = null,
          chatMessages = emptyList(),
          supportMessages = emptyList(),
          seenSupportReplyKeys = emptySet(),
          isLoadingSupportMessages = false,
          supportMessagesError = null,
          needsProfileCompletion = false,
          authMessage = null,
          actionFeedback = "تم تسجيل الخروج",
        )
      }
    }
  }

  fun publishAd(
    title: String,
    priceText: String,
    category: StoreCategory,
    whatsappNumber: String,
    imageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String,
  ) {
    val parsedPrice = priceText.trim().replace(",", ".").toDoubleOrNull()
    val sellerName = _uiState.value.currentUser?.fullName?.trim().orEmpty()
    when {
      !_uiState.value.isAuthenticated -> {
        _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً") }
        return
      }
      _uiState.value.isRestricted || _uiState.value.restrictPosting -> {
        _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من نشر الإعلانات من قبل الإدارة") }
        return
      }
      sellerName.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "أكمل اسم حسابك أولاً قبل نشر الإعلان") }
        return
      }
      title.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "يرجى كتابة اسم الصنف") }
        return
      }
      parsedPrice == null || parsedPrice < 0 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال سعر صحيح") }
        return
      }
      imageFiles.isEmpty() || imageFiles.size > 4 -> {
        _uiState.update { it.copy(actionFeedback = "اختر من صورة واحدة إلى أربع صور") }
        return
      }
      contactMethod == "whatsapp" && whatsappNumber.filter { it.isDigit() }.length < 8 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال رقم واتساب صحيح") }
        return
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isPublishingAd = true, adPublishSuccess = false) }
      repository
        .createAd(
          title = title,
          price = parsedPrice,
          category = category,
          sellerName = sellerName,
          whatsappNumber = whatsappNumber,
          imageFiles = imageFiles,
          size = size,
          color = color,
          contactMethod = contactMethod,
          description = description,
        )
        .onSuccess { newAd ->
          _uiState.update { state ->
            val all =
              if (state.selectedCategory == StoreCategory.ALL ||
                state.selectedCategory.title == newAd.category
              ) {
                PinnedAdsCodec.sortAdsWithPinnedFirst(listOf(newAd) + state.ads, state.pinnedAdIds)
              } else {
                state.ads
              }
            state.copy(
              isPublishingAd = false,
              adPublishSuccess = true,
              ads = all,
              userAds = listOf(newAd) + state.userAds,
              actionFeedback = "تم نشر إعلانك بنجاح",
            )
          }
          loadAds(_uiState.value.selectedCategory)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isPublishingAd = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر نشر الإعلان"),
            )
          }
        }
    }
  }

  fun updateAd(
    adId: String,
    title: String,
    priceText: String,
    category: StoreCategory,
    whatsappNumber: String,
    keptImageUrls: List<String>,
    newImageFiles: List<Pair<ByteArray, String>>,
    size: String?,
    color: String?,
    contactMethod: String,
    description: String,
  ) {
    val state = _uiState.value
    val targetAd = (state.userAds + state.ads + state.selectedSellerAds).firstOrNull { it.id == adId }
    val parsedPrice = priceText.trim().replace(",", ".").toDoubleOrNull()
    val sellerName = state.currentUser?.fullName?.trim().orEmpty()
    val totalImages = keptImageUrls.size + newImageFiles.size
    when {
      !state.isAuthenticated -> {
        _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً") }
        return
      }
      state.isDeletedAccount -> {
        _uiState.update { it.copy(actionFeedback = "تم حذف هذا الحساب نهائياً من قبل الإدارة") }
        return
      }
      state.isRestricted || state.restrictPosting -> {
        _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من تعديل الإعلانات من قبل الإدارة") }
        return
      }
      adId.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "معرف الإعلان غير صالح") }
        return
      }
      targetAd != null && !state.isAdOwner(targetAd) -> {
        _uiState.update { it.copy(actionFeedback = "لا تملك صلاحية تعديل هذا الإعلان") }
        return
      }
      sellerName.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "أكمل اسم حسابك أولاً قبل تعديل الإعلان") }
        return
      }
      title.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "يرجى كتابة اسم الصنف") }
        return
      }
      parsedPrice == null || parsedPrice < 0 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال سعر صحيح") }
        return
      }
      totalImages !in 1..4 -> {
        _uiState.update { it.copy(actionFeedback = "يجب أن يحتوي الإعلان على صورة واحدة إلى أربع صور") }
        return
      }
      contactMethod == "whatsapp" && whatsappNumber.filter { it.isDigit() }.length < 8 -> {
        _uiState.update { it.copy(actionFeedback = "يرجى إدخال رقم واتساب صحيح") }
        return
      }
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isPublishingAd = true, adPublishSuccess = false) }
      repository
        .updateAd(
          adId = adId,
          title = title,
          price = parsedPrice,
          category = category,
          sellerName = sellerName,
          whatsappNumber = whatsappNumber,
          keptImageUrls = keptImageUrls,
          newImageFiles = newImageFiles,
          size = size,
          color = color,
          contactMethod = contactMethod,
          description = description,
        )
        .onSuccess { updatedAd ->
          _uiState.update { current ->
            val matchesSelectedCategory =
              current.selectedCategory == StoreCategory.ALL ||
                current.selectedCategory.title == updatedAd.category
            val updatedHomeAds =
              if (matchesSelectedCategory) {
                if (current.ads.any { it.id == updatedAd.id }) {
                  current.ads.map { if (it.id == updatedAd.id) updatedAd else it }
                } else {
                  listOf(updatedAd) + current.ads
                }
              } else {
                current.ads.filterNot { it.id == updatedAd.id }
              }
            val updatedUserAds =
              if (current.userAds.any { it.id == updatedAd.id }) {
                current.userAds.map { if (it.id == updatedAd.id) updatedAd else it }
              } else {
                listOf(updatedAd) + current.userAds
              }
            current.copy(
              isPublishingAd = false,
              adPublishSuccess = true,
              ads = updatedHomeAds,
              userAds = updatedUserAds,
              selectedSellerAds = current.selectedSellerAds.map { if (it.id == updatedAd.id) updatedAd else it },
              actionFeedback = "تم تحديث الإعلان بنجاح",
            )
          }
          loadAds(_uiState.value.selectedCategory)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isPublishingAd = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر تحديث الإعلان"),
            )
          }
        }
    }
  }

  fun openChatForAd(adId: String) {
    val cleanAdId = adId.trim()
    chatLoadJob?.cancel()
    chatRequestSeq++
    if (cleanAdId.isEmpty()) {
      _uiState.update { it.copy(activeChatAdId = null, chatMessages = emptyList()) }
      return
    }
    _uiState.update { state ->
      if (state.activeChatAdId == cleanAdId) {
        state
      } else {
        state.copy(activeChatAdId = cleanAdId, chatMessages = emptyList())
      }
    }
    loadChatMessages(cleanAdId)
  }

  fun closeChat() {
    chatLoadJob?.cancel()
    chatRequestSeq++
    _uiState.update { it.copy(activeChatAdId = null, chatMessages = emptyList()) }
  }

  fun loadUnreadChatCounts() {
    if (!_uiState.value.isAuthenticated) return
    val requestedUid = repository.currentUserId() ?: return
    viewModelScope.launch {
      repository.fetchUnreadChatCounts().onSuccess { counts ->
        if (repository.currentUserId() == requestedUid && _uiState.value.isAuthenticated) {
          _uiState.update { it.copy(unreadChatCounts = counts) }
          val currentState = _uiState.value
          val missingAdIds = counts.keys.filter { adId -> currentState.resolveAdById(adId) == null }
          if (missingAdIds.isNotEmpty()) {
            repository.fetchAdsByIds(missingAdIds).onSuccess { fetchedAds ->
              if (repository.currentUserId() == requestedUid && fetchedAds.isNotEmpty()) {
                _uiState.update { latest ->
                  latest.copy(
                    notificationAdsById = latest.notificationAdsById + fetchedAds.associateBy { it.id }
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  fun ensureAdLoadedForNotification(adId: String) {
    val cleanId = adId.trim()
    if (cleanId.isEmpty() || _uiState.value.resolveAdById(cleanId) != null) return
    viewModelScope.launch {
      repository.fetchAdsByIds(listOf(cleanId)).onSuccess { fetchedAds ->
        if (fetchedAds.isNotEmpty()) {
          _uiState.update { latest ->
            latest.copy(
              notificationAdsById = latest.notificationAdsById + fetchedAds.associateBy { it.id }
            )
          }
        }
      }
    }
  }

  fun refreshNotifications() {
    loadUnreadChatCounts()
    loadSupportMessages(silent = false)
    if (_uiState.value.canManageSupportInbox && _uiState.value.canViewRegisteredUsers) {
      loadRegisteredUsers()
    }
  }

  fun markSupportRepliesSeen() {
    val uid = repository.currentUserId() ?: _uiState.value.currentUserId ?: return
    val keys = _uiState.value.supportMessages.mapNotNull { SupportChatCodec.supportReplyNotificationKey(it) }.toSet()
    if (keys.isEmpty()) return
    val updated = repository.markSupportReplyKeysSeen(uid, keys)
    _uiState.update { it.copy(seenSupportReplyKeys = it.seenSupportReplyKeys + updated) }
  }

  fun markChatMessagesRead(adId: String, otherUserId: String) {
    val cleanAdId = adId.trim()
    val cleanOther = otherUserId.trim()
    val requestedUid = repository.currentUserId() ?: return
    if (cleanAdId.isEmpty() || cleanOther.isEmpty() || cleanOther == requestedUid) return

    var markedMessageIds: Set<String> = emptySet()
    var markedCount = 0
    _uiState.update { state ->
      if (state.activeChatAdId != cleanAdId) {
        state
      } else {
        val mePid = state.currentProfileId?.trim().orEmpty()
        val unreadIdsForSender = state.chatMessages
          .filter { msg ->
            val recipient = msg.recipientId.trim()
            val isToMe = recipient == requestedUid || (mePid.isNotEmpty() && recipient == mePid)
            msg.adId == cleanAdId && msg.senderId.trim() == cleanOther && isToMe && !msg.read
          }
          .map { it.id }
          .filter { it.isNotBlank() }
          .toSet()
        markedMessageIds = unreadIdsForSender
        markedCount = state.chatMessages.count { msg ->
          val recipient = msg.recipientId.trim()
          val isToMe = recipient == requestedUid || (mePid.isNotEmpty() && recipient == mePid)
          msg.adId == cleanAdId && msg.senderId.trim() == cleanOther && isToMe && !msg.read
        }
        if (markedCount == 0) {
          state
        } else {
          val updatedMessages = state.chatMessages.map { msg ->
            val recipient = msg.recipientId.trim()
            val isToMe = recipient == requestedUid || (mePid.isNotEmpty() && recipient == mePid)
            if (msg.adId == cleanAdId && msg.senderId.trim() == cleanOther && isToMe && !msg.read) {
              msg.copy(read = true)
            } else {
              msg
            }
          }
          val currentCount = state.unreadChatCounts[cleanAdId] ?: 0
          val remainingCount = (currentCount - markedCount).coerceAtLeast(0)
          val updatedCounts = if (remainingCount > 0) {
            state.unreadChatCounts + (cleanAdId to remainingCount)
          } else {
            state.unreadChatCounts - cleanAdId
          }
          state.copy(
            chatMessages = updatedMessages,
            unreadChatCounts = updatedCounts,
          )
        }
      }
    }

    viewModelScope.launch {
      repository
        .markChatMessagesRead(cleanAdId, cleanOther)
        .onSuccess {
          if (repository.currentUserId() == requestedUid) {
            loadUnreadChatCounts()
          }
        }
        .onFailure { err ->
          if (repository.currentUserId() == requestedUid) {
            if (markedMessageIds.isNotEmpty()) {
              _uiState.update { state ->
                val revertedMessages = if (state.activeChatAdId == cleanAdId) {
                  state.chatMessages.map { msg ->
                    if (msg.id in markedMessageIds) msg.copy(read = false) else msg
                  }
                } else {
                  state.chatMessages
                }
                state.copy(
                  chatMessages = revertedMessages,
                  actionFeedback = mapFirebaseError(err, fallback = "تعذر تحديث حالة القراءة"),
                )
              }
            } else {
              _uiState.update {
                it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر تحديث حالة القراءة"))
              }
            }
            loadUnreadChatCounts()
          }
        }
    }
  }

  fun loadChatMessages(adId: String) {
    val cleanAdId = adId.trim()
    if (cleanAdId.isEmpty() || !_uiState.value.isAuthenticated) return
    val requestedUid = repository.currentUserId() ?: return
    val requestSeq = ++chatRequestSeq
    chatLoadJob?.cancel()
    if (_uiState.value.activeChatAdId != cleanAdId) {
      _uiState.update { it.copy(activeChatAdId = cleanAdId, chatMessages = emptyList()) }
    }
    chatLoadJob = viewModelScope.launch {
      repository
        .fetchChatMessages(cleanAdId)
        .onSuccess { messages ->
          val stillSameUser = repository.currentUserId() == requestedUid && _uiState.value.isAuthenticated
          val stillSameRequest = requestSeq == chatRequestSeq && _uiState.value.activeChatAdId == cleanAdId
          if (stillSameUser && stillSameRequest) {
            val strictMessages = messages.filter { msg ->
              msg.adId == cleanAdId &&
                msg.senderId.isNotBlank() &&
                msg.recipientId.isNotBlank() &&
                msg.senderId != msg.recipientId &&
                (msg.senderId == requestedUid || msg.recipientId == requestedUid)
            }
            _uiState.update { it.copy(chatMessages = strictMessages) }
            loadUnreadChatCounts()
          }
        }
        .onFailure { err ->
          val stillSameUser = repository.currentUserId() == requestedUid && _uiState.value.isAuthenticated
          if (stillSameUser && requestSeq == chatRequestSeq && _uiState.value.activeChatAdId == cleanAdId) {
            _uiState.update {
              it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر تحميل المحادثة"))
            }
          }
        }
    }
  }

  fun sendChatMessage(adId: String, recipientId: String, body: String) {
    val cleanAdId = adId.trim()
    val cleanRecipient = recipientId.trim()
    if (body.isBlank() || cleanAdId.isEmpty()) return
    val state = _uiState.value
    val requestedUid = repository.currentUserId() ?: return
    when {
      state.isDeletedAccount -> {
        _uiState.update { it.copy(actionFeedback = "تم حذف هذا الحساب نهائياً من قبل الإدارة") }
        return
      }
      state.isRestricted || state.restrictMessaging -> {
        _uiState.update { it.copy(actionFeedback = "تم تقييد حسابك ومنعك من المراسلة من قبل الإدارة") }
        return
      }
      state.currentUser == null -> {
        _uiState.update { it.copy(actionFeedback = "ملف حسابك غير مكتمل؛ أعد تسجيل الدخول أو أكمل ملفك للمراسلة") }
        return
      }
      !state.moderationVerificationError.isNullOrBlank() -> {
        _uiState.update { it.copy(actionFeedback = state.moderationVerificationError) }
        return
      }
      cleanRecipient.isEmpty() || cleanRecipient == "null" || cleanRecipient == requestedUid -> {
        _uiState.update { it.copy(actionFeedback = "تعذر تحديد المستلم الصحيح لهذه المحادثة") }
        return
      }
    }
    val targetAd = (state.ads + state.userAds + state.selectedSellerAds).firstOrNull { it.id == cleanAdId }
    val resolvedRecipient = if (targetAd != null) {
      com.example.data.model.ChatIsolation.resolveAllowedRecipient(
        ad = targetAd,
        currentUserId = requestedUid,
        requestedRecipientId = cleanRecipient,
        currentProfileId = state.currentProfileId,
      )
    } else {
      cleanRecipient
    }
    if (resolvedRecipient == null) {
      _uiState.update { it.copy(actionFeedback = "لا يمكنك إرسال هذه الرسالة إلا لصاحب الإعلان") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSendingChat = true) }
      val senderName = _uiState.value.currentUser?.fullName.orEmpty()
      repository
        .sendChatMessage(cleanAdId, resolvedRecipient, body, senderName)
        .onSuccess {
          _uiState.update { it.copy(isSendingChat = false) }
          if (repository.currentUserId() == requestedUid && _uiState.value.activeChatAdId == cleanAdId) {
            loadChatMessages(cleanAdId)
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingChat = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر إرسال الرسالة"),
            )
          }
        }
    }
  }

  fun deleteAd(adId: String) {
    val state = _uiState.value
    val targetAd = (state.userAds + state.ads + state.selectedSellerAds).firstOrNull { it.id == adId }
    when {
      !state.isAuthenticated -> {
        _uiState.update { it.copy(actionFeedback = "يرجى تسجيل الدخول أولاً") }
        return
      }
      state.isDeletedAccount -> {
        _uiState.update { it.copy(actionFeedback = "تم حذف هذا الحساب نهائياً من قبل الإدارة") }
        return
      }
      adId.isBlank() -> {
        _uiState.update { it.copy(actionFeedback = "معرف الإعلان غير صالح") }
        return
      }
      targetAd != null && !state.canDeleteAd(targetAd) -> {
        _uiState.update { it.copy(actionFeedback = "لا تملك صلاحية حذف هذا الإعلان") }
        return
      }
    }
    viewModelScope.launch {
      repository
        .deleteAd(adId)
        .onSuccess {
          val wasPinned = adId in _uiState.value.pinnedAdIds
          val updatedPinned = _uiState.value.pinnedAdIds.filterNot { it == adId }
          val canPin = _uiState.value.canPinAdsToTop
          _uiState.update { state ->
            state.copy(
              ads = state.ads.filterNot { it.id == adId },
              userAds = state.userAds.filterNot { it.id == adId },
              selectedSellerAds = state.selectedSellerAds.filterNot { it.id == adId },
              pinnedAdIds = updatedPinned,
              actionFeedback = "تم حذف الإعلان",
            )
          }
          if (wasPinned && canPin) {
            runCatching { repository.savePinnedAdIds(updatedPinned) }
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(actionFeedback = mapFirebaseError(err, fallback = "تعذر حذف الإعلان"))
          }
        }
    }
  }

  fun sendContactMessage(senderName: String, contactInfo: String, message: String) {
    if (senderName.isBlank() || contactInfo.isBlank() || message.isBlank()) {
      _uiState.update { it.copy(actionFeedback = "يرجى تعبئة جميع الحقول") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSendingMessage = true, contactSendSuccess = false) }
      repository
        .sendContactMessage(senderName, contactInfo, message)
        .onSuccess {
          val wasAuthenticated = _uiState.value.isAuthenticated
          _uiState.update {
            it.copy(
              isSendingMessage = false,
              contactSendSuccess = true,
              actionFeedback = if (wasAuthenticated) null else "تم إرسال رسالتك بنجاح، سنتواصل معك قريباً",
            )
          }
          loadSupportMessages(silent = true)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingMessage = false,
              actionFeedback = mapFirebaseError(err, fallback = "تعذر إرسال الرسالة"),
            )
          }
        }
    }
  }

  fun loadSupportMessages(silent: Boolean = false) {
    if (!_uiState.value.isAuthenticated) return
    val isSupportStaff = _uiState.value.canManageSupportInbox
    viewModelScope.launch {
      if (!silent) {
        _uiState.update { it.copy(isLoadingSupportMessages = true, supportMessagesError = null) }
      }
      repository.fetchSupportMessages(isAdmin = isSupportStaff)
        .onSuccess { msgs ->
          _uiState.update {
            it.copy(
              supportMessages = msgs,
              isLoadingSupportMessages = false,
              supportMessagesError = null,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingSupportMessages = false,
              supportMessagesError = if (silent) it.supportMessagesError else (err.message ?: "تعذر تحميل رسائل الدعم"),
            )
          }
        }
    }
  }

  fun markSupportMessageRead(messageId: String) {
    markSupportMessagesRead(listOf(messageId))
  }

  fun markSupportMessagesRead(messageIds: List<String>) {
    if (!_uiState.value.canManageSupportInbox) return
    val targetIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    if (targetIds.isEmpty()) return
    val previouslyUnreadIds = _uiState.value.supportMessages
      .filter { it.id in targetIds && !it.isRead }
      .map { it.id }
      .toSet()
    if (previouslyUnreadIds.isEmpty()) return
    _uiState.update { state ->
      state.copy(
        supportMessages = state.supportMessages.map {
          if (it.id in previouslyUnreadIds) it.copy(isRead = true) else it
        }
      )
    }
    viewModelScope.launch {
      repository.markSupportMessagesRead(previouslyUnreadIds.toList())
        .onFailure { err ->
          _uiState.update { state ->
            state.copy(
              supportMessages = state.supportMessages.map {
                if (it.id in previouslyUnreadIds) it.copy(isRead = false) else it
              },
              actionFeedback = err.message ?: "تعذر تحديث حالة الرسائل",
            )
          }
        }
    }
  }

  fun markAllSupportMessagesRead() {
    if (!_uiState.value.canManageSupportInbox) return
    _uiState.update { state ->
      state.copy(supportMessages = state.supportMessages.map { it.copy(isRead = true) })
    }
    viewModelScope.launch {
      repository.markAllSupportMessagesRead()
        .onSuccess {
          _uiState.update { it.copy(actionFeedback = "تم تحديد جميع رسائل الدعم كمقروءة") }
        }
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر تحديث الرسائل") }
        }
    }
  }

  fun replySupportMessage(messageId: String, reply: String) {
    if (!_uiState.value.canManageSupportInbox || reply.isBlank()) return
    val cleanReply = reply.trim()
    viewModelScope.launch {
      repository.replySupportMessage(messageId, cleanReply)
        .onSuccess { repliedAtIso ->
          _uiState.update { state ->
            state.copy(
              supportMessages = state.supportMessages.map {
                if (it.id == messageId) it.copy(isRead = true, adminReply = cleanReply, repliedAt = repliedAtIso) else it
              },
              actionFeedback = "تم حفظ الرد وإعلام المستخدم",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر إرسال الرد") }
        }
    }
  }

  fun sendAdminSupportThreadReply(threadMessages: List<SupportMessageModel>, reply: String) {
    if (!_uiState.value.canManageSupportInbox || reply.isBlank() || threadMessages.isEmpty()) return
    val cleanReply = reply.trim()
    val targetMessage =
      threadMessages
        .filter { it.adminReply.isNullOrBlank() }
        .maxByOrNull { SupportChatCodec.parseInstantMillis(it.createdAt) }
        ?: threadMessages.maxByOrNull { SupportChatCodec.parseInstantMillis(it.createdAt) }
        ?: return
    val remainingUnreadIds = threadMessages.filter { !it.isRead && it.id != targetMessage.id }.map { it.id }

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingMessage = true) }
      repository.replySupportThreadMessage(targetMessage, cleanReply)
        .onSuccess { (encodedReply, repliedAtIso) ->
          if (remainingUnreadIds.isNotEmpty()) {
            repository.markSupportMessagesRead(remainingUnreadIds)
          }
          val markedSet = (remainingUnreadIds + targetMessage.id).toSet()
          _uiState.update { state ->
            state.copy(
              isSendingMessage = false,
              supportMessages = state.supportMessages.map { msg ->
                when {
                  msg.id == targetMessage.id -> msg.copy(
                    isRead = true,
                    adminReply = encodedReply,
                    repliedAt = repliedAtIso,
                  )
                  msg.id in markedSet -> msg.copy(isRead = true)
                  else -> msg
                }
              },
            )
          }
          loadSupportMessages(silent = true)
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingMessage = false,
              actionFeedback = err.message ?: "تعذر إرسال الرد",
            )
          }
        }
    }
  }

  fun deleteSupportMessage(messageId: String) {
    if (!_uiState.value.canManageSupportInbox) return
    viewModelScope.launch {
      repository.deleteSupportMessage(messageId)
        .onSuccess {
          _uiState.update { state ->
            state.copy(
              supportMessages = state.supportMessages.filterNot { it.id == messageId },
              actionFeedback = "تم حذف رسالة الدعم",
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(actionFeedback = err.message ?: "تعذر حذف الرسالة") }
        }
    }
  }

  fun consumePublishSuccess() {
    _uiState.update { it.copy(adPublishSuccess = false) }
  }

  fun consumeContactSuccess() {
    _uiState.update { it.copy(contactSendSuccess = false) }
  }

  fun clearActionFeedback() {
    _uiState.update { it.copy(actionFeedback = null) }
  }

  fun clearAuthMessage() {
    _uiState.update { it.copy(authMessage = null) }
  }

  private fun mapFirebaseError(error: Throwable?, fallback: String): String {
    if (error == null) return fallback
    if (error is FirebaseNetworkException) {
      return "تعذر الاتصال بالشبكة. تحقق من اتصال الإنترنت وحاول مجدداً."
    }
    if (error is FirebaseAuthException) {
      return when (error.errorCode) {
        "ERROR_EMAIL_ALREADY_IN_USE" ->
          "هذا البريد الإلكتروني مسجل مسبقاً. يمكنك تسجيل الدخول أو استعادة كلمة المرور."
        "ERROR_INVALID_EMAIL" ->
          "صيغة البريد الإلكتروني غير صحيحة؛ أدخل بريداً صالحاً."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
          "البريد الإلكتروني أو كلمة المرور غير صحيحة."
        "ERROR_USER_NOT_FOUND" ->
          "لا يوجد حساب مسجل بهذا البريد الإلكتروني."
        "ERROR_USER_DISABLED" ->
          "تم تعطيل هذا الحساب؛ يرجى التواصل مع إدارة المتجر."
        "ERROR_WEAK_PASSWORD" ->
          "كلمة المرور ضعيفة جداً؛ استخدم 6 أحرف على الأقل."
        "ERROR_TOO_MANY_REQUESTS" ->
          "تم إرسال طلبات كثيرة خلال وقت قصير. انتظر قليلاً ثم أعد المحاولة."
        "ERROR_REQUIRES_RECENT_LOGIN" ->
          "لأسباب أمنية، يرجى تسجيل الخروج وإعادة تسجيل الدخول ثم تغيير كلمة المرور."
        "ERROR_OPERATION_NOT_ALLOWED" ->
          "طريقة المصادقة هذه غير مفعلة حالياً في Firebase Console للمشروع."
        "ERROR_NETWORK_REQUEST_FAILED" ->
          "انقطع الاتصال بالشبكة؛ تحقق من الإنترنت وحاول مرة أخرى."
        else -> error.localizedMessage ?: fallback
      }
    }
    if (error is SupabaseHttpException) {
      val codeLabel = error.errorCode?.let { " ($it)" }.orEmpty()
      val lowerDetail = error.detail.lowercase()
      return when {
        error.httpCode == 401 || error.httpCode == 403 || error.errorCode == "42501" || "permission denied" in lowerDetail ->
          "رفضت قاعدة البيانات الصلاحية (HTTP ${error.httpCode}$codeLabel): ${error.detail}. تحقق من تطبيق ترحيل الصلاحيات وحساب الإدارة."
        else -> error.message ?: fallback
      }
    }
    val raw = error.localizedMessage ?: return fallback
    val lower = raw.lowercase()
    return when {
      "network error" in lower || "unable to resolve host" in lower ->
        "تعذر الاتصال بالشبكة. تحقق من اتصال الإنترنت وحاول مجدداً."
      "too-many-requests" in lower ->
        "تم إرسال طلبات كثيرة خلال وقت قصير. انتظر قليلاً ثم أعد المحاولة."
      "http 401" in lower || "http 403" in lower || "permission denied" in lower || "42501" in lower ->
        "رفضت قاعدة البيانات الصلاحية: $raw"
      else -> raw
    }
  }
}


