# تطبيق أندرويد — نظام إدارة الأورنيك

غلاف أندرويد أصلي (Java) يلفّ بناء الويب الموجود في `dist/` داخل التطبيق نفسه، فلا يحتاج
إنترنت ولا أي خادم. قاعدة البيانات PostgreSQL المدمجة (PGlite) تعمل داخل WebView،
والبيانات تُحفظ على الجهاز في IndexedDB.

## كيف يعمل

| الطبقة | التفصيل |
| --- | --- |
| أصل الصفحة | `https://appassets.androidplatform.net/assets/www/index.html` عبر `WebViewAssetLoader` (لا `file://`)، لذلك يعمل IndexedDB والمسارات النسبية و`manifest` كما في الويب |
| ملفات الواجهة | منسوخة داخل `app/src/main/assets/www` (من `dist/` بعد `npm run build`) |
| قاعدة البيانات | PGlite: `pglite-*.wasm` + `pglite-*.data` تُقرأ من داخل الحزمة بنوع MIME صحيح (`application/wasm`)، وتُخزَّن غير مضغوطة (`noCompress`) |
| الشبكة | لا طلبات خارجية: `shouldInterceptRequest` يرفض أي طلب ليس من ملفات التطبيق بـ 403 |
| شاشة التشغيل | شاشة عربية داكنة بشعار السجن تبقى حتى تنادي الواجهة `OrnikNative.notifyReady()` بعد جهوزية القاعدة (ومهلة أمان 45 ثانية) |
| زر الرجوع | يعود داخل التطبيق عبر تاريخ الـ WebView، ويغلق التطبيق فقط عند الوصول إلى أول شاشة |
| التصدير | PDF / JPG / Excel تُرسل إلى الجسر `OrnikNative.saveFile(base64, name, mime)` فتُحفظ في `التنزيلات/Ornik` عبر MediaStore، بلا أي منتقي ملفات |
| الأيقونة | أيقونة تكيفية (adaptive) بشعار السجن في كل الكثافات + نسخ PNG قديمة |
| الاسم | نظام إدارة الأورنيك |

## البناء

```bash
# من جذر المستودع: يبني الواجهة ثم ينسخها إلى أصول الأندرويد
npm ci
npm run build          # نسخة التطبيق: قاعدة بيانات فارغة
npm run android:sync

# ثم
cd android
./gradlew assembleRelease
# الناتج: app/build/outputs/apk/release/app-release.apk
```

المتطلبات: JDK 17، Android SDK مع `platforms;android-35` و`build-tools;35.0.0`.
`compileSdk 35`، `minSdk 29` (أندرويد 10)، `targetSdk 34`.

## GitHub Actions

`.github/workflows/android.yml` يبني الـ APK عند كل دفع إلى `main`، ويرفع
`ornik-admin-apk` كـ artifact. لا يحتاج أي أسرار: ملفات الواجهة مضمّنة في المستودع
داخل `android/app/src/main/assets/www`، فالبناء يعتمد على Gradle و Android SDK فقط.

## التوقيع

البناء الحالي يوقّع نسخة الإصدار بمفتاح التصحيح (debug) ليعمل التحميل المباشر
(sideload) بلا إعدادات. قبل النشر على أي متجر، أنشئ مفتاح إصدار خاصاً:

```bash
keytool -genkeypair -v -keystore ornik-release.jks -alias ornik -keyalg RSA -keysize 2048 -validity 10000
```

ثم أضف `signingConfigs.release` في `app/build.gradle` واستخدمه في `buildTypes.release`.
احتفظ بالمفتاح: بدونه لا يمكن تحديث التطبيق المثبَّت فوق نفسه.

## الاختبارات

```bash
# يتحقق أن الحزمة المبنية تعمل من داخل الـ APK: يفكّ assets/www من ملف APK،
# يقدّمها بنفس خريطة MIME، ويفتحها في Chromium مع جسر مزيّف
node scripts/apk-assets-test.mjs
```

## ما لم يُختبر على جهاز حقيقي

لم يتوفر جهاز أو محاكي أندرويد هنا، لذلك:

- شاشة التشغيل وزر الرجوع والأيقونة على الشاشة الرئيسية لم تُعاين على جهاز.
- الجسر `saveFile` اختُبر بجسر مزيّف في المتصفح، لا مع MediaStore على جهاز.
- العمل جُرّب في Chromium (نفس محرّك WebView) على نفس ملفات الحزمة.

## ملاحظة عن جذر assets (خطأ الإصدار 1.0.0)

الإصدار الأول أظهر صفحة خطأ WebView على الجهاز:
`net::ERR_HTTP_RESPONSE_CODE_FAILURE` على `https://appassets.androidplatform.net/assets/www/index.html`.
السبب: جذر `AssetManager` هو مجلد `app/src/main/assets` نفسه، بينما كان المعالج
يفتح `assets/www/index.html` (بالبادئة `assets/`) فيفشل البحث ويعيد 404.
اختبار المتصفح السابق لم يكشفه لأنه كان يقدّم الملفات من قرص فيه مجلد `assets/` فعلاً.

الإصلاح:

- `AssetPaths.toAssetKey()` يحوّل مسار URL إلى مفتاح صحيح: `/assets/www/index.html` ← `www/index.html`،
  ويرفض `..`، ويعامل المسار بلا امتداد كمجلد.
- المعالج مسجّل على البادئة `/assets/` ويستخدم `AssetPaths` و`AssetMime` (كلاهما بلا اعتماد على الأندرويد).
- `android/tools/AssetPathsCheck.java` اختبار JVM حقيقي يشغّل نفس الكود، ويتحقق من المسار الظاهر في شاشة الخطأ،
  ومن أن كل ملف في `assets/` يعود إلى نفسه، ويكتب خريطة URL → مفتاح يستخدمها مختبِر الحزمة.
- أي فشل في صفحة HTML يعرض `assets/fallback/error.html` (عربية، بزر إعادة محاولة) بحالة 200،
  بدل صفحة خطأ المتصفح، مع `onReceivedError` و`onReceivedHttpError` كخط دفاع ثانٍ.

تشغيل الاختبار:

```bash
javac -encoding UTF-8 -d /tmp/assetcheck \
  android/app/src/main/java/com/ornik/admin/AssetPaths.java \
  android/app/src/main/java/com/ornik/admin/AssetMime.java \
  android/tools/AssetPathsCheck.java
java -cp /tmp/assetcheck AssetPathsCheck android/app/src/main/assets /tmp/asset-map.json
```

وهو أيضًا خطوة في `.github/workflows/android.yml` قبل بناء الـ APK.
