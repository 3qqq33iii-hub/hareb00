package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.components.HintSearchBar
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.TopAdsSpaceBanner
import com.example.ui.components.TrimFrameMarginsTransformation
import com.example.data.model.AppClickEventType
import com.example.data.model.AppDisplaySettings
import com.example.data.model.AdModel
import com.example.data.model.BannerModel
import com.example.data.model.CategoryFrameSetting
import com.example.data.model.CategoryIconModel
import com.example.data.model.StoreCategory
import com.example.data.model.normalizeExternalAdUrl
import com.example.data.model.resolveCategoryFrameSetting
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.FooterOliveTint
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.HeroHeaderLight
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SandGoldBackground
import com.example.ui.theme.ShareCircleGray
import com.example.ui.theme.SkyBlueBorder
import com.example.ui.theme.SliderGray
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
  uiState: StoreUiState,
  onSelectCategory: (StoreCategory) -> Unit,
  onRefresh: () -> Unit,
  onCreateAdClick: () -> Unit,
  onChatClick: (AdModel) -> Unit,
  onSellerClick: (String, String) -> Unit,
  unreadChatCounts: Map<String, Int>,
  isAuthenticated: Boolean,
  onLoginClick: () -> Unit,
  onEditAd: (AdModel) -> Unit = {},
  onDeleteAd: (String) -> Unit = {},
  isAdmin: Boolean = false,
  pinnedAdIds: List<String> = emptyList(),
  onTogglePinAd: (AdModel) -> Unit = {},
  onTrackClick: (AppClickEventType, String?) -> Unit = { _, _ -> },
  scrollToTopTrigger: Int = 0,
  listState: LazyListState = rememberLazyListState(),
  notificationBellCount: Int = unreadChatCounts.values.sum(),
  isDeviceNotificationsEnabled: Boolean = true,
  isNotificationBellEnabled: Boolean = true,
  onNotificationBellClick: () -> Unit = {},
  searchQuery: String = "",
  onSearchQueryChange: ((String) -> Unit)? = null,
  onOpen3DGallery: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var activeFooterDialog by remember { mutableStateOf<FooterDialogType?>(null) }
  var selectedAd by remember { mutableStateOf<AdModel?>(null) }
  var pendingDeleteAd by remember { mutableStateOf<AdModel?>(null) }
  var showDemoChatNotice by remember { mutableStateOf(false) }
  var localSearchQuery by remember { mutableStateOf(searchQuery) }
  val activeSearchQuery = if (onSearchQueryChange != null) searchQuery else localSearchQuery
  val updateSearchQuery: (String) -> Unit = { query ->
    if (onSearchQueryChange != null) {
      onSearchQueryChange(query)
    } else {
      localSearchQuery = query
    }
  }
  val searchFieldsSelector: (AdModel) -> List<String> = remember {
    { ad ->
      listOfNotNull(
        ad.title,
        ad.category,
        ad.description?.takeIf { it.isNotBlank() },
      )
    }
  }

  val adRows = remember(uiState.ads) { uiState.ads.chunked(2) }

  val activeTopAds = remember(uiState.banners) {
    uiState.banners.filter { it.isActive }.sortedBy { it.sortOrder }
  }
  val showTopAdsSpace = uiState.topAdsVisible && activeTopAds.isNotEmpty()
  LaunchedEffect(showTopAdsSpace) {
    if (showTopAdsSpace && listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) {
      listState.scrollToItem(0)
    }
  }
  LaunchedEffect(scrollToTopTrigger) {
    if (scrollToTopTrigger > 0 && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
      if (listState.firstVisibleItemIndex > 12) {
        listState.scrollToItem(12)
      }
      listState.animateScrollToItem(0)
    }
  }

  Column(
    modifier = modifier.fillMaxSize().background(SandGoldBackground),
  ) {
    // 1 & 2. Pinned Unified Top Header + Marquee Welcome Bar fixed while browsing/scrolling ads
    Surface(
      color = Color.Transparent,
      shadowElevation = 4.dp,
      modifier = Modifier.fillMaxWidth().testTag("pinned_header_container"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        TopHeaderSection(
          displaySettings = uiState.appDisplaySettings,
          isAuthenticated = isAuthenticated,
          notificationBellCount = notificationBellCount,
          isDeviceNotificationsEnabled = isDeviceNotificationsEnabled,
          isNotificationBellEnabled = isNotificationBellEnabled,
          onNotificationBellClick = onNotificationBellClick,
          onLoginClick = onLoginClick,
          onShopNowClick = {
            coroutineScope.launch {
              listState.animateScrollToItem(if (showTopAdsSpace || uiState.smartBrowse3dEnabled) 2 else 1)
            }
          },
        )
        MarqueeWelcomeBar(uiState.appDisplaySettings)
      }
    }

    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth().testTag("home_screen_list"),
    ) {
      // 3. Featured Top Ads Space (shown only when admin enables visibility and at least one active card exists)
      if (showTopAdsSpace) {
        item(key = "featured_slider") {
          Spacer(modifier = Modifier.height(16.dp))
          FeaturedSliderSection(
            banners = activeTopAds,
            onBannerClick = { banner ->
              onTrackClick(AppClickEventType.BANNER_CLICK, banner.id)
              val normalizedLink = normalizeExternalAdUrl(banner.linkUrl)
              if (normalizedLink != null) {
                runCatching {
                  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizedLink)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  }
                  context.startActivity(intent)
                }.onFailure {
                  Toast.makeText(context, "تعذر فتح الرابط: $normalizedLink", Toast.LENGTH_SHORT).show()
                }
              }
            },
            onLinkOpenError = { errMsg ->
              android.widget.Toast.makeText(context, errMsg, android.widget.Toast.LENGTH_SHORT).show()
            },
          )
          if (uiState.smartBrowse3dEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Browse3dFrameButton(onClick = onOpen3DGallery)
          }
        }
      } else if (uiState.smartBrowse3dEnabled) {
        item(key = "browse_3d_button") {
          Spacer(modifier = Modifier.height(12.dp))
          Browse3dFrameButton(onClick = onOpen3DGallery)
        }
      }

    // 4. Categories Section ("الأقسام")
    item(key = "categories_section") {
      Spacer(modifier = Modifier.height(14.dp))
      CategoriesSection(
        selectedCategory = uiState.selectedCategory,
        frameSettings = uiState.categoryFrameSettings,
        categoryIcons = uiState.categoryIcons,
        onSelectCategory = { cat ->
          onTrackClick(AppClickEventType.CATEGORY_CLICK, cat.name)
          onSelectCategory(cat)
        },
      )
      CreateAdFrameButton(onClick = {
        onTrackClick(AppClickEventType.CREATE_AD_CLICK, null)
        onCreateAdClick()
      })
    }

    // 5. HintSearchBar on the right (RTL start), Latest Ads Framed Title beside it, Refresh button on the left (RTL end)
    item(key = "latest_ads_header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
      ) {
        HintSearchBar(
          query = activeSearchQuery,
          onQueryChange = updateSearchQuery,
          allItems = uiState.ads,
          itemTitle = { ad -> ad.title },
          itemSubtitle = { ad -> ad.category },
          fieldsSelector = searchFieldsSelector,
          onResultClick = { ad ->
            onTrackClick(AppClickEventType.AD_OPEN, ad.id)
            selectedAd = ad
          },
          placeholder = "ابحث...",
          modifier = Modifier.weight(1.08f),
        )
        LatestAdsCategoryFrame(
          label = "${stringResource(R.string.latest_ads_prefix)} (${uiState.selectedCategory.title})",
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.padding(top = 6.dp).size(48.dp).testTag("refresh_ads_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = "تحديث الإعلانات",
            tint = DarkPetrolGreen,
          )
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
    }

    // Loading / Error / Empty / Ads Grid
    if (uiState.isLoadingAds && uiState.ads.isEmpty()) {
      item(key = "ads_loading") {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = DarkPetrolGreen)
        }
      }
    } else if (uiState.adsErrorMessage != null && uiState.ads.isEmpty()) {
      item(key = "ads_error") {
        StatusNoticeCard(
          message = uiState.adsErrorMessage,
          actionLabel = "إعادة المحاولة",
          onAction = onRefresh,
        )
      }
    } else if (uiState.ads.isEmpty()) {
      item(key = "ads_empty") {
        val emptyMsg = "لا توجد إعلانات في قسم ${uiState.selectedCategory.title} حالياً"
        StatusNoticeCard(message = emptyMsg, actionLabel = "تحديث", onAction = onRefresh)
      }
    } else {
      items(items = adRows, key = { row -> row.joinToString("-") { it.id } }) { rowAds ->
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AdItemCard(
            ad = rowAds[0],
            displaySettings = uiState.appDisplaySettings,
            isSellerVerified = uiState.verifiedUserIds.contains(rowAds[0].userId) ||
              (rowAds[0].profileId.isNotBlank() && uiState.verifiedUserIds.contains(rowAds[0].profileId)),
            isPinned = rowAds[0].id in pinnedAdIds,
            isAdmin = isAdmin,
            onTogglePinClick = { onTogglePinAd(rowAds[0]) },
            onShareClick = {
              onTrackClick(AppClickEventType.AD_SHARE, rowAds[0].id)
              shareAd(context, rowAds[0])
            },
            onCardClick = {
              onTrackClick(AppClickEventType.AD_OPEN, rowAds[0].id)
              selectedAd = rowAds[0]
            },
            onSellerClick = {
              onTrackClick(AppClickEventType.SELLER_OPEN, rowAds[0].userId)
              onSellerClick(rowAds[0].userId, rowAds[0].sellerName)
            },
            onWhatsAppClick = {
              onTrackClick(AppClickEventType.AD_WHATSAPP, rowAds[0].id)
              openWhatsApp(context, rowAds[0])
            },
            onChatClick = {
              onTrackClick(AppClickEventType.AD_CHAT, rowAds[0].id)
              if (rowAds[0].id.startsWith("demo_")) {
                showDemoChatNotice = true
              } else {
                onChatClick(rowAds[0])
              }
            },
            unreadCount = unreadChatCounts[rowAds[0].id] ?: 0,
            modifier = Modifier.weight(1f),
          )
          if (rowAds.size > 1) {
            AdItemCard(
              ad = rowAds[1],
              displaySettings = uiState.appDisplaySettings,
              isSellerVerified = uiState.verifiedUserIds.contains(rowAds[1].userId) ||
                (rowAds[1].profileId.isNotBlank() && uiState.verifiedUserIds.contains(rowAds[1].profileId)),
              isPinned = rowAds[1].id in pinnedAdIds,
              isAdmin = isAdmin,
              onTogglePinClick = { onTogglePinAd(rowAds[1]) },
              onShareClick = {
                onTrackClick(AppClickEventType.AD_SHARE, rowAds[1].id)
                shareAd(context, rowAds[1])
              },
              onCardClick = {
                onTrackClick(AppClickEventType.AD_OPEN, rowAds[1].id)
                selectedAd = rowAds[1]
              },
              onSellerClick = {
                onTrackClick(AppClickEventType.SELLER_OPEN, rowAds[1].userId)
                onSellerClick(rowAds[1].userId, rowAds[1].sellerName)
              },
              onWhatsAppClick = {
                onTrackClick(AppClickEventType.AD_WHATSAPP, rowAds[1].id)
                openWhatsApp(context, rowAds[1])
              },
              onChatClick = {
                onTrackClick(AppClickEventType.AD_CHAT, rowAds[1].id)
                if (rowAds[1].id.startsWith("demo_")) {
                  showDemoChatNotice = true
                } else {
                  onChatClick(rowAds[1])
                }
              },
              unreadCount = unreadChatCounts[rowAds[1].id] ?: 0,
              modifier = Modifier.weight(1f),
            )
          } else {
            Spacer(modifier = Modifier.weight(1f))
          }
        }
      }
    }

    // 6. Footer ("Matjar Harib" + links + copyright)
      item(key = "footer_section") {
        Spacer(modifier = Modifier.height(24.dp))
        StoreFooterSection(onOpenDialog = { activeFooterDialog = it })
      }
    }
  }

  activeFooterDialog?.let { dialogType ->
    FooterInfoDialog(type = dialogType, onDismiss = { activeFooterDialog = null })
  }
  selectedAd?.let { staleAd ->
    val ad = (uiState.ads + uiState.userAds + uiState.selectedSellerAds)
      .firstOrNull { it.id == staleAd.id } ?: staleAd
    val isDemoAd = ad.id.startsWith("demo_")
    val isOwner = !isDemoAd &&
      isAuthenticated &&
      !uiState.isDeletedAccount &&
      ad.isOwnedBy(uiState.currentUserId ?: uiState.currentUser?.resolvedUid, uiState.currentProfileId)
    val canDeleteAsStaff = !isDemoAd && isAuthenticated && uiState.canDeleteAnyAd
    val canDelete = isOwner || canDeleteAsStaff
    val sellerVerified = uiState.verifiedUserIds.contains(ad.userId) ||
      (ad.profileId.isNotBlank() && uiState.verifiedUserIds.contains(ad.profileId))
    AdDetailsDialog(
      ad = ad,
      isSellerVerified = sellerVerified,
      isOwner = isOwner,
      canDelete = canDelete,
      isAdmin = isAdmin,
      isPinned = ad.id in pinnedAdIds,
      onTogglePinClick = { onTogglePinAd(ad) },
      onDismiss = { selectedAd = null },
      onWhatsAppClick = {
        onTrackClick(AppClickEventType.AD_WHATSAPP, ad.id)
        openWhatsApp(context, ad)
      },
      onChatClick = {
        onTrackClick(AppClickEventType.AD_CHAT, ad.id)
        selectedAd = null
        if (isDemoAd) {
          showDemoChatNotice = true
        } else {
          onChatClick(ad)
        }
      },
      onEditClick = {
        selectedAd = null
        onEditAd(ad)
      },
      onDeleteClick = { pendingDeleteAd = ad },
    )
  }

  if (showDemoChatNotice) {
    AlertDialog(
      onDismissRequest = { showDemoChatNotice = false },
      containerColor = CreamGoldSelected,
      title = {
        Text(
          text = "إعلان تجريبي",
          color = DarkPetrolGreen,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text = "هذا إعلان تجريبي للعرض فقط",
          color = DarkTextOnGold,
        )
      },
      confirmButton = {
        Button(
          onClick = { showDemoChatNotice = false },
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
          modifier = Modifier.testTag("demo_chat_notice_ok_button"),
        ) {
          Text("حسناً", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      },
    )
  }

  pendingDeleteAd?.let { ad ->
    val isOwnAd = uiState.isAdOwner(ad)
    val confirmMessage = if (!isOwnAd && uiState.canDeleteAnyAd) {
      "هل أنت متأكد من حذف إعلان \"${ad.title}\" للمعلن \"${ad.sellerName}\" بصلاحية الإدارة؟"
    } else {
      "هل أنت متأكد من رغبتك في حذف إعلان \"${ad.title}\"؟"
    }
    AlertDialog(
      onDismissRequest = { pendingDeleteAd = null },
      containerColor = CreamGoldSelected,
      title = { Text("حذف الإعلان", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = confirmMessage,
          color = DarkTextOnGold,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteAd(ad.id)
            pendingDeleteAd = null
            selectedAd = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
        ) {
          Text("حذف", color = WhiteText)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteAd = null }) {
          Text("إلغاء", color = DarkPetrolGreen)
        }
      },
    )
  }
}

