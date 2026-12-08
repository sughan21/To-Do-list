package com.taskpulse.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.CombinedVibration;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

public class WebAppInterface {

    private final Context mContext;
    private final WebView mWebView;

    public WebAppInterface(Context context, WebView webView) {
        this.mContext = context;
        this.mWebView = webView;
    }

    @JavascriptInterface
    public boolean isNativeApp() {
        return true;
    }

    @JavascriptInterface
    public void showToast(String message) {
        if (message == null) return;
        mWebView.post(() -> Toast.makeText(mContext, message, Toast.LENGTH_SHORT).show());
    }

    @JavascriptInterface
    public void requestNotificationPermission() {
        if (mContext instanceof MainActivity) {
            ((MainActivity) mContext).requestNotificationPermissionExplicitly();
        }
    }

    @JavascriptInterface
    public void vibrate(long milliseconds) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager) mContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) {
                    CombinedVibration cv = CombinedVibration.createParallel(
                            VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE)
                    );
                    vm.vibrate(cv);
                    return;
                }
            }

            Vibrator v = (Vibrator) mContext.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(milliseconds);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @JavascriptInterface
    public void scheduleAlarm(String taskId, String title, String notes, long triggerAtMillis) {
        AlarmReceiver.scheduleAlarm(mContext, taskId, title, notes, triggerAtMillis);
        saveAlarmRecord(taskId, title, notes, triggerAtMillis);
    }

    @JavascriptInterface
    public void cancelAlarm(String taskId) {
        AlarmReceiver.cancelAlarm(mContext, taskId);
        removeAlarmRecord(taskId);
    }

    @JavascriptInterface
    public void triggerAlarm(String taskId, String title, String notes) {
        NotificationHelper.showAlarmNotification(mContext, taskId, title, notes);
    }

    @JavascriptInterface
    public void dismissAlarm(String taskId) {
        NotificationHelper.cancelNotification(mContext, taskId);
    }

    private synchronized void saveAlarmRecord(String taskId, String title, String notes, long triggerAtMillis) {
        try {
            SharedPreferences prefs = mContext.getSharedPreferences(BootReceiver.PREF_ALARMS, Context.MODE_PRIVATE);
            String raw = prefs.getString(BootReceiver.KEY_ALARMS_JSON, "[]");
            JSONArray array = new JSONArray(raw);
            JSONArray updated = new JSONArray();

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                if (!obj.optString("id").equals(taskId)) {
                    updated.put(obj);
                }
            }

            JSONObject newObj = new JSONObject();
            newObj.put("id", taskId);
            newObj.put("title", title);
            newObj.put("notes", notes);
            newObj.put("time", triggerAtMillis);
            updated.put(newObj);

            prefs.edit().putString(BootReceiver.KEY_ALARMS_JSON, updated.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private synchronized void removeAlarmRecord(String taskId) {
        try {
            SharedPreferences prefs = mContext.getSharedPreferences(BootReceiver.PREF_ALARMS, Context.MODE_PRIVATE);
            String raw = prefs.getString(BootReceiver.KEY_ALARMS_JSON, "[]");
            JSONArray array = new JSONArray(raw);
            JSONArray updated = new JSONArray();

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                if (!obj.optString("id").equals(taskId)) {
                    updated.put(obj);
                }
            }

            prefs.edit().putString(BootReceiver.KEY_ALARMS_JSON, updated.toString()).apply();
        } catch (Exception ignored) {
        }
    }
}
