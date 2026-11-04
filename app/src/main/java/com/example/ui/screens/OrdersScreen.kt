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
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import com.example.model.OrderItem
import com.example.model.OrderStatus
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihAmberLight
import com.example.ui.theme.SallihAmberWarning
import com.example.ui.theme.SallihBackground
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
fun OrdersScreen(
  state: SulhUiState,
  onSelectOrder: (String) -> Unit,
  onAcceptOrder: (String) -> Unit,
  onRejectOrder: (String) -> Unit,
  onStartTrip: (String) -> Unit,
  onOpenChat: () -> Unit,
  onScheduleFollowUp: (String, Int) -> Unit = { _, _ -> },
  modifier: Modifier = Modifier
) {
  var selectedFilterTab by remember { mutableStateOf(0) }
  val filterTabs = listOf(
    "النشطة (${state.orders.count { it.status != OrderStatus.PAID && it.status != OrderStatus.CANCELLED }})",
    "الجديدة",
    "المكتملة والمدفوعة"
  )

  val filteredOrders = when (selectedFilterTab) {
    0 -> state.orders.filter { it.status != OrderStatus.PAID && it.status != OrderStatus.CANCELLED }
    1 -> state.orders.filter { it.status == OrderStatus.NEW || it.status == OrderStatus.ACCEPTED }
    else -> state.orders.filter { it.status == OrderStatus.PAID || it.status == OrderStatus.COMPLETED }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    // Filter Tabs
    TabRow(
      selectedTabIndex = selectedFilterTab,
      containerColor = SallihSurface,
      contentColor = SallihTealPrimary
    ) {
      filterTabs.forEachIndexed { index, title ->
        Tab(
          selected = selectedFilterTab == index,
          onClick = { selectedFilterTab = index },
          text = {
            Text(
              text = title,
              fontSize = 11.5.sp,
              fontWeight = if (selectedFilterTab == index) FontWeight.Bold else FontWeight.Normal,
              color = if (selectedFilterTab == index) SallihTealPrimary else SallihSlate500
            )
          },
          modifier = Modifier.testTag("orders_tab_$index")
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (filteredOrders.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(40.dp),
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(
                imageVector = Icons.Default.Assignment,
                contentDescription = null,
                tint = SallihSlate400,
                modifier = Modifier.size(42.dp)
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "لا توجد طلبات في هذا التبويب حالياً",
                fontSize = 12.sp,
                color = SallihSlate500
              )
            }
          }
        }
      } else {
        items(filteredOrders) { order ->
          OrderCardItem(
            order = order,
            onOpenDetails = { onSelectOrder(order.id) },
            onAccept = { onAcceptOrder(order.id) },
            onReject = { onRejectOrder(order.id) },
            onStartTrip = { onStartTrip(order.id) },
            onOpenChat = onOpenChat,
            onScheduleFollowUp = { days -> onScheduleFollowUp(order.id, days) }
          )
        }
      }
    }
  }
}