@Composable
private fun TopHeaderSection(
  displaySettings: AppDisplaySettings,
  isAuthenticated: Boolean,
  notificationBellCount: Int,
  isDeviceNotificationsEnabled: Boolean,
  isNotificationBellEnabled: Boolean,
  onNotificationBellClick: () -> Unit,
  onLoginClick: () -> Unit,
  onShopNowClick: () -> Unit,
) {
  val hasHeaderImage = !displaySettings.headerBackgroundImageUrl.isNullOrBlank()
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .background(parseDisplayColor(displaySettings.headerBackgroundColor, HeroHeaderLight))
      .clipToBounds()
  ) {
    if (hasHeaderImage) {
      AsyncImage(
        model = displaySettings.headerBackgroundImageUrl,
        contentDescription = "خلفية الترويسة",
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
    }
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding(),
    ) {
      if (!isAuthenticated) {
        TopLoginButton(onClick = onLoginClick)
      }
      Box(modifier = Modifier.fillMaxWidth()) {
        TopHeroBannerSection(
          hasCustomHeaderImage = hasHeaderImage,
          onShopNowClick = onShopNowClick,
        )
        NotificationBellButton(
          unreadCount = notificationBellCount,
          deviceNotificationsEnabled = isDeviceNotificationsEnabled,
          bellEnabled = isNotificationBellEnabled,
          onClick = onNotificationBellClick,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 14.dp, end = 18.dp),
        )
      }
    }
  }
}

