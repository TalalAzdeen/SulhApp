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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PlanType
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihAmberLight
import com.example.ui.theme.SallihAmberWarning
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihBlueLight
import com.example.ui.theme.SallihBlueSecondary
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
fun PlansScreen(
  state: SulhUiState,
  onChangePlan: (PlanType) -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedPlanToBuy by remember { mutableStateOf<PlanType?>(null) }
  var showSuccessModal by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    Surface(
      color = SallihSurface,
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(14.dp)) {
        Text(
          text = "باقات اشتراك فني صلح",
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = SallihSlate900
        )
        Text(
          text = "اختر الباقة المناسبة لحجم أعمالك مع عمولة مخفضة وأولوية في الطلبات",
          fontSize = 11.sp,
          color = SallihSlate500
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
      PlanType.values().forEach { plan ->
        val isCurrent = state.activePlan == plan
        item {
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
              containerColor = if (isCurrent) SallihTealLight.copy(alpha = 0.5f) else SallihSurface
            ),
            border = if (isCurrent) androidx.compose.foundation.BorderStroke(1.5.dp, SallihTealPrimary) else androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isCurrent) 2.dp else 0.8.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("plan_card_${plan.name}")
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when (plan) {
                      PlanType.START -> SallihSlate100
                      PlanType.GROWTH -> SallihTealLight
                      PlanType.PRO -> SallihAmberLight
                    }
                  ) {
                    Text(
                      text = plan.badge,
                      color = when (plan) {
                        PlanType.START -> SallihSlate500
                        PlanType.GROWTH -> SallihTealDark
                        PlanType.PRO -> SallihAmberWarning
                      },
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                  }

                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = plan.titleAr,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihSlate900
                  )
                }

                Row(verticalAlignment = Alignment.Bottom) {
                  Text(
                    text = "${plan.priceSar}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SallihTealPrimary
                  )
                  Text(
                    text = " ر.س / شهرياً",
                    fontSize = 10.5.sp,
                    color = SallihSlate400,
                    modifier = Modifier.padding(bottom = 2.dp)
                  )
                }
              }

              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = plan.description,
                fontSize = 11.sp,
                color = SallihSlate500
              )

              Spacer(modifier = Modifier.height(10.dp))
              Divider(color = SallihSlate200, thickness = 0.5.dp)
              Spacer(modifier = Modifier.height(8.dp))

              // Features checklist
              PlanFeatureRow("الحد الأقصى للطلبات:", if (plan == PlanType.PRO) "غير محدود (أقصى استقبال)" else "${plan.maxOrdersPerMonth} طلب شهرياً")
              PlanFeatureRow("صور المعرض لكل خدمة:", "${plan.maxPhotosPerService} صور بجودة عالية")
              PlanFeatureRow("نسبة العمولة لمنصة صلح:", plan.commissionRate)

              if (plan == PlanType.PRO) {
                PlanFeatureRow("شارة الموثق الذهبية:", "✓ شارة الفني المعتمد الأول")
                PlanFeatureRow("الدعم الفني المخصص:", "✓ خط مباشر 24/7 مع مشرفي المنصة")
              }

              Spacer(modifier = Modifier.height(12.dp))

              if (isCurrent) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = SallihTealLight,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = SallihTealPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("باقتك الحالية المفعلة", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                  }
                }
              } else {
                Button(
                  onClick = { selectedPlanToBuy = plan },
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = if (plan == PlanType.PRO) SallihAmberWarning else SallihTealPrimary
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("select_plan_${plan.name}")
                ) {
                  Text("الترقية لهذه الباقة (${plan.priceSar} ر.س)", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }

  // Simulated Checkout Dialog
  if (selectedPlanToBuy != null) {
    val plan = selectedPlanToBuy!!
    AlertDialog(
      onDismissRequest = { selectedPlanToBuy = null },
      title = { Text("محاكاة سداد اشتراك ${plan.titleAr}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("المبلغ الإجمالي للاشتراك: ${plan.priceSar} ر.س / شهر", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SallihTealPrimary)
          Text("اختر وسيلة الدفع لإتمام المحاكاة فورياً:", fontSize = 11.sp, color = SallihSlate500)

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihTealLight,
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onChangePlan(plan)
                selectedPlanToBuy = null
                showSuccessModal = true
              }
              .padding(10.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.CreditCard, contentDescription = null, tint = SallihTealPrimary)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("بطاقة مدى البنكية / فيزا", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SallihTealDark)
                Text("محاكاة خصم ${plan.priceSar} ر.س وتفعيل المزايا فورياً", fontSize = 9.5.sp, color = SallihSlate500)
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = SallihSlate100,
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                onChangePlan(plan)
                selectedPlanToBuy = null
                showSuccessModal = true
              }
              .padding(10.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.Diamond, contentDescription = null, tint = SallihSlate500)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("Apple Pay", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
                Text("سداد بلمسة واحدة ببصمة الإصبع / الوجه", fontSize = 9.5.sp, color = SallihSlate500)
              }
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { selectedPlanToBuy = null }) { Text("إلغاء", fontSize = 11.sp, color = SallihSlate500) }
      }
    )
  }

  // Success Modal
  if (showSuccessModal) {
    AlertDialog(
      onDismissRequest = { showSuccessModal = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = SallihTealPrimary)
          Spacer(modifier = Modifier.width(6.dp))
          Text("تم تفعيل الباقة بنجاح!", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("مبروك! تم تحديث كوتا الطلبات وعدد صور المعرض إلى المستوى الجديد.", fontSize = 11.5.sp, color = SallihSlate500)
          Text("تمنحك الباقة أولوية ظهور بالبحث وتسهيل الحصول على تقييمات العملاء.", fontSize = 10.5.sp, color = SallihSlate400)
        }
      },
      confirmButton = {
        Button(
          onClick = { showSuccessModal = false },
          colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary)
        ) {
          Text("متابعة العمل", fontSize = 11.sp)
        }
      }
    )
  }
}

@Composable
fun PlanFeatureRow(label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(text = label, fontSize = 10.5.sp, color = SallihSlate500)
    Text(text = value, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = SallihSlate900)
  }
}
