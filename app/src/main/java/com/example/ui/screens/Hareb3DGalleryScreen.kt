package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdModel
import com.example.data.model.AppClickEventType
import com.example.data.model.StoreCategory
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WhiteText
import com.example.ui.viewmodel.StoreUiState
import org.json.JSONArray
import org.json.JSONObject

private val GlassEmeraldBg = Color(0xCC123732)
private val GlassEmeraldStrong = Color(0xE8102F2B)
private val GlassGoldBorder = Color(0x99D4AF37)
private val PearlText = Color(0xFFF7F1E3)
private val FavoriteRed = Color(0xFFE53935)

private class HarebGalleryJsBridge(
  private val onProductTap: (String) -> Unit,
  private val onPavilionChange: (String, String) -> Unit,
  private val onEngineReadyCb: (String) -> Unit,
) {
  @JavascriptInterface
  fun onProductSelected(productId: String?) {
    val clean = productId?.trim().orEmpty()
    if (clean.isNotEmpty()) onProductTap(clean)
  }

  @JavascriptInterface
  fun onActivePavilionChanged(pavilionId: String?, label: String?) {
    val cleanId = pavilionId?.trim().orEmpty()
    val cleanLabel = label?.trim().orEmpty()
    if (cleanLabel.isNotEmpty()) onPavilionChange(cleanId, cleanLabel)
  }

  @JavascriptInterface
  fun onEngineReady(engineMode: String?) {
    onEngineReadyCb(engineMode?.trim().orEmpty().ifEmpty { "2.5d" })
  }
}

private fun galleryCategoryVector(category: StoreCategory): ImageVector = when (category) {
  StoreCategory.ALL -> Icons.Rounded.Storefront
  StoreCategory.CLOTHING, StoreCategory.ACCESSORIES -> Icons.Rounded.Checkroom
  StoreCategory.FOOD, StoreCategory.VEGETABLES, StoreCategory.MEAT -> Icons.Rounded.ShoppingBasket
  StoreCategory.RESTAURANTS -> Icons.Rounded.Restaurant
  StoreCategory.ELECTRICITY, StoreCategory.PLUMBING -> Icons.Rounded.ElectricalServices
  StoreCategory.EQUIPMENT, StoreCategory.CRAFTS -> Icons.Rounded.Build
  StoreCategory.HOMEWARE, StoreCategory.FURNISHINGS -> Icons.Rounded.Home
  StoreCategory.HOME_APPLIANCES -> Icons.Rounded.Kitchen
  StoreCategory.PHONES, StoreCategory.ELECTRONICS -> Icons.Rounded.PhoneAndroid
  StoreCategory.BEAUTY -> Icons.Rounded.FormatPaint
  StoreCategory.BOOKS -> Icons.Rounded.MenuBook
  StoreCategory.CARS -> Icons.Rounded.DirectionsCar
  else -> Icons.Rounded.Category
}

private fun buildProductsJsonForGallery(
  ads: List<AdModel>,
  favoriteIds: Set<String>,
): String {
  val arr = JSONArray()
  ads.forEach { ad ->
    val catKey = StoreCategory.fromCategoryTitle(ad.category)?.name
      ?: ad.category.trim().ifEmpty { "OTHER" }
    val obj = JSONObject()
      .put("id", ad.id)
      .put("title", ad.title)
      .put("description", ad.description.orEmpty().take(180))
      .put("priceText", ad.formattedPrice)
      .put("category", ad.category.trim())
      .put("categoryKey", catKey)
      .put("imageUrl", ad.gallery.firstOrNull().orEmpty())
      .put("sellerName", ad.sellerName.trim())
      .put("isFavorite", ad.id in favoriteIds)
    arr.put(obj)
  }
  return arr.toString()
}

