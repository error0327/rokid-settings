package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class SettingsNavigationService extends AccessibilityService {
    private enum DeveloperConsent { NONE, WAITING, STARTED }

    private static final int NATIVE_ROW = 0;
    private static final int DISPLAY_POSITION = -1;
    private static final int DEVELOPER_OPTIONS = -2;
    private static boolean fullSettingsOpen;
    private static SettingsNavigationService connectedService;
    private static DeveloperConsent developerConsent = DeveloperConsent.NONE;
    private static int sessionNumber;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final DeveloperOptionsSetup developerSetup = new DeveloperOptionsSetup(this, this::refreshSelection);
    private final SwipeGate swipes = new SwipeGate();
    private final Map<Page, String> pageSelections = new HashMap<>();
    private final Set<String> homeActivities = new HashSet<>();
    private final Set<PressedKey> handledKeys = new HashSet<>();
    private final ArrayDeque<Integer> queuedActions = new ArrayDeque<>();
    private final Runnable refresh = this::refreshSelection;
    private final Runnable resumeAfterClick = () -> {
        launchingNativeItem = false;
        refreshSelection();
    };
    private String settingsPackage;
    private Intent developerOptions;
    private NavigationPanel panel;
    private AccessibilityNodeInfo selected;
    private String selectedLabel;
    private String positionAnchor;
    private CharSequence screenTitle;
    private Page visiblePage;
    private int homeWindow = -1;
    private int observedSession = -1;
    private PageScroll pageScroll;
    private boolean leaving;
    private int shortcut = NATIVE_ROW;
    private boolean editingPosition;
    private int savedPosition;
    private int previewPosition;
    private boolean failedClick;
    private boolean launchingNativeItem;

    static void setFullSettingsOpen(boolean open) {
        if (open || fullSettingsOpen) sessionNumber++;
        fullSettingsOpen = open;
    }

    static boolean isConnected() {
        return connectedService != null;
    }

    static boolean startDeveloperSetup(Context origin) {
        return connectedService != null && connectedService.beginDeveloperSetup(origin);
    }

    static void requestDeveloperSetupAfterConsent() {
        developerConsent = DeveloperConsent.WAITING;
    }

    static boolean clearDeveloperConsentRequest() {
        boolean started = developerConsent == DeveloperConsent.STARTED;
        developerConsent = DeveloperConsent.NONE;
        return started;
    }

    @Override
    protected void onServiceConnected() {
        ResolveInfo settings = getPackageManager().resolveActivity(new Intent(Settings.ACTION_SETTINGS),
                PackageManager.MATCH_SYSTEM_ONLY | PackageManager.MATCH_DEFAULT_ONLY);
        settingsPackage = settings == null ? null : settings.activityInfo.packageName;
        connectedService = settingsPackage == null ? null : this;
        developerOptions = NativeSettings.resolve(this, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        homeActivities.clear();
        if (settings != null) {
            homeActivities.add(settings.activityInfo.name);
            if (settings.activityInfo.targetActivity != null) {
                homeActivities.add(settings.activityInfo.targetActivity);
            }
        }
        savedPosition = NavigationPanel.loadPosition(this);
        if (developerConsent == DeveloperConsent.WAITING) {
            main.postDelayed(() -> continueAfterConsent(6), 350);
        }
        refreshSelection();
    }

    private void continueAfterConsent(int retries) {
        if (connectedService != this || developerConsent != DeveloperConsent.WAITING) return;
        if (isSettings(getRootInActiveWindow()) && beginDeveloperSetup(this)) {
            developerConsent = DeveloperConsent.STARTED;
        } else if (retries > 0) {
            main.postDelayed(() -> continueAfterConsent(retries - 1), 350);
        }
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
            if (!event.isCanceled() && (direction == 0 || swipes.accept(direction, 0, event.getEventTime()))) {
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
        syncSession();
        int type = event.getEventType();
        if (fullSettingsOpen && type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && settingsPackage.contentEquals(event.getPackageName() == null ? "" : event.getPackageName())
                && event.getClassName() != null && homeActivities.contains(event.getClassName().toString())
                && event.getWindowId() >= 0) {
            homeWindow = event.getWindowId();
        }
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
        if (connectedService == this) connectedService = null;
        clear();
        super.onDestroy();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        if (connectedService == this) connectedService = null;
        clear();
        return super.onUnbind(intent);
    }

    private AccessibilityNodeInfo settingsRoot() {
        syncSession();
        if (!fullSettingsOpen || settingsPackage == null
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) {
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
            Rect bounds = new Rect();
            candidate.getBoundsInScreen(bounds);
            return usableRoot(candidate.getRoot(), candidate.getTitle(), bounds);
        }
        AccessibilityNodeInfo active = getRootInActiveWindow();
        if (active == null) return null;
        Rect bounds = new Rect();
        active.getBoundsInScreen(bounds);
        return usableRoot(active, null, bounds);
    }

    private void syncSession() {
        if (observedSession == sessionNumber) return;
        observedSession = sessionNumber;
        homeWindow = -1;
        visiblePage = null;
        pageSelections.clear();
        swipes.reset();
        launchingNativeItem = false;
        main.removeCallbacks(resumeAfterClick);
        resetPage();
    }

    private AccessibilityNodeInfo usableRoot(AccessibilityNodeInfo root, CharSequence title, Rect bounds) {
        if (!isSettings(root)) return null;
        // Platform dialogs keep their own buttons, prompts, and focus.
        var display = getResources().getDisplayMetrics();
        if (bounds.width() < display.widthPixels * 0.9f || bounds.height() < display.heightPixels * 0.7f) {
            return null;
        }
        if (homeWindow < 0) homeWindow = root.getWindowId();
        screenTitle = title;
        return root;
    }

    private boolean isSettings(AccessibilityNodeInfo root) {
        return root != null && root.getPackageName() != null
                && settingsPackage.contentEquals(root.getPackageName());
    }

    private void refreshSelection() {
        if (leaving || launchingNativeItem || developerSetup.isRunning()) return;
        AccessibilityNodeInfo root = settingsRoot();
        if (root == null) {
            pageScroll = null;
            queuedActions.clear();
            hidePanel();
            return;
        }
        Page page = pageOf(root);
        if (!page.equals(visiblePage)) {
            visiblePage = page;
            selected = null;
            selectedLabel = pageSelections.get(page);
            shortcut = NATIVE_ROW;
            editingPosition = false;
            failedClick = false;
            pageScroll = null;
            queuedActions.clear();
            swipes.reset();
            savedPosition = NavigationPanel.loadPosition(this);
        }
        AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focused != null && focused.isEditable()) {
            hidePanel();
            return;
        }
        if (pageScroll != null) return;
        List<Row> rows = rows(root);
        if (page.windowId() == homeWindow && positionAnchor == null && !rows.isEmpty()) {
            int firstCategory = initialIndex(root, rows);
            positionAnchor = rows.subList(0, firstCategory).stream()
                    .filter(row -> isSearch(row.node())).findFirst().orElse(rows.get(firstCategory)).label();
        }
        int current = indexOf(rows);
        if (current < 0 && !rows.isEmpty()) current = initialIndex(root, rows);
        showRows(rows, current);
    }

    private Page pageOf(AccessibilityNodeInfo root) {
        String title = TextUtils.isEmpty(screenTitle) ? "" : screenTitle.toString();
        if (title.isEmpty() && visiblePage != null && visiblePage.windowId() == root.getWindowId()) {
            title = visiblePage.title();
        }
        return new Page(root.getWindowId(), title);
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
                NavigationPanel.savePosition(this, savedPosition);
                editingPosition = false;
            } else {
                previewPosition = NavigationPanel.clampPosition(previewPosition + direction);
            }
            showRows(rows, indexOf(rows));
            return;
        }
        if (shortcut != NATIVE_ROW) {
            navigateShortcut(rows, direction);
            return;
        }
        if (selected == null) return;
        if (direction == 0) {
            queuedActions.clear();
            if (!selected.isClickable()) return;
            if (selected.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                handOffToAndroid();
            } else {
                showUnavailable();
            }
            return;
        }
        int current = indexOf(rows);
        if (current < 0) return;
        int next = current + direction;
        int positionIndex = positionIndex(rows);
        if ((direction < 0 && current == positionIndex)
                || (direction > 0 && next == positionIndex)) {
            shortcut = direction < 0 || developerOptions == null ? DISPLAY_POSITION : DEVELOPER_OPTIONS;
            showRows(rows, positionIndex);
            return;
        }
        Row nextRow = next >= 0 && next < rows.size() ? rows.get(next) : null;
        AccessibilityNodeInfo container = scrollContainer(selected);
        if (container != null && (nextRow == null || !inside(nextRow.node(), container))
                && startScroll(rows, container, direction)) return;
        if (nextRow != null) showRows(rows, next);
    }

    private void navigateShortcut(List<Row> rows, int direction) {
        int anchor = positionIndex(rows);
        if (anchor < 0) {
            shortcut = NATIVE_ROW;
            refreshSelection();
            return;
        }
        if (direction == 0) {
            if (shortcut == DISPLAY_POSITION) {
                previewPosition = savedPosition;
                editingPosition = true;
            } else {
                if (!NativeSettings.developerOptionsEnabled(this)) {
                    if (!beginDeveloperSetup(this)) showUnavailable();
                    return;
                }
                try {
                    startActivity(new Intent(developerOptions).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    handOffToAndroid();
                    return;
                } catch (ActivityNotFoundException | SecurityException unavailable) {
                    showUnavailable();
                    return;
                }
            }
        } else if (direction < 0 && shortcut == DISPLAY_POSITION && developerOptions != null) {
            shortcut = DEVELOPER_OPTIONS;
        } else if (direction > 0 && shortcut == DEVELOPER_OPTIONS) {
            shortcut = DISPLAY_POSITION;
        } else if (direction > 0 || anchor > 0) {
            shortcut = NATIVE_ROW;
            if (direction < 0) anchor--;
        }
        showRows(rows, anchor);
    }

    private boolean beginDeveloperSetup(Context origin) {
        if (!developerSetup.start(origin)) return false;
        hidePanel();
        return true;
    }

    private void handOffToAndroid() {
        launchingNativeItem = true;
        hidePanel();
        main.postDelayed(resumeAfterClick, 450);
    }

    private void showUnavailable() {
        failedClick = true;
        refreshSelection();
        main.postDelayed(() -> {
            failedClick = false;
            refreshSelection();
        }, 1500);
    }

    private boolean startScroll(List<Row> rows, AccessibilityNodeInfo container, int direction) {
        int action = direction > 0 ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        AccessibilityNodeInfo scrolled = container;
        while (scrolled != null && !scrolled.performAction(action)) {
            scrolled = scrollContainer(scrolled);
        }
        if (scrolled == null) return false;
        AccessibilityNodeInfo viewport = scrolled;
        List<String> visible = labels(rows.stream().filter(row -> inside(row.node(), viewport))
                .collect(Collectors.toList()));
        PageScroll scroll = new PageScroll(direction, viewport, visible);
        pageScroll = scroll;
        main.postDelayed(() -> finishScroll(scroll), 400);
        return true;
    }

    private void finishScroll(PageScroll scroll) {
        if (pageScroll != scroll) return;
        pageScroll = null;
        AccessibilityNodeInfo root = settingsRoot();
        if (root != null && pageOf(root).equals(visiblePage)) {
            List<Row> fresh = rows(root).stream()
                    .filter(row -> inside(row.node(), scroll.container()) && !scroll.visible().contains(row.label()))
                    .collect(Collectors.toList());
            if (!fresh.isEmpty()) {
                remember(fresh.get(scroll.direction() > 0 ? 0 : fresh.size() - 1));
            }
        }
        refreshSelection();
        while (pageScroll == null && !queuedActions.isEmpty()) navigate(queuedActions.removeFirst());
    }

    private void goBack() {
        if (leaving || settingsRoot() == null) return;
        if (editingPosition || shortcut != NATIVE_ROW) {
            if (editingPosition) editingPosition = false;
            else shortcut = NATIVE_ROW;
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
        if (visiblePage == null || visiblePage.windowId() != homeWindow) return -1;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).label().equals(positionAnchor)) return i;
        }
        return -1;
    }

    private static boolean isSearch(AccessibilityNodeInfo node) {
        String id = node.getViewIdResourceName();
        return id != null && id.contains("search");
    }

    private List<Row> rows(AccessibilityNodeInfo root) {
        List<Row> rows = new ArrayList<>();
        collectRows(root, rows, false);
        rows.sort(Comparator.comparingInt((Row row) -> row.bounds().top)
                .thenComparingInt(row -> row.bounds().left));
        return rows;
    }

    private static List<String> labels(List<Row> rows) {
        return rows.stream().map(Row::label).collect(Collectors.toList());
    }

    private void collectRows(AccessibilityNodeInfo node, List<Row> rows, boolean insideAction) {
        if (!node.isVisibleToUser()) return;
        boolean action = node.isClickable() && !node.isScrollable();
        if (action) {
            addRow(node, node, rows);
        } else if (!insideAction && isInformationTitle(node)) {
            AccessibilityNodeInfo parent = node.getParent();
            if (hasSummary(parent)) addRow(node, parent, rows);
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) collectRows(child, rows, insideAction || action);
        }
    }

    private boolean isInformationTitle(AccessibilityNodeInfo node) {
        String id = node.getViewIdResourceName();
        return id != null && id.endsWith(":id/title") && !TextUtils.isEmpty(node.getText())
                && !node.isHeading() && scrollContainer(node) != null;
    }

    private boolean hasSummary(AccessibilityNodeInfo row) {
        if (row == null || row.isScrollable()) return false;
        for (int i = 0; i < row.getChildCount(); i++) {
            AccessibilityNodeInfo child = row.getChild(i);
            String id = child == null ? null : child.getViewIdResourceName();
            if (id != null && id.endsWith(":id/summary")) return true;
        }
        return false;
    }

    private void addRow(AccessibilityNodeInfo node, AccessibilityNodeInfo contentNode, List<Row> rows) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.isEmpty()) return;
        Set<String> content = new LinkedHashSet<>();
        if (node != contentNode) addLabel(content, node.getText());
        collectLabels(contentNode, content);
        List<String> labels = new ArrayList<>(content);
        String title = labels.isEmpty() ? getString(R.string.untitled_control) : labels.get(0);
        String key = node.getViewIdResourceName() + ":" + title;
        String summary = labels.size() > 1 ? String.join(" · ", labels.subList(1, labels.size())) : "";
        AccessibilityNodeInfo toggle = checkableNode(node);
        if (toggle != null) {
            title = getString(toggle.isChecked() ? R.string.control_enabled : R.string.control_disabled, title);
        }
        rows.add(new Row(node, bounds, key, title, summary));
    }

    private void collectLabels(AccessibilityNodeInfo node, Set<String> labels) {
        addLabel(labels, node.getText());
        addLabel(labels, node.getContentDescription());
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) collectLabels(child, labels);
        }
    }

    private static void addLabel(Set<String> labels, CharSequence value) {
        if (value == null) return;
        Arrays.stream(value.toString().split("\\R"))
                .map(String::trim).filter(line -> !line.isEmpty()).forEach(labels::add);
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
        if (visiblePage != null) pageSelections.put(visiblePage, selectedLabel);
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
        String developerTitle = getString(R.string.developer_options);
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
            String previous = current > 0 ? rows.get(current - 1).title() : "";
            if (shortcut == DEVELOPER_OPTIONS) {
                panel.show(title, previous, developerTitle, getString(R.string.developer_menu_summary),
                        positionTitle, hint, savedPosition);
            } else if (shortcut == DISPLAY_POSITION) {
                String before = developerOptions == null ? previous : developerTitle;
                panel.show(title, before, positionTitle, rows.get(current).title(), hint, savedPosition);
            } else {
                String before = current == anchor ? positionTitle
                        : previous;
                String after = current + 1 == anchor ? (developerOptions == null ? positionTitle : developerTitle)
                        : current + 1 < rows.size() ? rows.get(current + 1).title() : "";
                Row row = rows.get(current);
                String rowHint = row.node().isClickable() ? hint : getString(R.string.information_row_help);
                panel.show(title, before, row.title(), row.summary(), after, rowHint, savedPosition);
            }
        }
    }

    private void hidePanel() {
        if (panel == null) return;
        getSystemService(WindowManager.class).removeView(panel);
        panel = null;
    }

    private void clear() {
        developerSetup.cancel();
        main.removeCallbacksAndMessages(null);
        handledKeys.clear();
        resetPage();
        leaving = false;
        launchingNativeItem = false;
        visiblePage = null;
        pageSelections.clear();
        swipes.reset();
        hidePanel();
    }

    private void resetPage() {
        selected = null;
        selectedLabel = null;
        positionAnchor = null;
        pageScroll = null;
        queuedActions.clear();
        shortcut = NATIVE_ROW;
        editingPosition = false;
        failedClick = false;
    }

    private record PressedKey(int device, int code) {}
    private record Page(int windowId, String title) {}
    private record Row(AccessibilityNodeInfo node, Rect bounds, String label, String title, String summary) {}
    private record PageScroll(int direction, AccessibilityNodeInfo container, List<String> visible) {}

}
