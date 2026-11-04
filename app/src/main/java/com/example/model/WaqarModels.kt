package com.example.model

/**
 * بيانات القطاعات الجغرافية لمنصة وقار (Waqar Sectors)
 */
data class WaqarSector(
  val id: String,
  val nameAr: String,
  val shortName: String,
  val description: String,
  val districts: List<String>,
  val activeCentersCount: Int,
  val coverageStatus: String = "تغطية فورية نشطة",
  val isUserCurrentSector: Boolean = false
)

/**
 * مراكز وقار المعتمدة في كل قطاع
 */
data class WaqarCenter(
  val id: String,
  val nameAr: String,
  val sectorId: String,
  val district: String,
  val address: String,
  val distanceKm: Double,
  val etaMinutes: Int,
  val rating: Float,
  val reviewsCount: Int,
  val isOnline: Boolean,
  val licenseNo: String,
  val supervisorName: String,
  val phone: String,
  val availableSpecialistsCount: Int = 4
)

/**
 * باقات وخدمات وقار المتاحة للشراء
 */
data class WaqarServicePackage(
  val id: String,
  val sectorId: String,
  val titleAr: String,
  val categoryAr: String,
  val badge: String,
  val priceSar: Double,
  val originalPriceSar: Double? = null,
  val durationMinutes: Int,
  val description: String,
  val features: List<String>,
  val providerCenterId: String,
  val providerName: String,
  val distanceKm: Double,
  val etaMinutes: Int,
  val warranty: String = "ضمان وقار الذهبي للجودة",
  val isInstantAvailable: Boolean = true,
  val iconType: String = "care"
)

/**
 * تفاصيل شراء خدمة وقار
 */
data class WaqarPurchaseOrder(
  val orderId: String,
  val packageTitle: String,
  val sectorName: String,
  val centerName: String,
  val priceSar: Double,
  val customerName: String,
  val customerPhone: String,
  val district: String,
  val scheduledTime: String,
  val status: String,
  val paymentMethod: String,
  val isConfirmed: Boolean,
  val trackingCode: String,
  val specialistName: String = "أخصائي الرعاية المعتمد لدى وقار"
)
