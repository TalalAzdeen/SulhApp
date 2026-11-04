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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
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
import com.example.ui.SulhUiState
import com.example.ui.theme.SallihBackground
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

data class CalendarDay(val dayName: String, val dateNum: String, val ordersCount: Int)

data class AppointmentItem(
  val time: String,
  val customerName: String,
  val serviceName: String,
  val district: String,
  val statusText: String,
  val isCurrent: Boolean = false
)

@Composable
fun AppointmentsScreen(
  state: SulhUiState,
  onNavigateToOrder: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var selectedDayIndex by remember { mutableStateOf(0) }
  var showRescheduleDialog by remember { mutableStateOf(false) }
  var rescheduleReason by remember { mutableStateOf("تأخر في إنجاز طلب سابق أو ازدحام طريق") }

  val days = listOf(
    CalendarDay("اليوم", "14 رجب", 2),
    CalendarDay("غداً", "15 رجب", 3),
    CalendarDay("الخميس", "16 رجب", 1),
    CalendarDay("الجمعة", "17 رجب", 0),
    CalendarDay("السبت", "18 رجب", 4)
  )

  val appointments = listOf(
    AppointmentItem("04:30 م", "محمد العتيبي", "كشف وإصلاح تسريب مياه وتغيير محبس", "حي النرجس", "قيد التنفيذ حالياً", isCurrent = true),
    AppointmentItem("07:00 م", "سلطان الغامدي", "تركيب وصيانة خلاطات مغاسل", "حي الملقا", "مؤكد"),
    AppointmentItem("09:00 م", "سعود الشمري", "فحص دينمو ومضخة مياه", "حي الياسمين", "مجدول مبدئياً")
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SallihBackground)
  ) {
    // Days horizontal strip
    Surface(
      color = SallihSurface,
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Text(
          text = "جدول المواعيد والزيارات اليومية",
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = SallihSlate900,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
        )
        Text(
          text = "المواعيد محددة ومختارة من قبل العملاء طالبي الخدمة مباشرة وفق أوقات فراغهم",
          fontSize = 10.sp,
          color = SallihSlate500,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
        )

        LazyRow(
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(days.size) { index ->
            val day = days[index]
            val isSelected = selectedDayIndex == index
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (isSelected) SallihTealPrimary else SallihSlate100,
              modifier = Modifier
                .clickable { selectedDayIndex = index }
                .testTag("calendar_day_$index")
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = day.dayName,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) Color.White else SallihSlate500
                )
                Text(
                  text = day.dateNum,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) Color.White else SallihSlate900
                )
                if (day.ordersCount > 0) {
                  Text(
                    text = "${day.ordersCount} مواعيد",
                    fontSize = 9.sp,
                    color = if (isSelected) SallihTealLight else SallihTealPrimary
                  )
                } else {
                  Text(
                    text = "متاح بالكامل",
                    fontSize = 9.sp,
                    color = SallihSlate400
                  )
                }
              }
            }
          }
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
      items(appointments) { appt ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = SallihSurface),
          border = if (appt.isCurrent) androidx.compose.foundation.BorderStroke(1.5.dp, SallihTealPrimary) else androidx.compose.foundation.BorderStroke(1.dp, SallihSlate200),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (appt.isCurrent) SallihTealLight else SallihSlate100),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = if (appt.isCurrent) SallihTealPrimary else SallihSlate500,
                    modifier = Modifier.size(16.dp)
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = appt.time,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (appt.isCurrent) SallihTealDark else SallihSlate900
                  )
                  Text(
                    text = appt.statusText,
                    fontSize = 9.5.sp,
                    color = if (appt.isCurrent) SallihTealPrimary else SallihSlate500
                  )
                }
              }

              if (appt.isCurrent) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = SallihTealLight
                ) {
                  Text(
                    text = "الطلب الحالي",
                    color = SallihTealDark,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = SallihSlate200)
            Spacer(modifier = Modifier.height(8.dp))

            Text(
              text = appt.serviceName,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = SallihSlate900
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = SallihSlate500, modifier = Modifier.size(12.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(text = "${appt.customerName} • ${appt.district}", fontSize = 10.5.sp, color = SallihSlate500)
            }

            Spacer(modifier = Modifier.height(4.dp))

            Surface(
              shape = RoundedCornerShape(6.dp),
              color = SallihSlate100,
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = "✓ الموعد محدد ومعتمد مباشرة من قبل العميل (${appt.customerName}) حسب وقته المناسب",
                fontSize = 9.5.sp,
                color = SallihTealDark,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              if (appt.isCurrent) {
                Button(
                  onClick = { onNavigateToOrder("104258") },
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary),
                  modifier = Modifier.weight(1f)
                ) {
                  Icon(imageVector = Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(13.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("الانتقال للتنفيذ والخريطة", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }

              OutlinedButton(
                onClick = { showRescheduleDialog = true },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SallihSlate500),
                modifier = if (!appt.isCurrent) Modifier.fillMaxWidth() else Modifier
              ) {
                Icon(imageVector = Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إعادة الجدولة واقتراح موعد", fontSize = 11.sp)
              }
            }
          }
        }
      }
    }
  }

  // Reschedule proposal dialog
  if (showRescheduleDialog) {
    AlertDialog(
      onDismissRequest = { showRescheduleDialog = false },
      title = { Text("طلب إعادة جدولة الموعد", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = SallihSlate900) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("سيتم إرسال اقتراح الموعد البديل للعميل مع تنبيه فوري:", fontSize = 11.sp, color = SallihSlate500)
          OutlinedTextField(
            value = rescheduleReason,
            onValueChange = { rescheduleReason = it },
            label = { Text("سبب إعادة الجدولة", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth()
          )
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = SallihTealLight,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
          ) {
            Text(
              text = "الموعد المقترح تلقائياً: غداً 15 رجب في نفس التوقيت",
              fontSize = 10.sp,
              color = SallihTealDark,
              modifier = Modifier.padding(8.dp)
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { showRescheduleDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = SallihTealPrimary)
        ) {
          Text("إرسال الاقتراح ومحاكاة القبول", fontSize = 11.sp)
        }
      },
      dismissButton = {
        TextButton(onClick = { showRescheduleDialog = false }) { Text("إلغاء", fontSize = 11.sp, color = SallihSlate500) }
      }
    )
  }
}
