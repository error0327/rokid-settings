package io.github.error0327.rokidsettings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.EditText;
import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends Activity {
    private static final String DEVELOPER_MENU = "Developer option";

    private final SwipeGate swipes = new SwipeGate();
    private final ArrayList<String> history = new ArrayList<>();
    private final ArrayList<Integer> selections = new ArrayList<>();
    private GlassesMenu menu;
    private MouseSettings mouse;
    private final Runnable refreshMouse = this::render;
    private final ContentObserver debuggingObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            if (DEVELOPER_MENU.equals(page) || GlassesMenu.RESULTS.equals(page)) render();
        }
    };
    private NavigationPanel panel;
    private TouchpadAccess touchpad;
    private List<GlassesMenu.Row> rows;
    private String page = GlassesMenu.ROOT;
    private String query = "";
    private int index = 1; // Search is above the initially highlighted Network & internet row.
    private boolean unavailable;
    private boolean selecting;
    private boolean longSelect;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        menu = new GlassesMenu(this);
        mouse = new MouseSettings(this);
        if (state != null && state.containsKey("page")) {
            page = state.getString("page", GlassesMenu.ROOT);
            query = state.getString("query", "");
            index = state.getInt("index", 1);
            history.addAll(state.getStringArrayList("history"));
            selections.addAll(state.getIntegerArrayList("selections"));
        }
        panel = new NavigationPanel(this, this::handleKey, () -> {
            selecting = false;
            swipes.reset();
        });
        touchpad = new TouchpadAccess(panel);
        panel.setMenuActions(() -> step(-1), this::activate, () -> step(1));
        panel.setSetupAction(this::openSetup);
        setContentView(panel);
        panel.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        SettingsNavigationService.prepareControl(null);
        SettingsNavigationService.setFullSettingsOpen(false);
        getContentResolver().registerContentObserver(Settings.Global.getUriFor(GlassesMenu.ADB_WIFI_ENABLED),
                false, debuggingObserver);
        getContentResolver().registerContentObserver(Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
                false, debuggingObserver);
        reload();
    }

    @Override
    protected void onPause() {
        getContentResolver().unregisterContentObserver(debuggingObserver);
        panel.removeCallbacks(refreshMouse);
        touchpad.cancel();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("page", page);
        state.putString("query", query);
        state.putInt("index", index);
        state.putStringArrayList("history", history);
        state.putIntegerArrayList("selections", selections);
    }

    private void reload() {
        rows = menu.rows(page, query);
        index = Math.max(0, Math.min(rows.size() - 1, index));
        render();
    }

    private void enter(String next) {
        history.add(page);
        selections.add(index);
        page = next;
        index = 0;
        unavailable = false;
        reload();
    }

    @Override
    public void onBackPressed() {
        touchpad.cancel();
        if (history.isEmpty()) {
            super.onBackPressed();
            return;
        }
        page = history.remove(history.size() - 1);
        index = selections.remove(selections.size() - 1);
        unavailable = false;
        reload();
    }

    private boolean handleKey(KeyEvent event) {
        int key = event.getKeyCode();
        if (SettingsKeys.select(key)) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (event.getRepeatCount() == 0) {
                    selecting = true;
                    longSelect = false;
                }
                if (event.isLongPress()) longSelect = true;
            }
            if (event.getAction() == KeyEvent.ACTION_UP && selecting) {
                selecting = false;
                if (!event.isCanceled()) {
                    if (longSelect || event.getEventTime() - event.getDownTime()
                            >= android.view.ViewConfiguration.getLongPressTimeout()) {
                        openSetup();
                    } else {
                        activate();
                    }
                }
            }
            return true;
        }
        int direction = SettingsKeys.direction(key);
        if (direction == 0) return false;
        if (event.getAction() == KeyEvent.ACTION_DOWN
                && swipes.accept(direction, event.getRepeatCount(), event.getEventTime())) step(direction);
        return true;
    }

    private void step(int direction) {
        touchpad.cancel();
        int next = index + direction;
        if (GlassesMenu.ROOT.equals(page) && !rows.isEmpty()) {
            index = Math.floorMod(next, rows.size());
        } else {
            index = Math.max(0, Math.min(rows.size() - 1, next));
        }
        unavailable = false;
        render();
    }

    private void openSetup() {
        startActivity(new Intent(this, SettingsSetupActivity.class));
    }

    private void activate() {
        if (rows.isEmpty()) return;
        GlassesMenu.Row selected = rows.get(index);
        if (GlassesMenu.SEARCH.equals(selected.title())) {
            search();
        } else if (MouseSettings.owns(selected)) {
            if (selected.key().isEmpty() && menu.hasPage(selected.title())) {
                enter(selected.title());
            } else {
                mouse.change(selected.key());
                render();
                if (("enabled".equals(selected.key()) && mouse.enabled())
                        || ("keep".equals(selected.key()) && mouse.keepActive())) {
                    touchpad.afterConnectionAttempt(() -> {
                        if (!SettingsNavigationService.isConnected()) {
                            Intent setup = NativeSettings.touchpadSettings(this);
                            if (setup != null) openShortcut(selected, setup);
                        }
                        render();
                    });
                }
            }
        } else if (GlassesMenu.ROOT.equals(selected.parent()) && menu.hasPage(selected.title())) {
            enter(selected.title());
            if (DEVELOPER_MENU.equals(selected.title()) && !NativeSettings.developerOptionsEnabled(this)) {
                showDeveloperOptionsHelp();
            }
        } else if (DEVELOPER_MENU.equals(selected.parent()) && !NativeSettings.developerOptionsEnabled(this)) {
            showDeveloperOptionsHelp();
        } else {
            Intent target = NativeSettings.shortcut(this, selected.target(), selected.key());
            if (target == null) {
                showNativeFallback(selected);
            } else if (DEVELOPER_MENU.equals(selected.parent()) && !selected.key().isEmpty()) {
                touchpad.afterConnectionAttempt(() -> {
                    if (!SettingsNavigationService.isConnected()) {
                        showTouchpadHelp(selected, target);
                        return;
                    }
                    SettingsNavigationService.prepareControl(selected.title());
                    openShortcut(selected, target);
                });
            } else {
                openShortcut(selected, target);
            }
        }
    }

    private void openShortcut(GlassesMenu.Row selected, Intent target) {
        try {
            startActivity(target);
        } catch (ActivityNotFoundException | SecurityException ignored) {
            SettingsNavigationService.prepareControl(null);
            showNativeFallback(selected);
        }
    }

    private void showTouchpadHelp(GlassesMenu.Row selected, Intent target) {
        AlertDialog.Builder explanation = new AlertDialog.Builder(this).setTitle(selected.title())
                .setMessage(TouchpadAccess.isEnabled(this) ? R.string.touchpad_disconnected : R.string.touchpad_needed)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.show_row, (dialog, which) -> openShortcut(selected, target));
        Intent accessibility = NativeSettings.touchpadSettings(this);
        if (accessibility != null) explanation.setPositiveButton(R.string.accessibility,
                (dialog, which) -> openShortcut(selected, accessibility));
        explanation.show();
    }

    private void showDeveloperOptionsHelp() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.enable_developer_options)
                .setMessage(R.string.developer_options_remote_help)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void showNativeFallback(GlassesMenu.Row row) {
        GlassesMenu.Row parent = menu.parentOf(row);
        Intent containingPage = parent == null ? null : NativeSettings.shortcut(this, parent.target(), parent.key());
        String label = parent == null ? "" : parent.title();
        if (containingPage == null) {
            containingPage = NativeSettings.resolve(this, android.provider.Settings.ACTION_SETTINGS);
            label = GlassesMenu.ORIGINAL;
        }
        Intent target = containingPage;
        if (target == null || GlassesMenu.ORIGINAL.equals(row.title())) {
            unavailable = true;
            render();
            return;
        }
        new AlertDialog.Builder(this).setTitle(row.title())
                .setMessage("Android has no direct shortcut for this control on this device.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(label, (dialog, button) -> {
                    try {
                        startActivity(target);
                    } catch (ActivityNotFoundException | SecurityException denied) {
                        unavailable = true;
                        render();
                    }
                }).show();
    }

    private void search() {
        EditText input = new EditText(this);
        input.setSingleLine();
        input.setHint(GlassesMenu.SEARCH);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(GlassesMenu.SEARCH).setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.search_go, (ignored, button) -> {
                    query = input.getText().toString().trim();
                    if (!query.isEmpty()) enter(GlassesMenu.RESULTS);
                }).create();
        input.setOnEditorActionListener((view, action, event) -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            return true;
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        input.requestFocus();
        dialog.show();
    }

    private NavigationPanel.Item item(int at) {
        if (at < 0 || at >= rows.size()) return new NavigationPanel.Item("");
        GlassesMenu.Row row = rows.get(at);
        return new NavigationPanel.Item(row.title(), MouseSettings.owns(row)
                ? mouse.summary(row) : menu.summary(this, row),
                SettingsIcons.forRow(row.title(), GlassesMenu.ROOT.equals(row.parent())), row.icon());
    }

    private void render() {
        panel.removeCallbacks(refreshMouse);
        if ((MouseSettings.PAGE.equals(page) || GlassesMenu.RESULTS.equals(page)) && mouse.enabled())
            panel.postDelayed(refreshMouse, 750);
        String hint = getString(unavailable ? R.string.control_unavailable : R.string.navigation_help);
        NavigationPanel.Item current = rows.isEmpty() ? new NavigationPanel.Item("No matching settings") : item(index);
        String heading = GlassesMenu.ROOT.equals(page) ? getString(R.string.app_name) : page;
        panel.show(heading, item(index - 1), current, item(index + 1), hint, NavigationPanel.loadPosition(this));
    }
}
