package com.example.hourlybeep;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.util.Log;

public class AlarmReceiver extends BroadcastReceiver {
    private static final String TAG = "HourlyBeep/AlarmReceiver";
    private static MediaPlayer mediaPlayer;

    @Override
    public void onReceive(Context context, Intent intent) {
        RingtoneHelper helper = new RingtoneHelper(context);
        if (!helper.isEnabled()) {
            Log.d(TAG, "Hourly beep disabled, skipping");
            return;
        }

        Uri ringtoneUri = helper.getRingtoneUri();
        Log.d(TAG, "Playing hourly beep: " + ringtoneUri);

        // 释放之前的 MediaPlayer
        releaseMediaPlayer();

        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(context, ringtoneUri);
            mediaPlayer.setOnPreparedListener(mp -> mp.start());
            mediaPlayer.setOnCompletionListener(mp -> releaseMediaPlayer());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                Log.e(TAG, "MediaPlayer error: " + what);
                releaseMediaPlayer();
                return true;
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            Log.e(TAG, "Failed to play ringtone", e);
            releaseMediaPlayer();
        }
    }

    private static void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }
}