package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.data.model.BannerModel
import com.example.data.model.TopAdDisplayEffect
import com.example.data.model.distributeTopAdPhaseDurationsMs
import com.example.data.model.nextTopAdIndex
import com.example.data.model.normalizeExternalAdUrl
import com.example.data.model.resolveTopAdPhaseCount
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.HeroGoldTitle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SliderGray
import kotlinx.coroutines.delay

const val TOP_AD_BANNER_WIDTH = 1200
const val TOP_AD_BANNER_HEIGHT = 1000
const val TOP_AD_BANNER_ASPECT_RATIO = TOP_AD_BANNER_WIDTH.toFloat() / TOP_AD_BANNER_HEIGHT.toFloat()

private object TopAdsImageLoaderHolder {
  @Volatile
  private var instance: ImageLoader? = null

  fun get(context: android.content.Context): ImageLoader {
    val existing = instance
    if (existing != null) return existing
    return synchronized(this) {
      instance ?: ImageLoader.Builder(context.applicationContext)
        .components {
          if (Build.VERSION.SDK_INT >= 28) {
            add(ImageDecoderDecoder.Factory())
          } else {
            add(GifDecoder.Factory())
          }
        }
        .crossfade(false)
        .build()
        .also { instance = it }
    }
  }
}

@Composable
fun rememberTopAdsImageLoader(): ImageLoader {
  val context = LocalContext.current
  return remember(context.applicationContext) {
    TopAdsImageLoaderHolder.get(context)
  }
}

@Composable
private fun rememberIsLifecycleResumed(): Boolean {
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
  return isResumed
}

