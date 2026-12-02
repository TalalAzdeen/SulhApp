# SulhApp

## منصة الخدمات الميدانية

- [تشغيل Backend وPostgreSQL](backend/README.md)
- [تشغيل Flutter واختبارات الواجهة](flutter_app/README.md)
- [أدلة التحقق من الدفعة الأولى](docs/ontolink/implementation-batch-01-evidence.txt)

دليل APK أدناه يخص تطبيق Android الأصلي الموجود في `app/`. مشروع Flutter
له مسار بناء مستقل داخل `flutter_app/`.

## إنشاء ملف APK

لا يوجد في المستودع حاليًا ملف APK منشور للتنزيل. يمكنك بناء نسخة تجريبية وتثبيتها على جهاز Android باتباع الخطوات أدناه.

### المتطلبات

- Android Studio بإصدار حديث، مع Android SDK الذي يطلبه المشروع.
- Java/JDK متوافق مع Gradle المستخدم في المشروع. إعدادات مصدر Kotlin/Java في التطبيق تستهدف Java 11.
- اتصال بالإنترنت عند أول مزامنة، لأن Gradle سيحمّل الإضافات والمكتبات المطلوبة.

### بناء APK باستخدام Android Studio

1. نزّل المشروع أو استنسخه من GitHub، ثم افتح مجلد المشروع الذي يحتوي على `settings.gradle.kts` في Android Studio.
2. انتظر انتهاء **Gradle Sync**. إذا طلب Android Studio تثبيت Android SDK أو مكونات إضافية، وافق على تثبيتها.
3. من القائمة اختر **Build → Build Bundle(s) / APK(s) → Build APK(s)**. قد تختلف صياغة القائمة قليلًا بين إصدارات Android Studio.
4. انتظر ظهور إشعار اكتمال البناء، ثم اضغط **Locate** في الإشعار لفتح مكان الملف.
5. غالبًا سيكون APK التجريبي في:

   `app/build/outputs/apk/debug/app-debug.apk`

هذه نسخة **Debug** مناسبة للتجربة والتثبيت المباشر. انقل الملف إلى الهاتف وافتحه لتثبيته. قد يطلب Android السماح بتثبيت التطبيقات من هذا المصدر؛ فعّل الإذن لهذا التطبيق فقط عند الحاجة.

### البناء من سطر الأوامر

إذا كان المشروع يتضمن Gradle Wrapper (`gradlew` على Linux/macOS أو `gradlew.bat` على Windows)، افتح الطرفية في مجلد المشروع ونفّذ:

```bash
# Linux أو macOS
./gradlew assembleDebug

# Windows
 gradlew.bat assembleDebug
```

بعد نجاح الأمر، تحقّق من وجود الملف في `app/build/outputs/apk/debug/app-debug.apk`. إذا لم يتضمن المستودع ملفات Gradle Wrapper، فاستخدم Android Studio أو أضف Wrapper متوافقًا مع إصدار Gradle للمشروع قبل تنفيذ الأمر.

### إصدار Release

إنشاء نسخة Release موقّعة يختلف عن نسخة Debug. إعدادات التطبيق تتطلب مفتاح توقيع (keystore) وبيانات اعتماد؛ لذلك لا تشارك ملف المفتاح أو كلمات مروره ولا تضعها في GitHub أو داخل ملفات المشروع. جهّز keystore خاصًا بالتوزيع، واضبط المتغيرات السرية `KEYSTORE_PATH` و`STORE_PASSWORD` و`KEY_PASSWORD` في بيئة البناء، مع استخدام الاسم المستعار `upload` كما هو محدد في إعدادات التطبيق. بعد ذلك يمكن بناء النسخة من Android Studio عبر **Build → Generate Signed Bundle / APK… → APK**، أو باستخدام Gradle task مناسبة بعد إعداد التوقيع.

لا تستخدم مفاتيح Debug للتوزيع العام، ولا يمكن تثبيت تحديث موقّع بمفتاح مختلف فوق التطبيق المثبت؛ يلزم أن تستخدم الإصدارات اللاحقة مفتاح التوقيع نفسه.

### معلومات التوافق

- الحد الأدنى المحدد في إعدادات التطبيق هو Android 7.0 (API 24).
- قد يحتاج البناء إلى تنزيل SDK والمنصات والمكتبات التي يحددها المشروع.
- إذا فشل البناء، راجع رسالة **Build Output** في Android Studio أولًا، وتأكد من اكتمال مزامنة Gradle وتثبيت SDK المطلوب.

> هذا الدليل يشرح بناء APK محليًا؛ لا ينشئ إصدارًا منشورًا أو رابط تنزيل تلقائيًا على GitHub. لنشر APK للمستخدمين، يلزم إعداد إصدار GitHub Release أو سير عمل GitHub Actions يرفق الملف الناتج.
