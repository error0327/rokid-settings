package io.github.error0327.rokidsettings;

import android.provider.Settings;
import android.content.Intent;
import java.util.List;

final class SettingsCatalog {
    private static final String DO_NOT_DISTURB = "android.settings.ZEN_MODE_SETTINGS";
    enum Destination { COMPACT, ORIGINAL, POSITION, ENABLE_DEVELOPER }

    record Entry(int label, String action, Destination destination, List<Entry> children) {
        boolean isGroup() {
            return !children.isEmpty();
        }
    }

    static final List<Entry> ROOT = List.of(
            new Entry(R.string.display_position, null, Destination.POSITION, List.of()),
            group(R.string.developer_options,
                    page(R.string.browse_developer_options, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                    new Entry(R.string.enable_developer_options, null, Destination.ENABLE_DEVELOPER, List.of())),
            group(R.string.accessibility,
                    new Entry(R.string.touchpad_navigation_access, Settings.ACTION_ACCESSIBILITY_SETTINGS,
                            Destination.ORIGINAL, List.of()),
                    page(R.string.browse_accessibility, Settings.ACTION_ACCESSIBILITY_SETTINGS),
                    page(R.string.captions, Settings.ACTION_CAPTIONING_SETTINGS)),
            group(R.string.network_internet,
                    page(R.string.browse_network, Settings.ACTION_WIRELESS_SETTINGS),
                    page(R.string.wifi, Settings.ACTION_WIFI_SETTINGS),
                    page(R.string.wifi_advanced, Settings.ACTION_WIFI_IP_SETTINGS),
                    page(R.string.mobile_network, Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
                    page(R.string.hotspot, "android.settings.TETHER_SETTINGS"),
                    page(R.string.vpn, Settings.ACTION_VPN_SETTINGS),
                    page(R.string.data_usage, Settings.ACTION_DATA_USAGE_SETTINGS)),
            group(R.string.connected_devices,
                    page(R.string.browse_connected, Settings.ACTION_BLUETOOTH_SETTINGS),
                    page(R.string.connection_preferences, Settings.ACTION_NFC_SETTINGS),
                    page(R.string.cast, Settings.ACTION_CAST_SETTINGS)),
            group(R.string.apps,
                    page(R.string.browse_apps, Settings.ACTION_APPLICATION_SETTINGS),
                    page(R.string.default_apps, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                    page(R.string.unknown_apps, Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)),
            group(R.string.notifications,
                    page(R.string.browse_notifications, "android.settings.NOTIFICATION_SETTINGS"),
                    page(R.string.notification_history, "android.settings.NOTIFICATION_HISTORY"),
                    page(R.string.do_not_disturb, DO_NOT_DISTURB)),
            group(R.string.battery,
                    page(R.string.battery_usage, "android.intent.action.POWER_USAGE_SUMMARY"),
                    page(R.string.battery_saver, Settings.ACTION_BATTERY_SAVER_SETTINGS)),
            page(R.string.storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            group(R.string.sound,
                    page(R.string.browse_sound, Settings.ACTION_SOUND_SETTINGS),
                    page(R.string.do_not_disturb, DO_NOT_DISTURB)),
            group(R.string.display,
                    page(R.string.browse_display, Settings.ACTION_DISPLAY_SETTINGS),
                    page(R.string.night_light, Settings.ACTION_NIGHT_DISPLAY_SETTINGS),
                    page(R.string.wallpaper, Intent.ACTION_SET_WALLPAPER)),
            group(R.string.security_privacy,
                    page(R.string.security, Settings.ACTION_SECURITY_SETTINGS),
                    page(R.string.privacy, Settings.ACTION_PRIVACY_SETTINGS),
                    page(R.string.location, Settings.ACTION_LOCATION_SOURCE_SETTINGS)),
            group(R.string.accounts,
                    page(R.string.browse_accounts, Settings.ACTION_SYNC_SETTINGS),
                    page(R.string.add_account, Settings.ACTION_ADD_ACCOUNT)),
            group(R.string.system,
                    page(R.string.languages, Settings.ACTION_LOCALE_SETTINGS),
                    page(R.string.keyboard, Settings.ACTION_INPUT_METHOD_SETTINGS),
                    page(R.string.date_and_time, Settings.ACTION_DATE_SETTINGS),
                    page(R.string.backup, "android.settings.BACKUP_AND_RESET_SETTINGS"),
                    page(R.string.about_device, Settings.ACTION_DEVICE_INFO_SETTINGS)),
            page(R.string.about_device, Settings.ACTION_DEVICE_INFO_SETTINGS),
            page(R.string.browse_every_setting, Settings.ACTION_SETTINGS),
            new Entry(R.string.all_android_settings, Settings.ACTION_SETTINGS,
                    Destination.ORIGINAL, List.of()));

    private SettingsCatalog() {}

    private static Entry page(int label, String action) {
        return new Entry(label, action, Destination.COMPACT, List.of());
    }

    private static Entry group(int label, Entry... entries) {
        return new Entry(label, null, Destination.COMPACT, List.of(entries));
    }
}
