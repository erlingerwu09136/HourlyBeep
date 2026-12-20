package com.example.hourlybeep;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.util.Log;

public class AlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "HourlyBeep/AlarmReceiver";
    private static MediaPlayer mediaPlayer;

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "onReceive triggered");

        // 关键：闹钟是一次性的，每次触发后立即调度下一个整点，
        // 否则只响一次之后就再也不响了
        AlarmScheduler.scheduleNextHour(context);

        RingtoneHelper helper = new RingtoneHelper(context);
        if (!helper.isEnabled()) {
            Log.d(TAG, "Hourly beep disabled, skipping");
            return;
        }

        // getRingtoneUri 内部已做了有效性检查，失效会自动回退系统默认铃声
        Uri ringtoneUri = helper.getRingtoneUri();
        Log.d(TAG, "Playing hourly beep: " + ringtoneUri);

        playUri(context, ringtoneUri, true);
    }

    /** 播放指定 URI，失败时（isFallback=false）自动回退到系统默认闹钟铃声 */
    private static void playUri(Context context, Uri uri, boolean allowFallback) {
        releaseMediaPlayer();
        try {
            mediaPlayer = new MediaPlayer();

            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                    .build();
            mediaPlayer.setAudioAttributes(attrs);
            mediaPlayer.setDataSource(context, uri);
            mediaPlayer.setVolume(1.0f, 1.0f);

            mediaPlayer.setOnPreparedListener(mp -> {
                mp.setVolume(1.0f, 1.0f);
                try { mp.start(); } catch (Exception e) {
                    Log.e(TAG, "start failed", e);
                    if (allowFallback) fallbackToSystem(context);
                }
            });
            mediaPlayer.setOnCompletionListener(mp -> releaseMediaPlayer());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "MediaPlayer error: what=" + what + " extra=" + extra);
                releaseMediaPlayer();
                if (allowFallback) fallbackToSystem(context);
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            Log.e(TAG, "Failed to play ringtone: " + e.getMessage());
            releaseMediaPlayer();
            if (allowFallback) fallbackToSystem(context);
        }
    }

    /** 回退到系统默认闹钟铃声（系统 URI 权限稳定） */
    private static void fallbackToSystem(Context context) {
        try {
            Uri sysUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            Log.d(TAG, "Fallback to system alarm: " + sysUri);
            playUri(context, sysUri, false); // 不再二次回退，避免死循环
        } catch (Exception e) {
            Log.e(TAG, "Fallback failed", e);
        }
    }

    private static void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.reset();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }
}