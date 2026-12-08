package com.taskpulse.app;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class NotificationHelper {

    public static final String CHANNEL_ID_ALARM = "taskpulse_alarms_channel";
    public static final String ACTION_DISMISS = "com.taskpulse.app.ACTION_DISMISS_ALARM";
    public static final String ACTION_SNOOZE = "com.taskpulse.app.ACTION_SNOOZE_ALARM";

    public static void createNotificationChannels(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) return;

            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID_ALARM,
                    context.getString(R.string.alarm_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription(context.getString(R.string.alarm_channel_desc));
            channel.enableLights(true);
            channel.setLightColor(Color.BLUE);
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 500, 200, 500, 200, 800});

            Uri alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmSound == null) {
                alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
            channel.setSound(alarmSound, audioAttributes);
            channel.setBypassDnd(true);

            manager.createNotificationChannel(channel);
        }
    }

    public static void showAlarmNotification(Context context, String taskId, String title, String notes) {
        createNotificationChannels(context);

        int notifId = (taskId != null ? taskId.hashCode() : (int) System.currentTimeMillis());

        // Intent to launch app and ring screen
        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setAction(Intent.ACTION_MAIN);
        openIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        openIntent.putExtra("EXTRA_TASK_ID", taskId);
        openIntent.putExtra("EXTRA_TASK_TITLE", title);
        openIntent.putExtra("EXTRA_RINGING", true);

        PendingIntent openPendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Intent for Dismiss button
        Intent dismissIntent = new Intent(context, AlarmReceiver.class);
        dismissIntent.setAction(ACTION_DISMISS);
        dismissIntent.putExtra("EXTRA_TASK_ID", taskId);
        PendingIntent dismissPendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        // Intent for Snooze button
        Intent snoozeIntent = new Intent(context, AlarmReceiver.class);
        snoozeIntent.setAction(ACTION_SNOOZE);
        snoozeIntent.putExtra("EXTRA_TASK_ID", taskId);
        snoozeIntent.putExtra("EXTRA_TASK_TITLE", title);
        PendingIntent snoozePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID_ALARM)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("⏰ " + (title != null ? title : "Task Reminder"))
                .setContentText(notes != null && !notes.isEmpty() ? notes : "Scheduled task is due right now!")
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openPendingIntent)
                .setFullScreenIntent(openPendingIntent, true) // Wakes screen & presents full-screen alarm over lock screen
                .setAutoCancel(true)
                .setOngoing(true)
                .setVibrate(new long[]{0, 500, 200, 500, 200, 800})
                .addAction(R.drawable.ic_stat_alarm, context.getString(R.string.dismiss), dismissPendingIntent)
                .addAction(R.drawable.ic_stat_alarm, context.getString(R.string.snooze), snoozePendingIntent);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        try {
            notificationManager.notify(notifId, builder.build());
        } catch (SecurityException ignored) {
            // Android 13 POST_NOTIFICATIONS check
        }
    }

    public static void cancelNotification(Context context, String taskId) {
        if (taskId == null) return;
        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        notificationManager.cancel(taskId.hashCode());
    }
}
