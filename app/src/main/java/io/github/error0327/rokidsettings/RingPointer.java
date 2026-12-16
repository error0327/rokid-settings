package io.github.error0327.rokidsettings;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import java.util.concurrent.ArrayBlockingQueue;

/** A non-touchable pointer. The Binder channel carries flags and cursor state only. */
final class RingPointer extends View {
    private static final int[] PIXELS = {30, 19, 12};
    private final WindowManager windows;
    private final WindowManager.LayoutParams params;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final MouseSettings settings;
    private final ArrayBlockingQueue<ButtonAction> centerPresses = new ArrayBlockingQueue<>(8);
    private ButtonAction heldCenter = ButtonAction.ORIGINAL;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private volatile boolean stopped;
    private final Runnable offline = () -> render(-3);
    private final int dimensions;
    private int last = -3;
    private boolean shown;
    String status = "Start ADB helper";

    RingPointer(AccessibilityService service) {
        super(service);
        settings = new MouseSettings(service);
        windows = service.getSystemService(WindowManager.class);
        var bounds = windows.getMaximumWindowMetrics().getBounds();
        dimensions = (bounds.width() << 16) | (bounds.height() << 4);
        params = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.setFitInsetsTypes(0);
        params.setTitle("D06 pointer");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        arrow.moveTo(1, 1);
        arrow.lineTo(1, 25);
        arrow.lineTo(7, 19);
        arrow.lineTo(12, 29);
        arrow.lineTo(17, 26);
        arrow.lineTo(12, 16);
        arrow.lineTo(22, 16);
        arrow.close();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.scale(getWidth() / 30f, getHeight() / 30f);
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeWidth(2 * 30f / getWidth());
        paint.setColor(Color.BLACK);
        canvas.drawPath(arrow, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawPath(arrow, paint);
    }

    // The D06 consumer interface sends a notification prefix (204), then
    // scan 158, which Rokid maps to Enter. Never grab its other media keys.
    boolean centerKey(KeyEvent event) {
        int scan = event.getScanCode();
        if (scan != 204 && scan != 158) return false;
        InputDevice device = event.getDevice();
        if (device == null || device.getVendorId() != 0x248a || device.getProductId() != 0x0101
                || !device.getName().startsWith("D06 Pro ")) return false;
        ButtonAction assignment = MouseSettings.READY.equals(status)
                ? settings.assignment("center") : ButtonAction.ORIGINAL;
        if (scan == 204) return assignment != ButtonAction.ORIGINAL;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
            heldCenter = assignment;
        if (heldCenter == ButtonAction.ORIGINAL) return false;
        if (event.getAction() == KeyEvent.ACTION_UP) {
            if (!event.isCanceled() && MouseSettings.READY.equals(status))
                centerPresses.offer(heldCenter);
            heldCenter = ButtonAction.ORIGINAL;
        }
        return true;
    }

    boolean keepActive() {
        return !stopped && settings.keepActive();
    }

    // Deliver a queued press only between gestures, once per key release.
    int report(int state, boolean acceptCenter) {
        if (stopped || !settings.enabled()) return -1;
        main.post(() -> {
            if (stopped) return;
            main.removeCallbacks(offline);
            main.postDelayed(offline, 3000);
            if (state != last) render(state);
        });
        // The helper requests display dimensions before grabbing a device.
        // Once connected it requests live options on each report.
        if (state < 0) {
            centerPresses.clear();
            return dimensions;
        }
        ButtonAction center = acceptCenter ? centerPresses.poll() : null;
        return settings.flags() | (center == null ? 0 : center.ordinal() << ButtonAction.CENTER);
    }

    void resize() { render(last); }

    private void render(int state) {
        if (stopped) return;
        if (state < 0) centerPresses.clear();
        last = state;
        status = switch (state) {
            case -3 -> "Start ADB helper";
            case -2 -> MouseSettings.DENIED;
            case -1 -> MouseSettings.WAIT;
            default -> MouseSettings.READY;
        };
        if (state < 0 || (state & (1 << 30)) == 0) {
            hidePointer();
            return;
        }
        params.x = (state >> 15) & 32767;
        params.y = state & 32767;
        params.width = params.height = PIXELS[settings.size()];
        if (shown) windows.updateViewLayout(this, params);
        else {
            windows.addView(this, params);
            shown = true;
        }
    }

    private void hidePointer() {
        if (shown) windows.removeViewImmediate(this);
        shown = false;
    }

    void stop() {
        stopped = true;
        main.removeCallbacks(offline);
        hidePointer();
    }
}
