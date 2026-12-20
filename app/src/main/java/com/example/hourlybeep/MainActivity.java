package com.example.hourlybeep;

import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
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
    private static final String PREF_ASKED_EXACT = "pref_asked_exact";

    private RingtoneHelper ringtoneHelper;
    private AlarmScheduler alarmScheduler;

    private Switch switchEnabled;
    private Button btnSelectRingtone;
    private Button btnPreviewRingtone;
    private Button btnTestNow;
    private Button btnResetRingtone;
    private TextView tvCurrentRingtone;

    private final ActivityResultLauncher<Intent> ringtonePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                    if (uri != null) {
                        ringtoneHelper.setRingtoneUri(uri);
                        updateUI();
                        Toast.makeText(this, "铃声已设置", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<Intent> exactAlarmLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                // 从设置页返回后，重新确保闹钟已注册
                updateUI();
                ensureAlarmScheduled();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);

            ringtoneHelper = new RingtoneHelper(this);
            alarmScheduler = new AlarmScheduler();

            initViews();
            updateUI();
            // 延迟请求权限，避免在 onCreate 中直接跳转导致崩溃
            switchEnabled.post(this::checkExactAlarmPermission);
        } catch (Exception e) {
            Log.e(TAG, "onCreate error", e);
            Toast.makeText(this, "初始化失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void initViews() {
        switchEnabled = findViewById(R.id.switch_enabled);
        btnSelectRingtone = findViewById(R.id.btn_select_ringtone);
        btnPreviewRingtone = findViewById(R.id.btn_preview_ringtone);
        btnTestNow = findViewById(R.id.btn_test_now);
        btnResetRingtone = findViewById(R.id.btn_reset_ringtone);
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
        btnPreviewRingtone.setOnClickListener(v -> previewRingtone());
        btnTestNow.setOnClickListener(v -> {
            Toast.makeText(this, "测试播放...", Toast.LENGTH_SHORT).show();
            alarmScheduler.triggerNow(this);
        });

        btnResetRingtone.setOnClickListener(v -> {
            ringtoneHelper.clearCustomRingtone();
            updateUI();
            Toast.makeText(this, "已恢复系统默认铃声", Toast.LENGTH_SHORT).show();
            previewRingtone();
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

    private void previewRingtone() {
        try {
            Uri uri = ringtoneHelper.getRingtoneUri();
            if (uri != null) {
                android.media.Ringtone ringtone = RingtoneManager.getRingtone(this, uri);
                if (ringtone != null) {
                    ringtone.play();
                    Toast.makeText(this, "正在播放预览...", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "previewRingtone error", e);
            Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI();
        // 每次回到界面都确保闹钟已注册（权限可能刚被授予）
        ensureAlarmScheduled();
    }

    /** 若开关开启且权限已授予，确保闹钟已注册 */
    private void ensureAlarmScheduled() {
        if (ringtoneHelper == null || alarmScheduler == null) return;
        try {
            if (!ringtoneHelper.isEnabled()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
                if (am != null && !am.canScheduleExactAlarms()) return; // 无权限，跳过
            }
            alarmScheduler.scheduleNextHour(this);
            Log.d(TAG, "ensureAlarmScheduled: alarm (re)scheduled");
        } catch (Exception e) {
            Log.e(TAG, "ensureAlarmScheduled error", e);
        }
    }

    private void checkExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                AlarmManager alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);
                if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                    // 只引导一次，避免反复跳转
                    boolean asked = ringtoneHelper.isAskedExact();
                    if (!asked) {
                        ringtoneHelper.setAskedExact(true);
                        Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                        exactAlarmLauncher.launch(intent);
                    }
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
            btnPreviewRingtone.setEnabled(enabled);
            btnTestNow.setEnabled(enabled);
            btnResetRingtone.setEnabled(enabled);
        } catch (Exception e) {
            Log.e(TAG, "updateUI error", e);
        }
    }
}