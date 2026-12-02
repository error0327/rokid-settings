package io.github.error0327.rokidsettings;

final class SwipeGate {
    private static final long SWIPE_GAP_MS = 200;
    private int previousDirection;
    private long previousReportAt;

    boolean accept(int direction, int repeatCount, long eventTime) {
        // A temple swipe can report both axes in the same direction.
        boolean separate = direction != previousDirection || eventTime < previousReportAt
                || eventTime - previousReportAt >= SWIPE_GAP_MS;
        previousDirection = direction;
        previousReportAt = eventTime;
        return repeatCount == 0 && separate;
    }

    void reset() {
        previousDirection = 0;
    }
}