@Composable
fun OrderCardItem(
  order: OrderItem,
  onOpenDetails: () -> Unit,
  onAccept: () -> Unit,
  onReject: () -> Unit,
  onStartTrip: () -> Unit,
  onOpenChat: () -> Unit,
  onScheduleFollowUp: (Int) -> Unit = {}
) {
  Card(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = SallihSurface),
    border = androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onOpenDetails() }
      .testTag("order_item_${order.id}")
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
            color = Color(order.status.badgeColor).copy(alpha = 0.12f)
          ) {
            Text(
              text = order.status.titleAr,
              color = Color(order.status.badgeColor),
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
            )
          }

          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "#${order.id}",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = SallihSlate900
          )
        }

        Text(
          text = "${order.totalAmountSar.toInt()} ر.س",
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = SallihTealPrimary
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = order.serviceTitle,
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
          text = "${order.district} - ${order.customerName}",
          fontSize = 11.sp,
          color = SallihSlate500
        )
      }

      Spacer(modifier = Modifier.height(2.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Default.AccessTime,
          contentDescription = null,
          tint = SallihSlate500,
          modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "موعد العميل: ${order.requestedDate} (${order.timeSlot})",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Medium,
          color = SallihTealDark
        )
      }

      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "• ${order.clientAppointmentDetail}",
        fontSize = 9.5.sp,
        color = SallihSlate500
      )

      if (order.extraWorks.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = SallihTealLight
        ) {
          Text(
            text = "+ ${order.extraWorks.size} أعمال إضافية معتمدة (+${order.extraWorks.filter { it.isApprovedByClient }.sumOf { it.priceSar }.toInt()} ر.س)",
            fontSize = 10.sp,
            color = SallihTealDark,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
      }

      if (order.rating != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          repeat(5) {
            Icon(
              imageVector = Icons.Default.Star,
              contentDescription = null,
              tint = SallihTealPrimary,
              modifier = Modifier.size(12.dp)
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "\"${order.reviewText ?: ""}\"",
            fontSize = 10.5.sp,
            color = SallihSlate500
          )
        }
      }

      if (order.status == OrderStatus.COMPLETED || order.status == OrderStatus.PAID) {
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = SallihTealLight,
          border = androidx.compose.foundation.BorderStroke(1.dp, SallihTealContainer)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "🔔 موعد الصيانة الدورية المجدول من وقت الطلب:",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = SallihTealDark
              )
              Text(
                text = order.scheduledFollowUpDate ?: "بعد 30 يوماً من موعد الطلب (${order.requestedDate})",
                fontSize = 9.sp,
                color = SallihTealPrimary
              )
              Text(
                text = "سيصل للعميل إشعار تذكيري تلقائي بالمتابعة",
                fontSize = 8.5.sp,
                color = SallihSlate500
              )
            }
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = SallihTealPrimary,
              modifier = Modifier.clickable { onScheduleFollowUp(30) }
            ) {
              Text(
                text = "تأكيد الإشعار",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      Divider(color = SallihSlate200)
      Spacer(modifier = Modifier.height(8.dp))

      // Contextual Action Buttons depending on status
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        when (order.status) {
          OrderStatus.NEW -> {
            Button(
              onClick = onAccept,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              modifier = Modifier.weight(1f)
            ) {
              Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("قبول الطلب", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = onReject,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihRedError)
            ) {
              Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("اعتذار", fontSize = 11.sp)
            }
          }
          OrderStatus.ACCEPTED -> {
            Button(
              onClick = onStartTrip,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              modifier = Modifier.weight(1f)
            ) {
              Icon(imageVector = Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("بدء التوجه للعميل", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = onOpenChat,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihSlate500)
            ) {
              Icon(imageVector = Icons.Default.Chat, contentDescription = "محادثة", modifier = Modifier.size(14.dp))
            }
          }
          OrderStatus.ON_THE_WAY, OrderStatus.ARRIVED, OrderStatus.IN_PROGRESS, OrderStatus.EXTRA_WORK_PENDING -> {
            Button(
              onClick = onOpenDetails,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
              modifier = Modifier.weight(1f)
            ) {
              Icon(imageVector = Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("شاشة التنفيذ المباشر", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = onOpenChat,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihSlate500)
            ) {
              Icon(imageVector = Icons.Default.Chat, contentDescription = "محادثة", modifier = Modifier.size(14.dp))
            }
          }
          OrderStatus.COMPLETED -> {
            Button(
              onClick = onOpenDetails,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.buttonColors(containerColor = SallihTealDark),
              modifier = Modifier.weight(1f)
            ) {
              Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("تحصيل الفاتورة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
          OrderStatus.PAID -> {
            OutlinedButton(
              onClick = onOpenDetails,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihTealDark),
              modifier = Modifier.fillMaxWidth()
            ) {
              Icon(imageVector = Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("عرض الفاتورة الضريبية وسجل السداد", fontSize = 11.sp)
            }
          }
          else -> {
            OutlinedButton(
              onClick = onOpenDetails,
              shape = RoundedCornerShape(8.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihSlate500),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("عرض التفاصيل", fontSize = 11.sp)
            }
          }
        }
      }
    }
  }
}