private fun escapeJsStringLiteral(raw: String): String = JSONObject.quote(raw)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Hareb3DGalleryScreen(
  uiState: StoreUiState,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  favoritesOnly: Boolean,
  onToggleFavoritesOnly: () -> Unit,
  onSelectCategory: (StoreCategory) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onBackToNormal: () -> Unit,
  onChatClick: (AdModel) -> Unit,
  onEditAd: (AdModel) -> Unit = {},
  onDeleteAd: (String) -> Unit = {},
  isAdmin: Boolean = false,
  pinnedAdIds: List<String> = emptyList(),
  onTogglePinAd: (AdModel) -> Unit = {},
  onTrackClick: (AppClickEventType, String?) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var pageLoaded by remember { mutableStateOf(false) }
  var engineMode by remember { mutableStateOf("2.5d") }
  var activePavilionLabel by remember { mutableStateOf("معرض حريب ثلاثي الأبعاد") }
  var showSearchBar by remember { mutableStateOf(searchQuery.isNotBlank()) }
  var showFilterRow by remember { mutableStateOf(favoritesOnly) }
  var selectedAdId by remember { mutableStateOf<String?>(null) }
  var detailsAdId by remember { mutableStateOf<String?>(null) }
  var zoomImageUrl by remember { mutableStateOf<String?>(null) }
  var pendingDeleteAd by remember { mutableStateOf<AdModel?>(null) }
  var showDemoChatNotice by remember { mutableStateOf(false) }

  // Track only categories that actually exist in loaded ad cards (never display empty hardcoded categories)
  var knownActiveCategories by remember { mutableStateOf<Set<StoreCategory>>(emptySet()) }
  LaunchedEffect(uiState.ads, uiState.selectedCategory) {
    val presentCategories = uiState.ads.mapNotNull { ad ->
      StoreCategory.fromCategoryTitle(ad.category)
    }.toSet()
    knownActiveCategories = if (uiState.selectedCategory == StoreCategory.ALL) {
      presentCategories
    } else {
      knownActiveCategories + presentCategories
    }
  }

  val visibleCategories = remember(knownActiveCategories, uiState.ads, uiState.selectedCategory) {
    val currentMatched = uiState.ads.mapNotNull { StoreCategory.fromCategoryTitle(it.category) }.toSet()
    val effective = (knownActiveCategories + currentMatched).filter { it != StoreCategory.ALL }.toSet()
    if (effective.isEmpty() && uiState.ads.isEmpty()) {
      if (uiState.selectedCategory == StoreCategory.ALL) emptyList()
      else listOf(StoreCategory.ALL, uiState.selectedCategory).distinct()
    } else {
      listOf(StoreCategory.ALL) + StoreCategory.entries.filter { it != StoreCategory.ALL && it in effective }
    }
  }

  // Reuse real app search & filter logic on loaded ad cards only
  val displayedAds = remember(uiState.ads, searchQuery, favoritesOnly, uiState.favoriteAdIds) {
    val cleanQuery = searchQuery.trim().lowercase()
    uiState.ads.filter { ad ->
      val favMatch = !favoritesOnly || ad.id in uiState.favoriteAdIds
      val queryMatch = cleanQuery.isEmpty() ||
        ad.title.lowercase().contains(cleanQuery) ||
        ad.category.lowercase().contains(cleanQuery) ||
        ad.sellerName.lowercase().contains(cleanQuery) ||
        ad.description.orEmpty().lowercase().contains(cleanQuery)
      favMatch && queryMatch
    }
  }

  val selectedAd = remember(selectedAdId, displayedAds, uiState.ads) {
    selectedAdId?.let { id ->
      displayedAds.firstOrNull { it.id == id } ?: uiState.ads.firstOrNull { it.id == id }
    }
  }

  val latestAdsRef by rememberUpdatedState(displayedAds)
  val latestOnTrackRef by rememberUpdatedState(onTrackClick)

  BackHandler {
    when {
      zoomImageUrl != null -> zoomImageUrl = null
      detailsAdId != null -> detailsAdId = null
      selectedAdId != null -> {
        selectedAdId = null
        webViewRef?.evaluateJavascript("window.resetCameraToGallery();", null)
      }
      else -> onBackToNormal()
    }
  }

  // Push real ads JSON whenever dataset or WebView load state updates
  val productsJson = remember(displayedAds, uiState.favoriteAdIds) {
    buildProductsJsonForGallery(displayedAds, uiState.favoriteAdIds)
  }

  LaunchedEffect(pageLoaded, productsJson) {
    if (pageLoaded) {
      webViewRef?.evaluateJavascript("window.setProductsData(${escapeJsStringLiteral(productsJson)});", null)
    }
  }

  LaunchedEffect(pageLoaded, uiState.selectedCategory) {
    if (pageLoaded) {
      val catKey = uiState.selectedCategory.name
      webViewRef?.evaluateJavascript("window.jumpToCategory(${escapeJsStringLiteral(catKey)});", null)
    }
  }

  // Pause WebGL / Canvas loop cleanly on background / screen exit
  DisposableEffect(lifecycleOwner, webViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
          webViewRef?.evaluateJavascript("window.setPaused(true);", null)
          webViewRef?.onPause()
        }
        Lifecycle.Event.ON_RESUME -> {
          webViewRef?.onResume()
          webViewRef?.evaluateJavascript("window.setPaused(false);", null)
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      webViewRef?.let { wv ->
        runCatching {
          wv.evaluateJavascript("window.setPaused(true);", null)
          wv.removeJavascriptInterface("AndroidBridge")
          wv.stopLoading()
          wv.loadUrl("about:blank")
          wv.clearHistory()
          wv.destroy()
        }
      }
      webViewRef = null
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF143631))
      .testTag("hareb_3d_gallery_screen"),
  ) {
    // 1. 3D WebView Canvas (WebGL Three.js + automatic offline Canvas 2.5D fallback)
    AndroidView(
      factory = { ctx ->
        WebView(ctx).apply {
          setBackgroundColor(AndroidColor.parseColor("#143631"))
          settings.javaScriptEnabled = true
          settings.domStorageEnabled = false
          settings.allowFileAccess = false
          settings.allowContentAccess = false
          settings.cacheMode = WebSettings.LOAD_DEFAULT
          settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          settings.setSupportZoom(false)
          settings.builtInZoomControls = false
          settings.displayZoomControls = false

          addJavascriptInterface(
            HarebGalleryJsBridge(
              onProductTap = { productId ->
                post {
                  if (latestAdsRef.any { it.id == productId }) {
                    selectedAdId = productId
                    latestOnTrackRef(AppClickEventType.AD_OPEN, productId)
                  }
                }
              },
              onPavilionChange = { _, label ->
                post { activePavilionLabel = label }
              },
              onEngineReadyCb = { readyMode ->
                post { engineMode = readyMode }
              },
            ),
            "AndroidBridge",
          )

          webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
              // Prevent JS inside the gallery from navigating to Supabase, Firebase, or external pages.
              return true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
              super.onPageFinished(view, url)
              pageLoaded = true
            }
          }

          loadUrl("file:///android_asset/hareb_gallery_3d.html")
          webViewRef = this
        }
      },
      modifier = Modifier.fillMaxSize().testTag("hareb_3d_webview"),
    )

    // 2. Top Glassmorphism HUD Bar + Real Category Strip
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(top = 8.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = GlassEmeraldBg,
        border = BorderStroke(1.dp, GlassGoldBorder),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onBackToNormal,
            modifier = Modifier.testTag("gallery_3d_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.gallery_3d_back),
              tint = HeroGoldTitle,
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.ViewInAr,
                contentDescription = null,
                tint = HeroGoldTitle,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = stringResource(R.string.gallery_3d_title),
                color = PearlText,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = activePavilionLabel,
              color = HeroGoldTitle,
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          IconButton(
            onClick = { showSearchBar = !showSearchBar },
            modifier = Modifier.testTag("gallery_3d_search_toggle"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "بحث في المعرض",
              tint = if (showSearchBar || searchQuery.isNotBlank()) HeroGoldTitle else PearlText,
            )
          }

          IconButton(
            onClick = { showFilterRow = !showFilterRow },
            modifier = Modifier.testTag("gallery_3d_filter_toggle"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "فلترة المنتجات",
              tint = if (showFilterRow || favoritesOnly) HeroGoldTitle else PearlText,
            )
          }

          IconButton(
            onClick = {
              selectedAdId = null
              webViewRef?.evaluateJavascript("window.resetCameraToGallery();", null)
            },
            modifier = Modifier.testTag("gallery_3d_reset_camera"),
          ) {
            Icon(
              imageVector = Icons.Rounded.CenterFocusStrong,
              contentDescription = "إعادة ضبط الكاميرا",
              tint = PearlText,
            )
          }
        }
      }

      // Optional expandable Glassmorphism Search Bar (synced with HomeScreen!)
      AnimatedVisibility(visible = showSearchBar) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = GlassEmeraldStrong,
          border = BorderStroke(1.dp, GlassGoldBorder),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              tint = HeroGoldTitle,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
              if (searchQuery.isEmpty()) {
                Text(
                  text = "ابحث عن منتج حقيقي في المعرض...",
                  color = PearlText.copy(alpha = 0.6f),
                  fontSize = 13.sp,
                )
              }
              BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = PearlText, fontSize = 14.sp),
                cursorBrush = SolidColor(HeroGoldTitle),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("gallery_3d_search_input"),
              )
            }
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "مسح البحث",
                  tint = PearlText,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }

      // Optional Filter Chip Row
      AnimatedVisibility(visible = showFilterRow) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            onClick = onToggleFavoritesOnly,
            shape = RoundedCornerShape(50),
            color = if (favoritesOnly) FavoriteRed.copy(alpha = 0.9f) else GlassEmeraldBg,
            border = BorderStroke(1.dp, if (favoritesOnly) WhiteText else GlassGoldBorder),
            modifier = Modifier.testTag("gallery_3d_favorites_filter"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = if (favoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = WhiteText,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "المفضلة فقط (${uiState.favoriteAdIds.size})",
                color = WhiteText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(50),
            color = GlassEmeraldBg,
            border = BorderStroke(1.dp, GlassGoldBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountBalance,
                contentDescription = null,
                tint = HeroGoldTitle,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (engineMode == "webgl") "WebGL 3D" else "وضع 2.5D",
                color = PearlText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // Active App Categories LazyRow (only categories present in ad cards)
      if (visibleCategories.isNotEmpty()) {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("gallery_3d_categories_row"),
        ) {
          items(visibleCategories, key = { it.name }) { category ->
            val active = category == uiState.selectedCategory
            Surface(
              onClick = {
                selectedAdId = null
                onSelectCategory(category)
                webViewRef?.evaluateJavascript("window.jumpToCategory(${escapeJsStringLiteral(category.name)});", null)
              },
              shape = RoundedCornerShape(50),
              color = if (active) HeroGoldTitle else GlassEmeraldBg,
              border = BorderStroke(1.dp, if (active) PureWhite else GlassGoldBorder),
              modifier = Modifier.testTag("gallery_3d_cat_${category.name}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = galleryCategoryVector(category),
                  contentDescription = null,
                  tint = if (active) DarkPetrolGreen else HeroGoldTitle,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = category.title,
                  color = if (active) DarkPetrolGreen else PearlText,
                  fontSize = 12.5.sp,
                  fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Roaming Status Counters Pill
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HudStatPill(label = "المعروض: ${displayedAds.size}")
        HudStatPill(label = "المفضلة: ${uiState.favoriteAdIds.size}")
        HudStatPill(label = uiState.selectedCategory.title)
      }
    }

    // 3. Bottom Roaming Hint / Animated Product Selection Card
    AnimatedVisibility(
      visible = selectedAd == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 14.dp, start = 16.dp, end = 16.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = GlassEmeraldBg,
        border = BorderStroke(1.dp, GlassGoldBorder),
        modifier = Modifier.clickable(onClick = onBackToNormal),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = if (displayedAds.isEmpty()) {
              "لا توجد منتجات مطابقة في هذا القسم"
            } else {
              "اسحب للتجول • انقر على أي منتج للاستعراض"
            },
            color = PearlText,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    AnimatedVisibility(
      visible = selectedAd != null,
      enter = slideInVertically(
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        initialOffsetY = { it },
      ) + fadeIn(),
      exit = slideOutVertically(
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        targetOffsetY = { it },
      ) + fadeOut(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
      selectedAd?.let { ad ->
        val isFav = ad.id in uiState.favoriteAdIds
        val sellerVerified = uiState.verifiedUserIds.contains(ad.userId) ||
          (ad.profileId.isNotBlank() && uiState.verifiedUserIds.contains(ad.profileId))
        SelectedGalleryProductCard(
          ad = ad,
          isFavorite = isFav,
          isSellerVerified = sellerVerified,
          onToggleFavorite = {
            val next = !isFav
            onToggleFavorite(ad.id)
            webViewRef?.evaluateJavascript(
              "window.updateFavoriteVisual(${escapeJsStringLiteral(ad.id)}, $next);",
              null,
            )
          },
          onOpenDetails = {
            detailsAdId = ad.id
          },
          onRotate360 = {
            webViewRef?.evaluateJavascript("window.rotateFocusedProduct(45);", null)
          },
          onZoomImage = { url ->
            zoomImageUrl = url
          },
          onClose = {
            selectedAdId = null
            webViewRef?.evaluateJavascript("window.resetCameraToGallery();", null)
          },
        )
      }
    }
  }

  // Fullscreen zoom viewer for real product photo
  zoomImageUrl?.let { url ->
    ZoomableProductImageDialog(
      imageUrl = url,
      onDismiss = { zoomImageUrl = null },
    )
  }

  // Original app AdDetailsDialog reused directly (zero duplication!)
  detailsAdId?.let { id ->
    val ad = (uiState.ads + uiState.userAds + uiState.selectedSellerAds)
      .firstOrNull { it.id == id }
    if (ad != null) {
      val isDemoAd = ad.id.startsWith("demo_")
      val isOwner = !isDemoAd &&
        uiState.isAuthenticated &&
        !uiState.isDeletedAccount &&
        ad.isOwnedBy(uiState.currentUserId ?: uiState.currentUser?.resolvedUid, uiState.currentProfileId)
      val canDelete = isOwner || (!isDemoAd && uiState.isAuthenticated && uiState.canDeleteAnyAd)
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
        onDismiss = { detailsAdId = null },
        onWhatsAppClick = {
          onTrackClick(AppClickEventType.AD_WHATSAPP, ad.id)
          openWhatsApp(context, ad)
        },
        onChatClick = {
          onTrackClick(AppClickEventType.AD_CHAT, ad.id)
          detailsAdId = null
          if (isDemoAd) showDemoChatNotice = true else onChatClick(ad)
        },
        onEditClick = {
          detailsAdId = null
          onEditAd(ad)
        },
        onDeleteClick = { pendingDeleteAd = ad },
      )
    } else {
      detailsAdId = null
    }
  }

  if (showDemoChatNotice) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { showDemoChatNotice = false },
      containerColor = CreamGoldSelected,
      title = { Text("إعلان تجريبي", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
      text = { Text("هذا إعلان تجريبي للعرض فقط", color = Color(0xFF1F2B28)) },
      confirmButton = {
        Button(
          onClick = { showDemoChatNotice = false },
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
        ) {
          Text("حسناً", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      },
    )
  }

  pendingDeleteAd?.let { ad ->
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { pendingDeleteAd = null },
      containerColor = CreamGoldSelected,
      title = { Text("تأكيد حذف الإعلان", color = DarkPetrolGreen, fontWeight = FontWeight.Bold) },
      text = { Text("هل أنت متأكد من حذف إعلان \"${ad.title}\"؟", color = Color(0xFF1F2B28)) },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteAd = null
            detailsAdId = null
            selectedAdId = null
            onDeleteAd(ad.id)
          },
          colors = ButtonDefaults.buttonColors(containerColor = FavoriteRed),
        ) {
          Text("حذف", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { pendingDeleteAd = null }) {
          Text("إلغاء", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        }
      },
    )
  }
}

@Composable
private fun HudStatPill(label: String) {
  Surface(
    shape = RoundedCornerShape(50),
    color = Color(0xB80E2A26),
    border = BorderStroke(0.75.dp, GlassGoldBorder),
  ) {
    Text(
      text = label,
      color = PearlText,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun SelectedGalleryProductCard(
  ad: AdModel,
  isFavorite: Boolean,
  isSellerVerified: Boolean,
  onToggleFavorite: () -> Unit,
  onOpenDetails: () -> Unit,
  onRotate360: () -> Unit,
  onZoomImage: (String) -> Unit,
  onClose: () -> Unit,
) {
  val gallery = ad.gallery
  val pagerState = rememberPagerState(pageCount = { gallery.size.coerceAtLeast(1) })

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = GlassEmeraldStrong,
    border = BorderStroke(1.2.dp, GlassGoldBorder),
    shadowElevation = 14.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("gallery_3d_selected_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Real photo gallery pager (supports multi-photo + tap-to-zoom)
        Box(
          modifier = Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E2925))
            .border(1.dp, GlassGoldBorder, RoundedCornerShape(14.dp)),
        ) {
          if (gallery.isNotEmpty()) {
            HorizontalPager(
              state = pagerState,
              modifier = Modifier.fillMaxSize(),
            ) { page ->
              val imgUrl = gallery[page]
              AsyncImage(
                model = imgUrl,
                contentDescription = ad.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxSize()
                  .clickable { onZoomImage(imgUrl) },
              )
            }
            Box(
              modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Color(0xAA000000))
                .padding(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ZoomIn,
                contentDescription = "تكبير الصورة",
                tint = WhiteText,
                modifier = Modifier.size(14.dp),
              )
            }
          } else {
            Icon(
              imageVector = Icons.Rounded.Image,
              contentDescription = ad.title,
              tint = HeroGoldTitle.copy(alpha = 0.7f),
              modifier = Modifier
                .size(36.dp)
                .align(Alignment.Center),
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = ad.title,
            color = PearlText,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = ad.formattedPrice,
            color = HeroGoldTitle,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = ad.category,
              color = PearlText.copy(alpha = 0.85f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isSellerVerified) {
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = "بائع موثق",
                tint = Color(0xFF64B5F6),
                modifier = Modifier.size(14.dp),
              )
            }
          }
          if (!ad.description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = ad.description,
              color = PearlText.copy(alpha = 0.72f),
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("gallery_3d_favorite_button"),
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
              tint = if (isFavorite) FavoriteRed else PearlText,
            )
          }
          IconButton(
            onClick = onRotate360,
            modifier = Modifier.testTag("gallery_3d_rotate_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.RotateRight,
              contentDescription = "تدوير المنصة 360 درجة",
              tint = HeroGoldTitle,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onOpenDetails,
          colors = ButtonDefaults.buttonColors(containerColor = HeroGoldTitle),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1.3f)
            .height(48.dp)
            .testTag("gallery_3d_details_button"),
        ) {
          Text(
            text = "التفاصيل الكاملة",
            color = DarkPetrolGreen,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.5.sp,
          )
        }
        OutlinedButton(
          onClick = onClose,
          border = BorderStroke(1.dp, GlassGoldBorder),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("gallery_3d_return_gallery_button"),
        ) {
          Text(
            text = "العودة للمعرض",
            color = PearlText,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun ZoomableProductImageDialog(
  imageUrl: String,
  onDismiss: () -> Unit,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xEE081715))
        .pointerInput(Unit) {
          detectTransformGestures { _, pan, zoom, _ ->
            scale = (scale * zoom).coerceIn(1f, 4f)
            offset = if (scale > 1f) {
              Offset(offset.x + pan.x, offset.y + pan.y)
            } else {
              Offset.Zero
            }
          }
        },
    ) {
      AsyncImage(
        model = imageUrl,
        contentDescription = "تكبير صورة المنتج",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            translationX = offset.x,
            translationY = offset.y,
          ),
      )
      IconButton(
        onClick = onDismiss,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .statusBarsPadding()
          .padding(12.dp)
          .background(GlassEmeraldBg, CircleShape)
          .border(1.dp, GlassGoldBorder, CircleShape),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "إغلاق التكبير",
          tint = WhiteText,
        )
      }
    }
  }
}
