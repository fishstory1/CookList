package com.lighttodo.app;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowInsetsControllerCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private static final String START_URL = "file:///android_asset/www/index.html";
    private static final long DOUBLE_BACK_MS = 2000L;

    private static final String BLOB_HOOK_JS =
            "(function(){"
            + "if(window.__ltodoBlobHooked)return;"
            + "window.__ltodoBlobHooked=true;"
            + "var origClick=HTMLAnchorElement.prototype.click;"
            + "HTMLAnchorElement.prototype.click=function(){"
            + "var href=this.getAttribute('href')||'';"
            + "var name=this.getAttribute('download')||'lighttodo-export.txt';"
            + "if(window.AndroidExport&&href.indexOf('blob:')===0){"
            + "fetch(href).then(function(r){return r.blob();}).then(function(b){"
            + "var fr=new FileReader();"
            + "fr.onloadend=function(){"
            + "var res=String(fr.result||'');"
            + "var idx=res.indexOf(',');"
            + "var b64=idx>=0?res.slice(idx+1):res;"
            + "window.AndroidExport.saveBlob(name,b.type||'application/octet-stream',b64);"
            + "};"
            + "fr.readAsDataURL(b);"
            + "}).catch(function(){origClick.call(this);}.bind(this));"
            + "return;"
            + "}"
            + "if(window.AndroidExport&&href.indexOf('data:')===0){"
            + "var comma=href.indexOf(',');"
            + "if(comma>=0){"
            + "var meta=href.slice(5,comma);"
            + "var payload=href.slice(comma+1);"
            + "var mime=meta.split(';')[0]||'application/octet-stream';"
            + "if(meta.indexOf(';base64')>=0){"
            + "window.AndroidExport.saveBlob(name,mime,payload);"
            + "}else{"
            + "window.AndroidExport.saveText(name,mime,decodeURIComponent(payload));"
            + "}"
            + "return;"
            + "}"
            + "}"
            + "return origClick.call(this);"
            + "};"
            + "})();";

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private long lastBackAt = 0L;

    private final ActivityResultLauncher<Intent> fileChooserLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (filePathCallback == null) {
                    return;
                }
                Uri[] results = null;
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Intent data = result.getData();
                    if (data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                        int count = data.getClipData().getItemCount();
                        results = new Uri[count];
                        for (int i = 0; i < count; i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    } else if (data.getData() != null) {
                        results = new Uri[]{data.getData()};
                    }
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            });

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applySystemBars();

        webView = new WebView(this);
        webView.setBackgroundColor(isNightMode() ? Color.parseColor("#0f172a") : Color.parseColor("#eef2f4"));
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }

        webView.addJavascriptInterface(new AndroidExportBridge(), "AndroidExport");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(BLOB_HOOK_JS, null);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if ("file".equals(scheme) || "about".equals(scheme) || "data".equals(scheme) || "blob".equals(scheme)) {
                    return false;
                }
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                        startActivity(intent);
                        return true;
                    } catch (ActivityNotFoundException ignored) {
                        return false;
                    }
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage cm) {
                if (cm != null) {
                    Log.d("LightTodoJS", cm.messageLevel() + " [" + cm.sourceId() + ":" + cm.lineNumber() + "] " + cm.message());
                }
                return super.onConsoleMessage(cm);
            }
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                    filePathCallback = null;
                }
                filePathCallback = callback;

                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                        "application/json",
                        "application/octet-stream",
                        "text/plain",
                        "text/csv",
                        "text/markdown",
                        "*/*"
                });
                try {
                    fileChooserLauncher.launch(Intent.createChooser(intent, "选择轻量待办备份文件"));
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "未找到可用的文件管理器", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        webView.setDownloadListener((DownloadListener) (url, userAgent, contentDisposition, mimeType, contentLength) -> {
            if (url != null && url.startsWith("http")) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(intent);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "无法打开下载链接", Toast.LENGTH_SHORT).show();
                }
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView != null && webView.canGoBack()) {
                    webView.goBack();
                    return;
                }
                long now = SystemClock.elapsedRealtime();
                if (now - lastBackAt < DOUBLE_BACK_MS) {
                    finish();
                } else {
                    lastBackAt = now;
                    Toast.makeText(MainActivity.this, "再按一次返回键退出轻量待办", Toast.LENGTH_SHORT).show();
                }
            }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(START_URL);
        }
    }

    private boolean isNightMode() {
        int mask = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applySystemBars() {
        Window window = getWindow();
        boolean night = isNightMode();
        int bgColor = night ? Color.parseColor("#0f172a") : Color.parseColor("#eef2f4");
        window.setStatusBarColor(bgColor);
        window.setNavigationBarColor(bgColor);
        View decor = window.getDecorView();
        WindowInsetsControllerCompat controller = new WindowInsetsControllerCompat(window, decor);
        controller.setAppearanceLightStatusBars(!night);
        controller.setAppearanceLightNavigationBars(!night);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private String sanitizeFileName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            name = "lighttodo-export.json";
        }
        name = name.replace('/', '_').replace('\\', '_');
        if (!name.matches("^[a-zA-Z0-9._\\u4e00-\\u9fa5 -]+$")) {
            name = "lighttodo-export.txt";
        }
        return name;
    }

    private String guessMime(String fileName, String fallbackMime) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".json")) {
            return "application/json";
        }
        if (lower.endsWith(".csv")) {
            return "text/csv";
        }
        if (lower.endsWith(".md")) {
            return "text/markdown";
        }
        if (lower.endsWith(".txt")) {
            return "text/plain";
        }
        if (fallbackMime != null && !fallbackMime.isEmpty()) {
            return fallbackMime;
        }
        return "application/octet-stream";
    }

    private void shareBytes(String rawName, String mimeType, byte[] bytes) {
        String safeName = sanitizeFileName(rawName);
        String finalMime = guessMime(safeName, mimeType);
        File exportDir = new File(getCacheDir(), "exports");
        if (!exportDir.exists() && !exportDir.mkdirs()) {
            Toast.makeText(this, "创建导出缓存目录失败", Toast.LENGTH_SHORT).show();
            return;
        }
        File outFile = new File(exportDir, safeName);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(bytes);
            fos.flush();
        } catch (IOException e) {
            Toast.makeText(this, "导出文件写入失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
            return;
        }

        Uri contentUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", outFile);
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType(finalMime);
        shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, safeName);
        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(shareIntent, "保存或分享：" + safeName));
    }

    public final class AndroidExportBridge {
        @JavascriptInterface
        public void saveBlob(String fileName, String mimeType, String base64Data) {
            if (base64Data == null || base64Data.isEmpty()) {
                return;
            }
            byte[] decoded;
            try {
                decoded = Base64.decode(base64Data, Base64.DEFAULT);
            } catch (IllegalArgumentException e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "导出数据解码失败", Toast.LENGTH_SHORT).show());
                return;
            }
            runOnUiThread(() -> shareBytes(fileName, mimeType, decoded));
        }

        @JavascriptInterface
        public void saveText(String fileName, String mimeType, String text) {
            if (text == null) {
                return;
            }
            byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
            runOnUiThread(() -> shareBytes(fileName, mimeType, bytes));
        }
    }
}
