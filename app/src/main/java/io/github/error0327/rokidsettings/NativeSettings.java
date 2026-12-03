package io.github.error0327.rokidsettings;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;

final class NativeSettings {
    private NativeSettings() {}

    static boolean developerOptionsEnabled(Context context) {
        return Settings.Global.getInt(context.getContentResolver(),
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0;
    }

    static Intent resolve(Context context, String action) {
        Intent intent = new Intent(action);
        int flags = PackageManager.MATCH_SYSTEM_ONLY;
        if (!Settings.ACTION_ACCESSIBILITY_SETTINGS.equals(action)) {
            flags |= PackageManager.MATCH_DEFAULT_ONLY;
        }
        ResolveInfo info = context.getPackageManager().resolveActivity(intent, flags);
        // Resolution already accounts for components enabled through a per-user override.
        if (info == null || !info.activityInfo.exported) return null;
        return intent.setClassName(info.activityInfo.packageName, info.activityInfo.name);
    }
}
