package io.github.error0327.rokidsettings;

import org.junit.Test;

import static io.github.error0327.rokidsettings.RingMotion.*;
import static io.github.error0327.rokidsettings.RingMotion.Action.*;
import static org.junit.Assert.*;

public class RingMotionTest {
    private final RingMotion m = new RingMotion(480, 640);
    private long time;

    private Action frame(int dx, int dy, int wheel, int buttons, int flags) {
        return m.update(new int[]{dx, dy, wheel, 0, buttons}, flags, time += 11);
    }

    @Test public void allSwitchCombinationsPreserveBothLegsOfCapturedScroll() {
        for (int flags = 0; flags < 16; flags++) {
            for (int dy : new int[]{-32, 32, -11, 11}) {
                int count = Math.abs(dy) == 11 ? 20 : 10;
                frame(1, 2, 0, 0, flags);
                int x = m.x, y = m.y;
                assertTrue(m.visible);
                assertEquals(START, frame(0, dy, 0, 1, flags));
                int start = m.swipeY;
                m.advance();
                for (int i = 1; i < count; i++)
                    assertEquals(SWIPE, frame(0, dy, 0, 1, flags));
                assertEquals(dy * count * ((flags & SCROLL) == 0 ? 1 : -1), m.swipeY - start);
                assertEquals(640, start + m.swipeY);
                assertEquals(END, frame(0, 0, 0, 0, flags));
                for (int i = 0; i < count; i++)
                    assertEquals(NONE, frame(0, -dy, 0, 0, flags));
                assertEquals(x, m.x);
                assertEquals(y, m.y);
                assertEquals((flags & HIDE) == 0, m.visible);
                assertEquals(MOUSE, frame(0, -dy, 0, 0, flags));
                assertTrue(m.visible);
            }
        }
    }

    @Test public void horizontalSwipeStaysIndependentOfVerticalInversion() {
        int flags = MOVE | BUTTONS | SCROLL | HIDE;
        assertEquals(START, frame(-14, 0, 0, 1, flags));
        int start = m.swipeX;
        m.advance();
        for (int i = 1; i < 16; i++) assertEquals(SWIPE, frame(-14, 0, 0, 1, flags));
        assertEquals(start - 224, m.swipeX);
        assertEquals(END, frame(0, 0, 0, 0, flags));
        for (int i = 0; i < 16; i++) assertEquals(NONE, frame(14, 0, 0, 0, flags));
        assertEquals(240, m.x);
    }

    @Test public void reversedSideButtonsFireOnceWithoutMovingOrHidingThePointer() {
        int map = ButtonAction.pack(ButtonAction.BACK, ButtonAction.CLICK);
        for (int flags = 0; flags < 16; flags++) {
            for (int dx : new int[]{-14, 14}) {
                frame(1, -1, 0, 0, flags);
                int x = m.x, y = m.y;
                for (int i = 0; i < 16; i++)
                    assertEquals(NONE, frame(dx, 0, 0, 1, flags | map));
                assertEquals(BUTTON, frame(0, 0, 0, 0, flags | map));
                assertEquals(dx < 0 ? ButtonAction.BACK : ButtonAction.CLICK, m.button);
                for (int i = 0; i < 16; i++)
                    assertEquals(NONE, frame(-dx, 0, 0, 0, flags | map));
                assertTrue(m.visible);
                assertEquals(x, m.x);
                assertEquals(y, m.y);
                assertEquals(0, m.buttons);
            }
        }
    }

    @Test public void incompleteSidePressCannotTriggerBackOrClick() {
        int flags = ButtonAction.pack(ButtonAction.BACK, ButtonAction.CLICK);
        for (int i = 0; i < 12; i++) assertEquals(NONE, frame(-14, 0, 0, 1, flags));
        assertEquals(NONE, frame(0, 0, 0, 0, flags));
        assertEquals(START, frame(0, 32, 0, 1, flags));
        assertEquals(ButtonAction.ORIGINAL, m.button);
    }

    @Test public void sideAssignmentIsLatchedAndCanBeDisabledIndependently() {
        int initial = ButtonAction.pack(ButtonAction.DISABLED, ButtonAction.ORIGINAL);
        int changed = ButtonAction.pack(ButtonAction.CLICK, ButtonAction.BACK);
        assertEquals(NONE, frame(-14, 0, 0, 1, initial));
        for (int i = 1; i < 16; i++) assertEquals(NONE, frame(-14, 0, 0, 1, changed));
        assertEquals(BUTTON, frame(0, 0, 0, 0, changed));
        assertEquals(ButtonAction.DISABLED, m.button);
        assertEquals(START, frame(14, 0, 0, 1, initial));
    }

    @Test public void ordinaryDragAndClicksDoNotBecomeScroll() {
        assertEquals(MOUSE, frame(0, 0, 0, 1, BUTTONS));
        assertEquals(2, m.buttons);
        assertEquals(MOUSE, frame(0, 32, 0, 1, MOVE));
        assertEquals(2, m.buttons);
        assertEquals(288, m.y);
        assertEquals(MOUSE, frame(0, 0, 0, 0, 0));
        assertEquals(0, m.buttons);
        frame(13, 4, 0, 2, BUTTONS | MOVE);
        assertEquals(1, m.buttons);
        assertEquals(227, m.x);
        assertEquals(284, m.y);
    }

    @Test public void wheelDoesNotMovePointerAndOnlyMovementRestoresIt() {
        frame(4, -3, 0, 0, 0);
        assertEquals(WHEEL, frame(9, 2, 1, 0, HIDE | SCROLL));
        assertEquals(-1, m.vertical);
        assertEquals(244, m.x);
        assertEquals(317, m.y);
        assertFalse(m.visible);
        frame(0, 0, 0, 1, 0);
        assertFalse(m.visible);
        frame(0, 0, 0, 0, 0);
        frame(1000, -1000, 0, 0, 0);
        assertTrue(m.visible);
        assertEquals(479, m.x);
        assertEquals(0, m.y);
    }

    @Test public void incompleteReturnDoesNotEatLaterMovement() {
        frame(0, 32, 0, 1, HIDE);
        m.advance();
        frame(0, 0, 0, 0, HIDE);
        time += 500;
        assertEquals(MOUSE, frame(0, -32, 0, 0, HIDE));
        assertTrue(m.visible);
    }
}
