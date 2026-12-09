package com.diabloglory.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import android.webkit.JavascriptInterface;
import android.provider.Settings;
import java.security.MessageDigest;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private static final String LOCAL_URL = "http://127.0.0.1:20000/";
    private static final int FILE_CHOOSER_REQUEST = 4102;
    private static final int NOTIFICATION_REQUEST = 4103;
    public static final String ACTION_CLOSE_APP = "com.diabloglory.app.CLOSE_APP";
    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            finishAndRemoveTask();
            finish();
        }
    };
    private WebView webView;
    private TextView serverLabel;
    private Button serverButton;
    private ValueCallback<Uri[]> fileCallback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean pageLoaded = false;

    // Stable per-install Android identity used only for the local one-account-per-device rule.
    private final class DeviceIdentityBridge {
        @JavascriptInterface
        public String getDeviceId() {
            try {
                String androidId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
                if (androidId == null || androidId.isEmpty()) return "";
                byte[] digest = MessageDigest.getInstance("SHA-256").digest(androidId.getBytes("UTF-8"));
                StringBuilder hex = new StringBuilder(64);
                for (byte value : digest) hex.append(String.format(java.util.Locale.US, "%02x", value & 0xff));
                return hex.toString();
            } catch (Exception ignored) { return ""; }
        }
    }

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

        // Fixed native scroll controls: always available even if dashboard CSS blocks touch scrolling.
        TextView scrollUp = new TextView(this);
        scrollUp.setText("↑");
        scrollUp.setTextColor(android.graphics.Color.WHITE);
        scrollUp.setTextSize(23);
        scrollUp.setGravity(Gravity.CENTER);
        scrollUp.setBackgroundColor(android.graphics.Color.rgb(35, 25, 58));
        scrollUp.setPadding(10, 0, 10, 0);
        scrollUp.setContentDescription("Scroll home up");
        scrollUp.setOnClickListener(v -> {
            if (webView != null) webView.scrollBy(0, -Math.max(450, webView.getHeight() * 3 / 4));
        });
        toolbar.addView(scrollUp, new LinearLayout.LayoutParams(42, 42));

        TextView scrollDown = new TextView(this);
        scrollDown.setText("↓");
        scrollDown.setTextColor(android.graphics.Color.WHITE);
        scrollDown.setTextSize(23);
        scrollDown.setGravity(Gravity.CENTER);
        scrollDown.setBackgroundColor(android.graphics.Color.rgb(35, 25, 58));
        scrollDown.setPadding(10, 0, 10, 0);
        scrollDown.setContentDescription("Scroll home down");
        scrollDown.setOnClickListener(v -> {
            if (webView != null) webView.scrollBy(0, Math.max(450, webView.getHeight() * 3 / 4));
        });
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(42, 42);
        scrollParams.setMargins(5, 0, 5, 0);
        toolbar.addView(scrollDown, scrollParams);

        serverButton = new Button(this);
        serverButton.setText("STARTING...");
        serverButton.setTextSize(11);
        serverButton.setOnClickListener(v -> showServerActions());
        toolbar.addView(serverButton, new LinearLayout.LayoutParams(-2, -2));
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, -2));

        serverLabel = new TextView(this);
        serverLabel.setText("DEVICE ENGINE  •  Starting...");
        serverLabel.setTextColor(android.graphics.Color.LTGRAY);
        serverLabel.setTextSize(11);
        serverLabel.setPadding(14, 5, 14, 5);
        root.addView(serverLabel, new LinearLayout.LayoutParams(-1, -2));

        webView = new WebView(this);
        webView.setBackgroundColor(android.graphics.Color.rgb(8, 6, 17));
        webView.setVerticalScrollBarEnabled(true);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        webView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        // Keep vertical finger drags inside the WebView; the parent must not steal them.
        webView.setNestedScrollingEnabled(false);
        webView.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (v.getParent() != null) {
                if (action == android.view.MotionEvent.ACTION_DOWN ||
                    action == android.view.MotionEvent.ACTION_MOVE) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (action == android.view.MotionEvent.ACTION_UP ||
                           action == android.view.MotionEvent.ACTION_CANCEL) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                }
            }
            return false; // Let WebView handle the gesture and scroll normally.
        });
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.addJavascriptInterface(new DeviceIdentityBridge(), "DiabloDevice");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        webView.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript("(function(){var s=document.getElementById('diablo-apk-scroll-fix');if(!s){s=document.createElement('style');s.id='diablo-apk-scroll-fix';document.head.appendChild(s);}s.textContent='html{height:auto!important;min-height:100%!important;max-height:none!important;overflow-x:hidden!important;overflow-y:scroll!important;-webkit-overflow-scrolling:touch!important;touch-action:pan-y!important;}body{display:block!important;position:relative!important;height:auto!important;min-height:100vh!important;max-height:none!important;padding-bottom:calc(160px + env(safe-area-inset-bottom))!important;overflow-x:hidden!important;overflow-y:visible!important;-webkit-overflow-scrolling:touch!important;touch-action:pan-y!important;}body>*{max-height:none!important;}.shell{min-height:100vh!important;padding-bottom:calc(190px + env(safe-area-inset-bottom))!important;box-sizing:border-box!important;}.tab-page,.tab-page.active,#page-home,#page-coupons,#page-history,#page-account{height:auto!important;min-height:calc(100vh + 140px)!important;max-height:none!important;padding-bottom:110px!important;overflow:visible!important;box-sizing:border-box!important;touch-action:pan-y!important;}@media(max-width:900px){.shell{padding-bottom:calc(210px + env(safe-area-inset-bottom))!important;}.tab-page.active,#page-home,#page-coupons,#page-history,#page-account{min-height:calc(100svh + 160px)!important;}}';var root=document.scrollingElement||document.documentElement;root.style.setProperty('overflow-y','scroll','important');root.style.setProperty('height','auto','important');root.style.setProperty('max-height','none','important');})();", null);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("127.0.0.1".equals(uri.getHost()) || "localhost".equals(uri.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                catch (ActivityNotFoundException ignored) { }
                return true;
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, android.webkit.WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) {
                    pageLoaded = false;
                    serverLabel.setText("DEVICE ENGINE  •  Connecting...");
                    handler.postDelayed(MainActivity.this::waitForServer, 1500);
                }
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

        IntentFilter closeFilter = new IntentFilter(ACTION_CLOSE_APP);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(closeReceiver, closeFilter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(closeReceiver, closeFilter);

        // Ask for notification permission BEFORE starting the foreground service.
        // On Android 13+, starting first can leave the ongoing notification hidden
        // when the permission dialog is still unresolved.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_REQUEST);
        } else {
            startBackendService();
            waitForServer();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_REQUEST) {
            // The backend may still run if permission is denied, but Android hides
            // foreground-service notifications from the notification drawer.
            startBackendService();
            waitForServer();
            if (Build.VERSION.SDK_INT >= 33 &&
                (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED)) {
                new AlertDialog.Builder(this)
                    .setTitle("Enable notifications")
                    .setMessage("Allow notifications for DIABLO GLORY so the running backend status and STOP control appear in your notification shade.")
                    .setPositiveButton("App settings", (d, w) -> {
                        Intent settings = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                        startActivity(settings);
                    })
                    .setNegativeButton("Later", null)
                    .show();
            }
        }
    }

    private void startBackendService() {
        Intent service = new Intent(this, BackendService.class);
        service.setAction(BackendService.ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(service);
        else startService(service);
    }

    private void waitForServer() {
        new Thread(() -> {
            for (int i = 0; i < 90 && !isFinishing(); i++) {
                HttpURLConnection connection = null;
                try {
                    connection = (HttpURLConnection) new URL(LOCAL_URL + "api/ping").openConnection();
                    connection.setConnectTimeout(700);
                    connection.setReadTimeout(700);
                    connection.setRequestMethod("GET");
                    if (connection.getResponseCode() >= 200 && connection.getResponseCode() < 500) {
                        runOnUiThread(() -> {
                            if (webView != null && !pageLoaded) {
                                pageLoaded = true;
                                serverButton.setText("SERVER • ON");
                                serverLabel.setText("DEVICE ENGINE  •  RUNNING");
                                webView.loadUrl(LOCAL_URL);
                            }
                        });
                        return;
                    }
                } catch (Exception ignored) {
                } finally {
                    if (connection != null) connection.disconnect();
                }
                try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
            }
            runOnUiThread(() -> {
                if (!pageLoaded) {
                    serverButton.setText("RETRY SERVER");
                    serverLabel.setText("Backend did not start. Tap RETRY SERVER.");
                }
            });
        }).start();
    }

    private void showServerActions() {
        new AlertDialog.Builder(this)
            .setTitle("DIABLO GLORY Backend")
            .setItems(new String[]{"Restart phone backend", "Stop backend"}, (dialog, which) -> {
                if (which == 0) {
                    Intent stop = new Intent(this, BackendService.class);
                    stop.setAction(BackendService.ACTION_STOP);
                    startService(stop);
                    handler.postDelayed(this::startBackendService, 1200);
                    pageLoaded = false;
                    serverLabel.setText("DEVICE ENGINE  •  Restarting...");
                    handler.postDelayed(this::waitForServer, 1800);
                } else {
                    Intent stop = new Intent(this, BackendService.class);
                    stop.setAction(BackendService.ACTION_STOP);
                    startService(stop);
                    serverButton.setText("SERVER • OFF");
                    serverLabel.setText("DEVICE ENGINE  •  Stopped");
                    finishAndRemoveTask();
                    finish();
                }
            })
            .setNegativeButton("Cancel", null)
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
        try { unregisterReceiver(closeReceiver); } catch (Exception ignored) { }
        if (webView != null) { webView.destroy(); webView = null; }
        super.onDestroy();
    }
}
