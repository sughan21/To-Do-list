package com.taskpulse.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends AppCompatActivity {

    private static MainActivity sInstance;
    private WebView mWebView;
    private long mLastBackPressTime = 0;

    private final ActivityResultLauncher<String> requestNotificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                // Handled
            });

    public static MainActivity getInstance() {
        return sInstance;
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sInstance = this;

        // Clean white status and navigation bars with dark icons
        setupSystemBars();

        setContentView(R.layout.activity_main);
        mWebView = findViewById(R.id.webView);

        if (getIntent() != null && getIntent().getBooleanExtra("EXTRA_RINGING", false)) {
            wakeUpAndUnlockScreen();
        }

        // Modern WebViewAssetLoader (bypasses CORS/file:// restrictions for Web Audio & Workers)
        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        WebSettings settings = mWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false); // Enable Web Audio alarms
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        // Hardware acceleration
        mWebView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        mWebView.setBackgroundColor(Color.WHITE);

        // Native Android JavaScript Interface
        mWebView.addJavascriptInterface(new WebAppInterface(this, mWebView), "Android");

        mWebView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                handleIntentData(getIntent());
            }
        });

        mWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, android.webkit.JsResult result) {
                new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("Task Remember")
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, (dialog, which) -> result.confirm())
                        .setOnCancelListener(dialog -> result.cancel())
                        .show();
                return true;
            }

            @Override
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                return super.onConsoleMessage(consoleMessage);
            }
        });

        // Handle Android hardware/gesture back press
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Ask JS if any modal or ringing screen is open
                mWebView.evaluateJavascript(
                        "(function() { return (typeof window.handleAndroidBackPressed === 'function') ? window.handleAndroidBackPressed() : false; })()",
                        value -> {
                            boolean handledInJs = "true".equalsIgnoreCase(value);
                            if (handledInJs) {
                                return;
                            }
                            if (mWebView.canGoBack()) {
                                mWebView.goBack();
                                return;
                            }
                            long now = System.currentTimeMillis();
                            if (now - mLastBackPressTime < 2000) {
                                finish();
                            } else {
                                mLastBackPressTime = now;
                                Toast.makeText(MainActivity.this, "Press back again to exit", Toast.LENGTH_SHORT).show();
                            }
                        }
                );
            }
        });

        // Request POST_NOTIFICATIONS permission for Android 13+
        requestNotificationPermissionIfNeeded();

        // Load the local PWA application from secure asset bundle
        mWebView.loadUrl("https://appassets.androidplatform.net/assets/www/index.html");
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntentData(intent);
    }

    private void handleIntentData(Intent intent) {
        if (intent == null || mWebView == null) return;
        if (intent.getBooleanExtra("EXTRA_RINGING", false)) {
            wakeUpAndUnlockScreen();
            String taskId = intent.getStringExtra("EXTRA_TASK_ID");
            String taskTitle = intent.getStringExtra("EXTRA_TASK_TITLE");
            triggerJsAlarm(taskId, taskTitle);
        }
    }

    public void wakeUpAndUnlockScreen() {
        runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true);
                setTurnScreenOn(true);
                android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
                if (km != null) {
                    km.requestDismissKeyguard(this, null);
                }
            }
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                    WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
            );
        });
    }

    public void resetScreenLockFlags() {
        runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setTurnScreenOn(false);
            }
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        });
    }

    public void triggerJsAlarm(String taskId, String title) {
        wakeUpAndUnlockScreen();
        if (mWebView == null) return;
        mWebView.post(() -> {
            String script = String.format(
                    "if (window.triggerAlarmFromNative) { window.triggerAlarmFromNative('%s', '%s'); }",
                    taskId != null ? taskId.replace("'", "\\'") : "",
                    title != null ? title.replace("'", "\\'") : ""
            );
            mWebView.evaluateJavascript(script, null);
        });
    }

    public void triggerJsDismissAlarm(String taskId) {
        resetScreenLockFlags();
        if (mWebView == null) return;
        mWebView.post(() -> {
            String script = String.format(
                    "if (window.dismissAlarmFromNative) { window.dismissAlarmFromNative('%s'); }",
                    taskId != null ? taskId.replace("'", "\\'") : ""
            );
            mWebView.evaluateJavascript(script, null);
        });
    }

    public void triggerJsSnoozeAlarm(String taskId, int minutes) {
        resetScreenLockFlags();
        if (mWebView == null) return;
        mWebView.post(() -> {
            String script = String.format(
                    "if (window.snoozeAlarmFromNative) { window.snoozeAlarmFromNative('%s', %d); }",
                    taskId != null ? taskId.replace("'", "\\'") : "",
                    minutes
            );
            mWebView.evaluateJavascript(script, null);
        });
    }

    private void setupSystemBars() {
        Window window = getWindow();
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(Color.WHITE);
        window.setNavigationBarColor(Color.WHITE);

        WindowInsetsControllerCompat insetsController =
                WindowCompat.getInsetsController(window, window.getDecorView());
        insetsController.setAppearanceLightStatusBars(true);
        insetsController.setAppearanceLightNavigationBars(true);
    }

    public void requestNotificationPermissionExplicitly() {
        runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                    return;
                }
            }
            Toast.makeText(this, "🔔 Alarms and notifications are active!", Toast.LENGTH_SHORT).show();
        });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (sInstance == this) {
            sInstance = null;
        }
        if (mWebView != null) {
            mWebView.destroy();
            mWebView = null;
        }
        super.onDestroy();
    }
}
