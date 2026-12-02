package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class SettingsNavigationService extends AccessibilityService {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<PressedKey> handledKeys = new HashSet<>();
    private final ArrayDeque<Integer> queuedActions = new ArrayDeque<>();
    private final Runnable refresh = this::refreshSelection;
    private String settingsPackage;
    private Highlight highlight;
    private AccessibilityNodeInfo selected;
    private int window = -1;
    private PageScroll pageScroll;
    private boolean leaving;

    @Override
    protected void onServiceConnected() {
        ResolveInfo settings = getPackageManager().resolveActivity(new Intent(Settings.ACTION_SETTINGS),
                PackageManager.MATCH_SYSTEM_ONLY);
        settingsPackage = settings == null ? null : settings.activityInfo.packageName;
        refreshSelection();
    }

    private boolean handleKey(KeyEvent event) {
        int code = event.getKeyCode();
        int direction = SettingsKeys.direction(code);
        boolean back = code == KeyEvent.KEYCODE_BACK;
        if (direction == 0 && !SettingsKeys.select(code) && !back) return false;

        PressedKey key = new PressedKey(event.getDeviceId(), code);
        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (!handledKeys.remove(key)) return false;
            if (!event.isCanceled()) {
                main.post(back ? this::goBack : () -> navigate(direction));
            }
            return true;
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (event.getRepeatCount() != 0) return handledKeys.contains(key);

        if (settingsRoot() == null) return false;
        handledKeys.add(key);
        return true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (settingsPackage == null) return;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || type == AccessibilityEvent.TYPE_WINDOWS_CHANGED
                || (event.getPackageName() != null && settingsPackage.contentEquals(event.getPackageName()))) {
            main.removeCallbacks(refresh);
            main.post(refresh);
        }
    }

    @Override
    public void onInterrupt() {
        clear();
    }

    @Override
    public void onDestroy() {
        clear();
        super.onDestroy();
    }

    private AccessibilityNodeInfo settingsRoot() {
        if (settingsPackage == null || getSystemService(KeyguardManager.class).isKeyguardLocked()) {
            return null;
        }
        // A focusable accessibility overlay can take key events that bypass Android's key filter.
        // Its trusted window still lets the service inspect the real Settings window underneath.
        for (AccessibilityWindowInfo candidate : getWindows()) {
            if (candidate.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return null;
            if (candidate.getType() == AccessibilityWindowInfo.TYPE_SYSTEM && candidate.isFocused()) {
                return null;
            }
            if (candidate.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = candidate.getRoot();
            return root != null && root.getPackageName() != null
                    && settingsPackage.contentEquals(root.getPackageName()) ? root : null;
        }
        return null;
    }

    private void refreshSelection() {
        if (leaving) return;
        AccessibilityNodeInfo root = settingsRoot();
        if (root == null) {
            window = -1;
            selected = null;
            pageScroll = null;
            queuedActions.clear();
            hideHighlight();
            return;
        }
        if (window != root.getWindowId()) {
            window = root.getWindowId();
            selected = null;
            pageScroll = null;
            queuedActions.clear();
        }
        AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focused != null && focused.isEditable()) {
            hideHighlight();
            return;
        }
        if (pageScroll != null) return;
        List<Row> rows = rows(root);
        int current = indexOf(rows);
        select(current >= 0 ? rows.get(current) : initialRow(root, rows));
    }

    private void navigate(int direction) {
        refreshSelection();
        if (pageScroll != null) {
            queuedActions.addLast(direction);
            return;
        }
        AccessibilityNodeInfo root = settingsRoot();
        if (root == null || selected == null || highlight == null) return;
        if (direction == 0) {
            queuedActions.clear();
            selected.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            return;
        }
        List<Row> rows = rows(root);
        int current = indexOf(rows);
        if (current < 0) return;
        int next = current + direction;
        Row nextRow = next >= 0 && next < rows.size() ? rows.get(next) : null;
        if (nextRow != null && !mostlyVisible(nextRow)) {
            AccessibilityNodeInfo container = scrollContainer(nextRow.node());
            if (startScroll(rows, container, direction, nextRow.label())) return;
        }
        AccessibilityNodeInfo container = scrollContainer(selected);
        if (container != null && (nextRow == null || !inside(nextRow.node(), container))
                && startScroll(rows, container, direction, null)) return;
        if (nextRow != null) select(nextRow);
    }

    private boolean startScroll(List<Row> rows, AccessibilityNodeInfo container, int direction,
                                String target) {
        if (container == null) return false;
        int action = direction > 0 ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        if (!container.performAction(action)) return false;
        List<String> visible = labels(rows.stream().filter(row -> inside(row.node(), container))
                .collect(Collectors.toList()));
        PageScroll scroll = new PageScroll(direction, container, visible, target);
        pageScroll = scroll;
        main.postDelayed(() -> finishScroll(scroll), 400);
        return true;
    }

    private void finishScroll(PageScroll scroll) {
        if (pageScroll != scroll) return;
        pageScroll = null;
        AccessibilityNodeInfo root = settingsRoot();
        if (root != null && root.getWindowId() == window) {
            List<Row> page = rows(root).stream().filter(row -> inside(row.node(), scroll.container()))
                    .collect(Collectors.toList());
            Row exact = page.stream().filter(row -> row.label().equals(scroll.target()))
                    .findFirst().orElse(null);
            if (exact != null) {
                select(exact);
            } else {
                List<Row> fresh = page.stream().filter(row -> !scroll.visible().contains(row.label()))
                        .collect(Collectors.toList());
                if (!fresh.isEmpty()) {
                    select(fresh.get(scroll.direction() > 0 ? 0 : fresh.size() - 1));
                }
            }
        }
        refreshSelection();
        while (pageScroll == null && !queuedActions.isEmpty()) navigate(queuedActions.removeFirst());
    }

    private boolean mostlyVisible(Row row) {
        AccessibilityNodeInfo container = scrollContainer(row.node());
        if (container == null) return true;
        Rect visible = new Rect();
        container.getBoundsInScreen(visible);
        return visible.intersect(row.bounds()) && visible.height() >= row.bounds().height() * 0.7f
                && visible.height() >= 24 * getResources().getDisplayMetrics().density;
    }

    private void goBack() {
        if (leaving || settingsRoot() == null) return;
        leaving = true;
        pageScroll = null;
        queuedActions.clear();
        hideHighlight();
        // Give Settings its window focus back before dispatching Android's Back action.
        main.postDelayed(() -> {
            if (settingsRoot() != null) performGlobalAction(GLOBAL_ACTION_BACK);
            main.postDelayed(() -> {
                leaving = false;
                refreshSelection();
            }, 200);
        }, 100);
    }

    private Row initialRow(AccessibilityNodeInfo root, List<Row> rows) {
        Rect windowBounds = new Rect();
        root.getBoundsInScreen(windowBounds);
        return rows.stream()
                .filter(row -> row.bounds().width() >= windowBounds.width() * 0.98f
                        && scrollContainer(row.node()) != null)
                .findFirst().orElse(rows.isEmpty() ? null : rows.get(0));
    }

    private List<Row> rows(AccessibilityNodeInfo root) {
        List<Row> rows = new ArrayList<>();
        collectRows(root, rows);
        rows.sort(Comparator.comparingInt((Row row) -> row.bounds().top)
                .thenComparingInt(row -> row.bounds().left));
        return rows;
    }

    private static List<String> labels(List<Row> rows) {
        return rows.stream().map(Row::label).collect(Collectors.toList());
    }

    private void collectRows(AccessibilityNodeInfo node, List<Row> rows) {
        if (!node.isVisibleToUser()) return;
        if (node.isEnabled() && node.isClickable() && !node.isScrollable()
                && node.getActionList().contains(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)) {
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) {
                StringBuilder label = new StringBuilder();
                appendLabel(node, label);
                rows.add(new Row(node, bounds, node.getViewIdResourceName() + ":" + label));
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) collectRows(child, rows);
        }
    }

    private void appendLabel(AccessibilityNodeInfo node, StringBuilder label) {
        if (node.getText() != null) label.append(node.getText()).append('\n');
        if (node.getContentDescription() != null) label.append(node.getContentDescription()).append('\n');
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) appendLabel(child, label);
        }
    }

    private static AccessibilityNodeInfo scrollContainer(AccessibilityNodeInfo row) {
        for (AccessibilityNodeInfo parent = row.getParent(); parent != null; parent = parent.getParent()) {
            if (parent.isScrollable()) return parent;
        }
        return null;
    }

    private static boolean inside(AccessibilityNodeInfo row, AccessibilityNodeInfo ancestor) {
        for (AccessibilityNodeInfo parent = row.getParent(); parent != null; parent = parent.getParent()) {
            if (ancestor.equals(parent)) return true;
        }
        return false;
    }

    private int indexOf(List<Row> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).node().equals(selected)) return i;
        }
        return -1;
    }

    private void select(Row row) {
        selected = row == null ? null : row.node();
        if (row == null) {
            hideHighlight();
            return;
        }
        if (highlight == null) {
            highlight = new Highlight();
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.setTitle("Settings touchpad highlight");
            getSystemService(WindowManager.class).addView(highlight, params);
            highlight.requestFocus();
        }
        highlight.bounds.set(row.bounds());
        highlight.invalidate();
    }

    private void hideHighlight() {
        if (highlight == null) return;
        getSystemService(WindowManager.class).removeView(highlight);
        highlight = null;
    }

    private void clear() {
        main.removeCallbacksAndMessages(null);
        handledKeys.clear();
        queuedActions.clear();
        pageScroll = null;
        leaving = false;
        selected = null;
        window = -1;
        hideHighlight();
    }

    private record PressedKey(int device, int code) {}
    private record Row(AccessibilityNodeInfo node, Rect bounds, String label) {}
    private record PageScroll(int direction, AccessibilityNodeInfo container, List<String> visible,
                              String target) {}

    private final class Highlight extends View {
        private final Rect bounds = new Rect();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] location = new int[2];

        Highlight() {
            super(SettingsNavigationService.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setFocusableInTouchMode(true);
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            return handleKey(event) || super.dispatchKeyEvent(event);
        }

        @Override
        public void onWindowFocusChanged(boolean hasFocus) {
            super.onWindowFocusChanged(hasFocus);
            if (!hasFocus) handledKeys.clear();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            getLocationOnScreen(location);
            float left = Math.max(0, bounds.left - location[0]);
            float top = Math.max(0, bounds.top - location[1]);
            float right = Math.min(getWidth(), bounds.right - location[0]);
            float bottom = Math.min(getHeight(), bounds.bottom - location[1]);
            float density = getResources().getDisplayMetrics().density;
            if (right - left < 4 * density || bottom - top < 4 * density) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x3377F8A3);
            canvas.drawRoundRect(left, top, right, bottom, 10 * density, 10 * density, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3 * density);
            paint.setColor(Color.rgb(45, 185, 106));
            canvas.drawRoundRect(left + 2 * density, top + 2 * density, right - 2 * density,
                    bottom - 2 * density, 8 * density, 8 * density, paint);
        }
    }
}
