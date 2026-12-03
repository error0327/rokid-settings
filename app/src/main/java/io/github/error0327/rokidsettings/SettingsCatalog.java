package io.github.error0327.rokidsettings;

import android.provider.Settings;
import java.util.List;

final class SettingsCatalog {
    enum Destination { COMPACT, ORIGINAL, POSITION, ENABLE_DEVELOPER, SETUP_NAVIGATION }

    record Entry(int label, String action, Destination destination) {}

    static final List<Entry> ROOT = List.of(
            new Entry(R.string.display_position, null, Destination.POSITION),
            new Entry(R.string.developer_options, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                    Destination.COMPACT),
            new Entry(R.string.enable_developer_options, null, Destination.ENABLE_DEVELOPER),
            new Entry(R.string.touchpad_navigation_access, Settings.ACTION_ACCESSIBILITY_SETTINGS,
                    Destination.SETUP_NAVIGATION),
            new Entry(R.string.all_android_settings, Settings.ACTION_SETTINGS, Destination.ORIGINAL));

    private SettingsCatalog() {}
}
