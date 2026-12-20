package com.example.hourlybeep;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.atomic.AtomicBoolean;

public class AlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "HourlyBeep/AlarmReceiver";
    private static MediaPlayer mediaPlayer;

    @Override
    public void onReceive(Context context, Intent intent) {
        final PendingResult pendingResult = goAsync();
        final Context app = context.getApplicationContext();
        final AtomicBoolean done = new AtomicBoolean(false);
        final Runnable finisher = () -> {
            if (done.compareAndSet(false, true)) {
                releaseMediaPlayer();
                try { pendingResult.finish(); } catch (Exception ignored) {}
            }
        };

        RingtoneHelper helper = new RingtoneHelper(app);
        if (!helper.isEnabled()) {
            Log.d(TAG, "Hourly beep disabled, skipping");
            finisher.run();
            return;
        }

        // 响一次就续上下一个整点：进程被系统杀掉后不会断档
        AlarmScheduler.scheduleNextHour(app);

        Uri ringtoneUri = helper.getRingtoneUri();
        Log.d(TAG, "Playing hourly beep: " + ringtoneUri);

        // 兜底：异常情况下 30 秒内释放 receiver，避免系统 ANR
        new Handler(Looper.getMainLooper()).postDelayed(finisher, 30_000);

        releaseMediaPlayer();
        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(app, ringtoneUri);
            mediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            mediaPlayer.setOnPreparedListener(mp -> mp.start());
            mediaPlayer.setOnCompletionListener(mp -> finisher.run());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "MediaPlayer error: " + what + "/" + extra);
                finisher.run();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            Log.e(TAG, "Failed to play ringtone", e);
            finisher.run();
        }
    }

    private static void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }
}
