package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.VerificationDoc
import com.example.model.VerificationStatus
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihAmberLight
import com.example.ui.theme.SallihAmberWarning
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihBlueLight
import com.example.ui.theme.SallihBlueSecondary
import com.example.ui.theme.SallihGreenAccent
import com.example.ui.theme.SallihRedError
import com.example.ui.theme.SallihRedLight
import com.example.ui.theme.SallihSlate100
import com.example.ui.theme.SallihSlate200
import com.example.ui.theme.SallihSlate400
import com.example.ui.theme.SallihSlate500
import com.example.ui.theme.SallihSlate900
import com.example.ui.theme.SallihSurface
import com.example.ui.theme.SallihTealContainer
import com.example.ui.theme.SallihTealDark
import com.example.ui.theme.SallihTealLight
import com.example.ui.theme.SallihTealPrimary

@Composable
fun ProfileAndVerificationScreen(
  state: SulhUiState,
  onUploadDoc: (String) -> Unit,
  onSubmitVerification: () -> Unit,
  onUpdateCoverageRadius: (Int) -> Unit,
  onToggleAutoAccept: () -> Unit,
  onNavigateToScreen: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var radiusSlider by remember { mutableStateOf(state.coverageRadiusKm.toFloat()) }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 1. Profile Bio Card
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SallihSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(SallihTealLight),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "ع",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = SallihTealPrimary
              )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = state.technicianName,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                  imageVector = Icons.Default.Verified,
                  contentDescription = "موثق",
                  tint = SallihTealPrimary,
                  modifier = Modifier.size(16.dp)
                )
              }
              Text(
                text = state.technicianProfession,
                fontSize = 11.sp,
                color = SallihSlate500
              )
              Text(
                text = "${state.technicianCity} • باقة ${state.activePlan.titleAr}",
                fontSize = 10.sp,
                color = SallihTealDark,
                fontWeight = FontWeight.Medium
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Divider(color = SallihSlate200)
          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("التقييم", fontSize = 10.sp, color = SallihSlate500)
              Text("${state.averageRating} ★", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SallihTealPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("الطلبات المنفذة", fontSize = 10.sp, color = SallihSlate500)
              Text("${state.completedOrdersThisMonth}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SallihTealPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("حالة الحساب", fontSize = 10.sp, color = SallihSlate500)
              Text("معتمد ومفعل", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
            }
          }
        }
      }
    }

    // 2. Verification Checklist & Document Simulation
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SallihSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "ملف التحقق والاعتماد المهني",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = SallihSlate900
              )
            }

            Surface(
              shape = RoundedCornerShape(6.dp),
              color = when (state.verificationStatus) {
                VerificationStatus.VERIFIED -> SallihTealLight
                VerificationStatus.UNDER_REVIEW -> SallihTealContainer
                else -> SallihSlate100
              }
            ) {
              Text(
                text = state.verificationStatus.titleAr,
                color = when (state.verificationStatus) {
                  VerificationStatus.VERIFIED -> SallihTealDark
                  VerificationStatus.UNDER_REVIEW -> SallihTealDark
                  else -> SallihSlate500
                },
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "المستندات المطلوبة للتوثيق والحصول على شارة الفني المعتمد وأولوية الطلبات:",
            fontSize = 10.5.sp,
            color = SallihSlate500
          )

          Spacer(modifier = Modifier.height(10.dp))

          state.verificationDocs.forEach { doc ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (doc.isUploaded) SallihSlate100 else SallihRedLight)
                .padding(8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = if (doc.isUploaded) Icons.Default.CheckCircle else Icons.Default.HourglassTop,
                    contentDescription = null,
                    tint = if (doc.isUploaded) SallihTealPrimary else SallihRedError,
                    modifier = Modifier.size(13.dp)
                  )
                  Spacer(modifier = Modifier.width(5.dp))
                  Text(text = doc.titleAr, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
                }
                Text(text = doc.statusText, fontSize = 9.5.sp, color = SallihSlate500)
              }

              OutlinedButton(
                onClick = { onUploadDoc(doc.id) },
                shape = RoundedCornerShape(6.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihTealDark),
                modifier = Modifier.testTag("upload_doc_btn_${doc.id}")
              ) {
                Icon(imageVector = Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(text = if (doc.isUploaded) "تحديث" else "رفع", fontSize = 10.sp)
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          Button(
            onClick = onSubmitVerification,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("submit_verification_sim_btn")
          ) {
            Text("محاكاة: إرسال واعتماد التحقق فورياً", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // 3. Coverage Radius & Settings
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SallihSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "نطاق التغطية الجغرافية للطلبات",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = SallihSlate900
            )
            Text(
              text = "${radiusSlider.toInt()} كم",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = SallihTealPrimary
            )
          }

          Slider(
            value = radiusSlider,
            onValueChange = {
              radiusSlider = it
              onUpdateCoverageRadius(it.toInt())
            },
            valueRange = 5f..40f,
            steps = 7,
            colors = SliderDefaults.colors(
              thumbColor = SallihTealPrimary,
              activeTrackColor = SallihTealPrimary,
              inactiveTrackColor = SallihSlate200
            )
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text("5 كم (الحي فقط)", fontSize = 9.sp, color = SallihSlate400)
            Text("20 كم (شمال الرياض)", fontSize = 9.sp, color = SallihTealPrimary)
            Text("40 كم (كامل المدينة)", fontSize = 9.sp, color = SallihSlate400)
          }

          Spacer(modifier = Modifier.height(10.dp))
          Divider(color = SallihSlate200)
          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("القبول التلقائي للطلبات الفورية", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = SallihSlate900)
              Text("تأكيد الطلبات القريبة فورياً دون انتظار القبول اليدوي", fontSize = 9.5.sp, color = SallihSlate500)
            }
            Switch(
              checked = state.autoAcceptInstantOrders,
              onCheckedChange = { onToggleAutoAccept() },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SallihTealPrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = SallihSlate200
              )
            )
          }
        }
      }
    }
  }
}
