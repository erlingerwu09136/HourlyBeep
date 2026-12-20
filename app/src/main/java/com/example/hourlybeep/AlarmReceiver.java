package com.example.hourlybeep;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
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

        releaseMediaPlayer();

        try {
            mediaPlayer = new MediaPlayer();

            // 关键优化：使用闹钟音频通道，音量跟随系统"闹钟音量"，
            // 而不是媒体音量，这样铃声和系统闹钟一样响亮
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                    .build();
            mediaPlayer.setAudioAttributes(attrs);

            mediaPlayer.setDataSource(context, ringtoneUri);

            // 音量拉满（在闹钟音量通道内）
            mediaPlayer.setVolume(1.0f, 1.0f);

            mediaPlayer.setOnPreparedListener(mp -> {
                mp.setVolume(1.0f, 1.0f);
                mp.start();
            });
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