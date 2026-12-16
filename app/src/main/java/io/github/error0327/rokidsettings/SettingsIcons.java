package io.github.error0327.rokidsettings;

import java.util.Locale;

final class SettingsIcons {
    private SettingsIcons() {}

    static int forRow(String title, boolean category) {
        return switch (title.toLowerCase(Locale.ROOT)) {
            case "mouse" -> R.drawable.ic_mouse;
            case "search settings" -> android.R.drawable.ic_menu_search;
            case "network & internet", "wi-fi" -> android.R.drawable.ic_menu_compass;
            case "connected devices", "bluetooth" -> android.R.drawable.stat_sys_data_bluetooth;
            case "apps", "default apps" -> android.R.drawable.ic_menu_sort_by_size;
            case "notifications", "notification history" -> android.R.drawable.ic_dialog_email;
            case "battery", "battery saver" -> android.R.drawable.ic_lock_idle_charging;
            case "storage" -> android.R.drawable.ic_menu_save;
            case "sound", "sound & vibration" -> android.R.drawable.ic_lock_silent_mode_off;
            case "display", "display & touch" -> android.R.drawable.ic_menu_view;
            case "wallpaper", "wallpaper & style" -> android.R.drawable.ic_menu_gallery;
            case "accessibility" -> android.R.drawable.ic_menu_crop;
            case "security", "security & privacy", "privacy" -> android.R.drawable.ic_lock_lock;
            case "location" -> android.R.drawable.ic_menu_mylocation;
            case "safety & emergency" -> android.R.drawable.stat_sys_warning;
            case "passwords & accounts", "passwords, passkeys & accounts" -> android.R.drawable.ic_menu_myplaces;
            case "system", "developer options" -> android.R.drawable.ic_menu_preferences;
            case "about phone", "about device", "about tablet" -> android.R.drawable.ic_menu_info_details;
            default -> category ? android.R.drawable.ic_menu_manage : 0;
        };
    }
}
