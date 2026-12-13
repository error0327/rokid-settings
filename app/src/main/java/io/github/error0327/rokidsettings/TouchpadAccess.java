package io.github.error0327.rokidsettings;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;

/** Recover only a previously connected service, in response to a foreground shortcut. */
final class TouchpadAccess {
    private static final String SERVICES = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES;
    private static final String WAS_CONNECTED = "touchpad_was_connected";
    private static final long BIND_TIMEOUT_MS = 3000;
    private final View panel;
    private Runnable pending;

    TouchpadAccess(View panel) {
        this.panel = panel;
    }

    static void rememberConnection(Context context, boolean connected) {
        context.getSharedPreferences("navigation", Context.MODE_PRIVATE)
                .edit().putBoolean(WAS_CONNECTED, connected).apply();
    }

    private static boolean containsService(Context context, String services) {
        if (services == null) return false;
        ComponentName touchpad = new ComponentName(context, SettingsNavigationService.class);
        for (String service : services.split(":")) {
            if (touchpad.equals(ComponentName.unflattenFromString(service))) return true;
        }
        return false;
    }

    static boolean isEnabled(Context context) {
        return containsService(context, Settings.Secure.getString(context.getContentResolver(), SERVICES));
    }

    private static boolean canRestore(Context context) {
        return context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED && context.getSharedPreferences("navigation",
                Context.MODE_PRIVATE).getBoolean(WAS_CONNECTED, false);
    }

    static boolean available(Context context) {
        return SettingsNavigationService.isConnected() || isEnabled(context) || canRestore(context);
    }

    private boolean ensureEnabled() {
        Context context = panel.getContext();
        String services = Settings.Secure.getString(context.getContentResolver(), SERVICES);
        if (containsService(context, services)) return true;
        if (!canRestore(context)) return false;

        String name = new ComponentName(context, SettingsNavigationService.class).flattenToString();
        String updated = services == null || services.isEmpty() ? name : services + ":" + name;
        try {
            return Settings.Secure.putString(context.getContentResolver(), SERVICES, updated);
        } catch (SecurityException denied) {
            return false;
        }
    }

    void afterConnectionAttempt(Runnable action) {
        if (pending != null) return;
        if (SettingsNavigationService.isConnected() || !ensureEnabled()) {
            action.run();
            return;
        }
        // Enabling the component and Android binding the service are asynchronous.
        long deadline = SystemClock.uptimeMillis() + BIND_TIMEOUT_MS;
        pending = new Runnable() {
            @Override public void run() {
                if (SettingsNavigationService.isConnected() || SystemClock.uptimeMillis() >= deadline) {
                    pending = null;
                    action.run();
                } else {
                    panel.postDelayed(this, 80);
                }
            }
        };
        panel.post(pending);
    }

    void cancel() {
        if (pending != null) panel.removeCallbacks(pending);
        pending = null;
    }
}
