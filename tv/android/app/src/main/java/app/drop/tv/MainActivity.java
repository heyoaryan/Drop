package app.drop.tv;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.DownloadManager;
import android.app.UiModeManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Drop for Android TV / Google TV / Fire TV (also runs on phones & tablets).
 *
 * A full-screen WebView around the Drop website, plus the things a TV needs
 * that a plain browser tab doesn't give you:
 *   - shows up on the TV home screen (LEANBACK_LAUNCHER + banner)
 *   - remote Back key closes photo / leaves session / exits (asks the page first)
 *   - remote D-pad goes straight to the page (the page has its own focus system)
 *   - friendly offline screen that reconnects by itself
 *   - links to other sites open in the TV's browser if there is one
 *   - file downloads go to the system Downloads folder
 */
public class MainActivity extends Activity {

    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final String OFFLINE_PAGE = "file:///android_asset/offline.html";

    private WebView web;
    private View splash;
    private boolean tv;
    private boolean showingOffline;
    private long lastBackPress;
    private ValueCallback<Uri[]> fileCallback;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tv = detectTv();
        if (tv) goFullscreen();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF161616);

        try {
            web = new WebView(this);
        } catch (Throwable t) {
            // WebView missing/disabled/updating on this device
            TextView msg = new TextView(this);
            msg.setText(R.string.no_webview);
            msg.setTextColor(Color.WHITE);
            msg.setTextSize(22);
            msg.setGravity(Gravity.CENTER);
            msg.setPadding(64, 64, 64, 64);
            root.addView(msg, new FrameLayout.LayoutParams(-1, -1));
            setContentView(root);
            return;
        }

        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        splash = buildSplash();
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        setupWebView();

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(startUrl());
        }
        // Never leave the user staring at the splash on a slow TV network
        ui.postDelayed(new Runnable() { public void run() { hideSplash(); } }, 9000);
    }

    // ── Setup ───────────────────────────────────────────────────────────────

    private boolean detectTv() {
        try {
            UiModeManager m = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
            if (m != null && m.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION) return true;
        } catch (Throwable ignored) { }
        PackageManager pm = getPackageManager();
        return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                || pm.hasSystemFeature("amazon.hardware.fire_tv")
                || !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
    }

    private String startUrl() {
        String base = BuildConfig.APP_URL;
        String sep = base.contains("?") ? "&" : "?";
        return base + sep + "app=android" + (tv ? "&tv=1" : "");
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupWebView() {
        web.setBackgroundColor(0xFF161616);
        web.setFocusable(true);
        web.setFocusableInTouchMode(true);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);   // target=_blank comes through shouldOverrideUrlLoading
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setTextZoom(100);                   // TV "large font" settings must not break the layout
        s.setUserAgentString(s.getUserAgentString()
                + (tv ? " Android TV" : "") + " DropApp/" + BuildConfig.VERSION_NAME);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.addJavascriptInterface(new Bridge(), "DropNative");
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());
        web.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
                startDownload(url, URLUtil.guessFileName(url, cd, mime), mime);
            }
        });
        web.requestFocus();
    }

    private View buildSplash() {
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(0xFF161616);
        f.setClickable(true);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        int size = dp(tv ? 120 : 96);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER);
        f.addView(logo, lp);

        ProgressBar bar = new ProgressBar(this);
        bar.setIndeterminate(true);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER);
        bp.topMargin = size / 2 + dp(56);
        f.addView(bar, bp);
        return f;
    }

    private void hideSplash() {
        if (splash == null || splash.getVisibility() != View.VISIBLE) return;
        final View v = splash;
        v.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() {
            public void run() { v.setVisibility(View.GONE); }
        }).start();
        if (web != null) web.requestFocus();
    }

    private void goFullscreen() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ── Back key ────────────────────────────────────────────────────────────

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        // Some TV remotes send ESCAPE / BUTTON_B instead of BACK
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_B) {
            if (e.getAction() == KeyEvent.ACTION_UP) onBackPressed();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web == null || showingOffline) { finish(); return; }
        // Let the page close the photo / leave the session first
        web.evaluateJavascript(
                "(function(){try{return !!(window.__dropBack&&window.__dropBack())}catch(e){return false}})()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String handled) {
                        if ("true".equals(handled)) return;
                        long now = System.currentTimeMillis();
                        if (now - lastBackPress < 2000) {
                            finish();
                        } else {
                            lastBackPress = now;
                            Toast.makeText(MainActivity.this, R.string.press_back_again, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    // ── Lifecycle ───────────────────────────────────────────────────────────

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && tv) goFullscreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) { web.onResume(); web.resumeTimers(); }
    }

    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null && !showingOffline) web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (web != null) {
            ViewGroup p = (ViewGroup) web.getParent();
            if (p != null) p.removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    // ── Files ───────────────────────────────────────────────────────────────

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (fileCallback != null) {
                fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
                fileCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void startDownload(String url, String name, String mime) {
        if (url == null || !(url.startsWith("http://") || url.startsWith("https://"))) {
            toast(R.string.download_failed);
            return;
        }
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            if (mime != null && mime.length() > 0) r.setMimeType(mime);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            dm.enqueue(r);
            toast(R.string.downloading);
        } catch (Throwable t) {
            openExternal(url);
        }
    }

    // ── Links ───────────────────────────────────────────────────────────────

    private boolean isAppPage(Uri u) {
        Uri app = Uri.parse(BuildConfig.APP_URL);
        return u.getHost() != null && u.getHost().equalsIgnoreCase(app.getHost())
                && ("https".equals(u.getScheme()) || "http".equals(u.getScheme()));
    }

    /** @return true if we handled it (the WebView must NOT load it). */
    private boolean handleUrl(String url) {
        if (url == null) return true;
        if (url.startsWith(OFFLINE_PAGE)) return false;
        Uri u = Uri.parse(url);
        if (isAppPage(u)) return false;
        openExternal(url);
        return true;
    }

    private void openExternal(String url) {
        try {
            Intent i;
            if (url.startsWith("intent:")) {
                i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                i.setComponent(null);   // a web page must not pick which app component runs
                i.setSelector(null);
            } else {
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            }
            i.addCategory(Intent.CATEGORY_BROWSABLE);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast(R.string.no_app_for_link);
        } catch (Throwable t) {
            toast(R.string.no_app_for_link);
        }
    }

    private void showOffline() {
        if (web == null || showingOffline) return;
        showingOffline = true;
        web.stopLoading();
        web.loadUrl(OFFLINE_PAGE);
        hideSplash();
    }

    private void retry() {
        if (web == null) return;
        showingOffline = false;
        web.clearHistory();
        web.loadUrl(startUrl());
    }

    private void toast(int res) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show();
    }

    // ── WebView callbacks ───────────────────────────────────────────────────

    private class Client extends WebViewClient {
        @Override
        @SuppressWarnings("deprecation")
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return handleUrl(url);
        }

        @Override
        @android.annotation.TargetApi(24)
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
            return handleUrl(req.getUrl().toString());
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (url != null && !url.startsWith(OFFLINE_PAGE)) CookieManager.getInstance().flush();
            hideSplash();
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onReceivedError(WebView view, int code, String desc, String failingUrl) {
            // Pre-Marshmallow: only called for the main page
            if (Build.VERSION.SDK_INT < 23) showOffline();
        }

        @Override
        @android.annotation.TargetApi(23)
        public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
            if (req.isForMainFrame()) showOffline();
        }

        @Override
        @android.annotation.TargetApi(26)
        public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
            // WebView crashed (low-memory TV): rebuild instead of taking the app down
            recreate();
            return true;
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int progress) {
            if (progress >= 85) hideSplash();
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (fileCallback != null) fileCallback.onReceiveValue(null);
            fileCallback = callback;
            try {
                Intent i = params.createIntent();
                i.addCategory(Intent.CATEGORY_OPENABLE);
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                startActivityForResult(Intent.createChooser(i, getString(R.string.choose_file)), FILE_CHOOSER_REQUEST);
                return true;
            } catch (Throwable t) {
                fileCallback = null;
                toast(R.string.no_file_picker);
                return false;
            }
        }
    }

    /** Exposed to the page as window.DropNative */
    private class Bridge {
        @JavascriptInterface
        public void download(final String url, final String name) {
            ui.post(new Runnable() { public void run() { startDownload(url, name, null); } });
        }

        @JavascriptInterface
        public void retry() {
            ui.post(new Runnable() { public void run() { MainActivity.this.retry(); } });
        }

        @JavascriptInterface
        public boolean isTv() {
            return tv;
        }

        @JavascriptInterface
        public void exit() {
            ui.post(new Runnable() { public void run() { finish(); } });
        }
    }
}
