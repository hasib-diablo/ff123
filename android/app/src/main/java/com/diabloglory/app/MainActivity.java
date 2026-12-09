package com.diabloglory.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String PREFS = "diablo_glory";
    private static final String URL_KEY = "backend_url";
    private static final String DEFAULT_URL = "http://127.0.0.1:20000/";
    private static final int FILE_CHOOSER_REQUEST = 4102;
    private WebView webView;
    private TextView serverLabel;
    private ValueCallback<Uri[]> fileCallback;
    private String appOrigin;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(8, 6, 17));
        getWindow().setNavigationBarColor(android.graphics.Color.rgb(8, 6, 17));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(android.graphics.Color.rgb(8, 6, 17));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(16, 8, 12, 8);
        toolbar.setBackgroundColor(android.graphics.Color.rgb(17, 12, 31));

        TextView brand = new TextView(this);
        brand.setText("DIABLO GLORY");
        brand.setTextColor(android.graphics.Color.WHITE);
        brand.setTextSize(16);
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        toolbar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        Button serverButton = new Button(this);
        serverButton.setText("BACKEND");
        serverButton.setTextSize(11);
        serverButton.setOnClickListener(v -> showBackendDialog());
        toolbar.addView(serverButton, new LinearLayout.LayoutParams(-2, -2));
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));

        serverLabel = new TextView(this);
        serverLabel.setTextColor(android.graphics.Color.LTGRAY);
        serverLabel.setTextSize(11);
        serverLabel.setPadding(14, 5, 14, 5);
        root.addView(serverLabel, new LinearLayout.LayoutParams(-1, -2));

        webView = new WebView(this);
        webView.setBackgroundColor(android.graphics.Color.rgb(8, 6, 17));
        webView.setVerticalScrollBarEnabled(true);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        webView.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // Keep the home page vertically scrollable inside the Android app.
                view.evaluateJavascript("(function(){var s=document.getElementById('diablo-apk-scroll-fix');if(!s){s=document.createElement('style');s.id='diablo-apk-scroll-fix';document.head.appendChild(s);}s.textContent='html{overflow-y:auto!important;overscroll-behavior-y:auto!important;}body{overflow-y:auto!important;min-height:100vh!important;height:auto!important;-webkit-overflow-scrolling:touch!important;}';})();", null);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (sameOrigin(uri)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                catch (ActivityNotFoundException ignored) { }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try { startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST); }
                catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "No file picker found", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
            catch (ActivityNotFoundException e) { Toast.makeText(this, "Cannot open download", Toast.LENGTH_SHORT).show(); }
        });
        root.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        String saved = getPreferences(MODE_PRIVATE).getString(URL_KEY, DEFAULT_URL);
        loadBackend(saved);
        if (getPreferences(MODE_PRIVATE).getBoolean("first_run", true)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("first_run", false).apply();
            showBackendDialog();
        }
    }

    private boolean sameOrigin(Uri uri) {
        Uri base = Uri.parse(appOrigin == null ? DEFAULT_URL : appOrigin);
        return base.getScheme() != null && base.getScheme().equalsIgnoreCase(uri.getScheme())
            && base.getHost() != null && base.getHost().equalsIgnoreCase(uri.getHost())
            && base.getPort() == uri.getPort();
    }

    private void loadBackend(String raw) {
        String url = raw == null ? "" : raw.trim();
        if (url.isEmpty()) url = DEFAULT_URL;
        if (!url.matches("(?i)^https?://.+")) url = "http://" + url;
        if (!url.endsWith("/")) url += "/";
        Uri parsed = Uri.parse(url);
        if (parsed.getHost() == null) {
            Toast.makeText(this, "Invalid backend address", Toast.LENGTH_LONG).show();
            return;
        }
        appOrigin = url;
        getPreferences(MODE_PRIVATE).edit().putString(URL_KEY, url).apply();
        serverLabel.setText("SERVER  •  " + url);
        webView.loadUrl(url);
    }

    private void showBackendDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("http://127.0.0.1:20000/");
        input.setText(getPreferences(MODE_PRIVATE).getString(URL_KEY, DEFAULT_URL));
        new AlertDialog.Builder(this)
            .setTitle("Connect to DIABLO backend")
            .setMessage("Phone backend: http://127.0.0.1:20000/\nPC backend: http://YOUR-PC-LAN-IP:20000/\nOnline server: use your HTTPS URL")
            .setView(input)
            .setNegativeButton("Cancel", (d, w) -> { })
            .setPositiveButton("CONNECT", (d, w) -> loadBackend(input.getText().toString()))
            .show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && fileCallback != null) {
            Uri[] result = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) webView.saveState(outState);
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (webView != null) { webView.destroy(); webView = null; }
        super.onDestroy();
    }
}