@Composable
private fun TopLoginButton(onClick: () -> Unit) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      onClick = onClick,
      shape = RoundedCornerShape(50),
      color = Color(0xFFFFB300),
      border = BorderStroke(3.dp, Color(0xFFE87500)),
      shadowElevation = 8.dp,
      modifier = Modifier
        .fillMaxWidth()
        .height(58.dp)
        .testTag("top_login_button"),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color(0xFFFFF176),
                Color(0xFFFFD600),
                Color(0xFFFFA000),
              )
            )
          ),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 5.dp)
            .fillMaxWidth(0.72f)
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.62f))
        )
        Text(
          text = "تسجيل الدخول",
          color = Color(0xFF5D2B00),
          fontSize = 19.sp,
          fontWeight = FontWeight.ExtraBold,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun TopHeroBannerSection(
  hasCustomHeaderImage: Boolean,
  onShopNowClick: () -> Unit,
) {
  if (hasCustomHeaderImage) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(156.dp)
        .clickable(onClick = onShopNowClick)
        .testTag("top_hero_banner"),
    )
    return
  }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp)
  ) {
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = Color.Transparent,
      shadowElevation = 6.dp,
      modifier = Modifier.fillMaxWidth().height(136.dp).testTag("top_hero_banner"),
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        // Tech electronics illustrative backdrop when no custom header image is set
        Canvas(modifier = Modifier.fillMaxSize()) {
          // Base gradient
          drawRect(
            brush =
              Brush.linearGradient(
                colors = listOf(Color(0xFF283747), Color(0xFF1B2631), Color(0xFF4A6274)),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
              )
          )

          // Right side light studio desk accent (in RTL right = start, left = end)
          drawRect(
            brush =
              Brush.linearGradient(
                colors = listOf(Color(0xFFD5D8DC), Color(0xFFABB2B9)),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.42f, size.height),
              ),
            size = Size(size.width * 0.34f, size.height),
          )

          // Camera silhouette on the left/studio edge
          val camLeft = size.width * 0.06f
          val camTop = size.height * 0.42f
          drawRoundRect(
            color = Color(0xFF212F3D),
            topLeft = Offset(camLeft, camTop),
            size = Size(size.width * 0.14f, size.height * 0.46f),
            cornerRadius = CornerRadius(10f, 10f),
          )
          drawCircle(
            color = Color(0xFF566573),
            radius = size.height * 0.15f,
            center = Offset(camLeft + size.width * 0.07f, camTop + size.height * 0.24f),
          )
          drawCircle(
            color = Color(0xFF17202A),
            radius = size.height * 0.09f,
            center = Offset(camLeft + size.width * 0.07f, camTop + size.height * 0.24f),
          )

          // Powerbank silhouette next to camera
          drawRoundRect(
            color = Color(0xFF34495E),
            topLeft = Offset(size.width * 0.22f, size.height * 0.56f),
            size = Size(size.width * 0.08f, size.height * 0.36f),
            cornerRadius = CornerRadius(8f, 8f),
          )

          // Dark curved overlay across upper-center/right
          val wavePath =
            Path().apply {
              moveTo(size.width * 0.25f, 0f)
              lineTo(size.width, 0f)
              lineTo(size.width, size.height * 0.68f)
              cubicTo(
                size.width * 0.78f,
                size.height * 0.92f,
                size.width * 0.46f,
                size.height * 0.85f,
                size.width * 0.25f,
                0f,
              )
              close()
            }
          drawPath(
            path = wavePath,
            brush =
              Brush.linearGradient(
                colors = listOf(Color(0xE614222D), Color(0xD91E3545)),
                start = Offset(size.width * 0.3f, 0f),
                end = Offset(size.width, size.height),
              ),
          )

          // Laptop & Headphones subtle tech silhouettes on right side
          drawRoundRect(
            color = Color(0xFF5D6D7E).copy(alpha = 0.45f),
            topLeft = Offset(size.width * 0.72f, size.height * 0.42f),
            size = Size(size.width * 0.24f, size.height * 0.52f),
            cornerRadius = CornerRadius(12f, 12f),
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            radius = size.height * 0.14f,
            center = Offset(size.width * 0.78f, size.height * 0.76f),
            style = Stroke(width = 4f),
          )
        }

        // Banner texts and CTA button
        Column(
          modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = stringResource(R.string.hero_subtitle),
              color = WhiteText,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.hero_caption),
              color = WhiteText.copy(alpha = 0.92f),
              fontSize = 10.sp,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(50))
                  .background(Color(0xCC101A24))
                  .border(1.dp, WhiteText.copy(alpha = 0.75f), RoundedCornerShape(50))
                  .clickable(onClick = onShopNowClick)
                  .padding(horizontal = 16.dp, vertical = 4.dp)
                  .testTag("hero_shop_now_button")
            ) {
              Text(
                text = stringResource(R.string.hero_cta),
                color = WhiteText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Text(
            text = stringResource(R.string.hero_title),
            color = HeroGoldTitle,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            style =
              TextStyle(
                shadow =
                  Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(2f, 3f),
                    blurRadius = 6f,
                  )
              ),
          )
        }
      }
    }
  }
}