@Composable
fun TopAdsSpaceBanner(
  banners: List<BannerModel>,
  modifier: Modifier = Modifier,
  aspectRatio: Float = TOP_AD_BANNER_ASPECT_RATIO,
  replayKey: Int = 0,
  imageModelOverride: Any? = null,
  showLinkBadge: Boolean = true,
  isPaused: Boolean = false,
  onBannerClick: ((BannerModel) -> Unit)? = null,
  onLinkOpenError: ((String) -> Unit)? = null,
) {
  if (banners.isEmpty()) return
  val context = LocalContext.current
  val imageLoader = rememberTopAdsImageLoader()
  val isResumed = rememberIsLifecycleResumed()
  val effectivelyPaused = isPaused || !isResumed
  val bannersSignature = remember(banners) {
    banners.joinToString("|") {
      "${it.id}:${it.imageUrl}:${it.displayEffect.key}:${it.durationSeconds}:${it.autoRepeatReveal}"
    }
  }
  var currentIndex by remember(bannersSignature) { mutableIntStateOf(0) }
  val safeIndex = currentIndex.coerceIn(0, banners.lastIndex)
  val currentBanner = banners[safeIndex]

  LaunchedEffect(bannersSignature, safeIndex, effectivelyPaused) {
    if (banners.size > 1 && !effectivelyPaused) {
      delay(currentBanner.effectiveDurationMillis)
      currentIndex = nextTopAdIndex(safeIndex, banners.size)
    }
  }

  var dragDelta by remember { mutableFloatStateOf(0f) }
  val normalizedLink = remember(currentBanner.linkUrl) {
    normalizeExternalAdUrl(currentBanner.linkUrl)
  }

  val clickModifier = if (normalizedLink != null || onBannerClick != null) {
    Modifier.clickable {
      if (onBannerClick != null) {
        onBannerClick(currentBanner)
      } else if (normalizedLink != null) {
        runCatching {
          val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizedLink)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
          context.startActivity(intent)
        }.onFailure {
          onLinkOpenError?.invoke("تعذر فتح الرابط: $normalizedLink")
        }
      }
    }
  } else {
    Modifier
  }

  val swipeModifier = if (banners.size > 1) {
    Modifier.pointerInput(bannersSignature, safeIndex) {
      detectHorizontalDragGestures(
        onDragStart = { dragDelta = 0f },
        onHorizontalDrag = { _, amount -> dragDelta += amount },
        onDragEnd = {
          if (dragDelta < -55f) {
            currentIndex = nextTopAdIndex(safeIndex, banners.size)
          } else if (dragDelta > 55f) {
            currentIndex = if (safeIndex == 0) banners.lastIndex else safeIndex - 1
          }
          dragDelta = 0f
        },
        onDragCancel = { dragDelta = 0f },
      )
    }
  } else {
    Modifier
  }

  val hasFooterBar = (showLinkBadge && normalizedLink != null) || banners.size > 1

  Column(
    modifier = modifier
      .fillMaxWidth()
      .then(swipeModifier)
      .then(clickModifier)
      .testTag("featured_slider_box"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Dedicated unobstructed image area matching exact 1200x1000 (6:5) ratio
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(aspectRatio)
        .clip(RoundedCornerShape(16.dp))
        .background(SliderGray)
        .testTag("top_ad_image_frame"),
    ) {
      AnimatedContent(
        targetState = Triple(safeIndex, currentBanner.id, replayKey),
        transitionSpec = {
          fadeIn(tween(450)) togetherWith fadeOut(tween(450))
        },
        label = "top_ads_carousel_transition",
        modifier = Modifier.fillMaxSize().clipToBounds(),
      ) { (pageIdx, _, activeReplayKey) ->
        val item = banners.getOrElse(pageIdx) { currentBanner }
        val model: Any = imageModelOverride ?: item.imageUrl
        TopAdEffectRenderer(
          imageModel = model,
          contentDescription = item.title ?: "إعلان مميز",
          effect = item.displayEffect,
          imageLoader = imageLoader,
          effectKey = "${item.id}_${pageIdx}_${item.displayEffect.key}_${item.durationSeconds}_${item.autoRepeatReveal}_$activeReplayKey",
          bannerId = item.id,
          durationSeconds = item.durationSeconds,
          autoRepeatReveal = item.autoRepeatReveal,
          replayKey = activeReplayKey,
          isPaused = effectivelyPaused,
        )
      }
    }

    // Place dots and link badge strictly outside the image so no part of the image is ever covered
    if (hasFooterBar) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp)
          .testTag("top_ad_controls_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (banners.size > 1) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(50))
              .background(DarkPetrolGreen.copy(alpha = 0.85f))
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .testTag("top_ad_dots_row"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            repeat(banners.size) { index ->
              val isSelected = safeIndex == index
              Box(
                modifier = Modifier
                  .size(if (isSelected) 8.dp else 6.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) HeroGoldTitle else PureWhite.copy(alpha = 0.6f)),
              )
            }
          }
        } else {
          Spacer(modifier = Modifier.size(1.dp))
        }

        if (showLinkBadge && normalizedLink != null) {
          Surface(
            shape = RoundedCornerShape(50),
            color = DarkPetrolGreen.copy(alpha = 0.9f),
            modifier = Modifier.testTag("top_ad_link_badge"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "يفتح رابط خارجي",
                tint = PureWhite,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = "افتح الرابط",
                color = PureWhite,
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

@Composable
internal fun TopAdEffectRenderer(
  imageModel: Any,
  contentDescription: String,
  effect: TopAdDisplayEffect,
  imageLoader: ImageLoader,
  effectKey: String,
  bannerId: String = "",
  durationSeconds: Int = 5,
  autoRepeatReveal: Boolean = false,
  replayKey: Int = 0,
  isPaused: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val totalDurationMs = durationSeconds.coerceIn(1, 120) * 1000L
  val fullEffectKey = "${effectKey}_${bannerId}_${effect.key}_${durationSeconds}_${autoRepeatReveal}_$replayKey"

  val request = remember(imageModel, context) {
    ImageRequest.Builder(context)
      .data(imageModel)
      .crossfade(false)
      .build()
  }

  when (effect) {
    TopAdDisplayEffect.ANIMATED_MEDIA -> {
      AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        contentScale = ContentScale.FillBounds,
        modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_animated_media"),
      )
    }

    TopAdDisplayEffect.FADE -> {
      val fadeAnim = remember(fullEffectKey) { Animatable(0f) }
      val animMs = minOf(850L, totalDurationMs).toInt().coerceAtLeast(1)
      LaunchedEffect(fullEffectKey, isPaused) {
        if (!isPaused && fadeAnim.value < 0.999f) {
          val remainingMs = (animMs * (1f - fadeAnim.value)).toInt().coerceAtLeast(1)
          fadeAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }
      AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
          .fillMaxSize()
          .clipToBounds()
          .graphicsLayer { alpha = fadeAnim.value }
          .testTag("top_ad_effect_fade"),
      )
    }

    TopAdDisplayEffect.ROTATE -> {
      val rotateAnim = remember(fullEffectKey) { Animatable(0f) }
      val animMs = minOf(950L, totalDurationMs).toInt().coerceAtLeast(1)
      LaunchedEffect(fullEffectKey, isPaused) {
        if (!isPaused && rotateAnim.value < 0.999f) {
          val remainingMs = (animMs * (1f - rotateAnim.value)).toInt().coerceAtLeast(1)
          rotateAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }
      AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
          .fillMaxSize()
          .clipToBounds()
          .graphicsLayer {
            val p = rotateAnim.value
            rotationZ = (1f - p) * -360f
            val scale = 0.42f + 0.58f * p
            scaleX = scale
            scaleY = scale
            alpha = 0.25f + 0.75f * p
          }
          .testTag("top_ad_effect_rotate"),
      )
    }

    TopAdDisplayEffect.PULSE -> {
      val pulseScale = if (isPaused) {
        1f
      } else {
        val infiniteTransition = rememberInfiniteTransition(label = "top_ad_pulse")
        val animated by infiniteTransition.animateFloat(
          initialValue = 0.94f,
          targetValue = 1.0f,
          animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
          ),
          label = "top_ad_pulse_scale",
        )
        animated
      }
      AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = contentDescription,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
          .fillMaxSize()
          .clipToBounds()
          .graphicsLayer {
            scaleX = pulseScale
            scaleY = pulseScale
          }
          .testTag("top_ad_effect_pulse"),
      )
    }

    TopAdDisplayEffect.FOUR_QUADRANTS -> {
      val assembleAnim = remember(fullEffectKey) { Animatable(0f) }
      val animMs = minOf(1050L, totalDurationMs).toInt().coerceAtLeast(1)
      LaunchedEffect(fullEffectKey, isPaused) {
        if (!isPaused && assembleAnim.value < 0.999f) {
          val remainingMs = (animMs * (1f - assembleAnim.value)).toInt().coerceAtLeast(1)
          assembleAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }
      val progress = assembleAnim.value
      if (progress >= 0.999f) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_quadrants"),
        )
      } else {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
          BoxWithConstraints(
            modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_quadrants"),
          ) {
            val totalW = maxWidth
            val totalH = maxHeight
            val halfW = totalW / 2f
            val halfH = totalH / 2f
            val spreadXPx = with(density) { (totalW * 0.14f * (1f - progress)).toPx() }
            val spreadYPx = with(density) { (totalH * 0.16f * (1f - progress)).toPx() }
            val tileScale = 0.48f + 0.52f * progress
            val tileCorner = 12.dp * (1f - progress)
            val tileAlpha = 0.35f + 0.65f * progress

            QuadrantPiece(
              request = request,
              imageLoader = imageLoader,
              contentDescription = contentDescription,
              alignment = Alignment.TopStart,
              boxAlignment = Alignment.TopStart,
              halfW = halfW + 1.dp,
              halfH = halfH + 1.dp,
              fullW = totalW,
              fullH = totalH,
              offsetX = -spreadXPx,
              offsetY = -spreadYPx,
              scale = tileScale,
              corner = tileCorner,
              alpha = tileAlpha,
            )
            QuadrantPiece(
              request = request,
              imageLoader = imageLoader,
              contentDescription = null,
              alignment = Alignment.TopEnd,
              boxAlignment = Alignment.TopEnd,
              halfW = halfW + 1.dp,
              halfH = halfH + 1.dp,
              fullW = totalW,
              fullH = totalH,
              offsetX = spreadXPx,
              offsetY = -spreadYPx,
              scale = tileScale,
              corner = tileCorner,
              alpha = tileAlpha,
            )
            QuadrantPiece(
              request = request,
              imageLoader = imageLoader,
              contentDescription = null,
              alignment = Alignment.BottomStart,
              boxAlignment = Alignment.BottomStart,
              halfW = halfW + 1.dp,
              halfH = halfH + 1.dp,
              fullW = totalW,
              fullH = totalH,
              offsetX = -spreadXPx,
              offsetY = spreadYPx,
              scale = tileScale,
              corner = tileCorner,
              alpha = tileAlpha,
            )
            QuadrantPiece(
              request = request,
              imageLoader = imageLoader,
              contentDescription = null,
              alignment = Alignment.BottomEnd,
              boxAlignment = Alignment.BottomEnd,
              halfW = halfW + 1.dp,
              halfH = halfH + 1.dp,
              fullW = totalW,
              fullH = totalH,
              offsetX = spreadXPx,
              offsetY = spreadYPx,
              scale = tileScale,
              corner = tileCorner,
              alpha = tileAlpha,
            )
          }
        }
      }
    }

    TopAdDisplayEffect.KEN_BURNS -> {
      val zoomAnim = remember(fullEffectKey) { Animatable(0f) }
      val animMs = totalDurationMs.toInt().coerceAtLeast(1)
      LaunchedEffect(fullEffectKey, isPaused) {
        if (!isPaused && zoomAnim.value < 0.999f) {
          val remainingMs = (animMs * (1f - zoomAnim.value)).toInt().coerceAtLeast(1)
          zoomAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }
      Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_ken_burns")) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              val p = zoomAnim.value
              val scale = 1.0f + 0.12f * p
              scaleX = scale
              scaleY = scale
              // Clamp pan inside the scaled excess so zero blank edges ever appear
              val maxPanX = size.width * (scale - 1f) * 0.45f
              val maxPanY = size.height * (scale - 1f) * 0.45f
              translationX = -maxPanX * p
              translationY = maxPanY * 0.5f * p
            },
        )
      }
    }

    TopAdDisplayEffect.GLASS_SHINE -> {
      val shineAnim = remember(fullEffectKey) { Animatable(0f) }
      val animMs = minOf(2200L, totalDurationMs).toInt().coerceAtLeast(1)
      LaunchedEffect(fullEffectKey, isPaused) {
        if (!isPaused && shineAnim.value < 0.999f) {
          val remainingMs = (animMs * (1f - shineAnim.value)).toInt().coerceAtLeast(1)
          shineAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
          )
        }
      }
      val progress = shineAnim.value
      Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_glass_shine")) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
        if (!isPaused && progress > 0f && progress < 0.999f) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val bandW = size.width * 0.24f
            val skew = size.height * 0.28f
            val startX = -bandW - skew + (size.width + bandW * 2f + skew * 2f) * progress
            val path = Path().apply {
              moveTo(startX, 0f)
              lineTo(startX + bandW, 0f)
              lineTo(startX + bandW - skew, size.height)
              lineTo(startX - skew, size.height)
              close()
            }
            drawPath(
              path = path,
              brush = Brush.linearGradient(
                colors = listOf(
                  Color.Transparent,
                  Color.White.copy(alpha = 0.28f),
                  HeroGoldTitle.copy(alpha = 0.20f),
                  Color.Transparent,
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + bandW, size.height * 0.25f),
              ),
            )
          }
        }
      }
    }

    TopAdDisplayEffect.CURTAIN_REVEAL -> {
      val phaseCount = resolveTopAdPhaseCount(effect, autoRepeatReveal)
      val phaseDurations = remember(totalDurationMs, phaseCount) {
        distributeTopAdPhaseDurationsMs(totalDurationMs, phaseCount)
      }
      var currentPhase by remember(fullEffectKey) { mutableIntStateOf(0) }
      val revealAnim = remember(fullEffectKey) { Animatable(0f) }

      LaunchedEffect(fullEffectKey, isPaused) {
        if (isPaused) return@LaunchedEffect
        for (phase in currentPhase until phaseCount) {
          currentPhase = phase
          val phaseMs = phaseDurations[phase].toInt().coerceAtLeast(1)
          if (revealAnim.value >= 0.999f) {
            revealAnim.snapTo(0f)
          }
          val remainingMs = (phaseMs * (1f - revealAnim.value)).toInt().coerceAtLeast(1)
          revealAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }

      val progress = revealAnim.value
      val isCompleted = currentPhase >= phaseCount - 1 && progress >= 0.999f
      val fromRight = currentPhase % 2 == 1

      Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_curtain_reveal")) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
        if (!isCompleted) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val remainingW = size.width * (1f - progress)
            if (remainingW > 0.5f) {
              val leftX = if (fromRight) 0f else size.width - remainingW
              drawRect(
                color = DarkPetrolGreen,
                topLeft = Offset(leftX, 0f),
                size = Size(remainingW, size.height),
              )
              val edgeX = if (fromRight) remainingW else leftX
              drawLine(
                color = HeroGoldTitle.copy(alpha = 0.85f),
                start = Offset(edgeX, 0f),
                end = Offset(edgeX, size.height),
                strokeWidth = with(density) { 2.5.dp.toPx() },
              )
            }
          }
        }
      }
    }

    TopAdDisplayEffect.SCAN_REVEAL -> {
      val phaseCount = resolveTopAdPhaseCount(effect, autoRepeatReveal)
      val phaseDurations = remember(totalDurationMs, phaseCount) {
        distributeTopAdPhaseDurationsMs(totalDurationMs, phaseCount)
      }
      var currentPhase by remember(fullEffectKey) { mutableIntStateOf(0) }
      val scanAnim = remember(fullEffectKey) { Animatable(0f) }

      LaunchedEffect(fullEffectKey, isPaused) {
        if (isPaused) return@LaunchedEffect
        for (phase in currentPhase until phaseCount) {
          currentPhase = phase
          val phaseMs = phaseDurations[phase].toInt().coerceAtLeast(1)
          if (scanAnim.value >= 0.999f) {
            scanAnim.snapTo(0f)
          }
          val remainingMs = (phaseMs * (1f - scanAnim.value)).toInt().coerceAtLeast(1)
          scanAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
          )
        }
      }

      val progress = scanAnim.value
      val isCompleted = currentPhase >= phaseCount - 1 && progress >= 0.999f
      val reverseDirection = currentPhase % 2 == 1

      Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_scan_reveal")) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
        if (!isCompleted) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val scanY = if (reverseDirection) size.height * (1f - progress) else size.height * progress
            val coverTop = if (reverseDirection) 0f else scanY
            val coverH = if (reverseDirection) scanY else size.height - scanY
            if (coverH > 0.5f) {
              drawRect(
                color = DarkPetrolGreen.copy(alpha = 0.92f),
                topLeft = Offset(0f, coverTop),
                size = Size(size.width, coverH),
              )
            }
            val glowH = with(density) { 18.dp.toPx() }
            val lineHalf = with(density) { 2.dp.toPx() }
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, HeroGoldTitle.copy(alpha = 0.45f), Color.Transparent),
                startY = scanY - glowH,
                endY = scanY + glowH,
              ),
              topLeft = Offset(0f, (scanY - glowH).coerceAtLeast(0f)),
              size = Size(size.width, (glowH * 2f).coerceAtMost(size.height)),
            )
            drawRect(
              color = HeroGoldTitle,
              topLeft = Offset(0f, (scanY - lineHalf).coerceIn(0f, size.height)),
              size = Size(size.width, lineHalf * 2f),
            )
          }
        }
      }
    }

    TopAdDisplayEffect.PERSPECTIVE_FOLD -> {
      val foldAnim = remember(fullEffectKey) { Animatable(0f) }
      val animMs = minOf(950L, totalDurationMs).toInt().coerceAtLeast(1)
      LaunchedEffect(fullEffectKey, isPaused) {
        if (!isPaused && foldAnim.value < 0.999f) {
          val remainingMs = (animMs * (1f - foldAnim.value)).toInt().coerceAtLeast(1)
          foldAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }
      Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_perspective_fold")) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              val p = foldAnim.value
              // Keep rotation strictly below 90° so the card never vanishes or mirrors
              rotationY = (1f - p) * -72f
              cameraDistance = 14f * density.density
              val scale = 0.86f + 0.14f * p
              scaleX = scale
              scaleY = scale
              alpha = 0.35f + 0.65f * p
            },
        )
      }
    }

    TopAdDisplayEffect.SHUTTER_BLINDS -> {
      val slatCount = resolveTopAdPhaseCount(effect, autoRepeatReveal) // exactly 6
      val phaseDurations = remember(totalDurationMs, slatCount) {
        distributeTopAdPhaseDurationsMs(totalDurationMs, slatCount)
      }
      var currentSlat by remember(fullEffectKey) { mutableIntStateOf(0) }
      val slatAnim = remember(fullEffectKey) { Animatable(0f) }

      LaunchedEffect(fullEffectKey, isPaused) {
        if (isPaused) return@LaunchedEffect
        for (slat in currentSlat until slatCount) {
          currentSlat = slat
          val phaseMs = phaseDurations[slat].toInt().coerceAtLeast(1)
          if (slatAnim.value >= 0.999f) {
            slatAnim.snapTo(0f)
          }
          val remainingMs = (phaseMs * (1f - slatAnim.value)).toInt().coerceAtLeast(1)
          slatAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }

      val progress = slatAnim.value
      val isCompleted = currentSlat >= slatCount - 1 && progress >= 0.999f

      Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_shutter_blinds")) {
        // Single AsyncImage underlying all 6 slats — no duplicate image loads or DB entries
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = Modifier.fillMaxSize(),
        )
        if (!isCompleted) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val slatH = size.height / slatCount.toFloat()
            for (i in 0 until slatCount) {
              val openProgress = when {
                i < currentSlat -> 1f
                i == currentSlat -> progress
                else -> 0f
              }
              val closedFraction = 1f - openProgress
              if (closedFraction > 0.002f) {
                val drawH = (slatH + 1f) * closedFraction
                val topY = i * slatH
                drawRect(
                  color = DarkPetrolGreen,
                  topLeft = Offset(0f, topY),
                  size = Size(size.width, drawH),
                )
              }
            }
          }
        }
      }
    }

    TopAdDisplayEffect.CENTER_SPLIT -> {
      val phaseCount = resolveTopAdPhaseCount(effect, autoRepeatReveal) // exactly 2
      val phaseDurations = remember(totalDurationMs, phaseCount) {
        distributeTopAdPhaseDurationsMs(totalDurationMs, phaseCount)
      }
      var currentPhase by remember(fullEffectKey) { mutableIntStateOf(0) }
      val splitAnim = remember(fullEffectKey) { Animatable(0f) }

      LaunchedEffect(fullEffectKey, isPaused) {
        if (isPaused) return@LaunchedEffect
        for (phase in currentPhase until phaseCount) {
          currentPhase = phase
          val phaseMs = phaseDurations[phase].toInt().coerceAtLeast(1)
          if (splitAnim.value >= 0.999f) {
            splitAnim.snapTo(0f)
          }
          val remainingMs = (phaseMs * (1f - splitAnim.value)).toInt().coerceAtLeast(1)
          splitAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = FastOutSlowInEasing),
          )
        }
      }

      val progress = splitAnim.value
      val isCompleted = currentPhase >= phaseCount - 1 && progress >= 0.999f

      if (isCompleted) {
        AsyncImage(
          model = request,
          imageLoader = imageLoader,
          contentDescription = contentDescription,
          contentScale = ContentScale.FillBounds,
          modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_center_split"),
        )
      } else {
        // Phase 0 opens from center to 50% of each half; Phase 1 completes flush to the full image
        val effectiveOpen = if (currentPhase == 0) 0.5f * progress else 0.5f + 0.5f * progress
        Box(modifier = modifier.fillMaxSize().clipToBounds().testTag("top_ad_effect_center_split")) {
          // Single AsyncImage clipped symmetrically from the center outward for pixel-exact alignment
          AsyncImage(
            model = request,
            imageLoader = imageLoader,
            contentDescription = contentDescription,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
              .fillMaxSize()
              .drawWithContent {
                val centerX = size.width / 2f
                val halfVisible = centerX * effectiveOpen
                if (halfVisible > 0.5f) {
                  clipRect(
                    left = (centerX - halfVisible).coerceAtLeast(0f),
                    top = 0f,
                    right = (centerX + halfVisible).coerceAtMost(size.width),
                    bottom = size.height,
                  ) {
                    this@drawWithContent.drawContent()
                  }
                }
              },
          )

          // Subtle center seam line that disappears cleanly at completion
          Canvas(modifier = Modifier.fillMaxSize()) {
            val lineAlpha = (1f - effectiveOpen).coerceIn(0f, 1f)
            if (lineAlpha > 0.02f) {
              val centerX = size.width / 2f
              drawLine(
                color = HeroGoldTitle.copy(alpha = 0.8f * lineAlpha),
                start = Offset(centerX, 0f),
                end = Offset(centerX, size.height),
                strokeWidth = with(density) { 2.dp.toPx() },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.QuadrantPiece(
  request: ImageRequest,
  imageLoader: ImageLoader,
  contentDescription: String?,
  alignment: Alignment,
  boxAlignment: Alignment,
  halfW: Dp,
  halfH: Dp,
  fullW: Dp,
  fullH: Dp,
  offsetX: Float,
  offsetY: Float,
  scale: Float,
  corner: Dp,
  alpha: Float,
) {
  Box(
    modifier = Modifier
      .align(boxAlignment)
      .size(width = halfW, height = halfH)
      .graphicsLayer {
        translationX = offsetX
        translationY = offsetY
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
      }
      .clip(RoundedCornerShape(corner)),
    contentAlignment = alignment,
  ) {
    AsyncImage(
      model = request,
      imageLoader = imageLoader,
      contentDescription = contentDescription,
      contentScale = ContentScale.FillBounds,
      modifier = Modifier.requiredSize(width = fullW, height = fullH),
    )
  }
}
