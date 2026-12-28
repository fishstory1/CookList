# Keep JavascriptInterface methods for WebView blob download & share bridge
-keepattributes JavascriptInterface
-keepclassmembers class com.lighttodo.app.MainActivity$AndroidExportBridge {
    @android.webkit.JavascriptInterface <methods>;
}
