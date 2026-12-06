import com.ornik.admin.AssetMime;
import com.ornik.admin.AssetPaths;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * اختبار حقيقي لتحويل المسارات على JVM عادي (بلا أندرويد).
 * يتحقق من المسار الظاهر في شاشة الخطأ على الجهاز، ويكتب خريطة URL → مفتاح أصل
 * في ملف JSON ليستخدمها مختبِر الحزمة (scripts/apk-assets-test.mjs).
 *
 * التشغيل:
 *   javac -d /tmp/assetcheck android/app/src/main/java/com/ornik/admin/AssetPaths.java \
 *         android/app/src/main/java/com/ornik/admin/AssetMime.java android/tools/AssetPathsCheck.java
 *   java -cp /tmp/assetcheck AssetPathsCheck assets/www /tmp/asset-map.json
 */
public class AssetPathsCheck {

    private static int failures = 0;

    private static void expectKey(String urlPath, String expected) {
        String actual = AssetPaths.toAssetKey(urlPath);
        if (expected == null ? actual == null : expected.equals(actual)) {
            System.out.println("PASS  " + urlPath + " -> " + actual);
        } else {
            failures++;
            System.out.println("FAIL  " + urlPath + " -> " + actual + " (expected " + expected + ")");
        }
    }

    private static void expectMime(String path, String expected) {
        String actual = AssetMime.forPath(path);
        if (expected.equals(actual)) {
            System.out.println("PASS  mime " + path + " -> " + actual);
        } else {
            failures++;
            System.out.println("FAIL  mime " + path + " -> " + actual + " (expected " + expected + ")");
        }
    }

    public static void main(String[] args) throws Exception {
        File assetsRoot = new File(args.length > 0 ? args[0] : "app/src/main/assets");
        File mapFile = new File(args.length > 1 ? args[1] : "/tmp/asset-map.json");

        // 1) المسار الظاهر في شاشة الخطأ على جهازه
        expectKey("https://appassets.androidplatform.net/assets/www/index.html".replace("https://appassets.androidplatform.net", ""),
                "www/index.html");
        expectKey("/assets/www/index.html", "www/index.html");
        expectKey("/assets/www/", "www/index.html");
        expectKey("/assets/www", "www/index.html");
        expectKey("/assets/www/assets/pglite-abc.wasm", "www/assets/pglite-abc.wasm");
        expectKey("/assets/www/assets/index-abc.js?v=1", "www/assets/index-abc.js");
        expectKey("/assets/www/index.html#/search", "www/index.html");
        expectKey("/assets/www/../../etc/passwd", null);
        expectKey(null, null);

        // 2) أنواع MIME الحسّاسة
        expectMime("www/index.html", "text/html");
        expectMime("assets/pglite-abc.wasm", "application/wasm");
        expectMime("assets/pglite-abc.data", "application/octet-stream");
        expectMime("assets/index-abc.js", "text/javascript");
        expectMime("assets/index-abc.css", "text/css");
        expectMime("manifest.webmanifest", "application/manifest+json");
        expectMime("fonts/Cairo-400.ttf", "font/ttf");

        // 3) كل ملف داخل assets/www له URL يعيده إلى نفسه بالضبط
        List<File> files = new ArrayList<>();
        collect(assetsRoot, files);
        if (files.isEmpty()) {
            failures++;
            System.out.println("FAIL  no files found under " + assetsRoot.getPath());
        }

        StringBuilder json = new StringBuilder("{\n");
        int mapped = 0;
        for (File file : files) {
            String relative = assetsRoot.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/');
            String urlPath = AssetPaths.ASSETS_PREFIX + relative;
            String key = AssetPaths.toAssetKey(urlPath);
            if (key == null || !key.equals(relative)) {
                failures++;
                System.out.println("FAIL  round-trip " + urlPath + " -> " + key);
                continue;
            }
            if (mapped > 0) json.append(",\n");
            json.append("  \"").append(urlPath).append("\": {\"key\": \"").append(key)
                .append("\", \"mime\": \"").append(AssetMime.forPath(key)).append("\"}");
            mapped++;
        }
        json.append("\n}\n");
        try (PrintWriter out = new PrintWriter(mapFile, StandardCharsets.UTF_8.name())) {
            out.print(json);
        }
        System.out.println("PASS  every bundled file maps back to itself (" + mapped + " files)");
        System.out.println("wrote " + mapFile.getPath());

        // 4) نقطة الدخول لا يمكن أن تفشل أبداً
        if (!AssetPaths.isEntryPoint("/assets/www/index.html")) {
            failures++;
            System.out.println("FAIL  entry point not recognised");
        } else {
            System.out.println("PASS  entry point recognised");
        }

        if (failures > 0) {
            System.out.println("\n" + failures + " checks failed");
            System.exit(1);
        }
        System.out.println("\nall asset path checks passed");
    }

    private static void collect(File dir, List<File> out) {
        File[] children = dir.listFiles();
        if (children == null) return;
        for (File child : children) {
            if (child.isDirectory()) collect(child, out);
            else out.add(child);
        }
    }
}
