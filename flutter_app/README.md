# الخدمات الميدانية

تطبيق Flutter مستقل داخل `flutter_app`. يستخدم Flutter 3.50.1 وDart 3.14.
واجهات العميل والفني والمؤسسة تعمل ببيانات معاينة اصطناعية.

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
