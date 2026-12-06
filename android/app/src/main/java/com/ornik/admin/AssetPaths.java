package com.ornik.admin;

/**
 * تحويل مسار URL إلى مفتاح داخل مجلد assets.
 *
 * مهم: جذر AssetManager في الأندرويد هو مجلد app/src/main/assets نفسه، وليس ما فوقه.
 * لذلك المسار https://appassets.androidplatform.net/assets/www/index.html
 * يقابله المفتاح www/index.html (بلا "assets/" في البداية).
 * هذا الصنف خالٍ من أي اعتماد على الأندرويد حتى يُختبر على JVM عادي.
 */
public final class AssetPaths {

    /** البادئة التي تُقدَّم عليها ملفات الواجهة. */
    public static final String WEB_PREFIX = "/assets/www/";

    /** البادئة التي يُسجَّل عليها المعالج: كل ما تحت مجلد assets. */
    public static final String ASSETS_PREFIX = "/assets/";

    private AssetPaths() {
    }

    /** يعيد مفتاح الأصل، أو null إذا كان المسار غير صالح. */
    public static String toAssetKey(String urlPath) {
        if (urlPath == null) return null;
        String path = urlPath;

        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        int fragment = path.indexOf('#');
        if (fragment >= 0) path = path.substring(0, fragment);
        if (path.isEmpty()) return null;

        if (!path.startsWith("/")) path = "/" + path;

        // "/assets" و "/assets/" تعني جذر مجلد assets
        if (path.equals("/assets") || path.equals("/assets/")) path = "/";

        // أزل بادئة "/assets/" مرة واحدة فقط (لا تتكرر)
        if (path.startsWith("/assets/")) {
            path = path.substring("/assets".length());
        }

        String key = path.startsWith("/") ? path.substring(1) : path;
        if (key.isEmpty() || key.endsWith("/")) {
            key = key + "index.html";
        } else {
            String last = key.substring(key.lastIndexOf('/') + 1);
            if (!last.contains(".")) key = key + "/index.html";
        }
        if (key.contains("..")) return null;
        return key;
    }

    /** هل هذا المسار هو صفحة التطبيق الرئيسية؟ */
    public static boolean isEntryPoint(String urlPath) {
        String key = toAssetKey(urlPath);
        return key != null && (key.equals("www/index.html") || key.equals("index.html"));
    }
}
