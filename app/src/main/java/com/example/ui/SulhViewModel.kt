package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.ChatMessage
import com.example.model.ClientSimEvent
import com.example.model.ExtraWork
import com.example.model.OrderItem
import com.example.model.OrderStatus
import com.example.model.PlanType
import com.example.model.ServiceItem
import com.example.model.SupportTicket
import com.example.model.TechnicianStatus
import com.example.model.VerificationDoc
import com.example.model.VerificationStatus
import com.example.model.WaqarCenter
import com.example.model.WaqarPurchaseOrder
import com.example.model.WaqarSector
import com.example.model.WaqarServicePackage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SulhUiState(
  // Current Navigation Tab: 0: Dashboard, 1: Orders, 2: Appointments, 3: Services, 4: Profile
  val selectedTab: Int = 0,
  // Jump to specific screen index (1 to 70) or special mode
  val activeScreenId: String = "S26_DASHBOARD",
  val showScreenSwitcher: Boolean = false,

  // Technician Status
  val technicianName: String = "عبدالله الحربي",
  val technicianProfession: String = "فني سباكة وتمديدات صحية",
  val technicianCity: String = "الرياض - شمال الرياض",
  val technicianStatus: TechnicianStatus = TechnicianStatus.AVAILABLE,
  val activePlan: PlanType = PlanType.GROWTH,
  val completedOrdersThisMonth: Int = 34,
  val monthlyEarningsSar: Double = 4850.0,
  val averageRating: Float = 4.9f,
  val totalRatingsCount: Int = 128,

  // Coverage settings
  val coverageRadiusKm: Int = 20,
  val autoAcceptInstantOrders: Boolean = true,
  val activeDistricts: List<String> = listOf("النرجس", "الياسمين", "الملقا", "العارض", "حطين", "الصحافة"),

  // Verification State
  val verificationStatus: VerificationStatus = VerificationStatus.VERIFIED,
  val verificationDocs: List<VerificationDoc> = listOf(
    VerificationDoc("1", "الهوية الوطنية / الإقامة", "صورة واضحة سارية المفعول للوجهين", true, "تم التدقيق والاعتماد", "national_id_front.jpg"),
    VerificationDoc("2", "وثيقة العمل الحر / السجل التجاري", "وثيقة مهنية في مجال الصيانة والتشغيل", true, "معتمد من وزارة الموارد البشرية", "freelance_cert.pdf"),
    VerificationDoc("3", "الآيبان البنكي (IBAN)", "شهادة بنكية باسم الفني لتحويل المستحقات", true, "تم التحقق من الحساب (الراجحي)", "iban_cert.pdf"),
    VerificationDoc("4", "الإقرار والتعهد المهني", "الالتزام بلائحة الجودة وميثاق التعامل مع العملاء", true, "موقّع إلكترونياً", "declaration_signed.pdf")
  ),

  // Services Catalog
  val services: List<ServiceItem> = listOf(
    ServiceItem("s1", "كشف وإصلاح تسريبات المياه بالأجهزة", "سباكة", 120.0, 45, true, 4, "فحص دقيق بأجهزة الموجات الصوتية والكاميرات الحرارية بدون تكسير"),
    ServiceItem("s2", "تركيب وصيانة خلاطات ومغاسل", "سباكة", 80.0, 30, true, 6, "تركيب جميع أنواع الخلاطات الأوروبية والمحلية مع ضمان التركيب"),
    ServiceItem("s3", "صيانة واستبدال مضخات المياه (الدينمو)", "سباكة", 180.0, 60, true, 5, "تركيب دينمو إيطالي أو فحص وصيانة مفتاح الضغط (الأوتوماتيك)"),
    ServiceItem("s4", "تسليك مجاري وتصريف بالضغط والنيتروجين", "سباكة", 150.0, 50, true, 3, "تسليك كامل خطوط الصرف الداخلية والخارجية وإزالة الترسبات"),
    ServiceItem("s5", "صيانة سخانات مياه مركزية وعادية", "سباكة", 110.0, 40, true, 4, "تغيير شمعات السخان وفحص صمام الأمان وتفقد التوصيلات الكهربائية")
  ),

  // Orders List
  val orders: List<OrderItem> = listOf(
    OrderItem(
      id = "104258",
      customerName = "محمد العتيبي",
      customerPhone = "0554129988",
      district = "حي النرجس",
      addressDetail = "شارع الأمير سعود بن مقرن، فيلا 24",
      serviceTitle = "كشف وإصلاح تسريب مياه وتغيير محبس",
      category = "سباكة",
      requestedDate = "اليوم، 14 رجب",
      timeSlot = "04:30 م - 05:30 م",
      clientAppointmentDetail = "موعد محدد من قبل العميل محمد العتيبي (فترة مسائية)",
      basePriceSar = 120.0,
      extraWorks = listOf(
        ExtraWork(
          id = "ew1",
          title = "تغيير محبس زاوية نحاسي إيطالي أصلي",
          priceSar = 65.0,
          reason = "المحبس القديم متآكل ويحدث تنقيط مستمر",
          isApprovedByClient = true,
          shopName = "محلات الوفاق لقطع الغيار والسباكة (فرع النرجس)",
          shopLocation = "طريق عثمان بن عفان - مخرج 7 (يبعد 1.2 كم)",
          partBrand = "إيطالي أصلي معتمد"
        )
      ),
      status = OrderStatus.ARRIVED,
      distanceKm = 2.4,
      etaMinutes = 8,
      beforePhotos = listOf("before_leak1.jpg", "before_pipe.jpg"),
      afterPhotos = emptyList(),
      isPaid = false
    ),
    OrderItem(
      id = "104255",
      customerName = "سلطان الغامدي",
      customerPhone = "0503341122",
      district = "حي الملقا",
      addressDetail = "شارع أنس بن مالك، شقة 12",
      serviceTitle = "تركيب وصيانة خلاطات مغاسل",
      category = "سباكة",
      requestedDate = "اليوم، 14 رجب",
      timeSlot = "07:00 م - 08:00 م",
      clientAppointmentDetail = "موعد محدد من قبل العميل سلطان الغامدي بعد الدوام",
      basePriceSar = 160.0,
      status = OrderStatus.NEW,
      distanceKm = 5.8,
      etaMinutes = 20
    ),
    OrderItem(
      id = "104240",
      customerName = "فهد القحطاني",
      customerPhone = "0561234455",
      district = "حي الياسمين",
      addressDetail = "شارع القادسية، عمارة الأمل",
      serviceTitle = "صيانة سخان مياه واستبدال ثرموستات",
      category = "سباكة",
      requestedDate = "أمس",
      timeSlot = "11:00 ص",
      clientAppointmentDetail = "موعد محدد من قبل العميل صباحاً",
      basePriceSar = 110.0,
      extraWorks = listOf(
        ExtraWork(
          id = "ew_prev",
          title = "استبدال شمعة تسخين أصلية",
          priceSar = 75.0,
          reason = "تلف الشمعة بالكامل بسبب الأملاح",
          isApprovedByClient = true,
          shopName = "محلات الوفاق لقطع الغيار (فرع الياسمين)",
          shopLocation = "طريق الملك عبدالعزيز تقاطع الثمامة",
          partBrand = "أريستون أصلي"
        )
      ),
      status = OrderStatus.PAID,
      isPaid = true,
      rating = 5.0f,
      reviewText = "فني خلوق جداً ومحترف، وصل في الوقت المحدد وحل المشكلة بإتقان، بارك الله فيه."
    )
  ),

  // Spare Parts Partner Shops (محلات الوفاق ومواقعها)
  val sparePartShops: List<com.example.model.SparePartShop> = listOf(
    com.example.model.SparePartShop(
      id = "w1",
      nameAr = "محلات الوفاق لقطع الغيار ومستلزمات السباكة (فرع النرجس)",
      district = "حي النرجس",
      address = "طريق عثمان بن عفان، تقاطع أنس بن مالك",
      distanceKm = 1.2,
      phone = "0112345671",
      rating = 4.9f,
      workingHours = "7:00 ص - 11:30 م",
      partsAvailable = listOf(
        com.example.model.SparePartItem("p1", "محبس زاوية نحاسي إيطالي أصلي (نص بوصة)", "سباكة", "Made in Italy - Arco", 45.0, inStock = true),
        com.example.model.SparePartItem("p2", "شمعة سخان نحاس مع ثرموستات إيطالي", "سخانات", "Thermowatt", 65.0, inStock = true),
        com.example.model.SparePartItem("p3", "مضخة دينمو أوتوماتيك نصف حصان", "مضخات", "Pedrollo Original", 280.0, inStock = true),
        com.example.model.SparePartItem("p4", "خلاط دش ألماني مع دش كامل", "خلاطات", "Grohe", 195.0, inStock = true),
        com.example.model.SparePartItem("p5", "لي مياه مرن مقوى استانلس ستيل (50 سم)", "سباكة", "Tucai Spain", 25.0, inStock = true)
      )
    ),
    com.example.model.SparePartShop(
      id = "w2",
      nameAr = "محلات الوفاق لقطع الغيار والأدوات الصحية (فرع الملقا)",
      district = "حي الملقا",
      address = "طريق الملك فهد، مخرج 4، بجانب أسواق التميمي",
      distanceKm = 3.5,
      phone = "0112345672",
      rating = 4.8f,
      workingHours = "8:00 ص - 12:00 منتصف الليل",
      partsAvailable = listOf(
        com.example.model.SparePartItem("p6", "عوامة خزان علوي نحاسية سمارت", "خزانات", "Conex Bänninger", 85.0, inStock = true),
        com.example.model.SparePartItem("p7", "محبس كروي جفري ألماني بوصة كاملة", "سباكة", "Gefferi", 70.0, inStock = true),
        com.example.model.SparePartItem("p8", "رداد مياه نحاس أصلي مانع للرجوع", "سباكة", "York Italy", 40.0, inStock = true),
        com.example.model.SparePartItem("p9", "قلب خلاط سيراميك 35 ملم", "خلاطات", "Sedal Spain", 30.0, inStock = true)
      )
    ),
    com.example.model.SparePartShop(
      id = "w3",
      nameAr = "محلات الوفاق المركزية للسباكة والكهرباء (فرع الياسمين)",
      district = "حي الياسمين",
      address = "شارع القادسية تقاطع الملك عبدالعزيز",
      distanceKm = 4.1,
      phone = "0112345673",
      rating = 4.7f,
      workingHours = "7:30 ص - 11:00 م",
      partsAvailable = listOf(
        com.example.model.SparePartItem("p10", "مفتاح ضغط إلكتروني (فلوماك أصلي)", "مضخات", "Italtecnica Brio", 120.0, inStock = true),
        com.example.model.SparePartItem("p11", "صفاية أرضية ضد الروائح والحشرات استانلس", "صرف", "Sallih Pro Fit", 55.0, inStock = true),
        com.example.model.SparePartItem("p12", "معجون تيب سباكة عالي الكثافة (طقم 5 حبات)", "مستلزمات", "Henkel Loctite", 20.0, inStock = true)
      )
    )
  ),

  // Active selected order for execution
  val currentExecutingOrderId: String = "104258",

  // Customer Chat Simulation
  val customerChatMessages: List<ChatMessage> = listOf(
    ChatMessage("m1", "النظام", false, "تم تأكيد طلبك #104258 ومشاركته مع العميل محمد العتيبي", "04:00 م", isSystemAlert = true),
    ChatMessage("m2", "عبدالله (أنت)", true, "السلام عليكم أخي محمد، أنا الفني المكلف بخدمتكم، متوجه إليكم حالياً في حي النرجس.", "04:15 م"),
    ChatMessage("m3", "محمد العتيبي", false, "وعليكم السلام يا هلا بك، بانتظارك، موقع البيت واضح في الخريطة وباب الكراج مفتوح.", "04:16 م"),
    ChatMessage("m4", "عبدالله (أنت)", true, "ممتاز، وصلت الآن أمام المنزل.", "04:28 م")
  ),

  // Vivo AI Chat Messages
  val vivoChatMessages: List<ChatMessage> = listOf(
    ChatMessage("v1", "مساعد فيفو الذكي", false, "أهلاً بك يا بطل! أنا فيفو، مساعدك الذكي في منصة صلح. كيف أقدر أساعدك اليوم في إدارة أعمالك أو تسعير الخدمات؟", "الآن", false)
  ),

  // Support Ticket #S2048
  val supportTicket: SupportTicket = SupportTicket(
    id = "#S2048",
    orderId = "104258",
    subject = "استفسار بخصوص تسوية سداد مدى وتحديث الفاتورة",
    statusAr = "مفتوحة - قيد المتابعة",
    date = "اليوم 04:35 م",
    messages = listOf(
      ChatMessage("st1", "سارة - الدعم الفني لصلح", false, "مرحباً بك كابتن عبدالله، نعتذر عن أي لبس، يتم إيداع مدفوعات مدى وأبل باي تلقائياً في حسابك المسجل خلال 24 ساعة بدون أي عمولة إضافية لباقة نمو.", "04:36 م")
    )
  ),

  // Waqar Geographic Sectors & Matching State (قطاعات وقار)
  val selectedWaqarSectorId: String = "SECTOR_NORTH",
  val waqarSectors: List<WaqarSector> = listOf(
    WaqarSector(
      id = "SECTOR_NORTH",
      nameAr = "قطاع الشمال (الرياض)",
      shortName = "قطاع الشمال",
      description = "يشمل أحياء: النرجس، الصحافة، الملقا، الياسمين، العارض، حطين",
      districts = listOf("النرجس", "الصحافة", "الملقا", "الياسمين", "العارض", "حطين"),
      activeCentersCount = 4,
      coverageStatus = "تغطية فورية نشطة",
      isUserCurrentSector = true
    ),
    WaqarSector(
      id = "SECTOR_CENTER",
      nameAr = "قطاع الوسط (الرياض)",
      shortName = "قطاع الوسط",
      description = "يشمل أحياء: العليا، السليمانية، المعذر، المربع، الملز",
      districts = listOf("العليا", "السليمانية", "المعذر", "المربع", "الملز"),
      activeCentersCount = 3,
      coverageStatus = "تغطية فورية نشطة",
      isUserCurrentSector = false
    ),
    WaqarSector(
      id = "SECTOR_EAST",
      nameAr = "قطاع الشرق (الرياض)",
      shortName = "قطاع الشرق",
      description = "يشمل أحياء: الروضة، الحمراء، اليرموك، قرطبة، القدس، غرناطة",
      districts = listOf("الروضة", "الحمراء", "اليرموك", "قرطبة", "القدس", "غرناطة"),
      activeCentersCount = 3,
      coverageStatus = "تغطية فورية نشطة",
      isUserCurrentSector = false
    ),
    WaqarSector(
      id = "SECTOR_WEST",
      nameAr = "قطاع الغرب (الرياض)",
      shortName = "قطاع الغرب",
      description = "يشمل أحياء: ظهرة لبن، السويدي، العريجاء، البديعة، طويق",
      districts = listOf("ظهرة لبن", "السويدي", "العريجاء", "البديعة", "طويق"),
      activeCentersCount = 2,
      coverageStatus = "تغطية فورية نشطة",
      isUserCurrentSector = false
    ),
    WaqarSector(
      id = "SECTOR_SOUTH",
      nameAr = "قطاع الجنوب (الرياض)",
      shortName = "قطاع الجنوب",
      description = "يشمل أحياء: الشفا، العزيزية، نمار، الحزم، الدار البيضاء",
      districts = listOf("الشفا", "العزيزية", "نمار", "الحزم", "الدار البيضاء"),
      activeCentersCount = 2,
      coverageStatus = "تغطية مجدولة وفورية",
      isUserCurrentSector = false
    )
  ),

  val waqarCenters: List<WaqarCenter> = listOf(
    WaqarCenter(
      id = "center_north_1",
      nameAr = "مركز وقار النرجس المعتمد",
      sectorId = "SECTOR_NORTH",
      district = "حي النرجس",
      address = "طريق عثمان بن عفان، تقاطع أنس بن مالك",
      distanceKm = 1.2,
      etaMinutes = 6,
      rating = 4.95f,
      reviewsCount = 312,
      isOnline = true,
      licenseNo = "WQR-LIC-1092",
      supervisorName = "د. طارق السبيعي (استشاري رعاية)",
      phone = "0112349901",
      availableSpecialistsCount = 6
    ),
    WaqarCenter(
      id = "center_north_2",
      nameAr = "مركز وقار الملقا وحطين",
      sectorId = "SECTOR_NORTH",
      district = "حي الملقا",
      address = "طريق الملك فهد، مخرج 4",
      distanceKm = 3.4,
      etaMinutes = 11,
      rating = 4.88f,
      reviewsCount = 189,
      isOnline = true,
      licenseNo = "WQR-LIC-1088",
      supervisorName = "أ. هند العريفي (أخصائية تمريض)",
      phone = "0112349902",
      availableSpecialistsCount = 4
    ),
    WaqarCenter(
      id = "center_center_1",
      nameAr = "مركز وقار العليا التخصصي",
      sectorId = "SECTOR_CENTER",
      district = "حي العليا",
      address = "طريق الملك فهد، برج وقار الصحي",
      distanceKm = 2.1,
      etaMinutes = 8,
      rating = 4.92f,
      reviewsCount = 420,
      isOnline = true,
      licenseNo = "WQR-LIC-2001",
      supervisorName = "د. عبدالعزيز المقرن (مشرف قطاع الوسط)",
      phone = "0114561122",
      availableSpecialistsCount = 8
    ),
    WaqarCenter(
      id = "center_east_1",
      nameAr = "مركز وقار قرطبة والشرق",
      sectorId = "SECTOR_EAST",
      district = "حي قرطبة",
      address = "طريق الثمامة، مجمع النخبة",
      distanceKm = 2.8,
      etaMinutes = 10,
      rating = 4.87f,
      reviewsCount = 215,
      isOnline = true,
      licenseNo = "WQR-LIC-3015",
      supervisorName = "أ. فهد الدوسري (أخصائي تأهيل)",
      phone = "0117893344",
      availableSpecialistsCount = 5
    ),
    WaqarCenter(
      id = "center_west_1",
      nameAr = "مركز وقار السويدي والغرب",
      sectorId = "SECTOR_WEST",
      district = "حي السويدي",
      address = "شارع حمزة بن عبدالمطلب",
      distanceKm = 3.2,
      etaMinutes = 12,
      rating = 4.81f,
      reviewsCount = 160,
      isOnline = true,
      licenseNo = "WQR-LIC-4022",
      supervisorName = "أ. ماجد العتيبي (أخصائي رعاية)",
      phone = "0118905566",
      availableSpecialistsCount = 3
    ),
    WaqarCenter(
      id = "center_south_1",
      nameAr = "مركز وقار الشفا والجنوب",
      sectorId = "SECTOR_SOUTH",
      district = "حي الشفا",
      address = "طريق ديراب تقاطع المشتل",
      distanceKm = 3.9,
      etaMinutes = 14,
      rating = 4.79f,
      reviewsCount = 142,
      isOnline = true,
      licenseNo = "WQR-LIC-5009",
      supervisorName = "أ. صالح المطيري (مشرف ميداني)",
      phone = "0119017788",
      availableSpecialistsCount = 3
    )
  ),

  val waqarPackages: List<WaqarServicePackage> = listOf(
    WaqarServicePackage(
      id = "wp_north_1",
      sectorId = "SECTOR_NORTH",
      titleAr = "باقة وقار للرعاية والمرافقة الشخصية المعتمدة",
      categoryAr = "رعاية ومرافقة",
      badge = "الأقرب إليك بالقطاع",
      priceSar = 160.0,
      originalPriceSar = 220.0,
      durationMinutes = 60,
      description = "زيارة منزلية متخصصة تشمل فحص العلامات الحيوية، تنظيم الأدوية، مرافقة واعية، ودعم حركي ونفسي مع تقرير رقمي فوري لولي الأمر.",
      features = listOf(
        "فحص الضغط، السكر، ونبضات القلب بجهاز معتمد",
        "مرافقة واعية ومساندة حركية آمنة داخل المنزل",
        "تنظيم ومراجعة جدول الأدوية والمواعيد",
        "تقرير رقمي فوري يرسل لأفراد الأسرة على التطبيق"
      ),
      providerCenterId = "center_north_1",
      providerName = "مركز وقار النرجس المعتمد",
      distanceKm = 1.2,
      etaMinutes = 6,
      warranty = "ضمان وقار للجودة والموثوقية 100%",
      isInstantAvailable = true
    ),
    WaqarServicePackage(
      id = "wp_north_2",
      sectorId = "SECTOR_NORTH",
      titleAr = "باقة وقار للتأهيل الحركي والتمارين الوقائية",
      categoryAr = "علاج طبيعي وتأهيل",
      badge = "تأهيل منزلي",
      priceSar = 210.0,
      originalPriceSar = 280.0,
      durationMinutes = 75,
      description = "جلسة علاج طبيعي وتمارين مرونة وتوازن مخصصة للوقاية من السقوط وتعزيز الاعتماد على النفس لكبار السن بإشراف معالج مرخص.",
      features = listOf(
        "تقييم دقيق لمستوى التوازن والتنقل المنزلي",
        "تمارين إطالة وتقوية العضلات بمعدات مخصصة",
        "إرشادات لتعديل البيئة المنزلية للحد من التعثر",
        "خطة تمارين منزلية مرافقة للمستفيد"
      ),
      providerCenterId = "center_north_2",
      providerName = "مركز وقار الملقا وحطين",
      distanceKm = 3.4,
      etaMinutes = 11,
      warranty = "إشراف أخصائي علاج طبيعي مرخص",
      isInstantAvailable = true
    ),
    WaqarServicePackage(
      id = "wp_north_3",
      sectorId = "SECTOR_NORTH",
      titleAr = "باقة وقار للسلامة والمساندة المنزلية",
      categoryAr = "أمان وسلامة مساكن",
      badge = "سلامة المرافق",
      priceSar = 140.0,
      originalPriceSar = 180.0,
      durationMinutes = 50,
      description = "فحص شامل لسلامة المنزل وتسهيل حركة المستفيد وتركيب مساند وموانع انزلاق وتفقد التمديدات ومخارج الطوارئ لضمان أقصى درجات الأمان.",
      features = listOf(
        "فحص دورات المياه وتركيب المقابض الداعمة",
        "فحص إضاءة الممرات ومسارات الحركة الآمنة",
        "معالجة التسريبات ومصادر الانزلاق المحتملة",
        "تركيب أزرار الاستغاثة الصوتية الذكية"
      ),
      providerCenterId = "center_north_1",
      providerName = "مركز وقار النرجس المعتمد",
      distanceKm = 1.2,
      etaMinutes = 6,
      warranty = "ضمان تركيب وقار لمدة سنة كاملة",
      isInstantAvailable = true
    ),
    WaqarServicePackage(
      id = "wp_center_1",
      sectorId = "SECTOR_CENTER",
      titleAr = "باقة وقار التخصصية للرعاية والمرافقة (قطاع الوسط)",
      categoryAr = "رعاية ومرافقة",
      badge = "أقرب خدمة بوسط الرياض",
      priceSar = 170.0,
      originalPriceSar = 230.0,
      durationMinutes = 60,
      description = "خدمة رعاية ومرافقة وقورة للمستفيدين بوسط الرياض تشمل القياسات الحيوية وتسهيل المواعيد الخارجية وزيارة المستشفيات.",
      features = listOf(
        "مرافقة خارجية للمواعيد والزيارات الخاصة",
        "طاقم تمريضي سعودي معتمد",
        "تنسيق سيارات مجهزة للكراسي المتحركة",
        "متابعة دورية وتوثيق رقمي للحالة"
      ),
      providerCenterId = "center_center_1",
      providerName = "مركز وقار العليا التخصصي",
      distanceKm = 2.1,
      etaMinutes = 8,
      warranty = "اعتماد طبي ورعاية VIP",
      isInstantAvailable = true
    ),
    WaqarServicePackage(
      id = "wp_east_1",
      sectorId = "SECTOR_EAST",
      titleAr = "باقة وقار للرعاية المنزلية المساندة (قطاع الشرق)",
      categoryAr = "رعاية ومرافقة",
      badge = "أقرب خدمة بشرق الرياض",
      priceSar = 160.0,
      originalPriceSar = 210.0,
      durationMinutes = 60,
      description = "خدمة رعاية ومرافقة شاملة لكبار السن والمستفيدين في شرق الرياض مع فحص العلامات الحيوية وإعداد التقارير اليومية.",
      features = listOf(
        "فحص ومتابعة المؤشرات الحيوية اليومية",
        "مساعدة في التغذية والتمارين الخفيفة",
        "تواصل مستمر مع الأبناء عبر المنصة",
        "خدمة عملاء وخط استجابة مخصص"
      ),
      providerCenterId = "center_east_1",
      providerName = "مركز وقار قرطبة والشرق",
      distanceKm = 2.8,
      etaMinutes = 10,
      warranty = "ضمان وقار المعتمد للجودة",
      isInstantAvailable = true
    ),
    WaqarServicePackage(
      id = "wp_west_1",
      sectorId = "SECTOR_WEST",
      titleAr = "باقة وقار للرعاية والاطمئنان (قطاع الغرب)",
      categoryAr = "رعاية ومرافقة",
      badge = "أقرب خدمة بغرب الرياض",
      priceSar = 150.0,
      originalPriceSar = 200.0,
      durationMinutes = 60,
      description = "زيارة تفقدية وتمريضية للمستفيد في قطاع الغرب، تشمل الرعاية الشخصية وفحص الأدوية وتهيئة راحة المستفيد.",
      features = listOf(
        "فحص السكر والضغط وتدوين السجل الصحي",
        "مساعدة وتأهيل حركي منزلي مريح",
        "جلسة ترفيه ومجالسة وقورة",
        "تقرير رقمي بالزيارة والتوصيات"
      ),
      providerCenterId = "center_west_1",
      providerName = "مركز وقار السويدي والغرب",
      distanceKm = 3.2,
      etaMinutes = 12,
      warranty = "كوادر مؤهلة ومرخصة",
      isInstantAvailable = true
    ),
    WaqarServicePackage(
      id = "wp_south_1",
      sectorId = "SECTOR_SOUTH",
      titleAr = "باقة وقار للرعاية والمرافقة (قطاع الجنوب)",
      categoryAr = "رعاية ومرافقة",
      badge = "أقرب خدمة بجنوب الرياض",
      priceSar = 150.0,
      originalPriceSar = 195.0,
      durationMinutes = 60,
      description = "رعاية واعية ومرافقة شخصية للمستفيد في جنوب الرياض مع تأمين كافة احتياجات الرعاية والتأهيل المنزلي بأعلى معايير وقار.",
      features = listOf(
        "فحص دوري للمؤشرات الحيوية",
        "دعم ومساندة الحركة والراحة المنزلية",
        "تحديث فوري للعائلة بعد الزيارة",
        "إمكانية الجدولة المسبقة أو الطلب الفوري"
      ),
      providerCenterId = "center_south_1",
      providerName = "مركز وقار الشفا والجنوب",
      distanceKm = 3.9,
      etaMinutes = 14,
      warranty = "ضمان وقار الشامل",
      isInstantAvailable = true
    )
  ),

  val waqarPurchases: List<WaqarPurchaseOrder> = emptyList(),

  // Notification Banner
  val bannerNotification: String? = null,
  val clientSimEvents: List<ClientSimEvent> = emptyList()
)

class SulhViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(SulhUiState())
  val uiState: StateFlow<SulhUiState> = _uiState.asStateFlow()

  fun setTab(index: Int) {
    _uiState.update { it.copy(selectedTab = index) }
  }

  fun setScreen(screenId: String) {
    _uiState.update { it.copy(activeScreenId = screenId, showScreenSwitcher = false) }
  }

  fun toggleScreenSwitcher(show: Boolean) {
    _uiState.update { it.copy(showScreenSwitcher = show) }
  }

  fun setTechnicianStatus(status: TechnicianStatus) {
    _uiState.update {
      it.copy(
        technicianStatus = status,
        bannerNotification = "تم تغيير حالتك إلى: ${status.titleAr}"
      )
    }
  }

  fun updateCoverageRadius(radius: Int) {
    _uiState.update {
      it.copy(
        coverageRadiusKm = radius,
        bannerNotification = "تم تحديث نطاق الخدمة إلى $radius كم"
      )
    }
  }

  fun toggleAutoAccept() {
    _uiState.update {
      it.copy(
        autoAcceptInstantOrders = !it.autoAcceptInstantOrders,
        bannerNotification = if (!it.autoAcceptInstantOrders) "تم تفعيل القبول التلقائي للطلبات الفورية" else "تم إيقاف القبول التلقائي"
      )
    }
  }

  // --- Subscriptions & Plans ---
  fun changePlan(plan: PlanType) {
    _uiState.update {
      it.copy(
        activePlan = plan,
        bannerNotification = "تم تفعيل ${plan.titleAr} بنجاح! مبروك ترقية مميزاتك."
      )
    }
  }

  // --- Verification Simulation ---
  fun simulateUploadDocument(docId: String) {
    _uiState.update { state ->
      val updated = state.verificationDocs.map {
        if (it.id == docId) it.copy(isUploaded = true, statusText = "تم الرفع - قيد الفحص", fileName = "doc_${docId}_verified.pdf")
        else it
      }
      state.copy(
        verificationDocs = updated,
        bannerNotification = "تم رفع المستند بنجاح ومحاكاة فحصه إلكترونياً"
      )
    }
  }

  fun simulateSubmitVerification() {
    _uiState.update {
      it.copy(
        verificationStatus = VerificationStatus.UNDER_REVIEW,
        bannerNotification = "تم إرسال جميع المستندات للمراجعة والتدقيق"
      )
    }
    // Auto simulate instant verification approval after short delay
    viewModelScope.launch {
      delay(1500)
      _uiState.update {
        it.copy(
          verificationStatus = VerificationStatus.VERIFIED,
          bannerNotification = "تهانينا! تم التحقق بنجاح وتفعيل الشارة المعتمدة لحسابك."
        )
      }
    }
  }

  // --- Orders Lifecycle Simulation ---
  fun acceptOrder(orderId: String) {
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(status = OrderStatus.ACCEPTED) else it
      }
      state.copy(
        orders = updated,
        currentExecutingOrderId = orderId,
        bannerNotification = "تم قبول الطلب #$orderId بنجاح!"
      )
    }
  }

  fun rejectOrder(orderId: String, reason: String = "غير متاح في هذا التوقيت") {
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(status = OrderStatus.CANCELLED) else it
      }
      state.copy(
        orders = updated,
        bannerNotification = "تم الاعتذار عن الطلب #$orderId: $reason"
      )
    }
  }

  fun startTrip(orderId: String) {
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(status = OrderStatus.ON_THE_WAY) else it
      }
      state.copy(
        orders = updated,
        bannerNotification = "أنت الآن في الطريق إلى العميل! تم إرسال إشعار تتبع للعميل."
      )
    }
    addCustomerChatMessage("أنا في طريقي إليكم الآن، الوصول المتوقع خلال 15 دقيقة بإذن الله.")
  }

  fun markArrived(orderId: String) {
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(status = OrderStatus.ARRIVED) else it
      }
      state.copy(
        orders = updated,
        bannerNotification = "تم تسجيل وصولك لموقع العميل بنجاح."
      )
    }
    addCustomerChatMessage("وصلت عند موقعكم الكريم.")
  }

  fun startWork(orderId: String) {
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(status = OrderStatus.IN_PROGRESS) else it
      }
      state.copy(
        orders = updated,
        bannerNotification = "تم بدء تنفيذ الخدمة وتسجيل الوقت."
      )
    }
  }

  fun requestExtraWork(
    orderId: String,
    title: String,
    priceSar: Double,
    reason: String,
    shopName: String? = "محلات الوفاق لقطع الغيار ومستلزمات السباكة (فرع النرجس)",
    shopLocation: String? = "طريق عثمان بن عفان، تقاطع أنس بن مالك (1.2 كم)",
    partBrand: String? = "إيطالي أصلي معتمد"
  ) {
    val newExtra = ExtraWork(
      id = "ew_${System.currentTimeMillis()}",
      title = title,
      priceSar = priceSar,
      reason = reason,
      isApprovedByClient = false,
      shopName = shopName,
      shopLocation = shopLocation,
      partBrand = partBrand
    )
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(
          extraWorks = it.extraWorks + newExtra,
          status = OrderStatus.EXTRA_WORK_PENDING
        ) else it
      }
      state.copy(
        orders = updated,
        bannerNotification = "تم إرسال طلب قطعة الغيار من [${shopName ?: "محلات الوفاق"}] للعميل بقيمة $priceSar ر.س"
      )
    }

    // Simulate Client reacting to extra work
    viewModelScope.launch {
      delay(2000)
      simulateClientApproveExtraWork(orderId, newExtra.id)
    }
  }

  fun simulateClientApproveExtraWork(orderId: String, extraWorkId: String) {
    _uiState.update { state ->
      val updated = state.orders.map { order ->
        if (order.id == orderId) {
          val updatedExtras = order.extraWorks.map {
            if (it.id == extraWorkId) it.copy(isApprovedByClient = true) else it
          }
          order.copy(extraWorks = updatedExtras, status = OrderStatus.IN_PROGRESS)
        } else order
      }
      state.copy(
        orders = updated,
        bannerNotification = "إشعار من العميل: وافق العميل على العمل الإضافي المطلوب!"
      )
    }
    addCustomerChatMessage("تمت الموافقة على إضافة القطعة، توكل على الله واكمل العمل.")
  }

  fun addWorkPhoto(orderId: String, isAfter: Boolean) {
    val photoName = if (isAfter) "after_done_${System.currentTimeMillis()}.jpg" else "before_issue_${System.currentTimeMillis()}.jpg"
    _uiState.update { state ->
      val updated = state.orders.map { order ->
        if (order.id == orderId) {
          if (isAfter) order.copy(afterPhotos = order.afterPhotos + photoName)
          else order.copy(beforePhotos = order.beforePhotos + photoName)
        } else order
      }
      state.copy(
        orders = updated,
        bannerNotification = "تم حفظ صورة التوثيق ${if (isAfter) "بعد" else "قبل"} العمل بنجاح"
      )
    }
  }

  fun completeOrder(orderId: String) {
    _uiState.update { state ->
      val updated = state.orders.map { order ->
        if (order.id == orderId) {
          // Schedule follow up maintenance automatically 30 days after the order date
          val followUp = "بعد شهر من تاريخ إنجاز الطلب (${order.requestedDate})"
          order.copy(
            status = OrderStatus.COMPLETED,
            scheduledFollowUpDate = followUp,
            followUpReminderScheduled = true
          )
        } else order
      }
      state.copy(
        orders = updated,
        bannerNotification = "تم إنهاء العمل بنجاح! تم اعتماد وقت الطلب وجدولة إشعار تذكيري للصيانة الدورية تلقائياً."
      )
    }
    addCustomerChatMessage("الحمد لله انتهيت من كامل أعمال الصيانة وتم اختبارها بنجاح. تم تسجيل موعد تذكيري للمتابعة الدورية.")
  }

  fun scheduleFollowUpMaintenance(orderId: String, daysLater: Int = 30) {
    _uiState.update { state ->
      val updated = state.orders.map { order ->
        if (order.id == orderId) {
          val reminderDate = "بعد $daysLater يوماً من موعد الطلب"
          order.copy(
            scheduledFollowUpDate = reminderDate,
            followUpReminderScheduled = true
          )
        } else order
      }
      val targetOrder = updated.find { it.id == orderId }
      val client = targetOrder?.customerName ?: "العميل"
      state.copy(
        orders = updated,
        bannerNotification = "تمت جدولة إشعار تذكيري لـ $client ($daysLater يوماً) وسيصله إشعار تلقائي في الموعد المحدد."
      )
    }
  }

  fun collectPayment(orderId: String, method: String) {
    _uiState.update { state ->
      val updated = state.orders.map {
        if (it.id == orderId) it.copy(status = OrderStatus.PAID, isPaid = true, paymentMethod = method) else it
      }
      val completedOrder = updated.find { it.id == orderId }
      val addedEarnings = completedOrder?.totalAmountSar ?: 0.0
      state.copy(
        orders = updated,
        completedOrdersThisMonth = state.completedOrdersThisMonth + 1,
        monthlyEarningsSar = state.monthlyEarningsSar + addedEarnings,
        bannerNotification = "تم تأكيد السداد وإصدار الفاتورة الضريبية الرسمية!"
      )
    }

    // Simulate customer rating shortly after
    viewModelScope.launch {
      delay(2500)
      _uiState.update { state ->
        val updated = state.orders.map {
          if (it.id == orderId) it.copy(
            rating = 5.0f,
            reviewText = "خدمة ممتازة وسريعة، الفني عبدالله فنان ومحترم، أنصح بالتعامل معه."
          ) else it
        }
        state.copy(
          orders = updated,
          bannerNotification = "قام العميل محمد العتيبي بتقييمك 5 نجوم وكتابة تعليق إيجابي!"
        )
      }
    }
  }

  // --- Customer Messaging Simulation ---
  fun addCustomerChatMessage(text: String, isFromMe: Boolean = true) {
    val newMsg = ChatMessage(
      id = "m_${System.currentTimeMillis()}",
      senderName = if (isFromMe) "عبدالله (أنت)" else "محمد العتيبي",
      isFromMe = isFromMe,
      messageText = text,
      timeString = "الآن"
    )
    _uiState.update { it.copy(customerChatMessages = it.customerChatMessages + newMsg) }

    if (isFromMe) {
      // Simulate intelligent customer auto-reply
      viewModelScope.launch {
        delay(1200)
        val reply = when {
          text.contains("طريق") || text.contains("متوجه") -> "حياك الله يا غالي، بانتظارك، الشارع هادئ والموقف متاح أمام الفيلا."
          text.contains("وصلت") || text.contains("الباب") -> "أهلاً بك، ثواني وأفتح لك الباب، مرحباً بك."
          text.contains("إضافي") || text.contains("قطعة") || text.contains("محبس") -> "تمام ما فيه مشكلة، أهم شيء نوعية ممتازة وتضمن الشغل."
          text.contains("انتهيت") || text.contains("جاهز") -> "تسلم يدك، شغلك نظيف ومتقن، سأقوم بسداد الفاتورة حالاً."
          else -> "شكراً لك كابتن، معك خطوة بخطوة."
        }
        val clientMsg = ChatMessage(
          id = "m_rep_${System.currentTimeMillis()}",
          senderName = "محمد العتيبي",
          isFromMe = false,
          messageText = reply,
          timeString = "الآن"
        )
        _uiState.update { it.copy(customerChatMessages = it.customerChatMessages + clientMsg) }
      }
    }
  }

  // --- Vivo AI Assistant Simulation ---
  fun askVivoAi(prompt: String) {
    val userMsg = ChatMessage("v_u_${System.currentTimeMillis()}", "أنت", true, prompt, "الآن", false)
    _uiState.update { it.copy(vivoChatMessages = it.vivoChatMessages + userMsg) }

    viewModelScope.launch {
      delay(900)
      val aiResponse = when {
        prompt.contains("تسعير") || prompt.contains("مكيف") || prompt.contains("سباكة") ->
          """بناءً على متوسط أسعار السوق في الرياض لباقة الفني المعتمد:
• فحص وكشف التسريب بالأجهزة: 100 - 150 ر.س
• تركيب مغسلة / خلاط: 70 - 100 ر.س
• استبدال قطع السباكة الرئيسية: 80 - 120 ر.س (بدون قيمة القطع)
نصيحة فيفو: احرص دائماً على توضيح تكلفة القطع منفصلة عن أجور اليد لتفادي أي سوء تفاهم مع العميل."""

        prompt.contains("خطاب") || prompt.contains("عمل إضافي") || prompt.contains("رسالة") ->
          """صيغة مقترحة جاهزة للإرسال للعميل:
"السلام عليكم أخي الكريم، أثناء إجراء الصيانة تبين وجود تآكل في المحبس الداخلي مما يسبب تسريباً خفياً. لتفادي أي تلفيات قادمة، أقترح استبداله بمحبس إيطالي أصلي بتكلفة إضافية (65 ر.س) مع ضمان 6 أشهر. هل تأذن لي بتركيبه لضمان جودة العمل؟" """

        prompt.contains("تقييم") || prompt.contains("نجوم") ->
          """أهم 4 خطوات لضمان تقييم 5 نجوم في منصة صلح:
1. الالتزام بالوقت: أرسل رسالة "أنا في الطريق" قبل 15 دقيقة من الموعد.
2. النظافة: ارتداء أغطية الأحذية وترك مكان العمل أنظف مما كان عليه.
3. التوثيق: التقط صوراً واضحة للمشكلة قبل وبعد الإصلاح.
4. الشرح الوافي: وضّح للعميل ما تم إنجازه وقدم نصيحة وقائية للحفاظ على السباكة."""

        prompt.contains("أرباح") || prompt.contains("5000") ->
          """تحليل وصولك لهدف 5,000 ر.س شهرياً:
• أرباحك الحالية: ${_uiState.value.monthlyEarningsSar.toInt()} ر.س (متبقي: ${(5000 - _uiState.value.monthlyEarningsSar).toInt().coerceAtLeast(0)} ر.س)
• بمعدل طلبين يومياً بمتوسط 140 ر.س للطلب، ستتجاوز الهدف خلال 4 أيام فقط!
• باقة ${_uiState.value.activePlan.titleAr} توفر لك عمولة منخفضة وتمنحك أولوية في الطلبات المباشرة."""

        else ->
          """أنا معك يا كابتن! بناءً على بياناتك في منصة صلح، يمكنك رفع كفاءة تنفيذ الطلبات وزيادة أرباحك من خلال تحديث قائمة الخدمات واستخدام ميزة الموافقة الفورية على الأعمال الإضافية مع العميل."""
      }

      val replyMsg = ChatMessage("v_ai_${System.currentTimeMillis()}", "مساعد فيفو الذكي", false, aiResponse, "الآن", false)
      _uiState.update { it.copy(vivoChatMessages = it.vivoChatMessages + replyMsg) }
    }
  }

  // --- Services Management ---
  fun toggleServiceActive(serviceId: String) {
    _uiState.update { state ->
      val updated = state.services.map {
        if (it.id == serviceId) it.copy(isActive = !it.isActive) else it
      }
      state.copy(
        services = updated,
        bannerNotification = "تم تحديث حالة تفعيل الخدمة"
      )
    }
  }

  fun addNewService(name: String, category: String, price: Double, duration: Int, desc: String) {
    val newService = ServiceItem(
      id = "s_${System.currentTimeMillis()}",
      nameAr = name,
      categoryAr = category,
      basePriceSar = price,
      estimatedMinutes = duration,
      isActive = true,
      photosCount = 1,
      description = desc
    )
    _uiState.update {
      it.copy(
        services = it.services + newService,
        bannerNotification = "تمت إضافة الخدمة بنجاح إلى ملفك المهني"
      )
    }
  }

  // --- Waqar Sector Discovery & Purchase Operations ---
  fun selectWaqarSector(sectorId: String) {
    _uiState.update { state ->
      val sector = state.waqarSectors.find { it.id == sectorId } ?: state.waqarSectors.first()
      val nearestCenter = state.waqarCenters.filter { it.sectorId == sectorId }.minByOrNull { it.distanceKm }
      val centerDesc = nearestCenter?.let { " • أقرب مركز: ${it.nameAr} (${it.distanceKm} كم)" } ?: ""
      state.copy(
        selectedWaqarSectorId = sectorId,
        bannerNotification = "تم تحديث القطاع: ${sector.nameAr}$centerDesc"
      )
    }
  }

  fun confirmWaqarPurchase(
    packageItem: WaqarServicePackage,
    center: WaqarCenter,
    clientName: String,
    clientPhone: String,
    clientDistrict: String
  ) {
    val newOrderId = "WQR-${(100000..999999).random()}"
    val currentSector = _uiState.value.waqarSectors.find { it.id == packageItem.sectorId }
      ?: _uiState.value.waqarSectors.first()
    
    val purchaseRecord = WaqarPurchaseOrder(
      orderId = newOrderId,
      packageTitle = packageItem.titleAr,
      sectorName = currentSector.nameAr,
      centerName = center.nameAr,
      priceSar = packageItem.priceSar,
      customerName = clientName,
      customerPhone = clientPhone,
      district = clientDistrict,
      scheduledTime = "فوري - خلال ${center.etaMinutes} دقائق",
      status = "تم الشراء وتعيين أخصائي وقار",
      paymentMethod = "مدى / Apple Pay",
      isConfirmed = true,
      trackingCode = newOrderId,
      specialistName = center.supervisorName
    )

    // Also add to active orders so it appears in live tracking, orders list, and execution map
    val newOrderItem = OrderItem(
      id = newOrderId,
      customerName = clientName,
      customerPhone = clientPhone,
      district = clientDistrict,
      addressDetail = "${currentSector.nameAr}، $clientDistrict",
      serviceTitle = "[وقار] ${packageItem.titleAr}",
      category = "خدمات وقار",
      requestedDate = "اليوم",
      timeSlot = "فوري (وصول متوقع خلال ${center.etaMinutes} دقائق)",
      clientAppointmentDetail = "تم شراء الخدمة مباشرة من أقرب مركز وقار بالقطاع (${center.nameAr})",
      basePriceSar = packageItem.priceSar,
      status = OrderStatus.ACCEPTED,
      distanceKm = center.distanceKm,
      etaMinutes = center.etaMinutes,
      isPaid = true
    )

    _uiState.update { state ->
      state.copy(
        waqarPurchases = listOf(purchaseRecord) + state.waqarPurchases,
        orders = listOf(newOrderItem) + state.orders,
        currentExecutingOrderId = newOrderId,
        bannerNotification = "تهانينا! تم شراء باقة وقار وتعيين ${center.supervisorName} (${center.distanceKm} كم)"
      )
    }
  }

  fun dismissBanner() {
    _uiState.update { it.copy(bannerNotification = null) }
  }
}
