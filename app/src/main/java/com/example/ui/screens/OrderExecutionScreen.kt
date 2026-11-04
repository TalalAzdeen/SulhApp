package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.material.icons.filled.Store
import com.example.model.OrderItem
import com.example.model.OrderStatus
import com.example.model.SparePartShop
import com.example.model.SparePartItem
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
fun OrderExecutionScreen(
  order: OrderItem,
  sparePartShops: List<SparePartShop> = emptyList(),
  onBack: () -> Unit,
  onStartTrip: () -> Unit,
  onMarkArrived: () -> Unit,
  onStartWork: () -> Unit,
  onRequestExtraWork: (String, Double, String, String, String, String) -> Unit,
  onAddPhoto: (Boolean) -> Unit,
  onCompleteOrder: () -> Unit,
  onCollectPayment: (String) -> Unit,
  onOpenChat: () -> Unit,
  modifier: Modifier = Modifier
) {
  var showExtraWorkDialog by remember { mutableStateOf(false) }
  var showSparePartsShopsDialog by remember { mutableStateOf(false) }
  var showPaymentDialog by remember { mutableStateOf(false) }
  var showInvoiceDialog by remember { mutableStateOf(false) }

  var selectedShopIndex by remember { mutableStateOf(0) }
  val activeShop = sparePartShops.getOrNull(selectedShopIndex) ?: sparePartShops.firstOrNull()

  var extraTitle by remember { mutableStateOf("استبدال محبس زاوية نحاسي أصلي") }
  var extraPrice by remember { mutableStateOf("65") }
  var extraReason by remember { mutableStateOf("المحبس القديم تالف ويسبب تسريباً خفياً خلف المغسلة") }
  var extraBrand by remember { mutableStateOf("إيطالي أصلي معتمد (Arco)") }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    // Top Bar Header
    Surface(
      color = SallihSurface,
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("back_from_execution_btn")) {
          Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "رجوع", tint = SallihSlate900)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "تنفيذ الطلب #${order.id}",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = SallihSlate900
          )
          Text(
            text = order.serviceTitle,
            fontSize = 11.sp,
            color = SallihSlate500
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(order.status.badgeColor).copy(alpha = 0.12f)
        ) {
          Text(
            text = order.status.titleAr,
            color = Color(order.status.badgeColor),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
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
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // 1. Simulated Interactive Map & Route Section
      item {
        com.example.ui.components.InteractiveMapView(
          districtName = order.district,
          destinationAddress = order.addressDetail,
          distanceKm = order.distanceKm,
          etaMinutes = order.etaMinutes,
          currentStreetName = "طريق الأمير سعود بن مقرن",
          turnInstruction = "بعد 350 متر انعطف يميناً إلى شارع القادسية",
          speedKmH = 42,
          isClientView = false,
          modifier = Modifier.fillMaxWidth()
        )
      }

      // 2. Customer Contact Card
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
              Column {
                Text(
                  text = order.customerName,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
                Text(
                  text = "${order.addressDetail} (${order.district})",
                  fontSize = 11.sp,
                  color = SallihSlate500
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                  onClick = onOpenChat,
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihTealDark),
                  modifier = Modifier.testTag("chat_customer_btn")
                ) {
                  Icon(imageVector = Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("المحادثة", fontSize = 11.sp)
                }

                Button(
                  onClick = { /* simulated direct phone call */ },
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                  modifier = Modifier.testTag("call_customer_btn")
                ) {
                  Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("اتصال", fontSize = 11.sp)
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = SallihSlate100
            ) {
              Text(
                text = "ملاحظة العميل: \"${order.clientNote}\"",
                fontSize = 10.5.sp,
                color = SallihSlate500,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
              )
            }
          }
        }
      }

      // 3. Extra Work & Parts Section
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
              Column {
                Text(
                  text = "الأعمال الإضافية وقطع الغيار",
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
                Text(
                  text = "اختيار قطع الغيار من محلات الوفاق المعتمدة",
                  fontSize = 9.5.sp,
                  color = SallihSlate500
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                  onClick = { showSparePartsShopsDialog = true },
                  shape = RoundedCornerShape(6.dp),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihTealDark),
                  modifier = Modifier.testTag("open_spare_shops_btn")
                ) {
                  Icon(imageVector = Icons.Default.Store, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text("محلات الوفاق", fontSize = 10.sp)
                }

                Button(
                  onClick = { showExtraWorkDialog = true },
                  shape = RoundedCornerShape(6.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                  modifier = Modifier.testTag("add_extra_work_btn")
                ) {
                  Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(12.dp))
                  Spacer(modifier = Modifier.width(3.dp))
                  Text("طلب قطعة / عمل", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
              }
            }

            if (order.extraWorks.isEmpty()) {
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "لم تتم إضافة قطع غيار بعد. يمكنك اختيار قطع الغيار مباشرة من أقرب فرع لمحلات الوفاق وإرسالها للعميل للموافقة.",
                fontSize = 10.5.sp,
                color = SallihSlate400
              )
            } else {
              Spacer(modifier = Modifier.height(10.dp))
              order.extraWorks.forEach { extra ->
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SallihTealLight)
                    .border(1.dp, SallihTealContainer, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = extra.title,
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = SallihTealDark
                    )
                    if (!extra.shopName.isNullOrEmpty()) {
                      Text(
                        text = "المصدر: ${extra.shopName}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SallihTealPrimary
                      )
                    }
                    if (!extra.shopLocation.isNullOrEmpty()) {
                      Text(
                        text = "الموقع: ${extra.shopLocation}",
                        fontSize = 9.sp,
                        color = SallihSlate500
                      )
                    }
                    Text(
                      text = extra.reason,
                      fontSize = 9.5.sp,
                      color = SallihSlate500
                    )
                    Text(
                      text = if (extra.isApprovedByClient) "✓ وافق العميل رسمياً على القطعة" else "بانتظار موافقة العميل...",
                      fontSize = 9.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (extra.isApprovedByClient) SallihTealPrimary else SallihAmberWarning
                    )
                  }

                  Text(
                    text = "+${extra.priceSar.toInt()} ر.س",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihTealDark
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
              }
            }
          }
        }
      }

      // 4. Photo Documentation Before & After
      item {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "توثيق العمل بالصور (ضمان صلح)",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = SallihSlate900
            )
            Text(
              text = "احرص على رفع صور واضحة قبل البدء وبعد إنهاء الإصلاح",
              fontSize = 10.5.sp,
              color = SallihSlate500
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // Before Photos
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = SallihTealLight,
                border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
                modifier = Modifier
                  .weight(1f)
                  .clickable { onAddPhoto(false) }
                  .testTag("add_photo_before_btn")
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(20.dp))
                  Spacer(modifier = Modifier.height(4.dp))
                  Text("صور قبل العمل", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                  Text("${order.beforePhotos.size} صور مرفوعة", fontSize = 9.5.sp, color = SallihSlate500)
                }
              }

              // After Photos
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = SallihTealLight,
                border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
                modifier = Modifier
                  .weight(1f)
                  .clickable { onAddPhoto(true) }
                  .testTag("add_photo_after_btn")
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(20.dp))
                  Spacer(modifier = Modifier.height(4.dp))
                  Text("صور بعد العمل", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                  Text("${order.afterPhotos.size} صور مرفوعة", fontSize = 9.5.sp, color = SallihTealPrimary)
                }
              }
            }
          }
        }
      }

      // 5. Total Price & Financial Breakdown
      item {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "الملخص المالي للفاتورة",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = SallihSlate900
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("قيمة أجور اليد الأساسية:", fontSize = 11.sp, color = SallihSlate500)
              Text("${order.basePriceSar.toInt()} ر.س", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SallihSlate900)
            }

            if (order.extraWorks.isNotEmpty()) {
              Spacer(modifier = Modifier.height(4.dp))
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("إجمالي الأعمال الإضافية وقطع الغيار:", fontSize = 11.sp, color = SallihSlate500)
                Text("+${order.extraWorks.filter { it.isApprovedByClient }.sumOf { it.priceSar }.toInt()} ر.س", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = SallihSlate900)
              }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("ضريبة القيمة المضافة (15% مشمولة):", fontSize = 10.5.sp, color = SallihSlate400)
              val vat = order.totalAmountSar * 0.15 / 1.15
              Text("${String.format("%.2f", vat)} ر.س", fontSize = 10.5.sp, color = SallihSlate400)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = SallihSlate200)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("المبلغ الإجمالي المستحق:", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
              Text("${order.totalAmountSar.toInt()} ر.س", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = SallihTealPrimary)
            }
          }
        }
      }
    }

    // Bottom Sticky Action Control Bar
    Surface(
      color = SallihSurface,
      shadowElevation = 8.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        when (order.status) {
          OrderStatus.ACCEPTED -> {
            Button(
              onClick = onStartTrip,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("action_start_trip")
            ) {
              Icon(imageVector = Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("بدء التحرك نحو موقع العميل", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
          OrderStatus.ON_THE_WAY -> {
            Button(
              onClick = onMarkArrived,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealDark),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("action_mark_arrived")
            ) {
              Icon(imageVector = Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("تسجيل الوصول لموقع العميل", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
          OrderStatus.ARRIVED -> {
            Button(
              onClick = onStartWork,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("action_start_work")
            ) {
              Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("بدء تنفيذ الصيانة والفحص", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
          OrderStatus.IN_PROGRESS, OrderStatus.EXTRA_WORK_PENDING -> {
            Button(
              onClick = onCompleteOrder,
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("action_complete_job")
            ) {
              Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("إنهاء العمل والانتقال للتحصيل", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
          OrderStatus.COMPLETED -> {
            Button(
              onClick = { showPaymentDialog = true },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihAmberWarning),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("action_open_payment")
            ) {
              Icon(imageVector = Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("تحصيل ${order.totalAmountSar.toInt()} ر.س (كاش / إلكتروني)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
          OrderStatus.PAID -> {
            Button(
              onClick = { showInvoiceDialog = true },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihGreenAccent),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("action_view_invoice")
            ) {
              Icon(imageVector = Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("عرض الفاتورة الضريبية الرسمية (تم السداد)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
          else -> {
            Text("الطلب ملغي أو مغلق", fontSize = 12.sp, color = SallihSlate500, modifier = Modifier.padding(8.dp))
          }
        }
      }
    }
  }

  // Dialog: Add Extra Work & Spare Parts
  if (showExtraWorkDialog) {
    AlertDialog(
      onDismissRequest = { showExtraWorkDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(imageVector = Icons.Default.Store, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("طلب قطعة غيار من محلات الوفاق", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
        }
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("اختر فرع محلات الوفاق القريب وموقع القطعة المطلوبة:", fontSize = 10.5.sp, color = SallihSlate500)

          // Branch selector chips
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            sparePartShops.forEachIndexed { idx, shop ->
              val isSelected = selectedShopIndex == idx
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) SallihTealPrimary else SallihSlate100,
                modifier = Modifier
                  .weight(1f)
                  .clickable { selectedShopIndex = idx }
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = shop.district,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color.White else SallihSlate900
                  )
                  Text(
                    text = "${shop.distanceKm} كم",
                    fontSize = 8.5.sp,
                    color = if (isSelected) SallihTealLight else SallihSlate500
                  )
                }
              }
            }
          }

          // Shop details summary banner
          activeShop?.let { shop ->
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = SallihTealLight,
              border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(8.dp)) {
                Text(shop.nameAr, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                Text("الموقع: ${shop.address}", fontSize = 9.sp, color = SallihSlate500)
                Text("الدوام: ${shop.workingHours} • هاتف: ${shop.phone}", fontSize = 8.5.sp, color = SallihTealPrimary)
              }
            }
          }

          OutlinedTextField(
            value = extraTitle,
            onValueChange = { extraTitle = it },
            label = { Text("اسم القطعة المطلوبة", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
              value = extraPrice,
              onValueChange = { extraPrice = it },
              label = { Text("السعر (ر.س)", fontSize = 11.sp) },
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = extraBrand,
              onValueChange = { extraBrand = it },
              label = { Text("الماركة والضمان", fontSize = 11.sp) },
              modifier = Modifier.weight(1.4f)
            )
          }

          OutlinedTextField(
            value = extraReason,
            onValueChange = { extraReason = it },
            label = { Text("سبب الاستبدال ومبرر الفحص للعميل", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val price = extraPrice.toDoubleOrNull() ?: 50.0
            val shop = activeShop
            onRequestExtraWork(
              extraTitle,
              price,
              extraReason,
              shop?.nameAr ?: "محلات الوفاق لقطع الغيار",
              shop?.address ?: "شمال الرياض",
              extraBrand
            )
            showExtraWorkDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary)
        ) {
          Text("إرسال للعميل ومحاكاة الموافقة", fontSize = 11.sp)
        }
      },
      dismissButton = {
        TextButton(onClick = { showExtraWorkDialog = false }) {
          Text("إلغاء", fontSize = 11.sp, color = SallihSlate500)
        }
      }
    )
  }

  // Dialog: Browse All Al-Wefaq Spare Parts Shops & Locations
  if (showSparePartsShopsDialog) {
    AlertDialog(
      onDismissRequest = { showSparePartsShopsDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(imageVector = Icons.Default.Store, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("محلات الوفاق لقطع الغيار ومواقعها", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
        }
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text("فروع ومواقع محلات الوفاق المعتمدة لتوفير القطع الأصلية للعملاء:", fontSize = 10.5.sp, color = SallihSlate500)

          sparePartShops.forEach { shop ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = SallihSurface,
              border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  selectedShopIndex = sparePartShops.indexOf(shop)
                  showSparePartsShopsDialog = false
                  showExtraWorkDialog = true
                }
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(shop.nameAr, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                  Surface(shape = RoundedCornerShape(4.dp), color = SallihTealLight) {
                    Text(
                      text = "${shop.distanceKm} كم",
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      color = SallihTealPrimary,
                      modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                  }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text("الموقع: ${shop.address}", fontSize = 9.5.sp, color = SallihSlate500)
                Text("ساعات العمل: ${shop.workingHours} • تقييم: ${shop.rating} ★", fontSize = 9.sp, color = SallihSlate400)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "أبرز القطع المتوفرة: ${shop.partsAvailable.take(2).joinToString { it.nameAr }}",
                  fontSize = 8.5.sp,
                  color = SallihTealPrimary
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showSparePartsShopsDialog = false
            showExtraWorkDialog = true
          },
          colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary)
        ) {
          Text("اختيار قطعة من الوفاق", fontSize = 11.sp)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSparePartsShopsDialog = false }) {
          Text("إغلاق", fontSize = 11.sp, color = SallihSlate500)
        }
      }
    )
  }

  // Dialog: Collect Payment Simulation
  if (showPaymentDialog) {
    AlertDialog(
      onDismissRequest = { showPaymentDialog = false },
      title = { Text("تحصيل المبلغ (${order.totalAmountSar.toInt()} ر.س)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SallihSlate900) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("اختر طريقة التحصيل لمحاكاة إتمام العملية:", fontSize = 11.5.sp, color = SallihSlate500)

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihTealLight,
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onCollectPayment("سداد إلكتروني (مدى / Apple Pay)")
                showPaymentDialog = false
                showInvoiceDialog = true
              }
              .padding(10.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.Payment, contentDescription = null, tint = SallihTealPrimary)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("محاكاة سداد إلكتروني (مدى / Apple Pay)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                Text("يقوم العميل بالدفع عبر جواله ويتحول الرصيد لمحفظتك", fontSize = 9.5.sp, color = SallihSlate500)
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihTealLight,
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onCollectPayment("نقداً (كاش)")
                showPaymentDialog = false
                showInvoiceDialog = true
              }
              .padding(10.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = SallihTealPrimary)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("استلام المبلغ كاش (نقداً)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                Text("تم استلام ${order.totalAmountSar.toInt()} ر.س يداً بيد من العميل", fontSize = 9.5.sp, color = SallihTealPrimary)
              }
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { showPaymentDialog = false }) { Text("إغلاق", fontSize = 11.sp, color = SallihSlate500) }
      }
    )
  }

  // Dialog: Official Tax Invoice
  if (showInvoiceDialog) {
    AlertDialog(
      onDismissRequest = { showInvoiceDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(imageVector = Icons.Default.Receipt, contentDescription = null, tint = SallihTealPrimary)
          Spacer(modifier = Modifier.width(6.dp))
          Text("فاتورة ضريبية مبسطة - صلح", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
        }
      },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SallihSlate100)
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text("رقم الفاتورة: INV-${order.id}-2026", fontSize = 10.sp, color = SallihSlate400)
          Text("اسم الفني: عبدالله الحربي (معتمد من صلح)", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = SallihSlate900)
          Text("العميل: ${order.customerName} - ${order.district}", fontSize = 10.5.sp, color = SallihSlate500)
          Text("طريقة السداد: ${order.paymentMethod} (مدفوع بالكامل)", fontSize = 10.5.sp, color = SallihGreenAccent, fontWeight = FontWeight.Bold)

          Divider(color = SallihSlate200, thickness = 0.5.dp)

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(order.serviceTitle, fontSize = 10.sp, color = SallihSlate500, modifier = Modifier.weight(1f))
            Text("${order.basePriceSar.toInt()} ر.س", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
          }

          order.extraWorks.filter { it.isApprovedByClient }.forEach {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(it.title, fontSize = 10.sp, color = SallihSlate500, modifier = Modifier.weight(1f))
              Text("+${it.priceSar.toInt()} ر.س", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
            }
          }

          Divider(color = SallihSlate200, thickness = 0.5.dp)

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("المبلغ الإجمالي شامل الضريبة:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
            Text("${order.totalAmountSar.toInt()} ر.س", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SallihTealPrimary)
          }

          Spacer(modifier = Modifier.height(4.dp))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(36.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(SallihTealLight),
            contentAlignment = Alignment.Center
          ) {
            Text("✓ الفاتورة معتمدة ومسجلة في هيئة الزكاة والضريبة", fontSize = 9.sp, color = SallihTealDark, fontWeight = FontWeight.Medium)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { showInvoiceDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary)
        ) {
          Text("تم وحفظ الفاتورة", fontSize = 11.sp)
        }
      }
    )
  }
}
