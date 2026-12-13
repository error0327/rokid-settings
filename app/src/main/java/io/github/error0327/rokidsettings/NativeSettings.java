package io.github.error0327.rokidsettings;

import android.content.Context;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;

final class NativeSettings {
    private NativeSettings() {}

    static Intent shortcut(Context context, String target, String preferenceKey) {
        if (target.isEmpty()) return null;
        Intent intent;
        if (target.startsWith("com.android.settings/") || target.equals("com.android.traceur/.MainActivity")) {
            intent = new Intent().setComponent(ComponentName.unflattenFromString(target));
            ResolveInfo info = context.getPackageManager().resolveActivity(intent, 0);
            if (info == null || !info.activityInfo.exported || (info.activityInfo.permission != null
                    && context.checkSelfPermission(info.activityInfo.permission) != PackageManager.PERMISSION_GRANTED))
                return null;
        } else {
            intent = resolve(context, target);
            if (intent == null) return null;
        }
        if (!preferenceKey.isEmpty()) {
            Bundle args = new Bundle();
            args.putString(":settings:fragment_args_key", preferenceKey);
            intent.putExtra(":settings:show_fragment_args", args);
            intent.putExtra(":settings:fragment_args_key", preferenceKey);
        }
        return intent;
    }

    static boolean developerOptionsEnabled(Context context) {
        return Settings.Global.getInt(context.getContentResolver(),
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0;
    }

    static Intent touchpadSettings(Context context) {
        return shortcut(context, Settings.ACTION_ACCESSIBILITY_SETTINGS,
                new ComponentName(context, SettingsNavigationService.class).flattenToString());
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
