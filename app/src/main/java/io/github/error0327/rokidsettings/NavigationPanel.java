package io.github.error0327.rokidsettings;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Predicate;

final class NavigationPanel extends FrameLayout {
    record Item(String title, String summary, int icon, String systemIcon) {
        Item(String title, String summary, int icon) { this(title, summary, icon, ""); }
        Item(String title) { this(title, "", 0); }
    }
    static final int POSITION_COUNT = 7;
    static final int DEFAULT_POSITION = 2;
    private static final int STANDARD_MENU_HEIGHT_DP = 204;
    private static final String DISPLAY_POSITION = "display_position";
    private static final int GREEN = 0xFF76F4A2;
    private static final int MUTED = 0xFFAAC7B5;

    private final Predicate<KeyEvent> handleKey;
    private final Runnable releaseKeys;
    private final LinearLayout menu;
    private final TextView title;
    private final TextView previous;
    private final TextView selected;
    private final TextView next;
    private final TextView help;
    private int position = DEFAULT_POSITION;
    private boolean menuActions;
    private Resources settingsResources;
    private Resources.Theme iconTheme;
    private Runnable previousAction;
    private Runnable nextAction;
    private float downX, downY;
    private boolean swiping, multitouch;

    NavigationPanel(Context context, Predicate<KeyEvent> handleKey, Runnable releaseKeys) {
        super(context);
        this.handleKey = handleKey;
        this.releaseKeys = releaseKeys;
        setBackgroundColor(Color.BLACK);
        setDefaultFocusHighlightEnabled(false);
        setFocusableInTouchMode(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);

        menu = new LinearLayout(context);
        menu.setOrientation(LinearLayout.VERTICAL);
        LayoutParams layout = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        layout.setMarginStart(dp(24));
        layout.setMarginEnd(dp(24));
        addView(menu, layout);

        title = addRow(17, GREEN, true, 1, 36);
        previous = addRow(17, MUTED, false, 2, 36);
        selected = addRow(23, GREEN, true, 4, 64);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(0xFF102519);
        outline.setCornerRadius(dp(12));
        outline.setStroke(dp(2), GREEN);
        selected.setBackground(outline);
        next = addRow(17, MUTED, false, 2, 36);
        help = addRow(14, MUTED, false, 1, 32);
    }

    static int clampPosition(int position) {
        return Math.max(0, Math.min(POSITION_COUNT - 1, position));
    }

    static int loadPosition(Context context) {
        return clampPosition(context.getSharedPreferences("navigation", Context.MODE_PRIVATE)
                .getInt(DISPLAY_POSITION, DEFAULT_POSITION));
    }

    static void savePosition(Context context, int position) {
        context.getSharedPreferences("navigation", Context.MODE_PRIVATE).edit()
                .putInt(DISPLAY_POSITION, clampPosition(position)).apply();
    }

    void setMenuActions(Runnable previousAction, Runnable selectedAction, Runnable nextAction) {
        menuActions = true;
        this.previousAction = previousAction;
        this.nextAction = nextAction;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        title.setAccessibilityHeading(true);
        previous.setOnClickListener(view -> previousAction.run());
        selected.setOnClickListener(view -> selectedAction.run());
        next.setOnClickListener(view -> nextAction.run());
    }

