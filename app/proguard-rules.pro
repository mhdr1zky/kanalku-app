# WebView memanggil Layar.call dari app.html dengan nama asli.
-keepattributes RuntimeVisibleAnnotations
-keepclassmembers class com.layaranak.tv.MainActivity$Bridge {
    @android.webkit.JavascriptInterface public <methods>;
}
