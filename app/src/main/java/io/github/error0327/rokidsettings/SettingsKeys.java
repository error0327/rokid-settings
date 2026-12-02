package io.github.error0327.rokidsettings;

import android.view.KeyEvent;

final class SettingsKeys {
    private SettingsKeys() {}

    static int direction(int key) {
        return switch (key) {
            case KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT -> -1;
            case KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT -> 1;
            default -> 0;
        };
    }

    static boolean select(int key) {
        return key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_DPAD_CENTER;
    }
}
