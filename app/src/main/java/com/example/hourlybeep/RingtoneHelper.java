package com.example.hourlybeep;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;
import android.preference.PreferenceManager;
import android.util.Log;

public class RingtoneHelper {
    private static final String TAG = "HourlyBeep/RingtoneHelper";
    private static final String PREF_RINGTONE_URI = "pref_ringtone_uri";
    private static final String PREF_ENABLED = "pref_enabled";
    private static final String PREF_ASKED_EXACT = "pref_asked_exact";

    private final SharedPreferences prefs;
    private final Context appContext;

    public RingtoneHelper(Context context) {
        appContext = context.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(appContext);
    }

    /** 系统默认闹钟铃声（最稳定，不会因授权失效而播放失败） */
    private Uri getSystemDefaultAlarm() {
        try {
            Uri uri = RingtoneManager.getActualDefaultRingtoneUri(appContext, RingtoneManager.TYPE_ALARM);
            if (uri != null) return uri;
        } catch (Exception e) {
            Log.e(TAG, "getActualDefaultRingtoneUri failed", e);
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
    }

    /** 检查某个 URI 当前是否还能正常读取/播放 */
    public boolean isUriPlayable(Uri uri) {
        if (uri == null) return false;
        try {
            // 尝试用 ContentResolver 打开，验证读取权限是否仍有效
            ContentResolver cr = appContext.getContentResolver();
            android.os.ParcelFileDescriptor pfd = cr.openFileDescriptor(uri, "r");
            if (pfd != null) {
                pfd.close();
                return true;
            }
        } catch (Exception e) {
            Log.w(TAG, "URI not playable (permission may have expired): " + uri, e);
            return false;
        }
        return false;
    }

    /** 获取当前应播放的铃声 URI：优先用户选择（若仍有效），否则回退系统默认 */
    public Uri getRingtoneUri() {
        String uriString = prefs.getString(PREF_RINGTONE_URI, null);
        if (uriString != null && !uriString.isEmpty()) {
            try {
                Uri uri = Uri.parse(uriString);
                if (isUriPlayable(uri)) {
                    return uri;
                }
                Log.w(TAG, "Saved ringtone no longer playable, falling back to system default");
            } catch (Exception e) {
                Log.w(TAG, "Invalid saved URI", e);
            }
        }
        return getSystemDefaultAlarm();
    }

    /** 保存选中的铃声 URI，并尽量持久化读取授权 */
    public void setRingtoneUri(Uri uri) {
        if (uri != null) {
            try {
                int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
                appContext.getContentResolver().takePersistableUriPermission(uri, flags);
            } catch (Exception e) {
                // 某些 provider 不支持持久化授权，忽略；播放时会自动回退系统默认
                Log.d(TAG, "takePersistableUriPermission not supported", e);
            }
            prefs.edit().putString(PREF_RINGTONE_URI, uri.toString()).apply();
        } else {
            prefs.edit().putString(PREF_RINGTONE_URI, "").apply();
        }
    }

    /** 清除自定义铃声，恢复系统默认 */
    public void clearCustomRingtone() {
        prefs.edit().putString(PREF_RINGTONE_URI, "").apply();
    }

    public boolean isEnabled() {
        return prefs.getBoolean(PREF_ENABLED, false);
    }

    public void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(PREF_ENABLED, enabled).apply();
    }

    public boolean isAskedExact() {
        return prefs.getBoolean(PREF_ASKED_EXACT, false);
    }

    public void setAskedExact(boolean asked) {
        prefs.edit().putBoolean(PREF_ASKED_EXACT, asked).apply();
    }

    public String getRingtoneTitle(Context context, Uri uri) {
        if (uri == null) return context.getString(R.string.default_ringtone);
        try {
            android.media.Ringtone r = RingtoneManager.getRingtone(context, uri);
            if (r != null) return r.getTitle(context);
        } catch (Exception e) {
            Log.d(TAG, "getRingtoneTitle failed", e);
        }
        return context.getString(R.string.default_ringtone);
    }
}