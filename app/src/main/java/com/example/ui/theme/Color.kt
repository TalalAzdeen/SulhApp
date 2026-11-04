package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// 1. ألوان الهوية الرئيسية (Brand Colors)
val SallihTealPrimary = Color(0xFF00897B) // الأخضر الفيروزي الأساسي
val SallihTealDark = Color(0xFF005B4F)    // الفيروزي الداكن
val SallihTealLight = Color(0xFFE0F2F1)   // الفيروزي الفاتح
val SallihTealContainer = Color(0xFFB2DFDB) // حاوية التيل

// 2. ألوان الحالة والتفاعل (Status & Accents)
val SallihGreenAccent = Color(0xFF10B981) // الأخضر للاتصال والنجاح
val SallihBlueSecondary = Color(0xFF0288D1) // الأزرق للتوثيق والـ GPS
val SallihBlueLight = Color(0xFFE1F5FE)     // خلفية زرقاء فاتحة للتوثيق والضمان
val SallihAmberWarning = Color(0xFFF59E0B)  // الذهبي / الكهرماني للتقييمات
val SallihAmberLight = Color(0xFFFEF3C7)    // خلفية كهرمانية ناعمة
val SallihRedError = Color(0xFFEF4444)      // الأحمر للتنبيهات والإلغاء
val SallihRedLight = Color(0xFFFEE2E2)      // خلفية حمراء ناعمة

// 3. ألوان الخلفيات والأسطح (Surfaces & Backgrounds)
val SallihBackground = Color(0xFFF8FAFC)    // Slate 50: رمادي فائق النعومة
val SallihSurface = Color(0xFFFFFFFF)       // Pure White
val SallihSlate100 = Color(0xFFF1F5F9)      // Slate 100: تبويبات وفلترة
val SallihSlate200 = Color(0xFFE2E8F0)      // Slate 200: فواصل وحدود

// 4. ألوان النصوص والخطوط (Typography Colors)
val SallihSlate900 = Color(0xFF0F172A)      // Slate 900: النص الأساسي
val SallihSlate500 = Color(0xFF64748B)      // Slate 500: النص الثانوي
val SallihSlate400 = Color(0xFF94A3B8)      // Slate 400: النص الخافت

// Aliases for compatibility
val SulhPrimary = SallihTealPrimary
val SulhPrimaryDark = SallihTealDark
val SulhPrimaryLight = Color(0xFF26A69A)
val SulhPrimaryContainer = SallihTealLight
val SulhOnPrimaryContainer = SallihTealDark

val SulhSecondary = SallihBlueSecondary
val SulhSecondaryContainer = SallihBlueLight
val SulhOnSecondaryContainer = Color(0xFF01579B)

val SulhBackground = SallihBackground
val SulhSurface = SallihSurface
val SulhSurfaceVariant = SallihSlate100
val SulhOutline = SallihSlate200
val SulhOutlineVariant = SallihTealContainer

val SulhTextPrimary = SallihSlate900
val SulhTextSecondary = SallihSlate500
val SulhTextMuted = SallihSlate400

val SulhSuccess = SallihGreenAccent
val SulhSuccessContainer = Color(0xFFD1FAE5)
val SulhWarning = SallihAmberWarning
val SulhWarningContainer = SallihAmberLight
val SulhError = SallihRedError
val SulhErrorContainer = SallihRedLight
val SulhInfo = SallihBlueSecondary
val SulhInfoContainer = SallihBlueLight

val SulhGold = SallihAmberWarning
val SulhGoldContainer = SallihAmberLight
