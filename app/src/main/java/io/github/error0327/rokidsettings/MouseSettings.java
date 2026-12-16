package io.github.error0327.rokidsettings;

import android.content.Context;
import android.content.SharedPreferences;

final class MouseSettings {
    static final String PAGE = "Mouse", INVERT = "Invert", ACTIONS = "Button actions";
    static final String READY = "Active", WAIT = "Waiting for D06 Pro", DENIED = "Input unavailable";
    private static final String[] SIZES = {"Standard", "Small", "Extra small"};
    private final SharedPreferences prefs;
    private final Context context;

    MouseSettings(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences("mouse", Context.MODE_PRIVATE);
    }

    boolean enabled() { return on("enabled"); }
    boolean keepActive() { return enabled() && on("keep"); }
    private boolean on(String key) { return prefs.getBoolean(key, key.equals("hide")); }
    int size() { return prefs.getInt("size", 0); }
    int flags() {
        return (on("movement") ? RingMotion.MOVE : 0)
                | (on("buttons") ? RingMotion.BUTTONS : 0)
                | (on("scroll") ? RingMotion.SCROLL : 0)
                | (on("hide") ? RingMotion.HIDE : 0)
                | (assignment("center") == ButtonAction.ORIGINAL ? 0 : ButtonAction.CUSTOM_CENTER)
                | ButtonAction.pack(assignment("right"), assignment("left"));
    }

    ButtonAction assignment(String key) {
        ButtonAction initial = switch (key) {
            case "right" -> ButtonAction.BACK;
            case "left" -> ButtonAction.CLICK;
            default -> ButtonAction.ORIGINAL;
        };
        return ButtonAction.valueOf(prefs.getString(key, initial.name()));
    }

    void change(String key) {
        if ("size".equals(key)) prefs.edit().putInt(key, (size() + 1) % SIZES.length).apply();
        else if ("right".equals(key) || "left".equals(key) || "center".equals(key))
            prefs.edit().putString(key, assignment(key).next().name()).apply();
        else prefs.edit().putBoolean(key, !on(key)).apply();
        SettingsNavigationService.updateMouse();
    }

    static boolean owns(GlassesMenu.Row row) {
        return PAGE.equals(row.parent()) || INVERT.equals(row.parent()) || ACTIONS.equals(row.parent());
    }

    String summary(GlassesMenu.Row row) {
        String key = row.key();
        return switch (key) {
            case "right", "left", "center" -> assignment(key).label + " · Tap to change";
            case "enabled" -> enabled() ? SettingsNavigationService.mouseStatus() : "Off · System-wide D06 Pro";
            case "size" -> SIZES[size()] + " · Tap to change";
            case "hide" -> on(key) ? "On · Move to show" : "Off · Keep visible";
            case "keep" -> !on(key) ? "Off · Recover after app exit"
                    : !enabled() ? "On · Ring controls off"
                    : !TouchpadAccess.canRestore(context) ? "On · Check Accessibility and ADB grant"
                    : "On · Recover after app exit";
            case "" -> row.summary();
            default -> (on(key) ? "On" : "Off") + " · " + row.summary();
        };
    }
}
