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
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihAmberLight
import com.example.ui.theme.SallihAmberWarning
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihBlueLight
import com.example.ui.theme.SallihBlueSecondary
import com.example.ui.theme.SallihRedError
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
fun ClientSimulationScreen(
  state: SulhUiState,
  onApproveExtraWork: (String) -> Unit,
  onPayInvoice: (String) -> Unit,
  onSubmitRating: (Float, String) -> Unit,
  onBackToTechView: () -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedClientTab by remember { mutableStateOf(0) }
  val clientTabs = listOf("C01 الخريطة", "C02 عمل إضافي", "C04 السداد", "C05 التقييم")

  val currentOrder = state.orders.find { it.id == state.currentExecutingOrderId } ?: state.orders.first()

  var reviewInput by remember { mutableStateOf("فني ممتاز ومحترف جداً، أنجز العمل بسرعة ونظافة عالية.") }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    // Mode Switcher Banner (Client view indicator)
    Surface(
      color = SallihTealDark,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Column {
            Text(
              text = "محاكاة واجهة العميل (محمد العتيبي)",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
            Text(
              text = "شاهد وتفاعل مع ما يراه العميل في جواله",
              fontSize = 9.5.sp,
              color = SallihTealLight
            )
          }
        }

        OutlinedButton(
          onClick = onBackToTechView,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.testTag("exit_client_sim_btn")
        ) {
          Text("العودة للفني", fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    TabRow(
      selectedTabIndex = selectedClientTab,
      containerColor = SallihSurface,
      contentColor = SallihTealPrimary
    ) {
      clientTabs.forEachIndexed { index, title ->
        Tab(
          selected = selectedClientTab == index,
          onClick = { selectedClientTab = index },
          text = {
            Text(
              text = title,
              fontSize = 11.sp,
              fontWeight = if (selectedClientTab == index) FontWeight.Bold else FontWeight.Normal,
              color = if (selectedClientTab == index) SallihTealPrimary else SallihSlate500
            )
          },
          modifier = Modifier.testTag("client_tab_$index")
        )
      }
    }

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .weight(1f),
      contentPadding = PaddingValues(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      when (selectedClientTab) {
        0 -> {
          // C01 Client Map Tracking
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
                  text = "الفني في الطريق إليك الآن",
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihTealDark
                )
                Text(
                  text = "الكابتن عبدالله الحربي (تقييم 4.9 ★) - فني معتمد",
                  fontSize = 11.sp,
                  color = SallihSlate500
                )

                Spacer(modifier = Modifier.height(10.dp))

                com.example.ui.components.InteractiveMapView(
                  districtName = currentOrder.district,
                  destinationAddress = currentOrder.addressDetail,
                  distanceKm = currentOrder.distanceKm,
                  etaMinutes = currentOrder.etaMinutes,
                  currentStreetName = "طريق الأمير سعود بن مقرن",
                  turnInstruction = "الفني يقترب من موقعك (350 م)",
                  speedKmH = 40,
                  isClientView = true,
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }
          }
        }

        1 -> {
          // C02 Client Extra Work Approval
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
                  text = "طلب موافقة على عمل إضافي / قطعة غيار",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihAmberWarning
                )
                Text(
                  text = "أرسل الفني عبدالله مقترحاً لإصلاح عطل إضافي أثناء الفحص:",
                  fontSize = 11.sp,
                  color = SallihSlate500
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = SallihTealLight,
                  border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Column(modifier = Modifier.padding(10.dp)) {
                    Text("القطعة: استبدال محبس زاوية نحاسي إيطالي أصلي", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                    Text("المصدر المعتمد: محلات الوفاق لقطع الغيار (فرع النرجس)", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = SallihTealPrimary)
                    Text("موقع المحل: طريق عثمان بن عفان، تقاطع أنس بن مالك (1.2 كم من موقعك)", fontSize = 9.sp, color = SallihSlate500)
                    Text("المبرر: المحبس القديم متآكل ويحدث تنقيط مستمر خلف المغسلة", fontSize = 9.5.sp, color = SallihSlate500)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("التكلفة الإضافية: +65 ر.س (شاملة الضريبة وضمان 12 شهراً)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
                  }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Button(
                    onClick = { onApproveExtraWork(currentOrder.id) },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("client_approve_extra_work_btn")
                  ) {
                    Icon(imageVector = Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("موافقة وإضافة للفاتورة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }

                  OutlinedButton(
                    onClick = { /* reject */ },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihRedError)
                  ) {
                    Text("رفض", fontSize = 11.sp)
                  }
                }
              }
            }
          }
        }

        2 -> {
          // C04 Client Payment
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
                  text = "سداد الفاتورة إلكترونياً",
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihTealDark
                )
                Text(
                  text = "إجمالي المبلغ المستحق للطلب #${currentOrder.id}:",
                  fontSize = 11.sp,
                  color = SallihSlate500
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "${currentOrder.totalAmountSar.toInt()} ر.س",
                  fontSize = 22.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihTealPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                  onClick = { onPayInvoice(currentOrder.id) },
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_pay_mada_applepay_btn")
                ) {
                  Icon(imageVector = Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("دفع إلكتروني فوري (مدى / Apple Pay)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        3 -> {
          // C05 Client Review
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
                  text = "تقييم أداء الفني عبدالله الحربي",
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
                Text(
                  text = "رأيك يساعدنا في الحفاظ على أعلى معايير الجودة",
                  fontSize = 10.5.sp,
                  color = SallihSlate500
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.Center
                ) {
                  repeat(5) {
                    Icon(
                      imageVector = Icons.Default.Star,
                      contentDescription = null,
                      tint = SallihTealPrimary,
                      modifier = Modifier
                        .size(32.dp)
                        .padding(2.dp)
                    )
                  }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                  value = reviewInput,
                  onValueChange = { reviewInput = it },
                  label = { Text("اكتب تعليقك على الخدمة", fontSize = 11.sp) },
                  modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                  onClick = { onSubmitRating(5.0f, reviewInput) },
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_submit_review_btn")
                ) {
                  Text("إرسال التقييم 5 نجوم للمنصة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }
}
