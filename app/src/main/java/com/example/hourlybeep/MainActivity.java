package com.example.hourlybeep;

import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "HourlyBeep/MainActivity";

    private RingtoneHelper ringtoneHelper;
    private AlarmScheduler alarmScheduler;

    private Switch switchEnabled;
    private Button btnSelectRingtone;
    private Button btnCustomRingtone;
    private Button btnPreviewRingtone;
    private Button btnTestNow;
    private TextView tvCurrentRingtone;
    private MediaPlayer previewPlayer;

    private final ActivityResultLauncher<Intent> ringtonePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                    if (uri != null) {
                        ringtoneHelper.setRingtoneUri(uri, false);
                        updateUI();
                        Toast.makeText(this, "铃声已设置", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    /** 从任意文件管理器选本地音频，并持久化读权限，重启后仍可用 */
    private final ActivityResultLauncher<String[]> customRingtoneLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException e) {
                    Log.e(TAG, "takePersistableUriPermission failed", e);
                    Toast.makeText(this, "无法保存该文件访问权限", Toast.LENGTH_LONG).show();
                    return;
                }
                ringtoneHelper.setRingtoneUri(uri, true);
                updateUI();
                Toast.makeText(this, "已使用自定义铃声", Toast.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<Intent> exactAlarmLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> updateUI());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);

            ringtoneHelper = new RingtoneHelper(this);
            alarmScheduler = new AlarmScheduler();

            initViews();
            updateUI();
            switchEnabled.post(this::checkExactAlarmPermission);
        } catch (Exception e) {
            Log.e(TAG, "onCreate error", e);
            Toast.makeText(this, "初始化失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void initViews() {
        switchEnabled = findViewById(R.id.switch_enabled);
        btnSelectRingtone = findViewById(R.id.btn_select_ringtone);
        btnCustomRingtone = findViewById(R.id.btn_custom_ringtone);
        btnPreviewRingtone = findViewById(R.id.btn_preview_ringtone);
        btnTestNow = findViewById(R.id.btn_test_now);
        tvCurrentRingtone = findViewById(R.id.tv_current_ringtone);

        switchEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            ringtoneHelper.setEnabled(isChecked);
            if (isChecked) {
                alarmScheduler.scheduleNextHour(this);
            } else {
                alarmScheduler.cancelAlarms(this);
            }
            updateUI();
        });

        btnSelectRingtone.setOnClickListener(v -> openRingtonePicker());
        btnCustomRingtone.setOnClickListener(v -> {
            try {
                customRingtoneLauncher.launch(new String[]{"audio/*"});
            } catch (Exception e) {
                Log.e(TAG, "open custom picker error", e);
                Toast.makeText(this, "无法打开文件选择器", Toast.LENGTH_SHORT).show();
            }
        });
        btnPreviewRingtone.setOnClickListener(v -> previewRingtone());
        btnTestNow.setOnClickListener(v -> {
            Toast.makeText(this, "测试播放...", Toast.LENGTH_SHORT).show();
            alarmScheduler.triggerNow(this);
        });
    }

    private void openRingtonePicker() {
        try {
            Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择整点提醒铃声");
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, ringtoneHelper.getRingtoneUri());
            ringtonePickerLauncher.launch(intent);
        } catch (Exception e) {
            Log.e(TAG, "openRingtonePicker error", e);
            Toast.makeText(this, "无法打开铃声选择", Toast.LENGTH_SHORT).show();
        }
    }

    /** 预览统一用 MediaPlayer，系统铃声和本地文件都能播 */
    private void previewRingtone() {
        Uri uri = ringtoneHelper.getRingtoneUri();
        if (uri == null) return;
        releasePreview();
        try {
            previewPlayer = new MediaPlayer();
            previewPlayer.setDataSource(this, uri);
            previewPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            previewPlayer.setOnPreparedListener(mp -> mp.start());
            previewPlayer.setOnCompletionListener(mp -> releasePreview());
            previewPlayer.setOnErrorListener((mp, what, extra) -> {
                releasePreview();
                Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show();
                return true;
            });
            previewPlayer.prepareAsync();
            Toast.makeText(this, "正在播放预览...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "previewRingtone error", e);
            releasePreview();
            Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void releasePreview() {
        if (previewPlayer != null) {
            try { previewPlayer.release(); } catch (Exception ignored) {}
            previewPlayer = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI();
    }

    @Override
    protected void onDestroy() {
        releasePreview();
        super.onDestroy();
    }

    private void checkExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                AlarmManager alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);
                if (alarmManager != null && !alarmManager.canScheduleExactAlarms()
                        && !ringtoneHelper.isAskedExact()) {
                    ringtoneHelper.setAskedExact(true);
                    exactAlarmLauncher.launch(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
                }
            } catch (Exception e) {
                Log.e(TAG, "checkExactAlarmPermission error", e);
            }
        }
    }

    private void updateUI() {
        if (ringtoneHelper == null || switchEnabled == null) return;
        try {
            boolean enabled = ringtoneHelper.isEnabled();
            switchEnabled.setChecked(enabled);

            Uri uri = ringtoneHelper.getRingtoneUri();
            String title = ringtoneHelper.getRingtoneTitle(this, uri);
            tvCurrentRingtone.setText("当前铃声: " + title);

            btnSelectRingtone.setEnabled(enabled);
            btnCustomRingtone.setEnabled(enabled);
            btnPreviewRingtone.setEnabled(enabled);
            btnTestNow.setEnabled(enabled);
        } catch (Exception e) {
            Log.e(TAG, "updateUI error", e);
        }
    }
}
