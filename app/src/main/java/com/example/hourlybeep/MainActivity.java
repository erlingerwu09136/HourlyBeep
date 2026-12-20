package com.example.hourlybeep;

import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_RINGTONE = 1001;
    private static final int REQUEST_EXACT_ALARM = 1002;

    private RingtoneHelper ringtoneHelper;
    private AlarmScheduler alarmScheduler;

    private Switch switchEnabled;
    private Button btnSelectRingtone;
    private Button btnPreviewRingtone;
    private Button btnTestNow;
    private TextView tvCurrentRingtone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ringtoneHelper = new RingtoneHelper(this);
        alarmScheduler = new AlarmScheduler();

        initViews();
        updateUI();
        checkExactAlarmPermission();
    }

    private void initViews() {
        switchEnabled = findViewById(R.id.switch_enabled);
        btnSelectRingtone = findViewById(R.id.btn_select_ringtone);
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

        btnPreviewRingtone.setOnClickListener(v -> previewRingtone());

        btnTestNow.setOnClickListener(v -> {
            Toast.makeText(this, "测试播放...", Toast.LENGTH_SHORT).show();
            alarmScheduler.triggerNow(this);
        });
    }

    private void openRingtonePicker() {
        Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM);
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择整点提醒铃声");
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, ringtoneHelper.getRingtoneUri());
        startActivityForResult(intent, REQUEST_RINGTONE);
    }

    private void previewRingtone() {
        Uri uri = ringtoneHelper.getRingtoneUri();
        if (uri != null) {
            try {
                android.media.Ringtone ringtone = RingtoneManager.getRingtone(this, uri);
                ringtone.play();
                Toast.makeText(this, "正在播放预览...", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "播放失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_RINGTONE && resultCode == Activity.RESULT_OK) {
            Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (uri != null) {
                ringtoneHelper.setRingtoneUri(uri);
                updateUI();
                Toast.makeText(this, "铃声已设置", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkExactAlarmPermission();
        updateUI();
    }

    private void checkExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                // 跳转到设置页面请求权限
                Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                startActivityForResult(intent, REQUEST_EXACT_ALARM);
            }
        }
    }

    private void updateUI() {
        boolean enabled = ringtoneHelper.isEnabled();
        switchEnabled.setChecked(enabled);

        Uri uri = ringtoneHelper.getRingtoneUri();
        String title = ringtoneHelper.getRingtoneTitle(this, uri);
        tvCurrentRingtone.setText("当前铃声: " + title);

        btnSelectRingtone.setEnabled(enabled);
        btnPreviewRingtone.setEnabled(enabled);
        btnTestNow.setEnabled(enabled);
    }
}