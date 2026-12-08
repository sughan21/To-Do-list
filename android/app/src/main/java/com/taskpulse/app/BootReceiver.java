package com.taskpulse.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public class BootReceiver extends BroadcastReceiver {

    public static final String PREF_ALARMS = "taskpulse_saved_alarms";
    public static final String KEY_ALARMS_JSON = "alarms_list";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) ||
            "android.intent.action.QUICKBOOT_POWERON".equals(action)) {

            NotificationHelper.createNotificationChannels(context);

            // Reschedule pending alarms from SharedPreferences
            SharedPreferences prefs = context.getSharedPreferences(PREF_ALARMS, Context.MODE_PRIVATE);
            String rawJson = prefs.getString(KEY_ALARMS_JSON, "[]");
            try {
                JSONArray array = new JSONArray(rawJson);
                long now = System.currentTimeMillis();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    String id = obj.optString("id");
                    String title = obj.optString("title");
                    String notes = obj.optString("notes");
                    long triggerAt = obj.optLong("time", 0);

                    if (triggerAt > now) {
                        AlarmReceiver.scheduleAlarm(context, id, title, notes, triggerAt);
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }
}
