package com.example.hourlybeep;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;
import android.preference.PreferenceManager;

public class RingtoneHelper {
    private static final String PREF_RINGTONE_URI = "pref_ringtone_uri";
    private static final String PREF_ENABLED = "pref_enabled";
    private static final String PREF_ASKED_EXACT = "pref_asked_exact";

    private final SharedPreferences prefs;
    private final Context appContext;

    public RingtoneHelper(Context context) {
        appContext = context.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(appContext);
    }

    /** 获取当前选中的铃声 URI，未设置则返回系统默认闹钟铃声 */
    public Uri getRingtoneUri() {
        String uriString = prefs.getString(PREF_RINGTONE_URI, null);
        if (uriString != null && !uriString.isEmpty()) {
            try {
                return Uri.parse(uriString);
            } catch (Exception e) {
                // 无效的 URI，回退到默认
            }
        }
        try {
            // 必须用真实的 Context，不能传 null
            Uri defaultUri = RingtoneManager.getActualDefaultRingtoneUri(
                    appContext, RingtoneManager.TYPE_ALARM);
            if (defaultUri != null) return defaultUri;
        } catch (Exception e) {
            // 某些机型可能获取失败
        }
        // 最终回退到系统 Uri
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
    }

    /** 保存选中的铃声 URI */
    public void setRingtoneUri(Uri uri) {
        prefs.edit().putString(PREF_RINGTONE_URI, uri != null ? uri.toString() : "").apply();
    }

    /** 获取开关状态 */
    public boolean isEnabled() {
        return prefs.getBoolean(PREF_ENABLED, false);
    }

    /** 设置开关状态 */
    public void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(PREF_ENABLED, enabled).apply();
    }

    /** 是否已引导过精确闹钟权限 */
    public boolean isAskedExact() {
        return prefs.getBoolean(PREF_ASKED_EXACT, false);
    }

    /** 标记已引导过精确闹钟权限 */
    public void setAskedExact(boolean asked) {
        prefs.edit().putBoolean(PREF_ASKED_EXACT, asked).apply();
    }

    /** 获取铃声标题（用于显示） */
    public String getRingtoneTitle(Context context, Uri uri) {
        if (uri == null) return context.getString(R.string.default_ringtone);
        try {
            android.media.Ringtone r = RingtoneManager.getRingtone(context, uri);
            if (r != null) return r.getTitle(context);
        } catch (Exception e) {
            // 忽略
        }
        return context.getString(R.string.default_ringtone);
    }
}