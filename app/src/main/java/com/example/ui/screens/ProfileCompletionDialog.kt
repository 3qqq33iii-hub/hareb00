package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkPetrolGreen
import com.example.ui.theme.DarkTextOnGold
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftErrorRed
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.WhiteText

@Composable
fun ProfileCompletionDialog(
  isLoading: Boolean,
  initialFullName: String = "",
  isDismissible: Boolean = false,
  onDismiss: () -> Unit = {},
  onSave: (String) -> Unit,
) {
  var fullName by remember(initialFullName) { mutableStateOf(initialFullName) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = {
      if (isDismissible && !isLoading) onDismiss()
    },
    title = {
      Text(
        text = if (isDismissible) "تعديل بيانات الحساب" else "أهلاً وسهلاً بكم في متجر حريب",
        color = DarkPetrolGreen,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column {
        Text(
          text = "أهلاً وسهلاً بكم في متجر حريب\nنتمنى لكم وقتاً ممتعاً وتسوق بأفضل الأسعار\nأتمنى من الجميع ترك أثراً طيباً\nوالالتزام بقوانين المتجر",
          color = DarkTextOnGold,
          fontSize = 13.sp,
          lineHeight = 20.sp,
          fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(14.dp))
        Text(
          text = "أدخل اسمك الذي سيظهر في التطبيق وفي بطاقات الإعلانات الخاصة بك:",
          color = Color.DarkGray,
          fontSize = 13.sp,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it; error = null },
          label = { Text("الاسم الكامل") },
          singleLine = true,
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth().testTag("profile_fullname_input"),
        )
        if (error != null) {
          Spacer(Modifier.height(8.dp))
          Text(error!!, color = SoftErrorRed, fontSize = 13.sp)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val trimmed = fullName.trim()
          if (trimmed.length < 2) {
            error = "اكتب اسماً صحيحاً من حرفين على الأقل"
          } else {
            onSave(trimmed)
          }
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
        modifier = Modifier.testTag("profile_save_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            color = WhiteText,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Text("حفظ ومتابعة", color = WhiteText, fontWeight = FontWeight.Bold)
        }
      }
    },
    dismissButton =
      if (isDismissible) {
        {
          TextButton(onClick = onDismiss, enabled = !isLoading) {
            Text("إلغاء", color = DarkPetrolGreen)
          }
        }
      } else {
        null
      },
    containerColor = PureWhite,
  )
}
