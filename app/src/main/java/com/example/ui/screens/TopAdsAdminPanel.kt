package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.BannerModel
import com.example.data.model.TopAdDisplayEffect
import com.example.data.model.normalizeExternalAdUrl
import com.example.ui.components.TOP_AD_BANNER_ASPECT_RATIO
import com.example.ui.components.TOP_AD_BANNER_HEIGHT
import com.example.ui.components.TOP_AD_BANNER_WIDTH
import com.example.ui.components.TopAdsSpaceBanner
import com.example.ui.components.rememberTopAdsImageLoader
import com.example.ui.theme.CreamGoldSelected
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhiteText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

private data class PreparedTopAdImage(
  val bytes: ByteArray,
  val mimeType: String,
  val summaryLabel: String,
  val isAnimated: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TopAdsAdminPanel(
  isTopAdsVisible: Boolean,
  banners: List<BannerModel>,
  isSaving: Boolean,
  feedback: String?,
  feedbackIsError: Boolean = false,
  loadError: String? = null,
  onToggleVisibility: (Boolean) -> Unit,
  onSaveCard: (
    existingId: String?,
    imageBytes: ByteArray?,
    imageMimeType: String?,
    title: String?,
    linkUrl: String?,
    durationSeconds: Int,
    displayEffect: TopAdDisplayEffect,
    sortOrder: Long,
    isActive: Boolean,
    autoRepeatReveal: Boolean,
    onSaved: () -> Unit,
  ) -> Unit,
  onDeleteCard: (String) -> Unit,
  onMoveCard: (String, Boolean) -> Unit,
  onRefresh: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val imageLoader = rememberTopAdsImageLoader()

  var editingBanner by remember { mutableStateOf<BannerModel?>(null) }
  var titleInput by remember { mutableStateOf("") }
  var linkUrlInput by remember { mutableStateOf("") }
  var durationInput by remember { mutableStateOf("5") }
  var selectedEffect by remember { mutableStateOf(TopAdDisplayEffect.FADE) }
  var autoRepeatReveal by remember { mutableStateOf(false) }
  var cardIsActive by remember { mutableStateOf(true) }
  var pickedImage by remember { mutableStateOf<PreparedTopAdImage?>(null) }
  var isProcessingImage by remember { mutableStateOf(false) }
  var localMessage by remember { mutableStateOf<String?>(null) }
  var localMessageIsError by remember { mutableStateOf(false) }
  var replayKey by remember { mutableIntStateOf(0) }
  var pendingDeleteBanner by remember { mutableStateOf<BannerModel?>(null) }

  val busy = isSaving || isProcessingImage

  fun resetEditorForm() {
    editingBanner = null
    titleInput = ""
    linkUrlInput = ""
    durationInput = "5"
    selectedEffect = TopAdDisplayEffect.FADE
    autoRepeatReveal = false
    cardIsActive = true
    pickedImage = null
  }

  fun startEditing(banner: BannerModel) {
    editingBanner = banner
    titleInput = banner.title.orEmpty()
    linkUrlInput = banner.linkUrl.orEmpty()
    durationInput = banner.durationSeconds.coerceIn(1, 120).toString()
    selectedEffect = banner.displayEffect
    autoRepeatReveal = banner.autoRepeatReveal && banner.displayEffect.supportsAutoRepeatReveal
    cardIsActive = banner.isActive
    pickedImage = null
    localMessage = null
    localMessageIsError = false
    replayKey++
  }

  fun handleSelectedImageUri(uri: Uri?) {
    if (uri == null) return
    scope.launch {
      isProcessingImage = true
      localMessage = "جارٍ تجهيز وضغط الصورة لتملأ مساحة الإعلانات..."
      localMessageIsError = false
      try {
        val prepared = withContext(Dispatchers.IO) { prepareTopAdImage(context, uri) }
        pickedImage = prepared
        if (prepared.isAnimated) {
          selectedEffect = TopAdDisplayEffect.ANIMATED_MEDIA
        }
        replayKey++
        isProcessingImage = false
        localMessage = "تم تجهيز الصورة (${prepared.summaryLabel}). اضغط حفظ لإضافتها."
        localMessageIsError = false
      } catch (err: Exception) {
        isProcessingImage = false
        localMessage = err.message ?: "تعذر قراءة أو ضغط الصورة المحددة"
        localMessageIsError = true
      }
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = ::handleSelectedImageUri,
  )

  val documentImageLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
    onResult = ::handleSelectedImageUri,
  )

  Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().testTag("top_ads_admin_panel"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "إعداد مساحة الإعلانات العلوية",
          color = DarkPetrolGreen,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "تحكم بإظهار المساحة أو إخفائها وأنشئ عدة بطاقات إعلانية متتالية بروابط ومؤثرات عرض.",
          color = DarkTextOnGold,
          fontSize = 12.sp,
        )
      }
      IconButton(
        onClick = onRefresh,
        enabled = !busy,
        modifier = Modifier.size(48.dp).testTag("top_ads_refresh_button"),
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = "تحديث بطاقات الإعلانات", tint = DarkPetrolGreen)
      }
    }

    if (!loadError.isNullOrBlank()) {
      Surface(
        modifier = Modifier.fillMaxWidth().testTag("top_ads_load_error_banner"),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFFEBEE),
        border = BorderStroke(1.dp, SoftErrorRed.copy(alpha = 0.45f)),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = loadError,
            color = SoftErrorRed,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
          )
          TextButton(
            onClick = {
              localMessage = null
              localMessageIsError = false
              onRefresh()
            },
            enabled = !busy,
            modifier = Modifier.heightIn(min = 48.dp).testTag("top_ads_error_retry_button"),
          ) {
            Text("إعادة المحاولة", color = SoftErrorRed, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // 1. Show / Hide Top Ads Space Toggle Card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = Color.White,
      border = BorderStroke(
        width = 1.5.dp,
        color = if (isTopAdsVisible) DarkPetrolGreen else SoftErrorRed.copy(alpha = 0.45f),
      ),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (isTopAdsVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
              contentDescription = null,
              tint = if (isTopAdsVisible) DarkPetrolGreen else SoftErrorRed,
              modifier = Modifier.size(22.dp),
            )
            Column {
              Text(
                text = if (isTopAdsVisible) "مساحة الإعلانات: ظاهرة" else "مساحة الإعلانات: مخفية",
                color = if (isTopAdsVisible) DarkPetrolGreen else SoftErrorRed,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = if (isTopAdsVisible) {
                  "تظهر مساحة الإعلانات العلوية في الواجهة الرئيسية للمستخدمين"
                } else {
                  "المساحة مخفية حالياً من الواجهة الرئيسية مع بقاء البطاقات محفوظة"
                },
                color = DarkTextOnGold,
                fontSize = 11.sp,
              )
            }
          }
          Switch(
            checked = isTopAdsVisible,
            onCheckedChange = {
              if (!busy) {
                localMessage = null
                localMessageIsError = false
                onToggleVisibility(it)
              }
            },
            enabled = !busy,
            colors = SwitchDefaults.colors(
              checkedThumbColor = WhiteText,
              checkedTrackColor = DarkPetrolGreen,
            ),
            modifier = Modifier.testTag("top_ads_visibility_switch"),
          )
        }

        OutlinedButton(
          onClick = {
            localMessage = null
            localMessageIsError = false
            onToggleVisibility(!isTopAdsVisible)
          },
          enabled = !busy,
          border = BorderStroke(1.dp, if (isTopAdsVisible) SoftErrorRed else DarkPetrolGreen),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("top_ads_visibility_toggle_button"),
        ) {
          Icon(
            imageVector = if (isTopAdsVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = null,
            tint = if (isTopAdsVisible) SoftErrorRed else DarkPetrolGreen,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isTopAdsVisible) "إخفاء المساحة من الواجهة" else "إظهار المساحة في الواجهة",
            color = if (isTopAdsVisible) SoftErrorRed else DarkPetrolGreen,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    // 2. Card Editor (Add / Edit Card)
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = if (editingBanner == null) "إضافة بطاقة إعلانية جديدة" else "تعديل البطاقة الإعلانية",
            color = DarkPetrolGreen,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          )
          if (editingBanner != null) {
            TextButton(
              onClick = { resetEditorForm() },
              enabled = !busy,
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("إلغاء التعديل", color = SoftErrorRed, fontWeight = FontWeight.Bold)
            }
          }
        }

        // Live effect preview
        val previewModel: Any? = pickedImage?.bytes ?: editingBanner?.imageUrl?.takeIf { it.isNotBlank() }
        if (previewModel != null) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("معاينة العرض والمؤثر", color = DarkPetrolGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              TextButton(
                onClick = { replayKey++ },
                modifier = Modifier.heightIn(min = 48.dp).testTag("top_ads_replay_preview_button"),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إعادة تشغيل المؤثر", color = DarkPetrolGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
            TopAdsSpaceBanner(
              banners = listOf(
                BannerModel(
                  id = editingBanner?.id ?: "preview",
                  imageUrl = editingBanner?.imageUrl.orEmpty(),
                  title = titleInput.ifBlank { "معاينة" },
                  linkUrl = linkUrlInput.trim().ifBlank { null },
                  durationSeconds = durationInput.toIntOrNull()?.coerceIn(1, 120) ?: 5,
                  displayEffect = selectedEffect,
                  autoRepeatReveal = if (selectedEffect.supportsAutoRepeatReveal) autoRepeatReveal else false,
                )
              ),
              aspectRatio = TOP_AD_BANNER_ASPECT_RATIO,
              replayKey = replayKey,
              imageModelOverride = previewModel,
              onBannerClick = {},
            )
            pickedImage?.let {
              Text(
                text = "الملف الجاهز: ${it.summaryLabel}",
                color = Color(0xFF2E7D32),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                localMessage = null
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              enabled = !busy,
              colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("top_ads_pick_image_button"),
            ) {
              Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = WhiteText, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = when {
                  isProcessingImage -> "جارٍ التجهيز..."
                  previewModel != null -> "تغيير من المعرض"
                  else -> "من المعرض"
                },
                color = WhiteText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            OutlinedButton(
              onClick = {
                localMessage = null
                documentImageLauncher.launch(arrayOf("image/*"))
              },
              enabled = !busy,
              border = BorderStroke(1.2.dp, DarkPetrolGreen),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("top_ads_pick_file_button"),
            ) {
              Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "ملفات الجهاز (GIF/WebP/كل الصيغ)",
                color = DarkPetrolGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Text(
            text = "المقاس المعتمد: ${TOP_AD_BANNER_WIDTH}×${TOP_AD_BANNER_HEIGHT} بكسل. عند رفع أي صورة تُضبط تلقائياً لتملأ المقاس الكامل بدون تصغير أو أطراف مموهة أو اقتصاص (يدعم JPG وPNG وGIF وWebP المتحركة والثابتة وHEIC وAVIF وBMP).",
            color = DarkTextOnGold,
            fontSize = 11.sp,
          )
        }

        OutlinedTextField(
          value = linkUrlInput,
          onValueChange = { linkUrlInput = it; localMessage = null },
          label = { Text("الرابط عند الضغط على الصورة (يدعم الروابط الخارجية)") },
          placeholder = { Text("https://example.com أو wa.me/967...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("top_ads_link_input"),
        )

        OutlinedTextField(
          value = titleInput,
          onValueChange = { titleInput = it },
          label = { Text("عنوان تعريفي للبطاقة (اختياري)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("top_ads_title_input"),
        )

        OutlinedTextField(
          value = durationInput,
          onValueChange = { input ->
            if (input.isEmpty() || input.all { it.isDigit() }) {
              durationInput = input.take(3)
            }
          },
          label = { Text("مدة عرض البطاقة بالثواني (1 إلى 120 ثانية)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("top_ads_duration_input"),
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          listOf(3, 5, 8, 10, 15, 30).forEach { seconds ->
            val isSelected = durationInput == seconds.toString()
            OutlinedButton(
              onClick = { durationInput = seconds.toString() },
              enabled = !busy,
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (isSelected) DarkPetrolGreen else Color.White,
                contentColor = if (isSelected) WhiteText else DarkPetrolGreen,
              ),
              border = BorderStroke(1.dp, DarkPetrolGreen),
              shape = RoundedCornerShape(50),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("$seconds ث", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }

        HorizontalDivider(color = DarkPetrolGreen.copy(alpha = 0.12f))
        Text(
          text = "طريقة عرض البطاقة داخل المساحة:",
          color = DarkPetrolGreen,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          TopAdDisplayEffect.entries.forEach { effect ->
            val isSelected = selectedEffect == effect
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = !busy) {
                  selectedEffect = effect
                  replayKey++
                }
                .testTag("top_ads_effect_option_${effect.key}"),
              shape = RoundedCornerShape(10.dp),
              color = if (isSelected) CreamGoldSelected else Color(0xFFFAFAFA),
              border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.16f),
              ),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                RadioButton(
                  selected = isSelected,
                  onClick = null,
                  colors = RadioButtonDefaults.colors(selectedColor = DarkPetrolGreen),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = effect.label,
                    color = DarkPetrolGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = effect.description,
                    color = DarkTextOnGold,
                    fontSize = 11.sp,
                  )
                }
              }
            }
          }
        }

        if (selectedEffect.supportsAutoRepeatReveal) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable(enabled = !busy) {
                autoRepeatReveal = !autoRepeatReveal
                replayKey++
              }
              .testTag("top_ads_auto_repeat_reveal_checkbox"),
            shape = RoundedCornerShape(10.dp),
            color = if (autoRepeatReveal) CreamGoldSelected else Color(0xFFFAFAFA),
            border = BorderStroke(
              width = if (autoRepeatReveal) 1.5.dp else 1.dp,
              color = if (autoRepeatReveal) DarkPetrolGreen else DarkPetrolGreen.copy(alpha = 0.2f),
            ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Checkbox(
                checked = autoRepeatReveal,
                onCheckedChange = null,
                enabled = !busy,
                colors = CheckboxDefaults.colors(checkedColor = DarkPetrolGreen),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "تكرار الكشف تلقائياً (مرحلتان)",
                  color = DarkPetrolGreen,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "يعيد حركة الكشف مرتين من اتجاهين متعاكسين ضمن نفس مدة البطاقة الإجمالية.",
                  color = DarkTextOnGold,
                  fontSize = 11.sp,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("تفعيل البطاقة للعرض", color = DarkPetrolGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("يمكنك إيقاف البطاقة مؤقتاً دون حذفها", color = DarkTextOnGold, fontSize = 11.sp)
          }
          Switch(
            checked = cardIsActive,
            onCheckedChange = { cardIsActive = it },
            enabled = !busy,
            colors = SwitchDefaults.colors(
              checkedThumbColor = WhiteText,
              checkedTrackColor = DarkPetrolGreen,
            ),
            modifier = Modifier.testTag("top_ads_card_active_switch"),
          )
        }

        Button(
          onClick = {
            localMessage = null
            localMessageIsError = false
            val parsedDuration = durationInput.toIntOrNull()
            if (parsedDuration == null || parsedDuration !in 1..120) {
              localMessage = "أدخل مدة عرض صحيحة بالثواني بين 1 و 120"
              localMessageIsError = true
              return@Button
            }
            val rawLink = linkUrlInput.trim()
            if (rawLink.isNotEmpty() && normalizeExternalAdUrl(rawLink) == null) {
              localMessage = "الرابط غير صالح؛ أدخل رابطاً يبدأ بـ https:// أو http://"
              localMessageIsError = true
              return@Button
            }
            val editing = editingBanner
            if (editing == null && pickedImage == null) {
              localMessage = "اختر صورة للبطاقة الإعلانية من جهازك أولاً"
              localMessageIsError = true
              return@Button
            }
            val nextSortOrder = editing?.sortOrder ?: ((banners.maxOfOrNull { it.sortOrder } ?: -1L) + 1L)
            onSaveCard(
              editing?.id,
              pickedImage?.bytes,
              pickedImage?.mimeType,
              titleInput.trim().ifBlank { null },
              rawLink.ifBlank { null },
              parsedDuration,
              selectedEffect,
              nextSortOrder,
              cardIsActive,
              if (selectedEffect.supportsAutoRepeatReveal) autoRepeatReveal else false,
            ) {
              resetEditorForm()
            }
          },
          enabled = !busy,
          colors = ButtonDefaults.buttonColors(containerColor = DarkPetrolGreen),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("top_ads_save_card_button"),
        ) {
          if (isSaving) {
            CircularProgressIndicator(color = WhiteText, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            text = if (editingBanner == null) "إضافة البطاقة وحفظها" else "حفظ تعديلات البطاقة",
            color = WhiteText,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }

    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

    val displayMsg = localMessage ?: feedback
    val displayIsError = if (localMessage != null) localMessageIsError else feedbackIsError
    displayMsg?.let { msg ->
      Surface(
        modifier = Modifier.fillMaxWidth().testTag(if (displayIsError) "top_ads_error_feedback" else "top_ads_success_feedback"),
        shape = RoundedCornerShape(10.dp),
        color = if (displayIsError) Color(0xFFFFEBEE) else Color(0xFFE8F5E9),
        border = BorderStroke(
          1.dp,
          if (displayIsError) SoftErrorRed.copy(alpha = 0.4f) else DarkPetrolGreen.copy(alpha = 0.25f),
        ),
      ) {
        Text(
          text = msg,
          color = if (displayIsError) SoftErrorRed else DarkPetrolGreen,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(10.dp),
        )
      }
    }

    // 3. Existing Top Ad Cards List
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = Color.White,
      border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.16f)),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "البطاقات المضافة (${banners.size})",
          color = DarkPetrolGreen,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "تُعرض البطاقات المفعلة بالتسلسل حسب مدة كل بطاقة بالثواني، وعند انتهاء آخر بطاقة يعود العرض تلقائياً للأولى.",
          color = DarkTextOnGold,
          fontSize = 11.sp,
        )

        if (banners.isEmpty()) {
          Text(
            text = "لا توجد بطاقات إعلانية علوية مضافة بعد. ارفع صورة من النموذج أعلاه لإضافة أول بطاقة.",
            color = DarkTextOnGold,
            fontSize = 13.sp,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        } else {
          banners.forEachIndexed { index, banner ->
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("top_ad_admin_card_${banner.id}"),
              shape = RoundedCornerShape(12.dp),
              color = if (banner.isActive) Color(0xFFFAF8F2) else Color(0xFFF3F3F3),
              border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.18f)),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier = Modifier
                      .width(110.dp)
                      .aspectRatio(TOP_AD_BANNER_ASPECT_RATIO)
                      .clip(RoundedCornerShape(10.dp))
                      .background(Color(0xFFE0E0E0)),
                  ) {
                    AsyncImage(
                      model = banner.imageUrl,
                      imageLoader = imageLoader,
                      contentDescription = banner.title ?: "بطاقة إعلان ${index + 1}",
                      contentScale = ContentScale.FillBounds,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                      text = banner.title?.takeIf { it.isNotBlank() } ?: "بطاقة إعلان #${index + 1}",
                      color = DarkPetrolGreen,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val repeatLabel =
                      if (banner.autoRepeatReveal && banner.displayEffect.supportsAutoRepeatReveal) {
                        " • تكرار الكشف"
                      } else {
                        ""
                      }
                    Text(
                      text = "${banner.displayEffect.label} • ${banner.durationSeconds} ثانية$repeatLabel",
                      color = DarkTextOnGold,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                    if (!banner.linkUrl.isNullOrBlank()) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                          contentDescription = null,
                          tint = DarkPetrolGreen,
                          modifier = Modifier.size(12.dp),
                        )
                        Text(
                          text = banner.linkUrl,
                          color = DarkPetrolGreen,
                          fontSize = 11.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                    Text(
                      text = if (banner.isActive) "الحالة: مفعلة" else "الحالة: متوقفة مؤقتاً",
                      color = if (banner.isActive) Color(0xFF2E7D32) else SoftErrorRed,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  if (banners.size > 1) {
                    IconButton(
                      onClick = { onMoveCard(banner.id, true) },
                      enabled = !busy && index > 0,
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(
                        Icons.Filled.ArrowUpward,
                        contentDescription = "تقديم البطاقة",
                        tint = if (index > 0) DarkPetrolGreen else Color.Gray,
                      )
                    }
                    IconButton(
                      onClick = { onMoveCard(banner.id, false) },
                      enabled = !busy && index < banners.lastIndex,
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(
                        Icons.Filled.ArrowDownward,
                        contentDescription = "تأخير البطاقة",
                        tint = if (index < banners.lastIndex) DarkPetrolGreen else Color.Gray,
                      )
                    }
                  }
                  OutlinedButton(
                    onClick = { startEditing(banner) },
                    enabled = !busy,
                    border = BorderStroke(1.dp, DarkPetrolGreen),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = DarkPetrolGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تعديل", color = DarkPetrolGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                  }
                  OutlinedButton(
                    onClick = {
                      onSaveCard(
                        banner.id,
                        null,
                        null,
                        banner.title,
                        banner.linkUrl,
                        banner.durationSeconds,
                        banner.displayEffect,
                        banner.sortOrder,
                        !banner.isActive,
                        banner.autoRepeatReveal && banner.displayEffect.supportsAutoRepeatReveal,
                        {},
                      )
                    },
                    enabled = !busy,
                    border = BorderStroke(1.dp, DarkPetrolGreen.copy(alpha = 0.5f)),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Text(
                      text = if (banner.isActive) "إيقاف" else "تفعيل",
                      color = DarkPetrolGreen,
                      fontWeight = FontWeight.Bold,
                      fontSize = 12.sp,
                    )
                  }
                  OutlinedButton(
                    onClick = { pendingDeleteBanner = banner },
                    enabled = !busy,
                    border = BorderStroke(1.dp, SoftErrorRed),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = SoftErrorRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حذف", color = SoftErrorRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  pendingDeleteBanner?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteBanner = null },
      containerColor = CreamGoldSelected,
      title = { Text("حذف البطاقة الإعلانية", color = SoftErrorRed, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = "هل تريد حذف \"${target.title?.takeIf { it.isNotBlank() } ?: "هذه البطاقة الإعلانية"}\" نهائياً من المساحة العلوية؟",
          color = DarkTextOnGold,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (editingBanner?.id == target.id) {
              resetEditorForm()
            }
            onDeleteCard(target.id)
            pendingDeleteBanner = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = SoftErrorRed),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("نعم، احذف", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDeleteBanner = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("إلغاء", color = DarkPetrolGreen, fontWeight = FontWeight.Bold)
        }
      },
    )
  }
}

internal fun isGifImageBytes(bytes: ByteArray): Boolean {
  if (bytes.size < 6) return false
  val header = String(bytes, 0, 6, Charsets.US_ASCII)
  return header == "GIF87a" || header == "GIF89a"
}

internal fun isWebPImageBytes(bytes: ByteArray): Boolean {
  if (bytes.size < 12) return false
  val riff = String(bytes, 0, 4, Charsets.US_ASCII)
  val webp = String(bytes, 8, 4, Charsets.US_ASCII)
  return riff == "RIFF" && webp == "WEBP"
}

internal fun isAnimatedWebPImageBytes(bytes: ByteArray): Boolean {
  if (!isWebPImageBytes(bytes) || bytes.size < 21) return false
  val firstChunk = String(bytes, 12, 4, Charsets.US_ASCII)
  if (firstChunk == "VP8X" && (bytes[20].toInt() and 0x02) != 0) {
    return true
  }
  val scanLen = minOf(bytes.size, 65_536)
  val ascii = String(bytes, 0, scanLen, Charsets.ISO_8859_1)
  return ascii.contains("ANIM")
}

private fun queryDisplayName(context: Context, uri: Uri): String {
  return runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) cursor.getString(idx) else null
      } else {
        null
      }
    }
  }.getOrNull().orEmpty().lowercase()
}

private fun decodeStaticTopAdBitmap(raw: ByteArray): Bitmap? {
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
  if (bounds.outWidth > 0 && bounds.outHeight > 0) {
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 2400 || bounds.outHeight / sampleSize > 2400) {
      sampleSize *= 2
    }
    val decodeOptions = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOptions)?.let { return it }
  }
  if (Build.VERSION.SDK_INT >= 28) {
    return runCatching {
      val source = ImageDecoder.createSource(ByteBuffer.wrap(raw))
      ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width
        val h = info.size.height
        if (w > 2400 || h > 2400) {
          val ratio = maxOf(w / 2400f, h / 2400f)
          decoder.setTargetSize(
            (w / ratio).toInt().coerceAtLeast(1),
            (h / ratio).toInt().coerceAtLeast(1),
          )
        }
      }
    }.getOrNull()
  }
  return null
}

private fun prepareTopAdImage(context: Context, uri: Uri): PreparedTopAdImage {
  val detectedMime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
  val displayName = queryDisplayName(context, uri)
  val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    ?: throw IllegalArgumentException("تعذر قراءة الصورة المحددة")
  require(raw.isNotEmpty() && raw.size <= 12 * 1024 * 1024) {
    "حجم الملف كبير جداً؛ اختر ملفاً لا يتجاوز 12 ميغابايت"
  }

  // Preserve animated GIF and animated WebP frames without flattening
  if (isGifImageBytes(raw) || detectedMime == "image/gif" || displayName.endsWith(".gif")) {
    require(raw.size <= 10 * 1024 * 1024) {
      "حجم صورة GIF المتحركة يجب ألا يتجاوز 10 ميغابايت"
    }
    return PreparedTopAdImage(
      bytes = raw,
      mimeType = "image/gif",
      summaryLabel = "صورة GIF متحركة (${maxOf(1, raw.size / 1024)} KB)",
      isAnimated = true,
    )
  }

  if (isAnimatedWebPImageBytes(raw)) {
    require(raw.size <= 10 * 1024 * 1024) {
      "حجم صورة WebP المتحركة يجب ألا يتجاوز 10 ميغابايت"
    }
    return PreparedTopAdImage(
      bytes = raw,
      mimeType = "image/webp",
      summaryLabel = "صورة WebP متحركة (${maxOf(1, raw.size / 1024)} KB)",
      isAnimated = true,
    )
  }

  val isWebPSource = isWebPImageBytes(raw) || detectedMime == "image/webp" || displayName.endsWith(".webp")

  // Any other image type (JPG/JPEG, PNG, static WebP, HEIC, HEIF, AVIF, BMP, etc.):
  // decode, apply EXIF orientation, resize directly to exact 1200x1000 without cropping or blurred margins, and compress cleanly.
  val exifOrientation = runCatching {
    ExifInterface(ByteArrayInputStream(raw))
      .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
  }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

  val decoded = decodeStaticTopAdBitmap(raw)
    ?: throw IllegalArgumentException("ملف الصورة غير صالح أو صيغته غير مدعومة على هذا الجهاز")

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
  val oriented = if (!matrix.isIdentity) {
    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
      if (it !== decoded) decoded.recycle()
    }
  } else {
    decoded
  }

  val keepAlphaAsWebP = isWebPSource || oriented.hasAlpha()
  val normalized = fitTopAdBitmapToExactSpace(
    source = oriented,
    targetWidth = TOP_AD_BANNER_WIDTH,
    targetHeight = TOP_AD_BANNER_HEIGHT,
  )
  oriented.recycle()

  val compressFormat = if (keepAlphaAsWebP) {
    if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
    else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
  } else {
    Bitmap.CompressFormat.JPEG
  }
  val outputMime = if (keepAlphaAsWebP) "image/webp" else "image/jpeg"

  var quality = 86
  var compressed: ByteArray
  while (true) {
    val output = ByteArrayOutputStream()
    normalized.compress(compressFormat, quality, output)
    compressed = output.toByteArray()
    if (compressed.size <= 1_200_000 || quality <= 60) break
    quality -= 8
  }
  normalized.recycle()

  require(compressed.size <= 8 * 1024 * 1024) {
    "الصورة الناتجة كبيرة جداً؛ اختر صورة أصغر"
  }
  val formatLabel = if (keepAlphaAsWebP) "WebP" else "JPEG"
  return PreparedTopAdImage(
    bytes = compressed,
    mimeType = outputMime,
    summaryLabel = "صورة $formatLabel كاملة بدون اقتصاص ${TOP_AD_BANNER_WIDTH}×${TOP_AD_BANNER_HEIGHT} (${maxOf(1, compressed.size / 1024)} KB)",
    isAnimated = false,
  )
}

/**
 * Resizes [source] directly to an exact [targetWidth] x [targetHeight] bitmap
 * filling the entire frame edge-to-edge with no shrinking, no blurred margins,
 * and no cropping of any part of [source].
 */
internal fun fitTopAdBitmapToExactSpace(
  source: Bitmap,
  targetWidth: Int = TOP_AD_BANNER_WIDTH,
  targetHeight: Int = TOP_AD_BANNER_HEIGHT,
): Bitmap {
  require(source.width > 0 && source.height > 0) { "ملف الصورة غير صالح" }
  require(targetWidth > 0 && targetHeight > 0) { "أبعاد المساحة الإعلانية غير صالحة" }

  if (source.width == targetWidth && source.height == targetHeight) {
    return source.copy(Bitmap.Config.ARGB_8888, false)
  }

  val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
  val canvas = Canvas(output)
  val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  canvas.drawBitmap(
    source,
    null,
    RectF(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat()),
    paint,
  )
  return output
}
