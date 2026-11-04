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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.model.ServiceItem
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihGreenAccent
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
fun ServicesScreen(
  state: SulhUiState,
  onToggleService: (String) -> Unit,
  onAddNewService: (String, String, Double, Int, String) -> Unit,
  onUpgradePlanClick: () -> Unit,
  onNavigateToWaqarPurchase: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  var showAddDialog by remember { mutableStateOf(false) }
  var serviceName by remember { mutableStateOf("") }
  var serviceCategory by remember { mutableStateOf("سباكة") }
  var servicePrice by remember { mutableStateOf("") }
  var serviceDuration by remember { mutableStateOf("45") }
  var serviceDesc by remember { mutableStateOf("") }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    // Waqar Sector Service Purchase Banner
    Card(
      shape = RoundedCornerShape(12.dp),
      colors = CardDefaults.cardColors(containerColor = SallihTealDark),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 8.dp)
        .clickable { onNavigateToWaqarPurchase() }
        .testTag("banner_waqar_services_tab")
    ) {
      Row(
        modifier = Modifier.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "شراء خدمة من وقار في قطاعك الجغرافي",
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
          )
          Text(
            text = "مطابقة أقرب مركز معتمد في قطاعك وحساب المسافة والوقت فورياً",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 10.sp
          )
        }
        Surface(
          color = SallihGreenAccent,
          shape = RoundedCornerShape(8.dp)
        ) {
          Text(
            text = "طلب فوري",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }
    }

    // Top Plan Quota Notice
    Card(
      shape = RoundedCornerShape(0.dp),
      colors = CardDefaults.cardColors(containerColor = SallihTealLight),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "حد صور المعرض لكل خدمة: ${state.activePlan.maxPhotosPerService} صور",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = SallihTealDark
          )
          Text(
            text = "باقة ${state.activePlan.titleAr} - ${state.services.size} خدمات معروضة",
            fontSize = 10.sp,
            color = SallihTealPrimary
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = SallihTealPrimary,
          modifier = Modifier
            .clickable { onUpgradePlanClick() }
            .testTag("services_upgrade_chip")
        ) {
          Text(
            text = "زيادة الحد",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .weight(1f),
      contentPadding = PaddingValues(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "قائمة الخدمات المتاحة للعملاء",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = SallihSlate900
          )

          Button(
            onClick = { showAddDialog = true },
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
            modifier = Modifier.testTag("open_add_service_dialog_btn")
          ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("إضافة خدمة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      items(state.services) { service ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
          elevation = CardDefaults.cardElevation(defaultElevation = 0.8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = service.nameAr,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (service.isActive) SallihSlate900 else SallihSlate400
                )
                Text(
                  text = service.description,
                  fontSize = 10.5.sp,
                  color = SallihSlate500
                )
              }

              Switch(
                checked = service.isActive,
                onCheckedChange = { onToggleService(service.id) },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = SallihTealPrimary,
                  uncheckedThumbColor = Color.White,
                  uncheckedTrackColor = SallihSlate200
                ),
                modifier = Modifier.testTag("switch_service_${service.id}")
              )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = SallihSlate200)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(imageVector = Icons.Default.AccessTime, contentDescription = null, tint = SallihSlate400, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text("${service.estimatedMinutes} دقيقة", fontSize = 10.5.sp, color = SallihSlate500)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null, tint = SallihSlate400, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text("${service.photosCount} صور معروضة", fontSize = 10.5.sp, color = SallihSlate500)
                }
              }

              Text(
                text = "${service.basePriceSar.toInt()} ر.س",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = SallihTealPrimary
              )
            }
          }
        }
      }
    }
  }

  // Add Service Dialog
  if (showAddDialog) {
    AlertDialog(
      onDismissRequest = { showAddDialog = false },
      title = { Text("إضافة خدمة صيانة جديدة", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = serviceName,
            onValueChange = { serviceName = it },
            label = { Text("اسم الخدمة (مثال: تركيب خلاط دش)", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = servicePrice,
            onValueChange = { servicePrice = it },
            label = { Text("السعر الأساسي لأجور اليد (ر.س)", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = serviceDuration,
            onValueChange = { serviceDuration = it },
            label = { Text("المدة التقديرية بالدقائق", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = serviceDesc,
            onValueChange = { serviceDesc = it },
            label = { Text("شرح مختصر عن طريقة التنفيذ والضمان", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (serviceName.isNotBlank()) {
              val p = servicePrice.toDoubleOrNull() ?: 90.0
              val d = serviceDuration.toIntOrNull() ?: 30
              onAddNewService(serviceName, serviceCategory, p, d, serviceDesc)
              showAddDialog = false
              serviceName = ""
              servicePrice = ""
              serviceDesc = ""
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary)
        ) {
          Text("حفظ الخدمة", fontSize = 11.sp)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddDialog = false }) { Text("إلغاء", fontSize = 11.sp, color = SallihSlate500) }
      }
    )
  }
}
