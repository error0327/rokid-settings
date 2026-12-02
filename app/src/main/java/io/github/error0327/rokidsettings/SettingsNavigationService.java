package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class SettingsNavigationService extends AccessibilityService {
    private static final String DISPLAY_POSITION = "display_position";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<PressedKey> handledKeys = new HashSet<>();
    private final ArrayDeque<Integer> queuedActions = new ArrayDeque<>();
    private final Runnable refresh = this::refreshSelection;
    private String settingsPackage;
    private NavigationPanel panel;
    private AccessibilityNodeInfo selected;
    private String selectedLabel;
    private String positionAnchor;
    private CharSequence screenTitle;
    private int window = -1;
    private PageScroll pageScroll;
    private boolean leaving;
    private boolean positionSelected;
    private boolean editingPosition;
    private int savedPosition;
    private int previewPosition;
    private boolean failedClick;

    @Override
    protected void onServiceConnected() {
        ResolveInfo settings = getPackageManager().resolveActivity(new Intent(Settings.ACTION_SETTINGS),
                PackageManager.MATCH_SYSTEM_ONLY);
        settingsPackage = settings == null ? null : settings.activityInfo.packageName;
        savedPosition = Math.max(0, Math.min(NavigationPanel.POSITION_COUNT - 1,
                preferences().getInt(DISPLAY_POSITION, NavigationPanel.DEFAULT_POSITION)));
        refreshSelection();
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        // The panel also receives input injected directly into the focused window.
        return panel != null && !panel.hasWindowFocus() && handleKey(event);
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
            if (!isSettings(root)) return null;
            screenTitle = candidate.getTitle();
            return root;
        }
        AccessibilityNodeInfo active = getRootInActiveWindow();
        screenTitle = null;
        return isSettings(active) ? active : null;
    }

    private boolean isSettings(AccessibilityNodeInfo root) {
        return root != null && root.getPackageName() != null
                && settingsPackage.contentEquals(root.getPackageName());
    }

    private void refreshSelection() {
        if (leaving) return;
        AccessibilityNodeInfo root = settingsRoot();
        if (root == null) {
            window = -1;
            resetPage();
            hidePanel();
            return;
        }
        if (window != root.getWindowId()) {
            window = root.getWindowId();
            resetPage();
        }
        AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focused != null && focused.isEditable()) {
            hidePanel();
            return;
        }
        if (pageScroll != null) return;
        List<Row> rows = rows(root);
        if (positionAnchor == null && !rows.isEmpty()) {
            positionAnchor = rows.get(initialIndex(root, rows)).label();
        }
        int current = indexOf(rows);
        if (current < 0 && !rows.isEmpty()) current = initialIndex(root, rows);
        showRows(rows, current);
    }

    private void navigate(int direction) {
        refreshSelection();
        if (pageScroll != null) {
            queuedActions.addLast(direction);
            return;
        }
        AccessibilityNodeInfo root = settingsRoot();
        if (root == null || panel == null) return;
        List<Row> rows = rows(root);
        if (editingPosition) {
            if (direction == 0) {
                savedPosition = previewPosition;
                preferences().edit().putInt(DISPLAY_POSITION, savedPosition).apply();
                editingPosition = false;
            } else {
                previewPosition = Math.max(0, Math.min(NavigationPanel.POSITION_COUNT - 1,
                        previewPosition + direction));
            }
            showRows(rows, indexOf(rows));
            return;
        }
        if (positionSelected) {
            int anchor = positionIndex(rows);
            if (direction == 0) {
                previewPosition = savedPosition;
                editingPosition = true;
            } else if (direction > 0 || anchor > 0) {
                positionSelected = false;
                if (direction < 0) anchor--;
            }
            showRows(rows, anchor);
            return;
        }
        if (selected == null) return;
        if (direction == 0) {
            queuedActions.clear();
            if (!selected.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                failedClick = true;
                refreshSelection();
                main.postDelayed(() -> {
                    failedClick = false;
                    refreshSelection();
                }, 1500);
            }
            return;
        }
        int current = indexOf(rows);
        if (current < 0) return;
        int next = current + direction;
        int positionIndex = positionIndex(rows);
        if ((direction < 0 && current == positionIndex)
                || (direction > 0 && next == positionIndex)) {
            positionSelected = true;
            showRows(rows, positionIndex);
            return;
        }
        Row nextRow = next >= 0 && next < rows.size() ? rows.get(next) : null;
        if (nextRow != null && !mostlyVisible(nextRow)) {
            AccessibilityNodeInfo container = scrollContainer(nextRow.node());
            if (startScroll(rows, container, direction, nextRow.label())) return;
        }
        AccessibilityNodeInfo container = scrollContainer(selected);
        if (container != null && (nextRow == null || !inside(nextRow.node(), container))
                && startScroll(rows, container, direction, null)) return;
        if (nextRow != null) showRows(rows, next);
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
                remember(exact);
            } else {
                List<Row> fresh = page.stream().filter(row -> !scroll.visible().contains(row.label()))
                        .collect(Collectors.toList());
                if (!fresh.isEmpty()) {
                    remember(fresh.get(scroll.direction() > 0 ? 0 : fresh.size() - 1));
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
        if (editingPosition || positionSelected) {
            if (editingPosition) editingPosition = false;
            else positionSelected = false;
            refreshSelection();
            return;
        }
        leaving = true;
        pageScroll = null;
        queuedActions.clear();
        hidePanel();
        // Give Settings its window focus back before dispatching Android's Back action.
        main.postDelayed(() -> {
            if (settingsRoot() != null) performGlobalAction(GLOBAL_ACTION_BACK);
            main.postDelayed(() -> {
                leaving = false;
                refreshSelection();
            }, 200);
        }, 100);
    }

    private SharedPreferences preferences() {
        return getSharedPreferences("navigation", MODE_PRIVATE);
    }

    private int initialIndex(AccessibilityNodeInfo root, List<Row> rows) {
        Rect bounds = new Rect();
        root.getBoundsInScreen(bounds);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (row.bounds().width() >= bounds.width() * 0.98f && scrollContainer(row.node()) != null) {
                return i;
            }
        }
        return 0;
    }

    private int positionIndex(List<Row> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).label().equals(positionAnchor)) return i;
        }
        return -1;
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
                String title = Arrays.stream(label.toString().split("\\R"))
                        .map(String::trim).filter(line -> !line.isEmpty()).findFirst()
                        .orElse(getString(R.string.untitled_control));
                AccessibilityNodeInfo toggle = checkableNode(node);
                if (toggle != null) {
                    title = getString(toggle.isChecked() ? R.string.control_enabled
                            : R.string.control_disabled, title);
                }
                rows.add(new Row(node, bounds, node.getViewIdResourceName() + ":" + label, title));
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

    private AccessibilityNodeInfo checkableNode(AccessibilityNodeInfo node) {
        if (node.isCheckable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null || child.isClickable()) continue;
            AccessibilityNodeInfo toggle = checkableNode(child);
            if (toggle != null) return toggle;
        }
        return null;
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
        if (selectedLabel == null) return -1;
        int sameLabel = -1;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (!row.label().equals(selectedLabel)) continue;
            if (row.node().equals(selected)) return i;
            if (sameLabel < 0) sameLabel = i;
        }
        return sameLabel;
    }

    private void remember(Row row) {
        selected = row.node();
        selectedLabel = row.label();
    }

    private void showRows(List<Row> rows, int current) {
        if (current < 0) {
            hidePanel();
            return;
        }
        remember(rows.get(current));
        if (panel == null) {
            panel = new NavigationPanel(this, this::handleKey, handledKeys::clear);
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.START;
            params.setTitle("Settings touchpad panel");
            getSystemService(WindowManager.class).addView(panel, params);
            panel.requestFocus();
        }
        String positionTitle = getString(R.string.display_position);
        if (editingPosition) {
            panel.show(positionTitle, "",
                    getString(R.string.display_position_value, previewPosition + 1,
                            NavigationPanel.POSITION_COUNT),
                    "", getString(R.string.display_position_help), previewPosition);
        } else {
            CharSequence title = screenTitle == null || screenTitle.length() == 0
                    ? getText(R.string.android_settings) : screenTitle;
            String hint = getString(failedClick ? R.string.control_unavailable
                    : R.string.navigation_help);
            int anchor = positionIndex(rows);
            if (positionSelected) {
                String before = current > 0 ? rows.get(current - 1).title() : "";
                panel.show(title, before, positionTitle, rows.get(current).title(), hint, savedPosition);
            } else {
                String before = current == anchor ? positionTitle
                        : current > 0 ? rows.get(current - 1).title() : "";
                String after = current + 1 == anchor ? positionTitle
                        : current + 1 < rows.size() ? rows.get(current + 1).title() : "";
                panel.show(title, before, rows.get(current).title(), after, hint, savedPosition);
            }
        }
    }

    private void hidePanel() {
        if (panel == null) return;
        getSystemService(WindowManager.class).removeView(panel);
        panel = null;
    }

    private void clear() {
        main.removeCallbacksAndMessages(null);
        handledKeys.clear();
        resetPage();
        leaving = false;
        window = -1;
        hidePanel();
    }

    private void resetPage() {
        selected = null;
        selectedLabel = null;
        positionAnchor = null;
        pageScroll = null;
        queuedActions.clear();
        positionSelected = false;
        editingPosition = false;
        failedClick = false;
    }

    private record PressedKey(int device, int code) {}
    private record Row(AccessibilityNodeInfo node, Rect bounds, String label, String title) {}
    private record PageScroll(int direction, AccessibilityNodeInfo container, List<String> visible,
                              String target) {}

}
