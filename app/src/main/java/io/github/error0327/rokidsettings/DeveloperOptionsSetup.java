package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

final class DeveloperOptionsSetup {
    private static final int BUILD_TAPS = 7;
    private static final int MAX_SCROLLS = 10;
    private static final long STEP_MS = 300;

    private enum Stage { ABOUT, FIND_VERSION, VERSION }

    private final AccessibilityService service;
    private final Runnable finished;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable step = this::advance;
    private Set<String> buildLabels;
    private Set<String> versionLabels;
    private Intent developerPage;
    private String settingsPackage;
    private Stage stage;
    private int taps;
    private int buildWindow;
    private int scrolls;
    private int missingWindowChecks;
    private boolean awaitingConfirmation;
    private long deadline;

    DeveloperOptionsSetup(AccessibilityService service, Runnable finished) {
        this.service = service;
        this.finished = finished;
    }

    boolean start(Context origin) {
        if (isRunning()) return true;
        Intent about = NativeSettings.resolve(origin, Settings.ACTION_DEVICE_INFO_SETTINGS);
        Intent developer = NativeSettings.resolve(origin, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        if (about == null || developer == null) return false;
        settingsPackage = about.getComponent().getPackageName();
        buildLabels = labels("build_number", "Build number");
        versionLabels = labels("firmware_version", "Android version", "Software information");
        versionLabels.addAll(labels("software_information", "Software information"));
        developerPage = developer;
        stage = Stage.ABOUT;
        taps = 0;
        buildWindow = -1;
        scrolls = 0;
        missingWindowChecks = 0;
        awaitingConfirmation = false;
        deadline = SystemClock.uptimeMillis() + 25_000;
        if (!open(origin, about)) {
            cancel();
            return false;
        }
        main.postDelayed(step, 500);
        return true;
    }

    boolean isRunning() {
        return developerPage != null;
    }

    void cancel() {
        developerPage = null;
        main.removeCallbacks(step);
    }

    private void advance() {
        if (!isRunning()) return;
        AccessibilityNodeInfo root = service.getRootInActiveWindow();
        boolean inSettings = root != null && settingsPackage.contentEquals(
                root.getPackageName() == null ? "" : root.getPackageName());

        if (inSettings && NativeSettings.developerOptionsEnabled(service)) {
            Intent target = developerPage;
            cancel();
            if (!open(service, target)) showManualHelp();
            finished.run();
            return;
        }
        if (SystemClock.uptimeMillis() >= deadline) {
            finishManually(inSettings);
            return;
        }
        if (awaitingConfirmation) {
            // Let the platform handle any device credential prompt.
            main.postDelayed(step, STEP_MS);
            return;
        }
        if (!inSettings) {
            if (taps > 0) waitForConfirmation();
            else if (++missingWindowChecks > 7) finishManually(false);
            else main.postDelayed(step, STEP_MS);
            return;
        }
        missingWindowChecks = 0;

        AccessibilityNodeInfo build = findRow(root, buildLabels, "build_number");
        if (build != null && build.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            buildWindow = root.getWindowId();
            if (++taps == BUILD_TAPS) {
                waitForConfirmation();
            } else {
                main.postDelayed(step, STEP_MS);
            }
            return;
        }
        if (taps > 0 && buildWindow != root.getWindowId()) {
            waitForConfirmation();
            return;
        }
        if (stage == Stage.FIND_VERSION) {
            AccessibilityNodeInfo version = findRow(root, versionLabels, "firmware_version");
            if (version != null && version.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                stage = Stage.VERSION;
                scrolls = 0;
                main.postDelayed(step, 650);
                return;
            }
        }
        int scroll = stage == Stage.FIND_VERSION ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
        if (scrolls < MAX_SCROLLS && scroll(root, scroll)) {
            scrolls++;
            main.postDelayed(step, 500);
        } else if (stage == Stage.ABOUT) {
            stage = Stage.FIND_VERSION;
            scrolls = 0;
            main.post(step);
        } else {
            finishManually(true);
        }
    }

    private void waitForConfirmation() {
        awaitingConfirmation = true;
        deadline = SystemClock.uptimeMillis() + 45_000;
        Toast.makeText(service, R.string.developer_finish_confirmation, Toast.LENGTH_SHORT).show();
        main.postDelayed(step, STEP_MS);
    }

    private void finishManually(boolean inSettings) {
        cancel();
        if (inSettings) showManualHelp();
        finished.run();
    }

    private void showManualHelp() {
        Toast.makeText(service, R.string.developer_build_number_help, Toast.LENGTH_LONG).show();
    }

    private boolean open(Context context, Intent intent) {
        Intent launch = new Intent(intent);
        if (!(context instanceof Activity)) launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(launch);
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private Set<String> labels(String resource, String... fallback) {
        Set<String> labels = new HashSet<>();
        for (String label : fallback) labels.add(normalize(label));
        try {
            Resources nativeResources = service.getPackageManager().getResourcesForApplication(settingsPackage);
            int id = nativeResources.getIdentifier(resource, "string", settingsPackage);
            if (id != 0) {
                String label = normalize(nativeResources.getString(id));
                if (!label.isEmpty()) labels.add(label);
            }
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException ignored) {
            // The stable resource ID and the known visible labels are also accepted.
        }
        return labels;
    }

    private AccessibilityNodeInfo findRow(AccessibilityNodeInfo node, Set<String> labels, String id) {
        if (!node.isVisibleToUser()) return null;
        String viewId = node.getViewIdResourceName();
        if ((viewId != null && viewId.endsWith("/" + id))
                || labels.contains(normalize(node.getText()))
                || labels.contains(normalize(node.getContentDescription()))) {
            for (AccessibilityNodeInfo row = node; row != null && !row.isScrollable(); row = row.getParent()) {
                if (row.isClickable() && row.isEnabled()) return row;
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AccessibilityNodeInfo match = findRow(child, labels, id);
            if (match != null) return match;
        }
        return null;
    }

    private boolean scroll(AccessibilityNodeInfo node, int action) {
        if (!node.isVisibleToUser()) return false;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null && scroll(child, action)) return true;
        }
        return node.isScrollable() && node.performAction(action);
    }

    private static String normalize(CharSequence value) {
        return value == null ? "" : value.toString().trim().toLowerCase(Locale.ROOT);
    }
}
