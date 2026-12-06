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
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * غلاف أندرويد لواجهة نظام إدارة الأورنيك.
 *
 * ملفات الواجهة (مجلد dist بعد البناء) مضمّنة داخل assets/www وتُقدَّم عبر
 * WebViewAssetLoader على الأصل https://appassets.androidplatform.net.
 *
 * جذر AssetManager هو مجلد assets نفسه، لذلك المسار
 * /assets/www/index.html يقابله المفتاح www/index.html — وهذا التحويل في
 * AssetPaths ومُختبر على JVM في android/tools/AssetPathsCheck.java.
 */
public class MainActivity extends Activity {

    private static final String DOMAIN = "appassets.androidplatform.net";
    private static final String ORIGIN = "https://" + DOMAIN;
    private static final String START_URL = ORIGIN + "/assets/www/index.html";
    private static final String ERROR_PAGE = "fallback/error.html";

    private WebView webView;
    private View splash;
    private AssetManager assets;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        splash = findViewById(R.id.splash);
        assets = getAssets();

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

        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(DOMAIN)
                .addPathHandler(AssetPaths.ASSETS_PREFIX, new WebAssetHandler(assets))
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
                return blocked();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                return url == null || !DOMAIN.equals(url.getHost());
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    showErrorPage(view);
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request != null && request.isForMainFrame()) {
                    showErrorPage(view);
                }
            }
        });

        webView.addJavascriptInterface(new Bridge(), "OrnikNative");
        webView.loadUrl(START_URL);

        // شبكة أمان: إن لم يصل إشعار الجهوزية من الواجهة، تُرفع شاشة التشغيل بعد 45 ثانية.
        webView.postDelayed(this::hideSplash, 45000);
    }

    /** شاشة خطأ عربية داخل التطبيق بدل صفحة خطأ المتصفح. */
    private void showErrorPage(WebView view) {
        try {
            view.loadUrl(ORIGIN + "/assets/fallback/error.html");
        } catch (Exception e) {
            view.loadDataWithBaseURL(null, inlineErrorHtml(), "text/html", "utf-8", null);
        }
    }

    private static String inlineErrorHtml() {
        return "<!doctype html><html lang='ar' dir='rtl'><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<body style='margin:0;background:#0f1115;color:#fff;font-family:sans-serif;display:flex;"
                + "min-height:100vh;align-items:center;justify-content:center;text-align:center;padding:24px'>"
                + "<div><h1 style='font-size:18px'>تعذر فتح التطبيق</h1>"
                + "<p style='color:#94a3b8;font-size:14px'>حدث خطأ في تحميل ملفات التطبيق من داخل الجهاز.</p>"
                + "<button onclick='location.replace(\"" + START_URL + "\")' style='margin-top:16px;padding:12px 20px;"
                + "border:0;border-radius:10px;background:#2f6fed;color:#fff;font-size:14px'>إعادة المحاولة</button>"
                + "</div></body></html>";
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

    private static WebResourceResponse blocked() {
        return new WebResourceResponse(
                "text/plain", "utf-8", 403, "Forbidden",
                new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
    }

    private static WebResourceResponse empty(int status, String reason) {
        return new WebResourceResponse(
                "text/plain", "utf-8", status, reason,
                new HashMap<String, String>(), new ByteArrayInputStream(new byte[0]));
    }

    /**
     * يقدّم ملفات الحزمة. لا يعيد 4xx أبداً لصفحات HTML: أي فشل في صفحة يتحول
     * إلى شاشة الخطأ العربية حتى لا يظهر للمستخدم خطأ المتصفح.
     */
    private static class WebAssetHandler implements WebViewAssetLoader.PathHandler {
        private final AssetManager assets;

        WebAssetHandler(AssetManager assets) {
            this.assets = assets;
        }

        @Override
        public WebResourceResponse handle(String path) {
            String key = AssetPaths.toAssetKey(path);
            if (key == null) {
                return AssetPaths.isEntryPoint(path) ? errorPage() : empty(404, "Not Found");
            }
            try {
                InputStream stream = assets.open(key);
                String mime = AssetMime.forPath(key);
                Map<String, String> headers = new HashMap<>();
                headers.put("Cache-Control", "no-cache");
                return new WebResourceResponse(mime, AssetMime.isText(mime) ? "utf-8" : null, 200, "OK", headers, stream);
            } catch (IOException e) {
                if (key.endsWith(".html")) {
                    return errorPage();
                }
                return empty(404, "Not Found");
            }
        }

        /** صفحة الخطأ العربية من داخل الحزمة، بحالة 200 حتى تُعرض بدل صفحة المتصفح. */
        private WebResourceResponse errorPage() {
            try {
                InputStream stream = assets.open(ERROR_PAGE);
                Map<String, String> headers = new HashMap<>();
                headers.put("Cache-Control", "no-cache");
                return new WebResourceResponse("text/html", "utf-8", 200, "OK", headers, stream);
            } catch (IOException e) {
                byte[] body = inlineErrorHtml().getBytes(StandardCharsets.UTF_8);
                return new WebResourceResponse("text/html", "utf-8", 200, "OK",
                        new HashMap<String, String>(), new ByteArrayInputStream(body));
            }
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