@Composable
private fun FeaturedSliderSection(
  banners: List<BannerModel>,
  onBannerClick: ((BannerModel) -> Unit)? = null,
  onLinkOpenError: (String) -> Unit = {},
) {
  TopAdsSpaceBanner(
    banners = banners,
    modifier = Modifier.padding(horizontal = 16.dp),
    onBannerClick = onBannerClick,
    onLinkOpenError = onLinkOpenError,
  )
}

internal fun parseDisplayColor(value: String, fallback: Color): Color =
  runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(fallback)

@Composable
private fun MarqueeWelcomeBar(settings: AppDisplaySettings) {
  val borderWidth = settings.marqueeBorderWidth.coerceIn(0f, 12f)
  val fontSizeSp = settings.marqueeFontSize.coerceIn(8f, 48f)
  val speedDpPerSec = settings.marqueeSpeed.coerceIn(20f, 180f)
  val density = LocalDensity.current
  val speedPxPerSec = with(density) { speedDpPerSec.dp.toPx() }
  val marqueeText = settings.marqueeText.ifBlank { stringResource(R.string.home_marquee_text) }
  var textWidthPx by remember(marqueeText, fontSizeSp) { mutableIntStateOf(0) }
  var offsetPx by remember(marqueeText, fontSizeSp) { mutableFloatStateOf(0f) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 38.dp)
      .background(parseDisplayColor(settings.marqueeBackgroundColor, DarkPetrolGreen))
      .then(
        if (borderWidth > 0f) {
          Modifier.border(
            borderWidth.dp,
            parseDisplayColor(settings.marqueeBorderColor, HeroGoldTitle),
          )
        } else {
          Modifier
        }
      )
      .clipToBounds()
      .padding(vertical = 4.dp)
      .testTag("marquee_welcome_bar"),
    contentAlignment = Alignment.CenterStart,
  ) {
    val containerWidthPx = with(density) { maxWidth.roundToPx() }
    LaunchedEffect(marqueeText, fontSizeSp, speedPxPerSec, containerWidthPx) {
      var lastNanos = 0L
      while (true) {
        withFrameNanos { frameNanos ->
          val currentTextWidth = textWidthPx
          if (lastNanos != 0L && containerWidthPx > 0 && currentTextWidth > 0) {
            val dtSeconds = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            val totalDistance = (containerWidthPx + currentTextWidth).toFloat()
            offsetPx = (offsetPx + speedPxPerSec * dtSeconds) % totalDistance
          }
          lastNanos = frameNanos
        }
      }
    }

    Layout(
      content = {
        Text(
          text = marqueeText,
          color = parseDisplayColor(settings.marqueeTextColor, WhiteText),
          fontSize = fontSizeSp.sp,
          maxLines = 1,
          softWrap = false,
          modifier = Modifier.onSizeChanged { textWidthPx = it.width },
        )
      }
    ) { measurables, constraints ->
      val childConstraints = Constraints(
        minWidth = 0,
        maxWidth = Constraints.Infinity,
        minHeight = 0,
        maxHeight = Constraints.Infinity,
      )
      val placeable = measurables.first().measure(childConstraints)
      val layoutWidth = constraints.maxWidth
      val layoutHeight = maxOf(constraints.minHeight, placeable.height)
      val x = (-placeable.width + offsetPx).roundToInt()
      val y = (layoutHeight - placeable.height) / 2
      layout(layoutWidth, layoutHeight) {
        placeable.place(x = x, y = y)
      }
    }
  }
}

@Composable
private fun CategoriesSection(
  selectedCategory: StoreCategory,
  frameSettings: List<CategoryFrameSetting>,
  categoryIcons: List<CategoryIconModel>,
  onSelectCategory: (StoreCategory) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.categories_title),
      color = DarkTextOnGold,
      fontSize = 18.sp,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 16.dp).testTag("categories_header"),
    )
    Spacer(modifier = Modifier.height(10.dp))
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("categories_row"),
    ) {
      items(StoreCategory.entries, key = { it.name }) { category ->
        val categoryFrameSetting = remember(frameSettings, category) {
          resolveCategoryFrameSetting(category, frameSettings)
        }
        val iconModel = remember(categoryIcons, category) {
          categoryIcons.firstOrNull { it.categoryKey == category.name }
        }
        CategoryCard(
          category = category,
          iconEmoji = categoryEmoji(category),
          iconUrl = iconModel?.imageUrl,
          isSelected = category == selectedCategory,
          frameSetting = categoryFrameSetting,
          onClick = { onSelectCategory(category) },
        )
      }
    }
  }
}

