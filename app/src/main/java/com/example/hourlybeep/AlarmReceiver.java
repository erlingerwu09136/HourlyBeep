package com.example.hourlybeep;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.util.Log;

public class AlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "HourlyBeep/AlarmReceiver";
    private static Ringtone currentRingtone;

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "onReceive triggered");

        // 闹钟是一次性的：每次触发后立即调度下一个整点，保证持续生效
        AlarmScheduler.scheduleNextHour(context);

        RingtoneHelper helper = new RingtoneHelper(context);
        if (!helper.isEnabled()) {
            Log.d(TAG, "Hourly beep disabled, skipping");
            return;
        }

        Uri ringtoneUri = helper.getRingtoneUri();
        Log.d(TAG, "Playing hourly beep: " + ringtoneUri);

        playRingtone(context, ringtoneUri, true);
    }

    /**
     * 用系统 Ringtone 播放（比 MediaPlayer 更适合闹钟场景）：
     - 默认走闹钟音量通道
     - 同步 prepare，不依赖异步回调，避免 BroadcastReceiver 生命周期结束导致播放失败
     - 内置FLAG_AUDIBILITY_ENFORCED 语义
     */
    private static void playRingtone(Context context, Uri uri, boolean allowFallback) {
        stopCurrent();
        try {
            Ringtone ringtone = RingtoneManager.getRingtone(context, uri);
            if (ringtone == null) {
                Log.e(TAG, "Ringtone is null for " + uri);
                if (allowFallback) fallbackToSystem(context);
                return;
            }
            // 设置闹钟用途（Android 8+）
            ringtone.setStreamType(android.media.AudioManager.STREAM_ALARM);
            currentRingtone = ringtone;
            if (!ringtone.isPlaying()) {
                ringtone.play();
            }
            Log.d(TAG, "Ringtone.play() called, playing=" + ringtone.isPlaying());

            // 播放结束后自动停止，释放资源（用 Handler 延迟，Ringtone 本身没有 postDelayed）
            final Ringtone finishedRingtone = ringtone;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (currentRingtone == finishedRingtone) stopCurrent();
            }, 8000); // 最多 8 秒后强制停止，防止长铃声停不下来
        } catch (Exception e) {
            Log.e(TAG, "Failed to play ringtone: " + e.getMessage());
            if (allowFallback) fallbackToSystem(context);
        }
    }

    /** 回退到系统默认闹钟铃声（系统 URI 权限稳定，不会失效） */
    private static void fallbackToSystem(Context context) {
        try {
            Uri sysUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (sysUri == null) {
                sysUri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM);
            }
            Log.d(TAG, "Fallback to system alarm: " + sysUri);
            if (sysUri != null) playRingtone(context, sysUri, false);
        } catch (Exception e) {
            Log.e(TAG, "Fallback failed", e);
        }
    }

    private static void stopCurrent() {
        if (currentRingtone != null) {
            try {
                if (currentRingtone.isPlaying()) currentRingtone.stop();
            } catch (Exception ignored) {}
            currentRingtone = null;
        }
    }
}