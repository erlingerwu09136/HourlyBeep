package com.example.hourlybeep;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.util.Calendar;

public class AlarmScheduler {
    private static final String TAG = "HourlyBeep/AlarmScheduler";
    private static final String ACTION_HOURLY_BEEP = "com.example.hourlybeep.HOURLY_BEEP";

    /** 安排下一个整点闹钟 */
    public static void scheduleNextHour(Context context) {
        RingtoneHelper helper = new RingtoneHelper(context);
        if (!helper.isEnabled()) {
            Log.d(TAG, "Hourly beep disabled, cancelling alarms");
            cancelAlarms(context);
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_HOURLY_BEEP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, 0, intent, flags);

        // 计算下一个整点时间
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        calendar.add(Calendar.HOUR_OF_DAY, 1); // 下一个整点

        long triggerAtMillis = calendar.getTimeInMillis();
        // 时钟被手动调整等异常情况下，保证目标时间在未来
        long now = System.currentTimeMillis();
        while (triggerAtMillis <= now) {
            calendar.add(Calendar.HOUR_OF_DAY, 1);
            triggerAtMillis = calendar.getTimeInMillis();
        }

        Log.d(TAG, "Scheduling next hourly beep at: " + calendar.getTime());

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
            }
        } catch (SecurityException e) {
            Log.e(TAG, "No SCHEDULE_EXACT_ALARM permission", e);
        }
    }

    /** 取消所有闹钟 */
    public static void cancelAlarms(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_HOURLY_BEEP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, 0, intent, flags);

        alarmManager.cancel(pendingIntent);
        Log.d(TAG, "Cancelled hourly alarms");
    }

    /** 立即触发一次（用于测试） */
    public static void triggerNow(Context context) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_HOURLY_BEEP);
        context.sendBroadcast(intent);
    }
}