@Composable
private fun CategoryCard(
  category: StoreCategory,
  iconEmoji: String,
  iconUrl: String?,
  isSelected: Boolean,
  frameSetting: CategoryFrameSetting?,
  onClick: () -> Unit,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val frameWidth = frameSetting?.frameWidthDp ?: 174
  val frameHeight = frameSetting?.frameHeightDp ?: 136
  val frameImageRequest = remember(frameSetting?.imageUrl, context) {
    frameSetting?.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
      ImageRequest.Builder(context)
        .data(url)
        .allowHardware(false)
        .transformations(TrimFrameMarginsTransformation)
        .build()
    }
  }
  val titleColor = remember(frameSetting?.textColor) {
    runCatching { Color(android.graphics.Color.parseColor(frameSetting?.textColor ?: "#2E3A45")) }
      .getOrDefault(DarkTextOnGold)
  }
  val titleSize = (frameSetting?.textSizeSp ?: 14).sp
  val titleShadow = remember(frameSetting?.textShadowColor, frameSetting?.textShadowSize, density) {
    buildCategoryTitleShadow(
      shadowColorHex = frameSetting?.textShadowColor ?: "#000000",
      shadowSizeDp = frameSetting?.textShadowSize ?: 4f,
      density = density,
    )
  }
  val iconSizeDp = if (frameHeight < 105) 32.dp else if (frameHeight < 125) 40.dp else 46.dp
  val emojiSizeSp = if (frameHeight < 105) 28f else if (frameHeight < 125) 34f else 40f
  val cleanIconUrl = iconUrl?.takeIf { it.isNotBlank() && it != "null" }

  Box(
    modifier = Modifier
      .width(frameWidth.dp)
      .height(frameHeight.dp)
      .clipToBounds()
      .clickable(onClick = onClick)
      .testTag("category_card_${category.name}"),
    contentAlignment = Alignment.Center,
  ) {
    var frameLoadFailed by remember(frameSetting?.imageUrl) { mutableStateOf(false) }
    if (frameImageRequest != null && !frameLoadFailed) {
      AsyncImage(
        model = frameImageRequest,
        contentDescription = "إطار ${category.title}",
        contentScale = ContentScale.FillBounds,
        onError = { frameLoadFailed = true },
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Image(
        painter = painterResource(id = R.drawable.category_frame),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize(),
      )
    }
    Column(
      modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      var iconLoadFailed by remember(cleanIconUrl) { mutableStateOf(false) }
      val localIconRes = remember(category) { categoryIconRes(category) }
      if (cleanIconUrl != null && !iconLoadFailed) {
        AsyncImage(
          model = cleanIconUrl,
          contentDescription = category.title,
          contentScale = ContentScale.Fit,
          onError = { iconLoadFailed = true },
          modifier = Modifier.size(iconSizeDp).testTag("category_icon_${category.name}"),
        )
      } else if (localIconRes != null) {
        Image(
          painter = painterResource(id = localIconRes),
          contentDescription = category.title,
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(iconSizeDp).testTag("category_icon_${category.name}"),
        )
      } else {
        Text(
          text = iconEmoji,
          fontSize = emojiSizeSp.sp,
          lineHeight = (emojiSizeSp + 4f).sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("category_icon_${category.name}"),
        )
      }
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = category.title,
        color = titleColor,
        fontSize = titleSize,
        lineHeight = (titleSize.value + 4f).sp,
        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        softWrap = true,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(shadow = titleShadow),
      )
    }
  }
}

