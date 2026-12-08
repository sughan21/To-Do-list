package com.taskpulse.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;

public class AlarmReceiver extends BroadcastReceiver {

    public static final String ACTION_ALARM_TRIGGER = "com.taskpulse.app.ACTION_ALARM_TRIGGER";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        String taskId = intent.getStringExtra("EXTRA_TASK_ID");
        String taskTitle = intent.getStringExtra("EXTRA_TASK_TITLE");
        String taskNotes = intent.getStringExtra("EXTRA_TASK_NOTES");

        if (NotificationHelper.ACTION_DISMISS.equals(action)) {
            NotificationHelper.cancelNotification(context, taskId);
            // Also notify active MainActivity if open
            if (MainActivity.getInstance() != null) {
                MainActivity.getInstance().triggerJsDismissAlarm(taskId);
            }
            return;
        }

        if (NotificationHelper.ACTION_SNOOZE.equals(action)) {
            NotificationHelper.cancelNotification(context, taskId);
            // Snooze for 5 minutes
            long snoozeTime = System.currentTimeMillis() + (5 * 60 * 1000);
            scheduleAlarm(context, taskId, taskTitle, taskNotes, snoozeTime);
            if (MainActivity.getInstance() != null) {
                MainActivity.getInstance().triggerJsSnoozeAlarm(taskId, 5);
            }
            return;
        }

        // Alarm Trigger: Physically wake screen/display and show notification
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            @SuppressWarnings("deprecation")
            PowerManager.WakeLock wakeLock = pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK |
                    PowerManager.ACQUIRE_CAUSES_WAKEUP |
                    PowerManager.ON_AFTER_RELEASE,
                    "TaskRemember:AlarmScreenWakeLock"
            );
            wakeLock.acquire(30 * 1000); // Keep display on for 30 seconds
        }

        // Show High-Priority Full Screen Notification only if app is not already open
        if (MainActivity.getInstance() == null) {
            NotificationHelper.showAlarmNotification(context, taskId, taskTitle, taskNotes);
        }

        // Directly launch MainActivity over lock screen
        Intent launchIntent = new Intent(context, MainActivity.class);
        launchIntent.setAction(Intent.ACTION_MAIN);
        launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        launchIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                             Intent.FLAG_ACTIVITY_CLEAR_TOP |
                             Intent.FLAG_ACTIVITY_SINGLE_TOP);
        launchIntent.putExtra("EXTRA_TASK_ID", taskId);
        launchIntent.putExtra("EXTRA_TASK_TITLE", taskTitle);
        launchIntent.putExtra("EXTRA_RINGING", true);

        try {
            context.startActivity(launchIntent);
        } catch (Exception ignored) {
        }

        if (MainActivity.getInstance() != null) {
            MainActivity.getInstance().wakeUpAndUnlockScreen();
            MainActivity.getInstance().triggerJsAlarm(taskId, taskTitle);
        }
    }

    public static void scheduleAlarm(Context context, String taskId, String title, String notes, long triggerAtMillis) {
        if (triggerAtMillis <= System.currentTimeMillis()) return;

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_ALARM_TRIGGER);
        intent.putExtra("EXTRA_TASK_ID", taskId);
        intent.putExtra("EXTRA_TASK_TITLE", title);
        intent.putExtra("EXTRA_TASK_NOTES", notes);

        int requestCode = taskId != null ? taskId.hashCode() : (int) triggerAtMillis;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            Intent openIntent = new Intent(context, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent showIntent = PendingIntent.getActivity(
                    context,
                    requestCode + 1000,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            AlarmManager.AlarmClockInfo alarmClockInfo = new AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent);
            alarmManager.setAlarmClock(alarmClockInfo, pendingIntent);
        } catch (SecurityException se) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            } catch (SecurityException se2) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            }
        }
    }

    public static void cancelAlarm(Context context, String taskId) {
        if (taskId == null) return;
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_ALARM_TRIGGER);
        int requestCode = taskId.hashCode();
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );

        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }

        NotificationHelper.cancelNotification(context, taskId);
    }
}