    void setSetupAction(Runnable action) {
        title.setOnClickListener(view -> action.run());
        title.setContentDescription("Settings menu options");
        selected.setOnLongClickListener(view -> {
            action.run();
            return true;
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (!menuActions) return super.dispatchTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            swiping = false;
            multitouch = false;
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN) multitouch = true;
        float dx = event.getX() - downX, dy = event.getY() - downY;
        float delta = Math.abs(dx) >= Math.abs(dy) ? dx : dy;
        if (!swiping && (multitouch || ((action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)
                && Math.abs(delta) > ViewConfiguration.get(getContext()).getScaledTouchSlop()))) {
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            swiping = true;
        }
        if (swiping) {
            if (!multitouch && action == MotionEvent.ACTION_UP && Math.abs(delta) >= dp(20))
                (delta < 0 ? nextAction : previousAction).run();
        } else {
            super.dispatchTouchEvent(event);
        }
        return true;
    }

    void show(CharSequence heading, String before, String current, String after, String hint,
              int verticalPosition) {
        show(heading, before, current, "", after, hint, verticalPosition);
    }

    void show(CharSequence heading, String before, String current, String summary, String after,
              String hint, int verticalPosition) {
        show(heading, new Item(before), new Item(current, summary, 0), new Item(after), hint, verticalPosition);
    }

    void show(CharSequence heading, Item before, Item current, Item after, String hint, int verticalPosition) {
        update(title, heading);
        updateItem(previous, before, 18);
        updateItem(selected, current, 22);
        updateItem(next, after, 18);
        update(help, hint);
        if (menuActions) {
            previous.setEnabled(!before.title().isEmpty());
            next.setEnabled(!after.title().isEmpty());
        }
        if (position != verticalPosition) {
            position = verticalPosition;
            requestLayout();
        }
    }

    private void updateItem(TextView view, Item item, int iconSize) {
        Object iconTag = item.systemIcon().isEmpty() ? item.icon() : item.systemIcon();
        if (!iconTag.equals(view.getTag())) {
            view.setTag(iconTag);
            Drawable image = systemIcon(item.systemIcon());
            if (image == null && item.icon() != 0) image = getContext().getDrawable(item.icon());
            if (image != null) {
                image = image.mutate();
                image.setTint(view == selected ? GREEN : MUTED);
                image.setBounds(0, 0, dp(iconSize), dp(iconSize));
            }
            view.setCompoundDrawablesRelative(image, null, null, null);
            view.setCompoundDrawablePadding(dp(8));
        }
        if (item.summary().isEmpty()) {
            update(view, item.title());
            return;
        }
        SpannableStringBuilder text = new SpannableStringBuilder(item.title()).append('\n');
        int start = text.length();
        text.append(item.summary());
        text.setSpan(new RelativeSizeSpan(0.66f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(MUTED), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new StyleSpan(Typeface.NORMAL), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        update(view, text);
    }

    private Drawable systemIcon(String name) {
        if (name.isEmpty()) return null;
        try {
            if (settingsResources == null) {
                settingsResources = getContext().getPackageManager().getResourcesForApplication("com.android.settings");
                iconTheme = settingsResources.newTheme();
                iconTheme.applyStyle(android.R.style.Theme_Material, true);
            }
            int id = settingsResources.getIdentifier(name, "drawable", "com.android.settings");
            if (id != 0) return settingsResources.getDrawable(id, iconTheme);
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException unavailable) {
            // Other firmware can supply different artwork.
        }
        return null;
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        WindowInsets windowInsets = getRootWindowInsets();
        Insets bars = windowInsets == null ? Insets.NONE
                : windowInsets.getInsets(WindowInsets.Type.systemBars());
        int firstTop = Math.max(dp(24), bars.top + dp(8));
        int availableBottom = getHeight() - bars.bottom - dp(24);
        int standardRange = Math.max(0, availableBottom - dp(STANDARD_MENU_HEIGHT_DP) - firstTop);
        int lastTop = Math.max(firstTop, availableBottom - menu.getHeight());
        int desiredTop = Math.min(lastTop,
                firstTop + standardRange * position / (POSITION_COUNT - 1));
        menu.offsetTopAndBottom(desiredTop - menu.getTop());
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        return handleKey.test(event) || super.dispatchKeyEvent(event);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) releaseKeys.run();
    }

    private TextView addRow(int size, int color, boolean bold, int lines, int height) {
        TextView row = new TextView(getContext());
        row.setTextColor(color);
        row.setTextSize(size);
        row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        row.setPadding(dp(14), dp(4), dp(14), dp(4));
        row.setMinHeight(dp(height));
        row.setMaxLines(lines);
        row.setEllipsize(TextUtils.TruncateAt.END);
        if (bold) row.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        menu.addView(row, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static void update(TextView view, CharSequence text) {
        if (!TextUtils.equals(view.getText(), text)) view.setText(text);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