@Composable
internal fun AdItemCard(
  ad: AdModel,
  displaySettings: AppDisplaySettings = AppDisplaySettings(),
  isSellerVerified: Boolean = false,
  isPinned: Boolean = false,
  isAdmin: Boolean = false,
  onTogglePinClick: () -> Unit = {},
  onShareClick: () -> Unit,
  onWhatsAppClick: () -> Unit,
  onChatClick: () -> Unit,
  onCardClick: () -> Unit,
  onSellerClick: () -> Unit,
  unreadCount: Int,
  modifier: Modifier = Modifier,
) {
  val cardBgColor = parseDisplayColor(displaySettings.adCardBackgroundColor, DarkPetrolGreen)
  val outerBorderColor = parseDisplayColor(displaySettings.adCardBorderColor, Color(0xFF39FF14))
  val innerBorderColor = parseDisplayColor(displaySettings.adCardInnerBorderColor, Color(0xFF00E5FF))
  val outerBorderWidth = if (displaySettings.adCardBorderEnabled) displaySettings.adCardBorderWidth.coerceIn(0f, 12f) else 0f
  val innerBorderWidth = if (displaySettings.adCardDoubleBorderEnabled) displaySettings.adCardInnerBorderWidth.coerceIn(0f, 12f) else 0f
  val isLightCard = cardBgColor.luminance() > 0.55f
  val primaryTextColor = if (isLightCard) DarkPetrolGreen else WhiteText
  val sellerChipColor = if (isLightCard) DarkPetrolGreen.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
  val priceTextColor = if (isLightCard) Color(0xFF0B6E4F) else WhatsAppGreen
  val outerShape = RoundedCornerShape(16.dp)
  val innerShape = RoundedCornerShape(13.dp)

  Column(
    modifier = modifier
      .shadow(4.dp, outerShape)
      .clip(outerShape)
      .background(cardBgColor)
      .then(
        if (outerBorderWidth > 0f) {
          Modifier.border(outerBorderWidth.dp, outerBorderColor, outerShape)
            .padding(outerBorderWidth.dp)
        } else {
          Modifier
        }
      )
      .then(
        if (innerBorderWidth > 0f) {
          Modifier.padding(3.dp)
            .clip(innerShape)
            .border(innerBorderWidth.dp, innerBorderColor, innerShape)
            .padding((innerBorderWidth + 6f).dp)
        } else {
          Modifier.padding(8.dp)
        }
      )
      .clickable(onClick = onCardClick)
      .testTag("ad_card_${ad.id}"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Surface(
      onClick = onSellerClick,
      shape = RoundedCornerShape(8.dp),
      color = sellerChipColor,
      border = BorderStroke(1.dp, HeroGoldTitle.copy(alpha = 0.85f)),
      modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("seller_name_${ad.id}"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Text(
          text = ad.sellerName, color = primaryTextColor, fontSize = 13.sp,
          fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
        )
        if (isSellerVerified) {
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = "شارة التوثيق الزرقاء",
            tint = Color(0xFF64B5F6),
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
    Box(
      modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(PureWhite)
    ) {
      if (ad.gallery.isNotEmpty()) {
        AsyncImage(model = ad.gallery.first(), contentDescription = ad.title,
          contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      } else {
        Icon(Icons.Filled.Image, contentDescription = ad.title, tint = SliderGray,
          modifier = Modifier.size(48.dp).align(Alignment.Center))
      }
      Box(
        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp)
          .clip(CircleShape).background(ShareCircleGray).clickable(onClick = onShareClick)
          .testTag("share_ad_button_${ad.id}"),
        contentAlignment = Alignment.Center
      ) {
        Icon(Icons.Filled.Share, contentDescription = "مشاركة الإعلان", tint = WhiteText, modifier = Modifier.size(18.dp))
      }
      if (ad.id.startsWith("demo_")) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(0xE6D97706),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .testTag("demo_badge_${ad.id}"),
        ) {
          Text(
            text = "(تجريبي)",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
      if (isPinned) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = HeroGoldTitle,
          border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.7f)),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(6.dp)
            .testTag("pinned_badge_${ad.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.PushPin,
              contentDescription = "إعلان مثبت في الأعلى",
              tint = DarkPetrolGreen,
              modifier = Modifier.size(11.dp),
            )
            Text(
              text = "مثبّت",
              color = DarkPetrolGreen,
              fontSize = 10.sp,
              fontWeight = FontWeight.ExtraBold,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
      if (ad.gallery.size > 1) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color.Black.copy(alpha = 0.68f),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .testTag("photo_count_badge_${ad.id}"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.PhotoLibrary,
              contentDescription = "عدد الصور ${ad.gallery.size}",
              tint = Color.White,
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = ad.gallery.size.toString(),
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }
    }
    Spacer(Modifier.height(8.dp))
    Text(ad.title, color = primaryTextColor, fontSize = 14.sp, fontWeight = FontWeight.Bold,
      maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    Spacer(Modifier.height(3.dp))
    Text(ad.formattedPrice, color = priceTextColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (ad.contactMethod == "whatsapp") {
        Image(
          painter = painterResource(id = R.drawable.ic_contact_whatsapp),
          contentDescription = "تواصل عبر واتساب",
          modifier = Modifier.size(38.dp).clickable(onClick = onWhatsAppClick),
        )
        Spacer(Modifier.width(18.dp))
      }
      Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
        Image(
          painter = painterResource(id = R.drawable.ic_contact_private_chat),
          contentDescription = "دردشة خاصة داخل التطبيق",
          modifier = Modifier.size(38.dp).clickable(onClick = onChatClick),
        )
        if (unreadCount > 0) {
          Box(
            modifier = Modifier.align(Alignment.TopEnd).sizeIn(minWidth = 18.dp, minHeight = 18.dp)
              .clip(CircleShape).background(Color(0xFFE53935)).padding(horizontal = 4.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = if (unreadCount > 99) "99+" else unreadCount.toString(),
              color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
            )
          }
        }
      }
    }
    if (isAdmin) {
      Spacer(Modifier.height(6.dp))
      Surface(
        onClick = onTogglePinClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isPinned) HeroGoldTitle else Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, if (isPinned) DarkPetrolGreen else HeroGoldTitle.copy(alpha = 0.85f)),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("pin_ad_card_button_${ad.id}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.PushPin,
            contentDescription = if (isPinned) "إلغاء التثبيت من الأعلى" else "تثبيت في الأعلى",
            tint = if (isPinned) DarkPetrolGreen else HeroGoldTitle,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(4.dp))
          Text(
            text = if (isPinned) "إلغاء التثبيت" else "تثبيت بالأعلى",
            color = if (isPinned) DarkPetrolGreen else primaryTextColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
internal fun AdDetailsDialog(
  ad: AdModel,
  isSellerVerified: Boolean = false,
  isOwner: Boolean = false,
  canDelete: Boolean = isOwner,
  isAdmin: Boolean = false,
  isPinned: Boolean = false,
  onTogglePinClick: () -> Unit = {},
  onDismiss: () -> Unit,
  onWhatsAppClick: () -> Unit,
  onChatClick: () -> Unit,
  onEditClick: () -> Unit = {},
  onDeleteClick: () -> Unit = {},
) {
  val gallery = ad.gallery
  val pagerState = rememberPagerState(pageCount = { gallery.size.coerceAtLeast(1) })
  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("ad_details_dialog"),
      shape = RoundedCornerShape(22.dp), color = CreamGoldSelected, shadowElevation = 18.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("تفاصيل الإعلان", color = DarkPetrolGreen, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
          TextButton(onClick = onDismiss) { Text("إغلاق", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) }
        }
        if (gallery.isNotEmpty()) {
          HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(280.dp)
            .clip(RoundedCornerShape(16.dp)).background(PureWhite)) { page ->
            AsyncImage(model = gallery[page], contentDescription = "صورة ${page + 1} من ${gallery.size}",
              contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
          }
          if (gallery.size > 1) {
            Text("الصورة ${pagerState.currentPage + 1} من ${gallery.size} • اسحب لعرض بقية الصور",
              color = DarkPetrolGreen, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = ad.sellerName,
            color = DarkPetrolGreen,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
          )
          if (isSellerVerified) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Filled.Verified,
              contentDescription = "حساب موثق بشارة زرقاء",
              tint = Color(0xFF1E88E5),
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(ad.title, color = DarkTextOnGold, fontSize = 20.sp, fontWeight = FontWeight.Bold,
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center)
        Text(ad.formattedPrice, color = WhatsAppGreen, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
          modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.fillMaxWidth().height(1.dp).padding(vertical = 8.dp).background(DarkPetrolGreen.copy(alpha = 0.25f)))
        DetailRow("القسم", ad.category)
        if (!ad.size.isNullOrBlank()) DetailRow("المقاس", ad.size)
        if (!ad.color.isNullOrBlank()) DetailRow("اللون", ad.color)
        if (!ad.description.isNullOrBlank()) {
          Text("الوصف", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), textAlign = TextAlign.Start)
          Text(ad.description, color = DarkTextOnGold, modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Start)
        }
        if (isOwner || canDelete) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (isOwner) {
              Button(
                onClick = onEditClick,
                colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_own_ad_button_${ad.id}"),
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = WhiteText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تعديل الإعلان", color = WhiteText, fontWeight = FontWeight.Bold)
              }
            }
            if (canDelete) {
              Button(
                onClick = onDeleteClick,
                colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("delete_own_ad_button_${ad.id}"),
              ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = WhiteText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                  text = if (isOwner) "حذف الإعلان" else "حذف الإعلان (إدارة)",
                  color = WhiteText,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
        if (isAdmin) {
          Button(
            onClick = onTogglePinClick,
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 12.dp)
              .heightIn(min = 48.dp)
              .testTag("pin_ad_details_button_${ad.id}"),
            colors = ButtonDefaults.buttonColors(
              containerColor = if (isPinned) SoftErrorRed else HeroGoldTitle,
            ),
          ) {
            Icon(
              imageVector = Icons.Filled.PushPin,
              contentDescription = null,
              tint = if (isPinned) WhiteText else DarkPetrolGreen,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = if (isPinned) "إلغاء تثبيت البطاقة من الأعلى" else "تثبيت البطاقة في الأعلى",
              color = if (isPinned) WhiteText else DarkPetrolGreen,
              fontWeight = FontWeight.ExtraBold,
            )
          }
        }
        if (ad.contactMethod == "whatsapp" && ad.whatsappNumber.isNotBlank()) {
          Button(onClick = onWhatsAppClick, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen)) {
            Text("التواصل عبر واتساب", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
        Button(onClick = onChatClick, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen)) {
          Text("الدردشة الخاصة داخل التطبيق", color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun DetailRow(label: String, value: String) {
  Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(label, color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    Text(value, color = DarkTextOnGold, fontSize = 14.sp, textAlign = TextAlign.End)
  }
}

@Composable
private fun CreateAdFrameButton(onClick: () -> Unit) {
  Box(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp)
      .height(74.dp).clickable(onClick = onClick).testTag("create_ad_frame_button"),
    contentAlignment = Alignment.Center
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val frame = Path().apply {
        moveTo(w * .06f, h * .28f); lineTo(w * .13f, h * .06f); lineTo(w * .70f, h * .06f)
        lineTo(w * .75f, h * .22f); lineTo(w * .96f, h * .22f); lineTo(w * .99f, h * .38f)
        lineTo(w * .99f, h * .76f); lineTo(w * .91f, h * .95f); lineTo(w * .38f, h * .95f)
        lineTo(w * .33f, h * .78f); lineTo(w * .06f, h * .78f); close()
      }
      drawPath(frame, Color.Black)
      val red = Path().apply {
        moveTo(w * .13f, h * .07f); lineTo(w * .26f, h * .07f); lineTo(w * .20f, h * .25f); lineTo(w * .08f, h * .25f); close()
      }
      drawPath(red, Color(0xFFFF1744))
      val lower = Path().apply {
        moveTo(w * .40f, h * .81f); lineTo(w * .91f, h * .81f); lineTo(w * .87f, h * .92f); lineTo(w * .35f, h * .92f); close()
      }
      drawPath(lower, Color(0xFFFF1744))
      drawRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(w * .075f, h * .31f),
        size = androidx.compose.ui.geometry.Size(w * .84f, h * .43f))
    }
    Text("＋ إنشاء إعلان", color = DarkTextOnGold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
  }
}

@Composable
private fun Browse3dFrameButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.965f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
    label = "browse_3d_press_scale",
  )
  val pressOffsetDp by animateFloatAsState(
    targetValue = if (isPressed) 2.5f else 0f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
    label = "browse_3d_press_offset",
  )

  val lifecycleOwner = LocalLifecycleOwner.current
  var isResumed by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, _ ->
      isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val sheenProgress = if (isResumed) {
    val transition = rememberInfiniteTransition(label = "browse_3d_sheen")
    val animated by transition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.45f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 3600, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "browse_3d_sheen_pos",
    )
    animated
  } else {
    -1f
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 42.dp)
      .height(66.dp)
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
        translationY = pressOffsetDp * density
      }
      .clip(RoundedCornerShape(14.dp))
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick,
      )
      .testTag("browse_3d_button"),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.bg_browse_3d_button),
      contentDescription = stringResource(R.string.browse_3d_button),
      contentScale = ContentScale.FillBounds,
      modifier = Modifier.fillMaxSize(),
    )

    if (sheenProgress >= -0.25f) {
      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 10.dp, vertical = 9.dp)
          .clip(RoundedCornerShape(8.dp)),
      ) {
        val bandWidth = size.width * 0.22f
        val centerX = sheenProgress * size.width
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.Transparent,
              Color.White.copy(alpha = 0.22f),
              Color(0xFF9EE8FF).copy(alpha = 0.14f),
              Color.Transparent,
            ),
            start = Offset(centerX - bandWidth, 0f),
            end = Offset(centerX + bandWidth, size.height),
          ),
        )
      }
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(bottom = 3.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.ViewInAr,
        contentDescription = null,
        tint = PureWhite,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = stringResource(R.string.browse_3d_button),
        color = PureWhite,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold,
        style = TextStyle(
          shadow = Shadow(
            color = Color(0xCC001A5C),
            offset = Offset(0f, 2f),
            blurRadius = 6f,
          ),
        ),
      )
    }
  }
}

