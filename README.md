# نظام إدارة الأورنيك الإداري

Administrative Ornik Management System

تطبيق أندرويد عربي (من اليمين إلى اليسار) لتسجيل وإدارة سجلات الأورنيك الإداري، ويعمل بدون إنترنت.
An Arabic right-to-left Android app for recording and managing administrative Ornik records. It works fully offline.

## التثبيت

Installation

1. افتح صفحة الإصدارات: https://github.com/YoussefMusic-dev/youssef-ornik-android/releases

   Open the releases page: https://github.com/YoussefMusic-dev/youssef-ornik-android/releases

2. نزّل ملف APK وثبّته على الجهاز.

   Download the APK and install it on the device.

3. اسمح بالتثبيت من مصادر غير معروفة إذا طلب الجهاز ذلك.

   Allow installation from unknown sources if the device asks for it.

## المحتويات

What is inside

- مشروع أندرويد كامل داخل مجلد `android/`.

  The full Android project is in `android/`.

- نسخة الويب المضمّنة داخل `android/app/src/main/assets/www`.

  The bundled web build is in `android/app/src/main/assets/www`.

- سير عمل GitHub Actions الذي يبني ملف APK للإصدار، داخل `.github/workflows/android.yml`.

  The GitHub Actions workflow that builds the release APK is in `.github/workflows/android.yml`.

## ملاحظات

Notes

- تُحفظ البيانات محليًا على الجهاز في قاعدة بيانات Postgres تعمل داخل التطبيق، ولا تُزامَن مع أي مكان آخر.

  Data is stored locally on the device in a Postgres database that runs inside the app. It is not synced anywhere.

- ملف APK في صفحة الإصدارات موقّع بمفتاح تصحيح (debug)، ولذلك يحتاج النشر في المتجر إلى مفتاح توقيع خاص.

  The release APK is signed with a debug key, so a store release would need a signing keystore of your own.
