package io.github.error0327.rokidsettings;

import android.app.ApplicationExitInfo;
import org.junit.Test;

import static io.github.error0327.rokidsettings.RingRecovery.Decision.*;
import static org.junit.Assert.assertEquals;

public class RingRecoveryTest {
    private static final String OBSERVED = "stop io.github.error0327.rokidsettings due to from pid 1954";

    @Test public void onlyConfirmedRokidCleanupRestoresAccessibility() {
        int stop = ApplicationExitInfo.REASON_USER_REQUESTED;
        assertEquals(RESTORE_SERVICE, RingRecovery.decide(stop, OBSERVED, 1954));
        assertEquals(STOP, RingRecovery.decide(stop, OBSERVED, 195));
        assertEquals(STOP, RingRecovery.decide(stop, OBSERVED, 0));
        assertEquals(STOP, RingRecovery.decide(stop, null, 1954));
        assertEquals(STOP, RingRecovery.decide(stop, "stop io.github.error0327.rokidsettings due to installPackageLI", 1954));
        assertEquals(STOP, RingRecovery.decide(stop, "stop another.app due to from pid 1954", 1954));
    }

    @Test public void processLossCanReconnectWithoutChangingAccessibility() {
        assertEquals(RECONNECT, RingRecovery.decide(ApplicationExitInfo.REASON_LOW_MEMORY, null, 0));
        assertEquals(RECONNECT, RingRecovery.decide(ApplicationExitInfo.REASON_SIGNALED, null, 0));
        assertEquals(STOP, RingRecovery.decide(ApplicationExitInfo.REASON_CRASH, OBSERVED, 1954));
        assertEquals(STOP, RingRecovery.decide(ApplicationExitInfo.REASON_UNKNOWN, null, 0));
    }
}
