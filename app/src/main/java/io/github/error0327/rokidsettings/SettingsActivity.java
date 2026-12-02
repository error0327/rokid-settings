package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class SettingsActivity extends Activity {
    private Button enable;
    private Button open;
    private boolean launched;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        launched = state != null && state.getBoolean("launched");

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(20), dp(16), dp(20), dp(16));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings);
        column.addView(gear, dp(56), dp(56));
        TextView title = addText(column, R.string.app_name, 26);
        title.setAccessibilityHeading(true);
        addText(column, R.string.setup_help, 17);
        addText(column, R.string.setup_accessibility, 16);
        enable = addButton(column, R.string.enable_navigation,
                () -> openSystemPage(Settings.ACTION_ACCESSIBILITY_SETTINGS,
                        R.string.accessibility_unavailable));
        open = addButton(column, R.string.open_settings, this::openSettings);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);
        enable.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!launched && navigationEnabled()) {
            openSettings();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("launched", launched);
        super.onSaveInstanceState(state);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int direction = SettingsKeys.direction(event.getKeyCode());
        if (direction == 0) return super.dispatchKeyEvent(event);
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            View next = direction > 0 ? open : enable;
            next.requestFocus();
        }
        return true;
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

    private void openSettings() {
        if (openSystemPage(Settings.ACTION_SETTINGS, R.string.settings_unavailable)) {
            launched = true;
            finish();
        }
    }

    private boolean openSystemPage(String action, int error) {
        Intent intent = new Intent(action);
        ResolveInfo target = getPackageManager().resolveActivity(intent, PackageManager.MATCH_SYSTEM_ONLY);
        if (target != null) {
            intent.setClassName(target.activityInfo.packageName, target.activityInfo.name);
            try {
                startActivity(intent);
                return true;
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                // Firmware may remove or restrict a system activity.
            }
        }
        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
        return false;
    }

    private TextView addText(LinearLayout column, int text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setPadding(0, 0, 0, dp(8));
        column.addView(view);
        return view;
    }

    private Button addButton(LinearLayout column, int label, Runnable click) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setOnClickListener(view -> click.run());
        column.addView(button);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
