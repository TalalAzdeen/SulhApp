package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.example.ui.theme.SallihBackground
import com.example.ui.theme.SallihSlate100
import com.example.ui.theme.SallihSlate200
import com.example.ui.theme.SallihSlate500
import com.example.ui.theme.SallihSlate900
import com.example.ui.theme.SallihSurface
import com.example.ui.theme.SallihTealContainer
import com.example.ui.theme.SallihTealDark
import com.example.ui.theme.SallihTealLight
import com.example.ui.theme.SallihTealPrimary
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SulhPrimary
import com.example.ui.theme.SulhPrimaryDark

data class ScreenGroup(
  val groupTitle: String,
  val subtitle: String,
  val screens: List<ScreenEntry>
)

data class ScreenEntry(
  val id: String,
  val code: String,
  val title: String,
  val desc: String
)

val ALL_70_SCREENS_GROUPS = listOf(
  ScreenGroup(
    groupTitle = "منظومة وقار: شراء الوقار ومطابقة القطاعات الجغرافية",
    subtitle = "اكتشاف وتحديد القطاع الجغرافي، مطابقة أقرب خدمة من وقار في قطاعك، وتأكيد الشراء",
    screens = listOf(
      ScreenEntry("S_WAQAR_PURCHASE", "WQR", "شراء الوقار وأقرب خدمة في قطاعك", "تحليل القطاع، حساب أقرب مركز وقار بالخريطة، شراء الباقة والدفع الفوري"),
      ScreenEntry("S26_DASHBOARD", "26", "الرئيسية ولوحة تحكم وقار", "الإحصائيات، هيرو شراء الوقار، ومتابعة الطلبات المعتمدة")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 1: التسجيل، الهوية والدخول (11 واجهة)",
    subtitle = "واجهات 01 إلى 11: الترحيب، الشروط، تسجيل رقم الجوال، التحقق OTP، والبيانات المهنية",
    screens = listOf(
      ScreenEntry("S01_SPLASH", "01", "شاشة البداية والهوية", "شعار صلح والتحميل الأولي"),
      ScreenEntry("S02_ONBOARD_1", "02", "التعريف بالمنصة", "مزايا الفني وزيادة الدخل"),
      ScreenEntry("S04_TERMS", "04", "الشروط والأحكام المهنية", "الموافقة على ميثاق صلح"),
      ScreenEntry("S05_LOGIN_PHONE", "05", "إدخال رقم الجوال", "إرسال رمز التحقق OTP"),
      ScreenEntry("S06_OTP_VERIFY", "06", "محاكاة إدخال رمز التحقق", "التحقق التلقائي 4 أرقام"),
      ScreenEntry("S08_PROFILE_DATA", "08", "البيانات الأساسية للفني", "الاسم، المدينة، التخصص المهني"),
      ScreenEntry("S09_PROF_DECLARATION", "09", "الإقرار المهني والتعهد", "الالتزام بالمعايير والضمان")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 2: التحقق، الإقرار والاشتراكات (14 واجهة)",
    subtitle = "واجهات 12 إلى 25: رفع المستندات، محاكاة المراجعة، باقات بداية ونمو واحترافي، والدفع",
    screens = listOf(
      ScreenEntry("S12_DOCS_UPLOAD", "12", "رفع مستندات التحقق", "الهوية، شهادة العمل الحر، الآيبان"),
      ScreenEntry("S14_UNDER_REVIEW", "14", "شاشة حالة التدقيق والمراجعة", "فحص المستندات والاعتماد"),
      ScreenEntry("S16_PLANS_COMPARE", "16", "مقارنة باقات الاشتراك", "بداية (100)، نمو (200)، احترافي (300)"),
      ScreenEntry("S18_CHECKOUT_SIM", "18", "محاكاة سداد الباقة", "مدى، بطاقة ائتمان، أبل باي"),
      ScreenEntry("S20_PLAN_SUCCESS", "20", "تأكيد الاشتراك وتفعيل الشارة", "شارة الفني المعتمد والمميزات"),
      ScreenEntry("S22_QUOTA_USAGE", "22", "استهلاك كوتا الطلبات والصور", "عداد الطلبات ومساحة المعرض")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 3: لوحة التحكم، النطاق والخدمات (9 واجهات)",
    subtitle = "واجهات 26 إلى 34: الإحصائيات، تبديل الحالة، نطاق التغطية، وإدارة قائمة الخدمات",
    screens = listOf(
      ScreenEntry("S26_DASHBOARD", "26", "الرئيسية ولوحة التحكم", "الإحصائيات، الطلب النشط، والمهام اليومية"),
      ScreenEntry("S27_STATUS_DRAWER", "27", "تبديل حالة العمل", "متاح، مشغول، غير متاح، إجازة"),
      ScreenEntry("S29_COVERAGE_RADIUS", "29", "نطاق التغطية الجغرافية", "تحديد الأحياء والمسافة بالكيلومتر"),
      ScreenEntry("S31_SERVICES_LIST", "31", "قائمة الخدمات المهنية", "تفعيل وتعطيل الخدمات وتعديل الأسعار"),
      ScreenEntry("S33_ADD_SERVICE", "33", "إضافة خدمة جديدة", "الاسم، السعر الأساسي، وعدد الصور حسب الباقة")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 4: الطلبات، الجدولة وبدء الرحلة (8 واجهات)",
    subtitle = "واجهات 35 إلى 42: استلام الطلبات، القبول، إعادة الجدولة، الخريطة وتتبع الوصول",
    screens = listOf(
      ScreenEntry("S35_NEW_ORDER_ALERT", "35", "تنبيه طلب جديد #104258", "تفاصيل العميل، العطل والموقع"),
      ScreenEntry("S37_ORDERS_LIST", "37", "قائمة الطلبات والمواعيد", "تبويبات: النشطة، المكتملة، المجدولة"),
      ScreenEntry("S39_RESCHEDULE_PROPOSAL", "39", "إعادة الجدولة وتحديد موعد", "اقتراح موعد بديل للعميل"),
      ScreenEntry("S41_EN_ROUTE_MAP", "41", "شاشة التوجه للعميل على الخريطة", "مسار GPS وتتبع الوقت والمسافة"),
      ScreenEntry("S42_ARRIVED_CONFIRM", "42", "تأكيد الوصول للموقع", "تسجيل الوصول وإشعار العميل")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 5: التنفيذ، العمل الإضافي وإنهاء العمل (5 واجهات)",
    subtitle = "واجهات 43 إلى 47: فحص المشكلة، طلب عمل إضافي ومحاكاة موافقة العميل، وتوثيق الصور",
    screens = listOf(
      ScreenEntry("S43_START_EXECUTION", "43", "بدء تنفيذ العمل", "فحص السباكة وتشخيص العطل"),
      ScreenEntry("S44_EXTRA_WORK_MODAL", "44", "طلب عمل إضافي وقطع غيار", "إضافة قطعة وتكلفة ومبرر للعميل"),
      ScreenEntry("S45_CLIENT_APPROVAL_SIM", "45", "محاكاة موافقة العميل الفورية", "إشعار قبول العميل للزيادة"),
      ScreenEntry("S46_PHOTO_DOCUMENT", "46", "توثيق العمل بالصور", "رفع صور المشكلة قبل وبعد الإصلاح"),
      ScreenEntry("S47_FINISH_JOB", "47", "إنهاء الخدمة والتأكيد", "تجهيز ملخص الأعمال للفاتورة")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 6: التحصيل، الفاتورة والتقييم (5 واجهات)",
    subtitle = "واجهات 48 إلى 52: خيارات التحصيل (كاش/إلكتروني)، الفاتورة الضريبية، ومراجعات العميل",
    screens = listOf(
      ScreenEntry("S48_PAYMENT_COLLECTION", "48", "خيارات التحصيل", "سداد نقدي أو رابط سداد إلكتروني"),
      ScreenEntry("S49_PAYMENT_VERIFIED", "49", "تأكيد استلام المبلغ", "إشعار نجاح السداد فورياً"),
      ScreenEntry("S50_TAX_INVOICE", "50", "الفاتورة الضريبية المبسطة", "تفاصيل القيمة المضافة والختم المعتمد"),
      ScreenEntry("S52_REVIEWS_RATING", "52", "تقييم العميل وملاحظاته", "5 نجوم وتعليق العميل الإيجابي")
    )
  ),
  ScreenGroup(
    groupTitle = "مرحلة 7: المساعد فيفو، الدعم والعميل C01-C06 (18 واجهة)",
    subtitle = "واجهات 53 إلى 70 و C01-C06: الذكاء الاصطناعي فيفو، التذاكر #S2048، وتجربة العميل المقابلة",
    screens = listOf(
      ScreenEntry("S53_VIVO_AI_CHAT", "53", "المساعد الذكي (فيفو)", "استشارات التسعير، خطابات العملاء، ونصائح النجاح"),
      ScreenEntry("S55_SUPPORT_TICKET", "55", "تذكرة الدعم والنزاع #S2048", "محادثة فريق عمليات صلح وحل الاستفسارات"),
      ScreenEntry("S58_EARNINGS_REPORT", "58", "تقرير الأرباح والمستحقات", "إجمالي الدخل والتحويلات للآيبان"),
      ScreenEntry("C01_CLIENT_TRACK", "C01", "[محاكاة العميل] تتبع الفني", "شاشة العميل وهو يشاهد الفني في الطريق"),
      ScreenEntry("C02_CLIENT_EXTRA_WORK", "C02", "[محاكاة العميل] موافقة العمل الإضافي", "استلام العميل لطلب الزيادة والموافقة بلمسة"),
      ScreenEntry("C04_CLIENT_PAYMENT", "C04", "[محاكاة العميل] سداد الفاتورة", "العميل يدفع بمدى أو أبل باي"),
      ScreenEntry("C05_CLIENT_REVIEW", "C05", "[محاكاة العميل] كتابة التقييم", "العميل يمنح 5 نجوم ويكتب شكر للفني")
    )
  )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenSwitcherSheet(
  activeScreenId: String,
  onSelectScreen: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SallihBackground,
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.85f)
        .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Default.PhoneAndroid,
              contentDescription = null,
              tint = SallihTealPrimary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "دليل واجهات صلح (٧٠ واجهة تفاعلية)",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = SallihSlate900
            )
          }
          Text(
            text = "اختر أي شاشة للتنقل المباشر وتجربة المحاكاة التفاعلية",
            fontSize = 11.sp,
            color = SallihSlate500
          )
        }

        IconButton(onClick = onDismiss) {
          Icon(imageVector = Icons.Default.Close, contentDescription = "إغلاق", tint = SallihSlate500)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        items(ALL_70_SCREENS_GROUPS) { group ->
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(SallihSurface)
              .border(1.dp, SallihSlate200, RoundedCornerShape(12.dp))
              .padding(12.dp)
          ) {
            Text(
              text = group.groupTitle,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = SallihTealPrimary
            )
            Text(
              text = group.subtitle,
              fontSize = 10.5.sp,
              color = SallihSlate500,
              modifier = Modifier.padding(bottom = 8.dp)
            )

            Divider(color = SallihSlate200, thickness = 0.5.dp)

            group.screens.forEach { screen ->
              val isSelected = screen.id == activeScreenId
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (isSelected) SallihTealLight else Color.Transparent)
                  .clickable { onSelectScreen(screen.id) }
                  .padding(vertical = 7.dp, horizontal = 8.dp)
                  .testTag("screen_jump_${screen.code}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(
                    modifier = Modifier
                      .size(26.dp)
                      .clip(CircleShape)
                      .background(if (isSelected) SallihTealPrimary else SallihSlate100),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = screen.code,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isSelected) Color.White else SallihSlate500
                    )
                  }

                  Spacer(modifier = Modifier.width(8.dp))

                  Column {
                    Text(
                      text = screen.title,
                      fontSize = 12.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color = if (isSelected) SallihTealDark else SallihSlate900
                    )
                    Text(
                      text = screen.desc,
                      fontSize = 10.sp,
                      color = SallihSlate500
                    )
                  }
                }

                if (isSelected) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SallihTealPrimary
                  ) {
                    Text(
                      text = "النشطة",
                      color = Color.White,
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
