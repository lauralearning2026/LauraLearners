package org.lauralearning.practice;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.window.OnBackInvokedDispatcher;

/** Shows LauraLearners inside the app. Nothing on the phone is exposed to the page. */
public class MainActivity extends Activity {
    private static final String HOST = "practice.lauralearning.org";
    private static final String HOME = "https://" + HOST + "/";
    private static final String OFFLINE = "file:///android_asset/offline.html";
    // Back leaves a practice set first; returns true if it did.
    private static final String LEAVE_SET =
            "(function(){var b=document.querySelector('[data-end-run]');if(b){b.click();return true}return false})()";

    private WebView web;
    private ProgressBar spinner;
    private boolean clearHistory;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.bar));
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bar));
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        spinner = new ProgressBar(this);
        root.addView(spinner, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        setContentView(root);

        // Android 15+ draws apps behind the system bars, so keep the page clear of them and of the keyboard.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            });
        }

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true); // progress for people practicing without a code
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setUserAgentString(s.getUserAgentString() + " LauraLearnersApp/2.0");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        web.setWebViewClient(new Client());

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }
        if (state == null || web.restoreState(state) == null) web.loadUrl(HOME);
    }

    private void goBack() {
        if (web.canGoBack()) { web.goBack(); return; }
        web.evaluateJavascript(LEAVE_SET, r -> { if (!"true".equals(r)) moveTaskToBack(true); });
    }

    // Older phones call this; newer ones use the callback registered in onCreate.
    @SuppressLint("GestureBackNavigation")
    @Override
    public void onBackPressed() { goBack(); }

    @Override
    protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }

    @Override
    protected void onPause() { super.onPause(); web.onPause(); CookieManager.getInstance().flush(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); }

    @Override
    protected void onDestroy() {
        ((FrameLayout) web.getParent()).removeView(web);
        web.destroy();
        super.onDestroy();
    }

    private class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
            Uri u = req.getUrl();
            String scheme = u.getScheme();
            if ("lauralearners".equals(scheme)) { clearHistory = true; v.loadUrl(HOME); return true; }
            if ("https".equals(scheme) && HOST.equals(u.getHost())) return false;
            // Email and other websites open in the phone's own apps.
            if ("https".equals(scheme) || "mailto".equals(scheme)) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException ignored) { }
            }
            return true;
        }

        @Override
        public void onPageStarted(WebView v, String url, Bitmap icon) { spinner.setVisibility(View.VISIBLE); }

        @Override
        public void onPageFinished(WebView v, String url) {
            spinner.setVisibility(View.GONE);
            if (clearHistory && url.startsWith(HOME)) { clearHistory = false; v.clearHistory(); }
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
            if (req.isForMainFrame()) v.loadUrl(OFFLINE);
        }

        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { recreate(); return true; }
    }
}