@Composable
private fun LatestAdsCategoryFrame(
  label: String,
  modifier: Modifier = Modifier,
) {
  val lifecycleOwner = LocalLifecycleOwner.current
  var isResumed by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, _ ->
      isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val shimmerProgress = if (isResumed) {
    val transition = rememberInfiniteTransition(label = "latest_ads_frame_shine")
    val animated by transition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.35f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 3200, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "latest_ads_frame_shine_pos",
    )
    animated
  } else {
    -1f
  }

  Box(
    modifier = modifier
      .height(60.dp)
      .shadow(
        elevation = 6.dp,
        shape = RoundedCornerShape(14.dp),
        ambientColor = HeroGoldTitle.copy(alpha = 0.55f),
        spotColor = SkyBlueBorder.copy(alpha = 0.45f),
      )
      .testTag("latest_ads_frame_box"),
    contentAlignment = Alignment.Center,
  ) {
    // Luminous enamel backing inside the extracted frame opening for crisp text contrast
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(horizontal = 9.dp, vertical = 8.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(
          Brush.verticalGradient(
            colors = listOf(
              CreamGoldSelected,
              PureWhite.copy(alpha = 0.9f),
              CreamGoldSelected,
              SandGoldBackground.copy(alpha = 0.55f),
            )
          )
        ),
    )

    // Extracted ornate golden & glossy metallic blue frame
    Image(
      painter = painterResource(id = R.drawable.bg_latest_ads_frame),
      contentDescription = null,
      contentScale = ContentScale.FillBounds,
      modifier = Modifier.matchParentSize(),
    )

    // Subtle animated diagonal sheen gliding across the glossy frame
    if (shimmerProgress >= -0.3f) {
      Canvas(
        modifier = Modifier
          .matchParentSize()
          .clip(RoundedCornerShape(14.dp)),
      ) {
        val bandWidth = size.width * 0.22f
        val skew = size.height * 0.55f
        val x = size.width * shimmerProgress
        val path = Path().apply {
          moveTo(x, 0f)
          lineTo(x + bandWidth, 0f)
          lineTo(x + bandWidth - skew, size.height)
          lineTo(x - skew, size.height)
          close()
        }
        drawPath(
          path = path,
          brush = Brush.linearGradient(
            colors = listOf(
              Color.Transparent,
              PureWhite.copy(alpha = 0.34f),
              HeroGoldTitle.copy(alpha = 0.22f),
              Color.Transparent,
            ),
            start = Offset(x, 0f),
            end = Offset(x + bandWidth, size.height * 0.3f),
          ),
        )
      }
    }

    Text(
      text = label,
      color = DarkTextOnGold,
      fontSize = 12.5.sp,
      lineHeight = 15.sp,
      fontWeight = FontWeight.ExtraBold,
      textAlign = TextAlign.Center,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      style = TextStyle(
        shadow = Shadow(
          color = PureWhite.copy(alpha = 0.7f),
          offset = Offset(0f, 1f),
          blurRadius = 2f,
        )
      ),
      modifier = Modifier
        .padding(horizontal = 14.dp, vertical = 8.dp)
        .testTag("latest_ads_title"),
    )
  }
}

