package io.github.error0327.rokidsettings;

import android.view.KeyEvent;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SwipeGateTest {
    @Test
    public void horizontalAndVerticalReportsMoveOneRowPerSwipe() {
        SwipeGate swipe = new SwipeGate();
        int right = SettingsKeys.direction(KeyEvent.KEYCODE_DPAD_RIGHT);
        int down = SettingsKeys.direction(KeyEvent.KEYCODE_DPAD_DOWN);
        assertTrue(swipe.accept(right, 0, 1_000));
        assertFalse(swipe.accept(down, 0, 1_025));
        assertFalse(swipe.accept(right, 0, 1_050));
        assertTrue(swipe.accept(down, 0, 1_250));
        assertFalse(swipe.accept(right, 0, 1_265));
    }

    @Test
    public void reverseSwipesAndNewMenusRemainResponsive() {
        SwipeGate swipe = new SwipeGate();
        int forward = SettingsKeys.direction(KeyEvent.KEYCODE_DPAD_RIGHT);
        int backward = SettingsKeys.direction(KeyEvent.KEYCODE_DPAD_LEFT);
        assertTrue(swipe.accept(forward, 0, 1_000));
        assertTrue(swipe.accept(backward, 0, 1_030));
        assertFalse(swipe.accept(backward, 1, 1_500));
        assertFalse(swipe.accept(backward, 0, 1_525));
        swipe.reset();
        assertTrue(swipe.accept(backward, 0, 1_550));
    }
}
