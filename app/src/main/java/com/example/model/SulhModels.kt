package com.example.model

enum class PlanType(
  val titleAr: String,
  val priceSar: Int,
  val maxOrdersPerMonth: Int,
  val maxPhotosPerService: Int,
  val badge: String,
  val commissionRate: String,
  val description: String
) {
  START(
    titleAr = "باقة بداية",
    priceSar = 100,
    maxOrdersPerMonth = 30,
    maxPhotosPerService = 3,
    badge = "أساسي",
    commissionRate = "عمولة 5%",
    description = "مثالية للفنيين المبتدئين لتجربة التطبيق وتلقي أولى الطلبات"
  ),
  GROWTH(
    titleAr = "باقة نمو",
    priceSar = 200,
    maxOrdersPerMonth = 80,
    maxPhotosPerService = 8,
    badge = "الأكثر طلباً",
    commissionRate = "عمولة 2.5%",
    description = "مناسبة للفنيين المتفرغين مع أولوية ظهور بالبحث وصور معرض أكبر"
  ),
  PRO(
    titleAr = "باقة احترافي",
    priceSar = 300,
    maxOrdersPerMonth = 999, // غير محدود
    maxPhotosPerService = 20,
    badge = "VIP احترافي",
    commissionRate = "عمولة 0% (أرباحك كاملة)",
    description = "طلبات غير محدودة، شارة الفني المعتمد، إشعارات فورية، ودعم فني مخصص 24/7"
  )
}

enum class TechnicianStatus(val titleAr: String, val colorHex: Long) {
  AVAILABLE("متاح للعمل", 0xFF10B981), // SallihGreenAccent: متاح الآن
  BUSY("مشغول بطلب", 0xFFF59E0B),      // SallihAmberWarning: عروض وأعمال جارية
  OFF_DUTY("غير متاح مؤقتاً", 0xFF64748B), // SallihSlate500
  VACATION("في إجازة", 0xFF0288D1)     // SallihBlueSecondary
}

enum class VerificationStatus(val titleAr: String) {
  NOT_SUBMITTED("غير مقدم"),
  UNDER_REVIEW("قيد المراجعة والتدقيق"),
  VERIFIED("معتمد وموثق رسمياً"),
  ACTION_REQUIRED("يتطلب تعديل مستند")
}

data class VerificationDoc(
  val id: String,
  val titleAr: String,
  val descriptionAr: String,
  val isUploaded: Boolean,
  val statusText: String,
  val fileName: String? = null
)

data class ServiceItem(
  val id: String,
  val nameAr: String,
  val categoryAr: String,
  val basePriceSar: Double,
  val estimatedMinutes: Int,
  val isActive: Boolean,
  val photosCount: Int,
  val description: String = ""
)

enum class OrderStatus(val titleAr: String, val badgeColor: Long) {
  NEW("طلب جديد", 0xFF0288D1),               // SallihBlueSecondary
  ACCEPTED("تم القبول", 0xFF00897B),           // SallihTealPrimary
  RESCHEDULED("مجدول لاحقاً", 0xFF64748B),      // SallihSlate500
  ON_THE_WAY("في الطريق للعميل", 0xFF0288D1),  // SallihBlueSecondary (GPS)
  ARRIVED("وصل للموقع", 0xFF005B4F),           // SallihTealDark
  IN_PROGRESS("قيد التنفيذ", 0xFF00897B),      // SallihTealPrimary
  EXTRA_WORK_PENDING("بانتظار موافقة العميل", 0xFFF59E0B), // SallihAmberWarning
  COMPLETED("مكتمل", 0xFF10B981),              // SallihGreenAccent
  PAID("تم السداد وإصدار الفاتورة", 0xFF10B981), // SallihGreenAccent (نجاح الدفع)
  CANCELLED("ملغي", 0xFFEF4444)                // SallihRedError
}

data class ExtraWork(
  val id: String,
  val title: String,
  val priceSar: Double,
  val reason: String,
  val isApprovedByClient: Boolean = false,
  val isRejected: Boolean = false,
  val shopName: String? = null,
  val shopLocation: String? = null,
  val partBrand: String? = null,
  val warrantyMonths: Int = 12
)

data class OrderItem(
  val id: String,
  val customerName: String,
  val customerPhone: String,
  val district: String,
  val addressDetail: String,
  val serviceTitle: String,
  val category: String,
  val requestedDate: String,
  val timeSlot: String,
  val clientAppointmentDetail: String = "تم تحديد الموعد من قبل العميل مباشرة وفق جدول أوقاته المناسب",
  val basePriceSar: Double,
  val extraWorks: List<ExtraWork> = emptyList(),
  val status: OrderStatus,
  val paymentMethod: String = "مدى / بطاقة",
  val isPaid: Boolean = false,
  val clientNote: String = "يرجى الحضور في الموعد المحدد، الجرس معطل يرجى الاتصال",
  val technicianNote: String = "",
  val beforePhotos: List<String> = emptyList(),
  val afterPhotos: List<String> = emptyList(),
  val rating: Float? = null,
  val reviewText: String? = null,
  val distanceKm: Double = 3.8,
  val etaMinutes: Int = 14,
  val scheduledFollowUpDate: String? = null,
  val followUpReminderScheduled: Boolean = false
) {
  val totalAmountSar: Double
    get() = basePriceSar + extraWorks.filter { it.isApprovedByClient }.sumOf { it.priceSar }
}

data class ChatMessage(
  val id: String,
  val senderName: String,
  val isFromMe: Boolean,
  val messageText: String,
  val timeString: String,
  val isSystemAlert: Boolean = false
)

data class SupportTicket(
  val id: String,
  val orderId: String,
  val subject: String,
  val statusAr: String,
  val date: String,
  val messages: List<ChatMessage>
)

data class SparePartShop(
  val id: String,
  val nameAr: String,
  val district: String,
  val address: String,
  val distanceKm: Double,
  val phone: String,
  val isPartner: Boolean = true,
  val rating: Float = 4.8f,
  val workingHours: String = "8:00 ص - 11:00 م",
  val partsAvailable: List<SparePartItem> = emptyList()
)

data class SparePartItem(
  val id: String,
  val nameAr: String,
  val categoryAr: String,
  val brand: String,
  val priceSar: Double,
  val inStock: Boolean = true,
  val warrantyMonths: Int = 12
)

data class ClientSimEvent(
  val title: String,
  val description: String,
  val time: String,
  val type: String
)
