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
import androidx.core.content.ContextCompat;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "HourlyBeep/MainActivity";

    private RingtoneHelper ringtoneHelper;
    private AlarmScheduler alarmScheduler;

    private Switch switchEnabled;
    private Button btnSelectRingtone;
    private Button btnPreviewRingtone;
    private Button btnTestNow;
    private Button btnResetRingtone;
    private TextView tvCurrentRingtone;
    private TextView tvStatus;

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
                // 从设置页返回后，刷新状态并确保闹钟注册
                refreshStatus();
            });

    private boolean permissionPromptShown = false; // 本次会话是否已引导过权限，避免死循环

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);

            ringtoneHelper = new RingtoneHelper(this);
            alarmScheduler = new AlarmScheduler();

            initViews();
            updateUI();
            refreshStatus();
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
        tvStatus = findViewById(R.id.tv_status);

        switchEnabled.setOnCheckedChangeListener((buttonView, isChecked) -> {
            ringtoneHelper.setEnabled(isChecked);
            if (isChecked) {
                // 开启时先检查权限，无权限则引导授权
                if (!hasExactAlarmPermission()) {
                    requestExactAlarmPermission();
                } else {
                    alarmScheduler.scheduleNextHour(this);
                }
            } else {
                alarmScheduler.cancelAlarms(this);
            }
            updateUI();
            refreshStatus();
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

        // 状态栏可点击：权限丢失时点它重新授权
        tvStatus.setOnClickListener(v -> {
            if (!hasExactAlarmPermission()) {
                requestExactAlarmPermission();
            } else if (!ringtoneHelper.isEnabled()) {
                switchEnabled.setChecked(true);
            }
        });
    }

    /** 是否有精确闹钟权限 */
    private boolean hasExactAlarmPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        try {
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            return am != null && am.canScheduleExactAlarms();
        } catch (Exception e) {
            Log.e(TAG, "hasExactAlarmPermission error", e);
            return false;
        }
    }

    /** 引导用户授权精确闹钟权限 */
    private void requestExactAlarmPermission() {
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            if (intent.resolveActivity(getPackageManager()) != null) {
                exactAlarmLauncher.launch(intent);
            } else {
                Toast.makeText(this, "无法打开权限设置，请手动到系统设置授权", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "requestExactAlarmPermission error", e);
            Toast.makeText(this, "授权失败，请手动到系统设置开启精确闹钟权限", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI();
        refreshStatus();
    }

    /**
     * 刷新状态：每次都检测权限，不再依赖"只提示一次"标志。
     * 覆盖安装后权限丢失会被立即发现并提示。
     */
    private void refreshStatus() {
        if (ringtoneHelper == null || tvStatus == null) return;
        try {
            boolean enabled = ringtoneHelper.isEnabled();
            boolean hasPermission = hasExactAlarmPermission();

            if (!enabled) {
                // 开关没开
                tvStatus.setText(R.string.status_disabled);
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_orange_dark));
                tvStatus.setBackgroundResource(R.drawable.status_bg_warn);
            } else if (!hasPermission) {
                // 开关开了但权限丢了 —— 明确提示，可点击授权
                tvStatus.setText(R.string.status_no_permission);
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_red_dark));
                tvStatus.setBackgroundResource(R.drawable.status_bg_warn);
                // 每次冷启动只主动引导一次，避免用户从设置返回未授权时反复弹窗
                if (!permissionPromptShown) {
                    permissionPromptShown = true;
                    requestExactAlarmPermission();
                }
            } else {
                // 一切正常：确保闹钟注册
                alarmScheduler.scheduleNextHour(this);
                tvStatus.setText(R.string.status_ok);
                tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark));
                tvStatus.setBackgroundResource(R.drawable.status_bg_ok);
                Log.d(TAG, "refreshStatus: alarm scheduled, status OK");
            }
        } catch (Exception e) {
            Log.e(TAG, "refreshStatus error", e);
        }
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
                    ringtone.setStreamType(android.media.AudioManager.STREAM_ALARM);
                    ringtone.play();
                    Toast.makeText(this, "正在播放预览...", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "previewRingtone error", e);
            Toast.makeText(this, "播放失败", Toast.LENGTH_SHORT).show();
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