package io.github.error0327.rokidsettings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends Activity {
    private static final String ENABLE_DEVELOPER_OPTIONS = "enable_developer_options";
    private static final List<Shortcut> SHORTCUTS = List.of(
            new Shortcut(R.string.display_position, null),
            new Shortcut(R.string.developer_options, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            new Shortcut(R.string.accessibility, Settings.ACTION_ACCESSIBILITY_SETTINGS),
            new Shortcut(R.string.enable_developer_options, ENABLE_DEVELOPER_OPTIONS),
            new Shortcut(R.string.wifi, Settings.ACTION_WIFI_SETTINGS),
            new Shortcut(R.string.bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
            new Shortcut(R.string.display, Settings.ACTION_DISPLAY_SETTINGS),
            new Shortcut(R.string.sound, Settings.ACTION_SOUND_SETTINGS),
            new Shortcut(R.string.apps, Settings.ACTION_APPLICATION_SETTINGS),
            new Shortcut(R.string.storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            new Shortcut(R.string.date_and_time, Settings.ACTION_DATE_SETTINGS),
            new Shortcut(R.string.about_device, Settings.ACTION_DEVICE_INFO_SETTINGS),
            new Shortcut(R.string.all_android_settings, Settings.ACTION_SETTINGS));

    private final List<Shortcut> available = new ArrayList<>();
    private final SwipeGate swipes = new SwipeGate();
    private NavigationPanel panel;
    private int selection;
    private int position;
    private int previewPosition;
    private boolean editingPosition;
    private boolean openingPage;
    private boolean unavailable;
    private boolean showFullMenuOnResume;
    private boolean returningFromAccessibility;
    private boolean continueDeveloperSetup;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        showFullMenuOnResume = state == null;
        for (Shortcut shortcut : SHORTCUTS) {
            if (shortcut.action() == null || shortcut.label() == R.string.accessibility
                    || shortcut.label() == R.string.developer_options
                    || ENABLE_DEVELOPER_OPTIONS.equals(shortcut.action())
                    || NativeSettings.resolve(this, shortcut.action()) != null) {
                available.add(shortcut);
            }
        }
        int savedLabel = state == null ? R.string.accessibility : state.getInt("selected_label");
        selection = Math.min(1, available.size() - 1);
        for (int i = 0; i < available.size(); i++) {
            if (available.get(i).label() == savedLabel) {
                selection = i;
                break;
            }
        }
        if (state != null) {
            editingPosition = state.getBoolean("editing_position");
            previewPosition = state.getInt("preview_position");
            returningFromAccessibility = state.getBoolean("returning_from_accessibility");
            continueDeveloperSetup = state.getBoolean("continue_developer_setup");
        }
        position = NavigationPanel.loadPosition(this);
        panel = new NavigationPanel(this, this::handleKey, swipes::reset);
        panel.setMenuActions(() -> step(-1), this::activate, () -> step(1));
        setContentView(panel);
        panel.requestFocus();
        showMenu();
    }

    @Override
    protected void onResume() {
        super.onResume();
        openingPage = false;
        SettingsNavigationService.setFullSettingsOpen(false);
        position = NavigationPanel.loadPosition(this);
        boolean openMirror = showFullMenuOnResume || returningFromAccessibility;
        boolean resumeDeveloper = returningFromAccessibility && continueDeveloperSetup;
        boolean developerStarted = resumeDeveloper
                && SettingsNavigationService.clearDeveloperConsentRequest();
        showFullMenuOnResume = false;
        returningFromAccessibility = false;
        continueDeveloperSetup = false;
        if (resumeDeveloper && !developerStarted && SettingsNavigationService.isConnected()
                && openPage(ENABLE_DEVELOPER_OPTIONS)) return;
        if (openMirror && SettingsNavigationService.isConnected() && openPage(Settings.ACTION_SETTINGS)) return;
        showMenu();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("selected_label", available.get(selection).label());
        state.putBoolean("editing_position", editingPosition);
        state.putInt("preview_position", previewPosition);
        state.putBoolean("returning_from_accessibility", returningFromAccessibility);
        state.putBoolean("continue_developer_setup", continueDeveloperSetup);
    }

    private boolean handleKey(KeyEvent event) {
        int direction = SettingsKeys.direction(event.getKeyCode());
        boolean confirm = SettingsKeys.select(event.getKeyCode());
        boolean cancel = editingPosition && event.getKeyCode() == KeyEvent.KEYCODE_BACK;
        if (direction == 0 && !confirm && !cancel) return false;
        if (cancel) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                editingPosition = false;
                showMenu();
            }
            return true;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (confirm && event.getRepeatCount() == 0) activate();
            if (direction != 0 && swipes.accept(direction, event.getRepeatCount(), event.getEventTime())) {
                step(direction);
            }
        }
        return true;
    }

    private void step(int direction) {
        if (openingPage) return;
        unavailable = false;
        if (editingPosition) {
            previewPosition = NavigationPanel.clampPosition(previewPosition + direction);
        } else {
            selection = Math.max(0, Math.min(available.size() - 1, selection + direction));
        }
        showMenu();
    }

    private void activate() {
        if (openingPage) return;
        if (editingPosition) {
            position = previewPosition;
            NavigationPanel.savePosition(this, position);
            editingPosition = false;
        } else {
            Shortcut shortcut = available.get(selection);
            if (shortcut.action() == null) {
                previewPosition = position;
                editingPosition = true;
            } else {
                unavailable = !openPage(shortcut.action());
            }
        }
        showMenu();
    }

    private boolean openPage(String action) {
        Intent intent = ENABLE_DEVELOPER_OPTIONS.equals(action) ? null : NativeSettings.resolve(this, action);
        boolean needsDeveloperSetup = ENABLE_DEVELOPER_OPTIONS.equals(action)
                || (Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS.equals(action) && intent == null);
        boolean enabled = SettingsNavigationService.isConnected();
        if (needsDeveloperSetup && SettingsNavigationService.startDeveloperSetup(this)) {
            openingPage = true;
            return true;
        }
        if (needsDeveloperSetup) {
            action = enabled ? Settings.ACTION_DEVICE_INFO_SETTINGS : Settings.ACTION_ACCESSIBILITY_SETTINGS;
            intent = NativeSettings.resolve(this, action);
        }
        if (intent == null && needsDeveloperSetup && !enabled) {
            action = Settings.ACTION_DEVICE_INFO_SETTINGS;
            intent = NativeSettings.resolve(this, action);
        }
        if (intent == null) return false;
        returningFromAccessibility = !enabled && Settings.ACTION_ACCESSIBILITY_SETTINGS.equals(action);
        continueDeveloperSetup = needsDeveloperSetup && returningFromAccessibility;
        SettingsNavigationService.setFullSettingsOpen(enabled && Settings.ACTION_SETTINGS.equals(action));
        try {
            openingPage = true;
            if (continueDeveloperSetup) SettingsNavigationService.requestDeveloperSetupAfterConsent();
            startActivity(intent);
            if (needsDeveloperSetup) {
                int hint = continueDeveloperSetup ? R.string.developer_accessibility_help
                        : R.string.developer_build_number_help;
                Toast.makeText(this, hint, Toast.LENGTH_LONG).show();
            }
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailablePage) {
            if (continueDeveloperSetup) SettingsNavigationService.clearDeveloperConsentRequest();
            openingPage = false;
            returningFromAccessibility = false;
            continueDeveloperSetup = false;
            SettingsNavigationService.setFullSettingsOpen(false);
            return false;
        }
    }

    private void showMenu() {
        if (editingPosition) {
            panel.show(getText(R.string.display_position),
                    previewPosition > 0 ? getString(R.string.raise_panel) : "",
                    getString(R.string.display_position_value, previewPosition + 1,
                            NavigationPanel.POSITION_COUNT),
                    previewPosition < NavigationPanel.POSITION_COUNT - 1 ? getString(R.string.lower_panel) : "",
                    getString(R.string.display_position_help), previewPosition);
            return;
        }
        int currentLabel = available.get(selection).label();
        int hint = unavailable ? R.string.control_unavailable
                : currentLabel == R.string.accessibility && !SettingsNavigationService.isConnected()
                ? R.string.mirror_setup_hint
                : currentLabel == R.string.developer_options ? R.string.developer_options_hint
                : R.string.navigation_help;
        panel.show(getText(R.string.shortcuts_title), labelAt(selection - 1), getString(currentLabel),
                labelAt(selection + 1), getString(hint), position);
    }

    private String labelAt(int index) {
        return index < 0 || index >= available.size() ? "" : getString(available.get(index).label());
    }

    private record Shortcut(int label, String action) {}
}
