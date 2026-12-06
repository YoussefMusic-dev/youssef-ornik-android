package com.ornik.admin;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ContentValues;
import android.content.res.AssetManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * غلاف أندرويد لواجهة نظام إدارة الأورنيك.
 *
 * ملفات الواجهة (مجلد dist بعد البناء) مضمّنة داخل assets/www وتُقدَّم عبر
 * WebViewAssetLoader على الأصل https://appassets.androidplatform.net — أي أنها
 * تُقرأ من داخل الحزمة، لا من الشبكة، مع أنواع MIME صحيحة (وأهمها application/wasm
 * حتى تعمل قاعدة بيانات PostgreSQL المدمجة PGlite داخل الـ WebView).
 */
public class MainActivity extends Activity {

    private static final String DOMAIN = "appassets.androidplatform.net";
    private static final String ORIGIN = "https://" + DOMAIN;
    private static final String START_URL = ORIGIN + "/assets/www/index.html";

    private WebView webView;
    private View splash;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        splash = findViewById(R.id.splash);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setTextZoom(100);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        webView.setBackgroundColor(0xFF0F1115);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        final AssetManager assets = getAssets();
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(DOMAIN)
                .addPathHandler("/assets/www/", new AssetPathHandler(assets))
                .build();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (url != null && "https".equals(url.getScheme()) && DOMAIN.equals(url.getHost())) {
                    WebResourceResponse response = loader.shouldInterceptRequest(url);
                    if (response != null) return response;
                }
                // لا اتصال بأي جهة خارجية: كل ما ليس من ملفات التطبيق يُرفض.
                return forbidden();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                return url == null || !DOMAIN.equals(url.getHost());
            }
        });

        webView.addJavascriptInterface(new Bridge(), "OrnikNative");
        webView.loadUrl(START_URL);

        // شبكة أمان: إن لم يصل إشعار الجهوزية من الواجهة، تُرفع شاشة التشغيل بعد 45 ثانية.
        webView.postDelayed(this::hideSplash, 45000);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        super.onBackPressed();
    }

    private void hideSplash() {
        runOnUiThread(() -> {
            if (splash != null && splash.getVisibility() == View.VISIBLE) {
                splash.animate().alpha(0f).setDuration(220).withEndAction(() -> splash.setVisibility(View.GONE)).start();
            }
        });
    }

    private static WebResourceResponse forbidden() {
        return new WebResourceResponse(
                "text/plain", "utf-8", 403, "Forbidden",
                new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
    }

    /** يقدّم ملفات assets/www مع نوع MIME صحيح لكل امتداد. */
    private static class AssetPathHandler implements WebViewAssetLoader.PathHandler {
        private final AssetManager assets;

        AssetPathHandler(AssetManager assets) {
            this.assets = assets;
        }

        @Override
        public WebResourceResponse handle(String path) {
            String relative = path.startsWith("/") ? path.substring(1) : path;
            if (relative.isEmpty() || relative.endsWith("/")) {
                relative = relative + "index.html";
            }
            try {
                InputStream stream = assets.open(relative);
                String mime = mimeOf(relative);
                Map<String, String> headers = new HashMap<>();
                headers.put("Cache-Control", "no-cache");
                return new WebResourceResponse(mime, isText(mime) ? "utf-8" : null, 200, "OK", headers, stream);
            } catch (IOException e) {
                return new WebResourceResponse(
                        "text/plain", "utf-8", 404, "Not Found",
                        new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
            }
        }

        private static boolean isText(String mime) {
            return mime.startsWith("text/") || mime.endsWith("json") || mime.endsWith("javascript")
                    || mime.endsWith("xml") || mime.endsWith("svg+xml");
        }

        private static String mimeOf(String path) {
            String p = path.toLowerCase();
            if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
            if (p.endsWith(".js") || p.endsWith(".mjs")) return "text/javascript";
            if (p.endsWith(".css")) return "text/css";
            if (p.endsWith(".json")) return "application/json";
            if (p.endsWith(".webmanifest")) return "application/manifest+json";
            if (p.endsWith(".wasm")) return "application/wasm";
            if (p.endsWith(".data")) return "application/octet-stream";
            if (p.endsWith(".png")) return "image/png";
            if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
            if (p.endsWith(".svg")) return "image/svg+xml";
            if (p.endsWith(".ttf")) return "font/ttf";
            if (p.endsWith(".woff")) return "font/woff";
            if (p.endsWith(".woff2")) return "font/woff2";
            if (p.endsWith(".ico")) return "image/x-icon";
            if (p.endsWith(".txt")) return "text/plain";
            return "application/octet-stream";
        }
    }

    /** الجسر بين الواجهة والأندرويد: إشعار الجهوزية وحفظ ملفات التصدير. */
    private class Bridge {

        @JavascriptInterface
        public void notifyReady() {
            hideSplash();
        }

        @JavascriptInterface
        public String platform() {
            return "android";
        }

        @JavascriptInterface
        public String saveFile(String base64, String filename, String mime) {
            try {
                byte[] data = Base64.decode(base64, Base64.DEFAULT);
                String safeName = sanitize(filename);
                String type = (mime == null || mime.isEmpty()) ? "application/octet-stream" : mime;

                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, type);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Ornik");

                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) return "{\"ok\":false,\"error\":\"تعذر إنشاء الملف في مجلد التنزيلات\"}";

                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) return "{\"ok\":false,\"error\":\"تعذر الكتابة في الملف\"}";
                    out.write(data);
                    out.flush();
                }

                runOnUiThread(() -> Toast
                        .makeText(MainActivity.this, "تم الحفظ في التنزيلات/Ornik: " + safeName, Toast.LENGTH_LONG)
                        .show());
                return "{\"ok\":true,\"path\":\"" + safeName + "\"}";
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                return "{\"ok\":false,\"error\":\"" + message.replace("\"", "'") + "\"}";
            }
        }

        private String sanitize(String name) {
            if (name == null || name.trim().isEmpty()) return "ornik-export";
            String cleaned = name.replaceAll("[\\\\/:*?\"<>|]", "-").trim();
            return cleaned.isEmpty() ? "ornik-export" : cleaned;
        }
    }
}
