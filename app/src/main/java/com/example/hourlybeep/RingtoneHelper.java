package com.example.hourlybeep;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;
import android.preference.PreferenceManager;

public class RingtoneHelper {
    private static final String PREF_RINGTONE_URI = "pref_ringtone_uri";
    private static final String PREF_ENABLED = "pref_enabled";

    private final SharedPreferences prefs;

    public RingtoneHelper(Context context) {
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
    }

    /** 获取当前选中的铃声 URI，未设置则返回系统默认闹钟铃声 */
    public Uri getRingtoneUri() {
        String uriString = prefs.getString(PREF_RINGTONE_URI, null);
        if (uriString != null && !uriString.isEmpty()) {
            return Uri.parse(uriString);
        }
        return RingtoneManager.getActualDefaultRingtoneUri(
                null, RingtoneManager.TYPE_ALARM);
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

    /** 获取铃声标题（用于显示） */
    public String getRingtoneTitle(Context context, Uri uri) {
        if (uri == null) return context.getString(R.string.default_ringtone);
        try {
            return RingtoneManager.getRingtone(context, uri).getTitle(context);
        } catch (Exception e) {
            return context.getString(R.string.default_ringtone);
        }
    }
}