package io.github.error0327.rokidsettings;

/** One Linux SYN_REPORT at a time. Display coordinates are in physical pixels. */
final class RingMotion {
    static final int MOVE = 1, BUTTONS = 2, SCROLL = 4, HIDE = 8;
    enum Action { NONE, MOUSE, WHEEL, START, SWIPE, END, CANCEL, BUTTON }
    ButtonAction button = ButtonAction.ORIGINAL;
    final int width, height;
    int x, y, buttons, vertical, horizontal;
    int swipeX, swipeY;
    boolean visible;
    private int stepX, stepY, steps, length, sign;
    private boolean swiping, swap;
    private long returnDeadline;

    RingMotion(int width, int height) {
        this.width = width;
        this.height = height;
        x = width / 2;
        y = height / 2;
    }

    Action update(int[] frame, int flags, long now) {
        int dx = frame[0], dy = frame[1], held = frame[4];
        boolean hide = (flags & HIDE) != 0;
        int scrollSign = (flags & SCROLL) == 0 ? 1 : -1;
        vertical = frame[2] * scrollSign;
        horizontal = frame[3];

        // D06 Pro sends a left drag in fixed steps followed by exactly as
        // many unpressed return steps. Neither leg should move the cursor.
        if (swiping) {
            if (held == 0 || dx != stepX || dy != stepY || steps >= length) {
                swiping = false;
                returnDeadline = now + 350;
                if (held != 0) {
                    steps = 0;
                    return button == ButtonAction.ORIGINAL ? Action.CANCEL : Action.NONE;
                }
                if (button != ButtonAction.ORIGINAL)
                    return steps == length ? Action.BUTTON : Action.NONE;
                return Action.END;
            }
            advance();
            return button == ButtonAction.ORIGINAL ? Action.SWIPE : Action.NONE;
        }
        if (steps > 0 && now <= returnDeadline && held == 0 && dx == -stepX && dy == -stepY
                && vertical == 0 && horizontal == 0) {
            steps--;
            return Action.NONE;
        }
        steps = 0;
        // The same direction can use either of the two vertical speeds.
        length = swipeLength(dx, dy);
        if (!wheelPresent() && buttons == 0 && held == 1 && length > 0) {
            stepX = dx;
            stepY = dy;
            sign = dy == 0 ? 1 : scrollSign;
            swiping = true;
            // Worn 180 degrees around, the right button sends 16 x -14,
            // and the left sends 16 x +14. Decode before pointer inversion.
            button = dx == 0 ? ButtonAction.ORIGINAL
                    : ButtonAction.read(flags, dx < 0 ? ButtonAction.RIGHT : ButtonAction.LEFT);
            if (button != ButtonAction.ORIGINAL) {
                steps = 1;
                return Action.NONE;
            }
            visible = !hide;
            swipeX = (width - sign * dx * length) / 2;
            swipeY = (height - sign * dy * length) / 2;
            return Action.START;
        }
        boolean wheel = wheelPresent();
        if (wheel) visible = !hide;
        else if (dx != 0 || dy != 0) {
            int direction = (flags & MOVE) == 0 ? 1 : -1;
            x = Math.max(0, Math.min(width - 1, x + direction * dx));
            y = Math.max(0, Math.min(height - 1, y + direction * dy));
            visible = true;
        }
        // A preference change in the middle of a press must not change its release.
        if (buttons == 0) swap = (flags & BUTTONS) != 0;
        int previous = buttons;
        buttons = swap ? (held & ~3) | ((held & 1) << 1) | ((held & 2) >> 1) : held;
        if (wheel) return Action.WHEEL;
        return previous != buttons || dx != 0 || dy != 0 ? Action.MOUSE : Action.NONE;
    }

    private static int swipeLength(int dx, int dy) {
        if (dx == 0 && Math.abs(dy) == 11) return 20;
        if (dx == 0 && Math.abs(dy) == 32) return 10;
        if (dy == 0 && Math.abs(dx) == 14) return 16;
        return 0;
    }

    private boolean wheelPresent() {
        return vertical != 0 || horizontal != 0;
    }

    void advance() {
        steps++;
        swipeX += sign * stepX;
        swipeY += sign * stepY;
    }
}
