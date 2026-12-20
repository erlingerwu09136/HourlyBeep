package com.example.hourlybeep;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.database.Cursor;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.preference.PreferenceManager;
import android.provider.OpenableColumns;
import android.util.Log;

import java.util.List;

public class RingtoneHelper {
    private static final String TAG = "HourlyBeep/RingtoneHelper";
    private static final String PREF_RINGTONE_URI = "pref_ringtone_uri";
    private static final String PREF_RINGTONE_CUSTOM = "pref_ringtone_custom";
    private static final String PREF_ENABLED = "pref_enabled";
    private static final String PREF_ASKED_EXACT = "pref_asked_exact";

    private final SharedPreferences prefs;
    private final Context appContext;

    public RingtoneHelper(Context context) {
        appContext = context.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(appContext);
    }

    /** 当前铃声 URI；自定义文件若已失去读权限则回退系统默认 */
    public Uri getRingtoneUri() {
        String uriString = prefs.getString(PREF_RINGTONE_URI, null);
        if (uriString != null && !uriString.isEmpty()) {
            try {
                Uri uri = Uri.parse(uriString);
                if (!isCustom() || hasPersistedReadPermission(uri)) return uri;
                Log.w(TAG, "Custom ringtone permission lost: " + uriString);
            } catch (Exception e) {
                Log.w(TAG, "Invalid saved ringtone URI: " + uriString);
            }
        }
        try {
            Uri defaultUri = RingtoneManager.getActualDefaultRingtoneUri(
                    appContext, RingtoneManager.TYPE_ALARM);
            if (defaultUri != null) return defaultUri;
        } catch (Exception ignored) {
        }
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
    }

    /** 保存铃声 URI。custom=true 表示来自 SAF 本地文件，需要持久化读权限 */
    public void setRingtoneUri(Uri uri, boolean custom) {
        prefs.edit()
                .putString(PREF_RINGTONE_URI, uri != null ? uri.toString() : "")
                .putBoolean(PREF_RINGTONE_CUSTOM, uri != null && custom)
                .apply();
    }

    public void setRingtoneUri(Uri uri) {
        setRingtoneUri(uri, false);
    }

    public boolean isCustom() {
        return prefs.getBoolean(PREF_RINGTONE_CUSTOM, false);
    }

    /** 检查 SAF 授权是否还在（文件被移动/权限被手动撤销时会失效） */
    private boolean hasPersistedReadPermission(Uri uri) {
        try {
            List<UriPermission> perms = appContext.getContentResolver().getPersistedUriPermissions();
            for (UriPermission p : perms) {
                if (p.isReadPermission() && p.getUri().equals(uri)) return true;
            }
        } catch (Exception e) {
            Log.w(TAG, "check persisted permission failed", e);
        }
        return false;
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

    /** 显示名：自定义文件优先取文件名，系统铃声取 Ringtone 标题 */
    public String getRingtoneTitle(Context context, Uri uri) {
        if (uri == null) return context.getString(R.string.default_ringtone);
        if (isCustom()) {
            String name = queryDisplayName(context, uri);
            if (name != null) return name;
        }
        try {
            Ringtone r = RingtoneManager.getRingtone(context, uri);
            if (r != null) {
                String title = r.getTitle(context);
                if (title != null && !title.isEmpty()) return title;
            }
        } catch (Exception ignored) {
        }
        String name = queryDisplayName(context, uri);
        return name != null ? name : context.getString(R.string.default_ringtone);
    }

    private String queryDisplayName(Context context, Uri uri) {
        Cursor c = null;
        try {
            c = context.getContentResolver().query(uri, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = c.getString(idx);
                    if (name != null && !name.isEmpty()) return name;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) {}
            }
        }
        return null;
    }
}
