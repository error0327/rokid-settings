package io.github.error0327.rokidsettings;

import android.app.ApplicationExitInfo;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;

/** Only the shell helper checks why its own connected Settings process died. */
final class RingRecovery {
    enum Decision { STOP, RECONNECT, RESTORE_SERVICE }
    private static final String PACKAGE = "io.github.error0327.rokidsettings";

    static Decision decide(int reason, String description, int rokidPid) {
        // A vendor background cleanup and a manual Force stop both have
        // REASON_USER_REQUESTED. Only restore Accessibility for the former.
        if (reason == ApplicationExitInfo.REASON_USER_REQUESTED && rokidPid > 0
                && ("stop " + PACKAGE + " due to from pid " + rokidPid).equals(description))
            return Decision.RESTORE_SERVICE;
        if (reason == ApplicationExitInfo.REASON_LOW_MEMORY
                || reason == ApplicationExitInfo.REASON_SIGNALED) return Decision.RECONNECT;
        return Decision.STOP;
    }

    static Decision afterExit(int pid) throws InterruptedException {
        if (pid <= 0) return Decision.STOP;
        try {
            Object am = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null);
            var history = Class.forName("android.app.IActivityManager").getMethod(
                    "getHistoricalProcessExitReasons", String.class, int.class, int.class, int.class);
            // The exit record can be posted after Binder notifies the helper.
            for (int delay : new int[]{500, 1000, 2000}) {
                Thread.sleep(delay);
                Object slice = history.invoke(am, PACKAGE, pid, 1, 0);
                List<?> rows = (List<?>) slice.getClass().getMethod("getList").invoke(slice);
                if (rows.isEmpty()) continue;
                ApplicationExitInfo exit = (ApplicationExitInfo) rows.get(0);
                if (exit.getPid() != pid || !PACKAGE.equals(exit.getProcessName())) return Decision.STOP;
                int rokidPid = 0;
                if (exit.getReason() == ApplicationExitInfo.REASON_USER_REQUESTED) {
                    Process lookup = new ProcessBuilder("/system/bin/pidof",
                            "com.rokid.os.sprite.assistserver").start();
                    try (var reader = new BufferedReader(new InputStreamReader(lookup.getInputStream()))) {
                        String found = reader.readLine();
                        if (lookup.waitFor() == 0 && found != null) rokidPid = Integer.parseInt(found.trim());
                    }
                }
                return decide(exit.getReason(), exit.getDescription(), rokidPid);
            }
        } catch (ReflectiveOperationException | java.io.IOException | RuntimeException unavailable) {
            System.err.println("Could not verify Settings exit: " + unavailable);
        }
        return Decision.STOP;
    }
}