@Composable
internal fun StatusNoticeCard(
  message: String,
  actionLabel: String,
  onAction: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = CreamGoldSelected,
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.3f)),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = message,
        color = DarkTextOnGold,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(12.dp))
      Button(
        onClick = onAction,
        colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
        shape = RoundedCornerShape(50),
      ) {
        Text(text = actionLabel, color = WhiteText, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun StoreFooterSection(onOpenDialog: (FooterDialogType) -> Unit) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(FooterOliveTint)
        .padding(horizontal = 16.dp, vertical = 22.dp)
        .testTag("store_footer"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(R.string.footer_brand),
      color = DarkTextOnGold,
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      fontFamily = FontFamily.SansSerif,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FooterLinkText(
        text = stringResource(R.string.footer_about),
        onClick = { onOpenDialog(FooterDialogType.ABOUT) },
      )
      Text(
        text = "  |  ",
        color = DarkTextOnGold.copy(alpha = 0.7f),
        fontSize = 13.sp,
      )
      FooterLinkText(
        text = stringResource(R.string.footer_terms),
        onClick = { onOpenDialog(FooterDialogType.TERMS) },
      )
      Text(
        text = "  |  ",
        color = DarkTextOnGold.copy(alpha = 0.7f),
        fontSize = 13.sp,
      )
      FooterLinkText(
        text = stringResource(R.string.footer_privacy),
        onClick = { onOpenDialog(FooterDialogType.PRIVACY) },
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = stringResource(R.string.footer_copyright),
      color = DarkTextOnGold,
      fontSize = 13.sp,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun FooterLinkText(text: String, onClick: () -> Unit) {
  Text(
    text = text,
    color = DarkTextOnGold,
    fontSize = 13.sp,
    fontWeight = FontWeight.Medium,
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 4.dp),
  )
}

private enum class FooterDialogType {
  ABOUT,
  TERMS,
  PRIVACY,
}

@Composable
private fun FooterInfoDialog(type: FooterDialogType, onDismiss: () -> Unit) {
  val (title, body) =
    when (type) {
      FooterDialogType.ABOUT ->
        "عن متجر حريب" to
          "متجر حريب الإلكتروني (Matjar Harib) هو أول منصة تسوق وإعلانات إلكترونية متكاملة في مديرية حريب، يربط البائعين والمشترين مباشرة عبر تطبيق الواتساب لعرض وشراء المنتجات بكل سهولة وموثوقية."
      FooterDialogType.TERMS ->
        "الشروط والأحكام" to
          "• يجب أن تكون الإعلانات المنشورة حقيقية ومطابقة للوصف والصور.\n• يتحمل المعلن كامل المسؤولية عن صحة البيانات وجودة المنتج المعروض.\n• يُمنع نشر أي منتجات مخالفة للأنظمة والقوانين المحلية.\n• يتم التواصل والاتفاق على الشراء والتسليم مباشرة بين المشتري والمعلن عبر الواتساب."
      FooterDialogType.PRIVACY ->
        "سياسة الخصوصية" to
          "نحترم خصوصيتك في متجر حريب. يتم استخدام بيانات حسابك (الاسم، البريد الإلكتروني، ورقم الواتساب) فقط لإدارة حسابك وعرض وسيلة التواصل في إعلاناتك، ولا يتم مشاركتها مع أي أطراف خارجية."
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = CreamGoldSelected,
    title = {
      Text(
        text = title,
        color = DarkPetrolGreen,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
      )
    },
    text = { Text(text = body, color = DarkTextOnGold, fontSize = 14.sp, lineHeight = 22.sp) },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(text = "حسناً", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
      }
    },
  )
}

private fun categoryEmoji(category: StoreCategory): String =
  when (category) {
    StoreCategory.ALL -> "🛍️"
    StoreCategory.FOOD -> "🛒"
    StoreCategory.CLOTHING -> "👕"
    StoreCategory.BEAUTY -> "💄"
    StoreCategory.ACCESSORIES -> "💍"
    StoreCategory.PHONES -> "📱"
    StoreCategory.HOMEWARE -> "🍽️"
    StoreCategory.FURNISHINGS -> "🛋️"
    StoreCategory.HOME_APPLIANCES -> "🧺"
    StoreCategory.ELECTRONICS -> "💻"
    StoreCategory.BOOKS -> "📚"
    StoreCategory.TOYS -> "🧸"
    StoreCategory.RESTAURANTS -> "🍽️"
    StoreCategory.LIVESTOCK -> "🐄"
    StoreCategory.MEAT -> "🥩"
    StoreCategory.VEGETABLES -> "🥦"
    StoreCategory.ELECTRICITY -> "⚡"
    StoreCategory.PLUMBING -> "🔧"
    StoreCategory.CRAFTS -> "🛠️"
    StoreCategory.CARS -> "🚗"
    StoreCategory.EQUIPMENT -> "🚜"
    StoreCategory.OTHER -> "📦"
  }

private fun categoryIconRes(category: StoreCategory): Int? =
  when (category) {
    StoreCategory.ALL -> R.drawable.ic_cat_all_img
    StoreCategory.FOOD -> R.drawable.ic_cat_food_img
    StoreCategory.CLOTHING -> R.drawable.ic_cat_clothing_img
    StoreCategory.LIVESTOCK -> R.drawable.ic_cat_livestock_img
    StoreCategory.ELECTRONICS -> R.drawable.ic_cat_electronics_img
    StoreCategory.HOME_APPLIANCES -> R.drawable.ic_cat_home_appliances_img
    StoreCategory.FURNISHINGS -> R.drawable.ic_cat_furnishings_img
    StoreCategory.RESTAURANTS -> R.drawable.ic_cat_restaurants_img
    StoreCategory.HOMEWARE -> R.drawable.ic_cat_homeware_img
    StoreCategory.PHONES -> R.drawable.ic_cat_phones_img
    StoreCategory.BEAUTY -> R.drawable.ic_cat_beauty_img
    StoreCategory.ACCESSORIES -> R.drawable.ic_cat_accessories_img
    StoreCategory.VEGETABLES -> R.drawable.ic_cat_vegetables_img
    else -> null
  }

internal fun openWhatsApp(context: Context, ad: AdModel) {
  val digits = ad.whatsappNumber.filter { it.isDigit() }
  if (digits.isBlank()) {
    Toast.makeText(context, "رقم الواتساب غير متوفر لهذا الإعلان", Toast.LENGTH_SHORT).show()
    return
  }
  val normalized = if (digits.startsWith("7") && digits.length == 9) "967$digits" else digits
  val message = Uri.encode("السلام عليكم، أستفسر عن إعلانك في متجر حريب: ${ad.title}")
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized?text=$message"))
  runCatching { context.startActivity(intent) }.onFailure {
    Toast.makeText(context, "تعذر فتح تطبيق واتساب", Toast.LENGTH_SHORT).show()
  }
}

private fun shareAd(context: Context, ad: AdModel) {
  val text =
    buildString {
      append("شاهد هذا المنتج في متجر حريب:\n")
      append("${ad.title} - ${ad.formattedPrice}\n")
      append("المعلن: ${ad.sellerName}\n")
      if (ad.imageUrl.isNotBlank()) append(ad.imageUrl)
    }
  val sendIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, text)
    }
  runCatching {
    context.startActivity(Intent.createChooser(sendIntent, "مشاركة الإعلان"))
  }
}
