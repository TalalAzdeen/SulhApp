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
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OrderItem
import com.example.model.OrderStatus
import com.example.model.PlanType
import com.example.model.TechnicianStatus
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihAmberLight
import com.example.ui.theme.SallihAmberWarning
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihBlueLight
import com.example.ui.theme.SallihBlueSecondary
import com.example.ui.theme.SallihGreenAccent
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
fun DashboardScreen(
  state: SulhUiState,
  onNavigateToOrder: (String) -> Unit,
  onNavigateToTab: (Int) -> Unit,
  onNavigateToScreen: (String) -> Unit,
  onStatusChange: (TechnicianStatus) -> Unit,
  modifier: Modifier = Modifier
) {
  val activeOrder = state.orders.find { it.id == state.currentExecutingOrderId } ?: state.orders.firstOrNull()

  val currentSector = state.waqarSectors.find { it.id == state.selectedWaqarSectorId } ?: state.waqarSectors.first()
  val nearestCenter = state.waqarCenters.filter { it.sectorId == currentSector.id }.minByOrNull { it.distanceKm } ?: state.waqarCenters.first()
  val nearestPackage = state.waqarPackages.filter { it.sectorId == currentSector.id }.firstOrNull() ?: state.waqarPackages.first()

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // 0. Hero: شراء الوقار وأقرب خدمة في قطاعك
    item {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SallihTealDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("card_buy_waqar_hero")
      ) {
        Column(modifier = Modifier.padding(15.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White.copy(alpha = 0.18f)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Icon(
                  imageVector = Icons.Default.VolunteerActivism,
                  contentDescription = null,
                  tint = SallihTealContainer,
                  modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = "منظومة وقار الذكية",
                  color = Color.White,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = SallihGreenAccent.copy(alpha = 0.25f)
            ) {
              Text(
                text = "${nearestCenter.distanceKm} كم عنك • وصول ${nearestCenter.etaMinutes} د",
                color = SallihGreenAccent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = "شراء الوقار — أقرب خدمة معتمدة في قطاعك",
            color = Color.White,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold
          )

          Spacer(modifier = Modifier.height(4.dp))

          Text(
            text = "القطاع المكتشف: ${currentSector.nameAr} • ${nearestCenter.nameAr}",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp
          )

          Spacer(modifier = Modifier.height(10.dp))

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = nearestPackage.titleAr,
                  color = Color.White,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium
                )
                Text(
                  text = "بإشراف ${nearestCenter.supervisorName}",
                  color = Color.White.copy(alpha = 0.75f),
                  fontSize = 9.5.sp
                )
              }
              Text(
                text = "${nearestPackage.priceSar.toInt()} ر.س",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Button(
              onClick = { onNavigateToScreen("S_WAQAR_PURCHASE") },
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .testTag("btn_buy_waqar_dashboard")
            ) {
              Icon(
                imageVector = Icons.Default.ShoppingCart,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "شراء الوقار الآن",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
            }

            OutlinedButton(
              onClick = { onNavigateToScreen("S_WAQAR_PURCHASE") },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .height(42.dp)
                .testTag("btn_browse_waqar_sector")
            ) {
              Text(
                text = "استعراض القطاع",
                fontSize = 11.sp,
                color = Color.White
              )
            }
          }
        }
      }
    }

    // 1. Status & Quota Summary Header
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
                text = "حالة الاستعداد لاستقبال الطلبات",
                fontSize = 11.5.sp,
                color = SallihSlate500
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(state.technicianStatus.colorHex))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = state.technicianStatus.titleAr,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
              }
            }

            // Quick Status Switcher Chips
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              TechnicianStatus.values().take(2).forEach { status ->
                val selected = state.technicianStatus == status
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (selected) SallihTealPrimary else SallihSlate100,
                  modifier = Modifier
                    .clickable { onStatusChange(status) }
                    .testTag("status_chip_${status.name}")
                ) {
                  Text(
                    text = status.titleAr,
                    color = if (selected) Color.White else SallihSlate500,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          Divider(color = SallihSlate200, thickness = 0.8.dp)
          Spacer(modifier = Modifier.height(10.dp))

          // Quota Usage for Current Plan
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = SallihTealLight
              ) {
                Text(
                  text = state.activePlan.titleAr,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihTealDark,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "${state.completedOrdersThisMonth} من أصل ${state.activePlan.maxOrdersPerMonth} طلب هذا الشهر",
                fontSize = 11.sp,
                color = SallihSlate500
              )
            }

            Text(
              text = "ترقية الباقة",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              color = SallihTealPrimary,
              modifier = Modifier
                .clickable { onNavigateToScreen("S16_PLANS_COMPARE") }
                .testTag("upgrade_plan_link")
            )
          }

          Spacer(modifier = Modifier.height(6.dp))
          val progress = (state.completedOrdersThisMonth.toFloat() / state.activePlan.maxOrdersPerMonth.toFloat()).coerceIn(0f, 1f)
          LinearProgressIndicator(
            progress = progress,
            modifier = Modifier
              .fillMaxWidth()
              .height(5.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = SallihTealPrimary,
            trackColor = SallihTealContainer
          )
        }
      }
    }

    // 2. Metrics 4-Box Grid
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        MetricCard(
          title = "أرباح الشهر",
          value = "${state.monthlyEarningsSar.toInt()} ر.س",
          subtitle = "إيداع آلي للآيبان",
          icon = Icons.Default.AttachMoney,
          iconBg = SallihTealLight,
          iconTint = SallihTealPrimary,
          modifier = Modifier.weight(1f)
        )
        MetricCard(
          title = "الطلبات المكتملة",
          value = "${state.completedOrdersThisMonth}",
          subtitle = "خلال هذا الشهر",
          icon = Icons.Default.Assignment,
          iconBg = SallihTealLight,
          iconTint = SallihTealPrimary,
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        MetricCard(
          title = "التقييم العام",
          value = "${state.averageRating} ★",
          subtitle = "من ${state.totalRatingsCount} عميل",
          icon = Icons.Default.Star,
          iconBg = SallihTealLight,
          iconTint = SallihTealPrimary,
          modifier = Modifier.weight(1f)
        )
        MetricCard(
          title = "نطاق التغطية",
          value = "${state.coverageRadiusKm} كم",
          subtitle = "${state.activeDistricts.size} أحياء مفعلة",
          icon = Icons.Default.NearMe,
          iconBg = SallihTealLight,
          iconTint = SallihTealPrimary,
          modifier = Modifier.weight(1f)
        )
      }
    }

    // 3. Active / In-Progress Order Spotlight
    if (activeOrder != null) {
      item {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("active_order_card")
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
                  color = Color(activeOrder.status.badgeColor).copy(alpha = 0.12f)
                ) {
                  Text(
                    text = activeOrder.status.titleAr,
                    color = Color(activeOrder.status.badgeColor),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                  )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "طلب #${activeOrder.id}",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = SallihSlate900
                )
              }

              Text(
                text = "${activeOrder.totalAmountSar.toInt()} ر.س",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SallihTealPrimary
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
              text = activeOrder.serviceTitle,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = SallihSlate900
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = SallihSlate500,
                modifier = Modifier.size(13.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "${activeOrder.district} - ${activeOrder.customerName} (${activeOrder.distanceKm} كم)",
                fontSize = 11.sp,
                color = SallihSlate500
              )
            }

            Spacer(modifier = Modifier.height(3.dp))
            Surface(
              shape = RoundedCornerShape(4.dp),
              color = SallihTealLight
            ) {
              Text(
                text = "موعد العميل: ${activeOrder.requestedDate} (${activeOrder.timeSlot})",
                fontSize = 9.5.sp,
                color = SallihTealDark,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = SallihSlate200)
            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = { onNavigateToOrder(activeOrder.id) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                modifier = Modifier
                  .weight(1f)
                  .testTag("open_execution_screen_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Navigation,
                  contentDescription = null,
                  modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "متابعة التنفيذ والخريطة", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
              }

              OutlinedButton(
                onClick = { onNavigateToScreen("S53_VIVO_AI_CHAT") },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihSlate500),
                modifier = Modifier.testTag("chat_order_btn")
              ) {
                Icon(
                  imageVector = Icons.Default.Chat,
                  contentDescription = "محادثة",
                  modifier = Modifier.size(14.dp)
                )
              }
            }
          }
        }
      }
    }

    // 4. Quick Action Shortcuts
    item {
      Text(
        text = "الخدمات والعمليات السريعة",
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = SallihSlate900,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        QuickActionTile(
          title = "المساعد الذكي فيفو",
          subtitle = "تسعير وخطابات العملاء",
          icon = Icons.Default.AutoAwesome,
          tint = SallihTealPrimary,
          bg = SallihTealLight,
          onClick = { onNavigateToScreen("S53_VIVO_AI_CHAT") },
          modifier = Modifier.weight(1f)
        )
        QuickActionTile(
          title = "إضافة خدمة جديدة",
          subtitle = "توسيع قائمة أعمالك",
          icon = Icons.Default.Add,
          tint = SallihTealPrimary,
          bg = SallihTealLight,
          onClick = { onNavigateToScreen("S33_ADD_SERVICE") },
          modifier = Modifier.weight(1f)
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        QuickActionTile(
          title = "باقات الاشتراك",
          subtitle = "${state.activePlan.titleAr} مفعلة",
          icon = Icons.Default.Upgrade,
          tint = SallihTealPrimary,
          bg = SallihTealLight,
          onClick = { onNavigateToScreen("S16_PLANS_COMPARE") },
          modifier = Modifier.weight(1f)
        )
        QuickActionTile(
          title = "محاكاة العميل C01",
          subtitle = "شاهد تجربة الزبون",
          icon = Icons.Default.CheckCircleOutline,
          tint = SallihTealPrimary,
          bg = SallihTealLight,
          onClick = { onNavigateToScreen("C01_CLIENT_TRACK") },
          modifier = Modifier.weight(1f)
        )
      }
    }
  }
}

@Composable
fun MetricCard(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  iconBg: Color,
  iconTint: Color,
  modifier: Modifier = Modifier
) {
  Card(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = SallihSurface),
    border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    modifier = modifier
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(iconBg),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(17.dp)
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column {
        Text(text = title, fontSize = 10.5.sp, color = SallihSlate500)
        Text(text = value, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900)
        Text(text = subtitle, fontSize = 9.5.sp, color = SallihSlate400)
      }
    }
  }
}

@Composable
fun QuickActionTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  tint: Color,
  bg: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Card(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = SallihSurface),
    border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    modifier = modifier.clickable { onClick() }
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .background(bg),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(16.dp)
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      Column {
        Text(text = title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = SallihSlate900)
        Text(text = subtitle, fontSize = 9.5.sp, color = SallihSlate500)
      }
    }
  }
}
