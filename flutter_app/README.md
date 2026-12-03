# الخدمات الميدانية

تطبيق Flutter مستقل داخل `flutter_app`. يستخدم Flutter 3.50.1 وDart 3.14.
واجهات العميل والفني والمؤسسة تعمل ببيانات معاينة اصطناعية.

لتشغيل مسار Android المتصل بالخادم، اضبط عنوان API ومصدر OIDC ومعرّف
العميل. سجّل عنوان العودة `com.sulhapp.fieldservice:/oauth/callback` للعميل
العام في مزود الهوية، وفعّل Authorization Code مع PKCE. يجب أن يطابق
جمهور رمز الوصول إعداد `OIDC_AUDIENCE` في الخادم. هذه القيم إعدادات عامة
للبناء. تُنشأ جلسة التطبيق بعد تسجيل الدخول وتحفظ في الذاكرة خلال التشغيل.

```sh
flutter run -d ANDROID_DEVICE_ID \
  --dart-define=SULH_API_ORIGIN=https://api.example.test \
  --dart-define=SULH_OIDC_ISSUER=https://identity.example.test/realms/sulhapp \
  --dart-define=SULH_OIDC_CLIENT_ID=sulhapp-android
```

بعد تسجيل الدخول تظهر الطلبات المخوّلة وحالة ملف الفني. يدعم التطبيق
اختيار صور JPEG أو PNG حتى ١ ميغابايت ومعاينتها وحذفها وفق الصلاحيات.
تظهر قائمة المراجعة لحساب مراجع المنصة عند توفر وثائق قيد المراجعة.

```sh
flutter pub get --enforce-lockfile
flutter analyze
flutter test
flutter build web
flutter build apk --debug
flutter test integration_test/startup_test.dart -d ANDROID_DEVICE_ID
```

اختبار Android الأخير يحتاج جهازًا أو محاكيًا متصلًا. اختبارات الواجهة المحلية
تفحص RTL وتسميات عناصر الوصول وإدخال العنوان والمبلغ وتبديل المؤسسة.
