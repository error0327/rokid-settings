package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Path;
import android.graphics.Rect;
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
    private int generation;
    private int scrolls;
    private int missingWindowChecks;
    private boolean awaitingConfirmation;
    private String scrolledFrom;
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
        generation++;
        taps = 0;
        buildWindow = -1;
        scrolls = 0;
        missingWindowChecks = 0;
        awaitingConfirmation = false;
        scrolledFrom = null;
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
        generation++;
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
            if (!open(service, target)) showStatus(R.string.control_unavailable);
            finished.run();
            return;
        }
        if (SystemClock.uptimeMillis() >= deadline) {
            finish(inSettings ? R.string.developer_setup_unconfirmed : 0);
            return;
        }
        if (awaitingConfirmation) {
            // Let the platform handle any device credential prompt.
            main.postDelayed(step, STEP_MS);
            return;
        }
        if (!inSettings) {
            if (taps > 0) waitForConfirmation();
            else if (++missingWindowChecks > 7) finish(0);
            else main.postDelayed(step, STEP_MS);
            return;
        }
        missingWindowChecks = 0;

        AccessibilityNodeInfo build = findRow(root, buildLabels, "build_number");
        Rect buildBounds = tapBounds(build, root);
        if (buildBounds != null) {
            scrolledFrom = null;
            int windowId = root.getWindowId();
            tap(buildBounds, () -> {
                buildWindow = windowId;
                if (++taps == BUILD_TAPS) waitForConfirmation();
                else main.postDelayed(step, STEP_MS);
            });
            return;
        }
        if (taps > 0 && buildWindow != root.getWindowId()) {
            waitForConfirmation();
            return;
        }
        if (stage == Stage.FIND_VERSION) {
            AccessibilityNodeInfo version = findRow(root, versionLabels, "firmware_version");
            Rect versionBounds = tapBounds(version, root);
            if (versionBounds != null) {
                tap(versionBounds, () -> {
                    stage = Stage.VERSION;
                    scrolls = 0;
                    scrolledFrom = null;
                    main.postDelayed(step, 650);
                });
                return;
            }
        }
        AccessibilityNodeInfo list = findScrollList(root);
        AccessibilityNodeInfo scrollArea = list == null ? root : list;
        Rect viewport = visibleBounds(scrollArea, root);
        String anchor = scrollAnchor(scrollArea);
        boolean atEdge = !anchor.isEmpty() && anchor.equals(scrolledFrom);
        if (viewport != null && !atEdge && scrolls < MAX_SCROLLS) {
            scrolls++;
            scrolledFrom = anchor;
            swipe(viewport, stage != Stage.FIND_VERSION);
        } else if (stage == Stage.ABOUT) {
            stage = Stage.FIND_VERSION;
            scrolls = 0;
            scrolledFrom = null;
            main.post(step);
        } else {
            finish(R.string.developer_build_number_missing);
        }
    }

    private void waitForConfirmation() {
        awaitingConfirmation = true;
        deadline = SystemClock.uptimeMillis() + 45_000;
        Toast.makeText(service, R.string.developer_finish_confirmation, Toast.LENGTH_SHORT).show();
        main.postDelayed(step, STEP_MS);
    }

    private void finish(int message) {
        cancel();
        if (message != 0) showStatus(message);
        finished.run();
    }

    private void showStatus(int message) {
        Toast.makeText(service, message, Toast.LENGTH_LONG).show();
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

    private AccessibilityNodeInfo findScrollList(AccessibilityNodeInfo node) {
        if (node == null || !node.isVisibleToUser()) return null;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = findScrollList(node.getChild(i));
            if (child != null) return child;
        }
        return node.isScrollable() ? node : null;
    }

    private Rect visibleBounds(AccessibilityNodeInfo node, AccessibilityNodeInfo root) {
        Rect bounds = new Rect();
        Rect limit = new Rect();
        node.getBoundsInScreen(bounds);
        root.getBoundsInScreen(limit);
        if (!bounds.intersect(limit)) return null;
        for (AccessibilityNodeInfo parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (!parent.isScrollable()) continue;
            parent.getBoundsInScreen(limit);
            if (!bounds.intersect(limit)) return null;
        }
        return bounds;
    }

    private Rect tapBounds(AccessibilityNodeInfo node, AccessibilityNodeInfo root) {
        Rect bounds = node == null ? null : visibleBounds(node, root);
        if (bounds == null || bounds.height() < 12 * service.getResources().getDisplayMetrics().density) {
            return null;
        }
        return bounds;
    }

    private String scrollAnchor(AccessibilityNodeInfo list) {
        StringBuilder anchor = new StringBuilder();
        if (list != null) appendRowPositions(list, anchor);
        return anchor.toString();
    }

    private void appendRowPositions(AccessibilityNodeInfo node, StringBuilder anchor) {
        if (!node.isVisibleToUser()) return;
        String id = node.getViewIdResourceName();
        if (id != null && id.endsWith(":id/title") && node.getText() != null) {
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            anchor.append(node.getText()).append('@').append(bounds.top).append('\n');
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) appendRowPositions(child, anchor);
        }
    }

    private void tap(Rect bounds, Runnable completed) {
        Path path = new Path();
        path.moveTo(bounds.exactCenterX(), bounds.exactCenterY());
        dispatch(path, 80, completed);
    }

    private void swipe(Rect viewport, boolean forward) {
        float upper = viewport.top + viewport.height() * 0.25f;
        float lower = viewport.top + viewport.height() * 0.77f;
        Path path = new Path();
        path.moveTo(viewport.exactCenterX(), forward ? lower : upper);
        path.lineTo(viewport.exactCenterX(), forward ? upper : lower);
        dispatch(path, 460, () -> main.postDelayed(step, 450));
    }

    private void dispatch(Path path, long duration, Runnable completed) {
        int request = generation;
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, duration))
                .build();
        if (!service.dispatchGesture(gesture, new AccessibilityService.GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription description) {
                if (isRunning() && request == generation) completed.run();
            }

            @Override
            public void onCancelled(GestureDescription description) {
                if (isRunning() && request == generation) finish(R.string.developer_touch_interrupted);
            }
        }, main)) {
            finish(R.string.developer_touch_unavailable);
        }
    }

    private static String normalize(CharSequence value) {
        return value == null ? "" : value.toString().trim().toLowerCase(Locale.ROOT);
    }
}
