package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.CategoryFrameSetting
import com.example.ui.components.TrimFrameMarginsTransformation
import com.example.ui.components.trimBitmapTransparentMargins
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.WhiteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

internal fun buildCategoryTitleShadow(
  shadowColorHex: String,
  shadowSizeDp: Float,
  density: Density,
): Shadow? {
  val clampedSize = shadowSizeDp.coerceIn(0f, 20f)
  if (clampedSize <= 0f) return null
  val color = runCatching {
    Color(android.graphics.Color.parseColor(shadowColorHex.trim().ifBlank { "#000000" }))
  }.getOrDefault(Color.Black)
  val blurPx = with(density) { clampedSize.dp.toPx() }
  val offsetYPx = with(density) { (clampedSize * 0.35f).dp.toPx() }
  return Shadow(color = color, offset = Offset(0f, offsetYPx), blurRadius = blurPx)
}

@Composable
internal fun CategoryFrameAdminPanel(
  settings: List<CategoryFrameSetting>,
  isSaving: Boolean,
  feedback: String?,
  onSave: (String, ByteArray?, String, Int, Int, String, Int, String, Float) -> Unit,
  onReset: (String) -> Unit,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val globalSetting = settings.firstOrNull { it.categoryKey == "GLOBAL" }
    ?: settings.firstOrNull { it.categoryKey == "ALL" }
  val effectiveSetting = globalSetting

  var frameWidthDp by remember { mutableStateOf(174f) }
  var frameHeightDp by remember { mutableStateOf(136f) }
  var textColor by remember { mutableStateOf("#2E3A45") }
  var textSizeSp by remember { mutableStateOf(14f) }
  var textShadowColor by remember { mutableStateOf("#000000") }
  var textShadowSize by remember { mutableStateOf(4f) }
  var isProcessingImage by remember { mutableStateOf(false) }
  var previewImageBytes by remember(effectiveSetting?.imageUrl) { mutableStateOf<ByteArray?>(null) }
  var localFeedback by remember { mutableStateOf<String?>(null) }
  var showResetConfirmation by remember { mutableStateOf(false) }

  val busy = isSaving || isProcessingImage

  LaunchedEffect(
    effectiveSetting?.frameWidthDp,
    effectiveSetting?.frameHeightDp,
    effectiveSetting?.textColor,
    effectiveSetting?.textSizeSp,
    effectiveSetting?.textShadowColor,
    effectiveSetting?.textShadowSize,
  ) {
    frameWidthDp = (effectiveSetting?.frameWidthDp ?: 174).toFloat()
    frameHeightDp = (effectiveSetting?.frameHeightDp ?: 136).toFloat()
    textColor = effectiveSetting?.textColor ?: "#2E3A45"
    textSizeSp = (effectiveSetting?.textSizeSp ?: 14).toFloat()
    textShadowColor = effectiveSetting?.textShadowColor ?: "#000000"
    textShadowSize = (effectiveSetting?.textShadowSize ?: 4f).coerceIn(0f, 20f)
  }

  LaunchedEffect(isSaving, isProcessingImage) {
    if (!isSaving && !isProcessingImage) {
      previewImageBytes = null
    }
  }

  val imagePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isProcessingImage = true
        localFeedback = "جارٍ تجهيز الإطار الموحد ورفعه..."
        try {
          val bytes = withContext(Dispatchers.IO) { normalizeFrameImage(context, uri) }
          previewImageBytes = bytes
          isProcessingImage = false
          localFeedback = null
          onSave(
            "GLOBAL",
            bytes,
            "#FFF1D1",
            frameWidthDp.toInt(),
            frameHeightDp.toInt(),
            textColor,
            textSizeSp.toInt(),
            textShadowColor,
            textShadowSize.roundToInt().toFloat(),
          )
        } catch (error: Exception) {
          isProcessingImage = false
          previewImageBytes = null
          localFeedback = error.message ?: "تعذر تجهيز الصورة المحددة"
        }
      }
    }
  }

  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    shape = RoundedCornerShape(18.dp),
    color = Color(0xFFFFF8E7),
    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.25f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("إدارة الإطار الموحد لجميع الأقسام", color = DarkPetrolGreen, fontSize = 18.sp, fontWeight = FontWeight.Bold)
      Text(
        "الإطار موحد لجميع أقسام المتجر. أي تعديل على صورة الإطار أو أبعاده أو لون وحجم الخط يسري تلقائياً على كل الأقسام.",
        color = DarkTextOnGold,
        fontSize = 12.sp,
      )

      Text("معاينة الإطار الموحد (يسري على كافة الأقسام)", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      val previewModel: Any? = remember(previewImageBytes, effectiveSetting?.imageUrl, context) {
        previewImageBytes ?: effectiveSetting?.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
          ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .transformations(TrimFrameMarginsTransformation)
            .build()
        }
      }
      var previewLoadFailed by remember(previewModel) { mutableStateOf(false) }

      Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier.width(frameWidthDp.dp).height(frameHeightDp.dp).clipToBounds(),
          contentAlignment = Alignment.Center,
        ) {
          if (previewModel != null && !previewLoadFailed) {
            AsyncImage(
              model = previewModel,
              contentDescription = "معاينة الإطار الموحد لجميع الأقسام",
              contentScale = ContentScale.FillBounds,
              onError = { previewLoadFailed = true },
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Image(
              painter = painterResource(id = R.drawable.category_frame),
              contentDescription = "الإطار الموحد الافتراضي",
              contentScale = ContentScale.FillBounds,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            val previewShadow = remember(textShadowColor, textShadowSize, density) {
              buildCategoryTitleShadow(textShadowColor, textShadowSize, density)
            }
            Text(
              text = "اسم القسم (معاينة موحدة)",
              color = runCatching { Color(android.graphics.Color.parseColor(textColor)) }.getOrDefault(DarkTextOnGold),
              fontSize = textSizeSp.sp,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(shadow = previewShadow),
            )
          }
        }
      }
      Text("العرض الأفقي: ${frameWidthDp.toInt()} dp", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(value = frameWidthDp, onValueChange = { frameWidthDp = it }, valueRange = 100f..260f, enabled = !busy)
      Text("الارتفاع: ${frameHeightDp.toInt()} dp", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(value = frameHeightDp, onValueChange = { frameHeightDp = it }, valueRange = 80f..220f, enabled = !busy)
      VisualColorPickerField(
        label = "لون خط اسم القسم الموحد",
        selectedHex = textColor,
        onColorSelected = { textColor = it },
        enabled = !busy,
        quickPresets = listOf("#2E3A45", "#1B4D46", "#0B6E4F", "#C2185B", "#7B1FA2", "#1565C0", "#E65100", "#000000"),
      )
      Text("حجم خط اسم القسم الموحد: ${textSizeSp.toInt()} sp", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(value = textSizeSp, onValueChange = { textSizeSp = it }, valueRange = 10f..24f, enabled = !busy)
      VisualColorPickerField(
        label = "لون ظل اسم القسم الموحد",
        selectedHex = textShadowColor,
        onColorSelected = { textShadowColor = it },
        enabled = !busy,
        quickPresets = listOf("#000000", "#2E3A45", "#FFFFFF", "#D4AF37", "#1B4D46", "#C62828", "#1565C0", "#4A148C"),
      )
      val shadowSizeLabel = if (textShadowSize.roundToInt() == 0) "بدون ظل" else "${textShadowSize.roundToInt()} dp"
      Text("حجم ظل اسم القسم الموحد: $shadowSizeLabel", color = DarkPetrolGreen, fontWeight = FontWeight.SemiBold)
      Slider(
        value = textShadowSize,
        onValueChange = { textShadowSize = it.roundToInt().toFloat() },
        valueRange = 0f..20f,
        steps = 19,
        enabled = !busy,
        modifier = Modifier.testTag("category_text_shadow_size_slider"),
      )
      Button(
        onClick = {
          localFeedback = null
          imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("upload_category_frame_button"),
        colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
      ) {
        Text(
          text = if (isProcessingImage) "جارٍ تجهيز الصورة..." else "رفع وحفظ صورة الإطار الموحد لجميع الأقسام",
          color = WhiteText,
        )
      }
      OutlinedButton(
        onClick = {
          localFeedback = null
          onSave(
            "GLOBAL",
            null,
            "#FFF1D1",
            frameWidthDp.toInt(),
            frameHeightDp.toInt(),
            textColor,
            textSizeSp.toInt(),
            textShadowColor,
            textShadowSize.roundToInt().toFloat(),
          )
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_category_frame_style_button"),
      ) {
        Text(if (isSaving) "جارٍ الحفظ..." else "حفظ أبعاد ولون وحجم وظل خط الإطار الموحد")
      }
      OutlinedButton(
        onClick = { showResetConfirmation = true },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reset_category_frame_button"),
      ) {
        Text("إعادة الإطار الموحد إلى الوضع الافتراضي")
      }
      if (showResetConfirmation) AlertDialog(
        onDismissRequest = { showResetConfirmation = false },
        title = {
          Text("تأكيد إعادة الإطار الموحد")
        },
        text = {
          Text("سيعود الإطار الموحد والأبعاد وإعدادات الخط لجميع الأقسام إلى الوضع الافتراضي الأصلي.")
        },
        confirmButton = {
          Button(
            onClick = {
              showResetConfirmation = false
              localFeedback = null
              onReset("GLOBAL")
            },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
            modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_reset_category_frame_button"),
          ) {
            Text("تأكيد الإعادة", color = WhiteText)
          }
        },
        dismissButton = {
          OutlinedButton(
            onClick = { showResetConfirmation = false },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("إلغاء")
          }
        },
      )
      if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      (localFeedback ?: feedback)?.let { msg ->
        Text(msg, color = DarkPetrolGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

private fun normalizeFrameImage(context: Context, uri: Uri): ByteArray {
  val resolver = context.contentResolver
  val exifOrientation = runCatching {
    resolver.openInputStream(uri)?.use { stream ->
      ExifInterface(stream).getAttributeInt(
        ExifInterface.TAG_ORIENTATION,
        ExifInterface.ORIENTATION_NORMAL,
      )
    } ?: ExifInterface.ORIENTATION_NORMAL
  }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  resolver.openInputStream(uri)?.use { stream ->
    BitmapFactory.decodeStream(stream, null, bounds)
  } ?: throw IllegalArgumentException("تعذر قراءة الصورة المحددة")
  require(bounds.outWidth > 0 && bounds.outHeight > 0) { "ملف الصورة غير صالح" }

  var sampleSize = 1
  while (bounds.outWidth / sampleSize > 1800 || bounds.outHeight / sampleSize > 1800) {
    sampleSize *= 2
  }
  val options = BitmapFactory.Options().apply {
    inSampleSize = sampleSize
    inPreferredConfig = Bitmap.Config.ARGB_8888
  }
  val decoded = resolver.openInputStream(uri)?.use { stream ->
    BitmapFactory.decodeStream(stream, null, options)
  } ?: throw IllegalArgumentException("تعذر فك ترميز الصورة")

  val matrix = Matrix()
  when (exifOrientation) {
    ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
    ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
    ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
    ExifInterface.ORIENTATION_TRANSPOSE -> {
      matrix.postRotate(90f)
      matrix.preScale(-1f, 1f)
    }
    ExifInterface.ORIENTATION_TRANSVERSE -> {
      matrix.postRotate(270f)
      matrix.preScale(-1f, 1f)
    }
  }
  val source = if (!matrix.isIdentity) {
    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
      if (it !== decoded) decoded.recycle()
    }
  } else {
    decoded
  }

  val trimmed = trimBitmapTransparentMargins(source)
  if (trimmed !== source) {
    source.recycle()
  }

  val maxDimension = 900f
  val scale = min(1f, min(maxDimension / trimmed.width, maxDimension / trimmed.height))
  val drawWidth = (trimmed.width * scale).toInt().coerceAtLeast(1)
  val drawHeight = (trimmed.height * scale).toInt().coerceAtLeast(1)

  val normalized = if (drawWidth == trimmed.width && drawHeight == trimmed.height) {
    trimmed
  } else {
    Bitmap.createBitmap(drawWidth, drawHeight, Bitmap.Config.ARGB_8888).also { scaled ->
      Canvas(scaled).drawBitmap(
        trimmed,
        null,
        Rect(0, 0, drawWidth, drawHeight),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
      )
    }
  }
  val output = ByteArrayOutputStream()
  normalized.compress(Bitmap.CompressFormat.PNG, 100, output)
  if (normalized !== trimmed) {
    normalized.recycle()
  }
  trimmed.recycle()
  val bytes = output.toByteArray()
  require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024) {
    "الصورة الناتجة كبيرة جداً؛ اختر إطاراً أبسط أو أصغر"
  }
  return bytes
}
