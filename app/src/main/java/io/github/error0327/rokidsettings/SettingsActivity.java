package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;
import android.widget.Toast;

public final class SettingsActivity extends Activity {
    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Intent intent = new Intent(Settings.ACTION_SETTINGS);
        ResolveInfo target = getPackageManager().resolveActivity(intent, PackageManager.MATCH_SYSTEM_ONLY);
        if (target != null) {
            intent.setClassName(target.activityInfo.packageName, target.activityInfo.name);
            try {
                startActivity(intent);
                if (!navigationEnabled()) {
                    Toast.makeText(this, R.string.setup_accessibility, Toast.LENGTH_LONG).show();
                }
                finish();
                return;
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                // Firmware may remove or restrict a system activity.
            }
        }
        Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_LONG).show();
        finish();
    }

    private boolean navigationEnabled() {
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        for (AccessibilityServiceInfo info :
                manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            var service = info.getResolveInfo().serviceInfo;
            if (getPackageName().equals(service.packageName)
                    && SettingsNavigationService.class.getName().equals(service.name)) return true;
        }
        return false;
    }
}
