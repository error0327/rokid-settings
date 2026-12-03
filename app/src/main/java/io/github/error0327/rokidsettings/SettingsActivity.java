package io.github.error0327.rokidsettings;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.widget.Toast;
import io.github.error0327.rokidsettings.SettingsCatalog.Destination;
import io.github.error0327.rokidsettings.SettingsCatalog.Entry;
import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends Activity {
    private final List<Entry> available = new ArrayList<>();
    private final SwipeGate swipes = new SwipeGate();
    private NavigationPanel panel;
    private Entry group;
    private int selection;
    private int position;
    private int previewPosition;
    private boolean editingPosition;
    private boolean openingPage;
    private boolean unavailable;
    private boolean continueFullBrowse;
    private boolean continueDeveloperSetup;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        int groupLabel = state == null ? 0 : state.getInt("group_label");
        group = SettingsCatalog.ROOT.stream().filter(entry -> entry.isGroup()
                && entry.label() == groupLabel && isAvailable(entry)).findFirst().orElse(null);
        loadRows(state == null ? R.string.developer_options : state.getInt("selected_label"));
        if (state != null) {
            editingPosition = state.getBoolean("editing_position");
            previewPosition = state.getInt("preview_position");
            continueFullBrowse = state.getBoolean("continue_full_browse");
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
        boolean openMirror = continueFullBrowse;
        boolean resumeDeveloper = continueDeveloperSetup;
        boolean developerStarted = resumeDeveloper
                && SettingsNavigationService.clearDeveloperConsentRequest();
        continueFullBrowse = false;
        continueDeveloperSetup = false;
        if (resumeDeveloper && !developerStarted && SettingsNavigationService.isConnected()
                && openPage(null, Destination.ENABLE_DEVELOPER)) return;
        if (openMirror && SettingsNavigationService.isConnected()
                && openPage(Settings.ACTION_SETTINGS, Destination.COMPACT)) return;
        showMenu();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("selected_label", available.get(selection).label());
        state.putInt("group_label", group == null ? 0 : group.label());
        state.putBoolean("editing_position", editingPosition);
        state.putInt("preview_position", previewPosition);
        state.putBoolean("continue_full_browse", continueFullBrowse);
        state.putBoolean("continue_developer_setup", continueDeveloperSetup);
    }

    private boolean handleKey(KeyEvent event) {
        int direction = SettingsKeys.direction(event.getKeyCode());
        boolean confirm = SettingsKeys.select(event.getKeyCode());
        boolean cancel = (editingPosition || group != null) && event.getKeyCode() == KeyEvent.KEYCODE_BACK;
        if (direction == 0 && !confirm && !cancel) return false;
        if (cancel) {
            if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                backInMenu();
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

    @Override
    public void onBackPressed() {
        if (editingPosition || group != null) backInMenu();
        else super.onBackPressed();
    }

    private void backInMenu() {
        if (editingPosition) {
            editingPosition = false;
        } else if (group != null) {
            int groupLabel = group.label();
            group = null;
            loadRows(groupLabel);
        }
        unavailable = false;
        showMenu();
    }

    private void loadRows(int selectedLabel) {
        available.clear();
        List<Entry> source = group == null ? SettingsCatalog.ROOT : group.children();
        source.stream().filter(this::isAvailable).forEach(available::add);
        selection = 0;
        for (int i = 0; i < available.size(); i++) {
            if (available.get(i).label() == selectedLabel) {
                selection = i;
                break;
            }
        }
    }

    private boolean isAvailable(Entry entry) {
        if (entry.isGroup()) return entry.children().stream().anyMatch(this::isAvailable);
        return entry.action() == null || entry.destination() == Destination.ORIGINAL
                || NativeSettings.resolve(this, entry.action()) != null;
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
            Entry shortcut = available.get(selection);
            if (shortcut.isGroup()) {
                group = shortcut;
                loadRows(0);
            } else if (shortcut.destination() == Destination.POSITION) {
                previewPosition = position;
                editingPosition = true;
            } else if (shortcut.label() == R.string.browse_every_setting
                    && !SettingsNavigationService.isConnected()) {
                continueFullBrowse = openPage(Settings.ACTION_ACCESSIBILITY_SETTINGS, Destination.ORIGINAL);
                unavailable = !continueFullBrowse;
                if (continueFullBrowse) {
                    Toast.makeText(this, R.string.developer_accessibility_help, Toast.LENGTH_LONG).show();
                }
            } else {
                unavailable = !openPage(shortcut.action(), shortcut.destination());
            }
        }
        showMenu();
    }

    private boolean openPage(String action, Destination destination) {
        boolean needsDeveloperSetup = destination == Destination.ENABLE_DEVELOPER;
        boolean enabled = SettingsNavigationService.isConnected();
        if (needsDeveloperSetup && SettingsNavigationService.startDeveloperSetup(this)) {
            openingPage = true;
            return true;
        }
        if (needsDeveloperSetup) {
            action = enabled ? Settings.ACTION_DEVICE_INFO_SETTINGS : Settings.ACTION_ACCESSIBILITY_SETTINGS;
        }
        Intent intent = NativeSettings.resolve(this, action);
        if (intent == null && needsDeveloperSetup && !enabled) {
            action = Settings.ACTION_DEVICE_INFO_SETTINGS;
            intent = NativeSettings.resolve(this, action);
        }
        if (intent == null) return false;
        continueDeveloperSetup = needsDeveloperSetup && !enabled
                && Settings.ACTION_ACCESSIBILITY_SETTINGS.equals(action);
        boolean opensHome = Settings.ACTION_SETTINGS.equals(action);
        SettingsNavigationService.setSettingsOpen(enabled && destination == Destination.COMPACT, opensHome);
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
        Entry selected = available.get(selection);
        int currentLabel = selected.label();
        int hint = unavailable ? R.string.control_unavailable
                : currentLabel == R.string.browse_every_setting && !SettingsNavigationService.isConnected()
                ? R.string.mirror_setup_hint : selected.isGroup() ? R.string.open_category_hint
                : currentLabel == R.string.browse_developer_options ? R.string.developer_options_hint
                : R.string.navigation_help;
        panel.show(getText(group == null ? R.string.shortcuts_title : group.label()),
                labelAt(selection - 1), getString(currentLabel),
                labelAt(selection + 1), getString(hint), position);
    }

    private String labelAt(int index) {
        return index < 0 || index >= available.size() ? "" : getString(available.get(index).label());
    }

}
