# Methods called from the web page through window.DropNative
-keepclassmembers class app.drop.tv.MainActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
