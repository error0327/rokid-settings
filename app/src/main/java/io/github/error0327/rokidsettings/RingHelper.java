package io.github.error0327.rokidsettings;

import android.content.AttributionSource;
import android.os.Binder;
import android.os.Bundle;
import android.os.DeadObjectException;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.lang.reflect.Method;

import static android.view.MotionEvent.*;

/** Run only by the owner's ADB shell. No app component has input injection privileges. */
public final class RingHelper {
    private static native int grab();
    private static native int readFrame(int fd, int[] frame, int timeoutMs);
    private static native void release(int fd);
    private final Object input;
    private final Method inject, setButton;
    private long down;
    private boolean touch;
    private int pressed;
    private boolean keepActive;
    private int providerPid;

    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        RingHelper helper = new RingHelper();
        helper.run();
    }

    private void run() throws Exception {
        IBinder channel = connect(false);
        System.out.println("Ready");
        while (true) {
            try {
                session(channel);
                return;
            } catch (DeadObjectException lost) {
                // session() closes the input device before any retry. Never
                // reopen Settings on a manual stop, app update or opt-out.
                if (!keepActive || channel.isBinderAlive()) return;
                keepActive = false;
                RingRecovery.Decision decision = RingRecovery.afterExit(providerPid);
                if (decision == RingRecovery.Decision.STOP) return;
                channel = connect(decision == RingRecovery.Decision.RESTORE_SERVICE);
                System.out.println("Reconnected to Settings (" + decision + ")");
            }
        }
    }

    // Obtain the app's channel using the same provider lookup as Android's
    // content command. Release the provider reference immediately.
    private IBinder connect(boolean restore) throws Exception {
        Object am = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null);
        Class<?> api = Class.forName("android.app.IActivityManager");
        Binder token = new Binder();
        String name = RingProvider.AUTHORITY;
        Object holder = api.getMethod("getContentProviderExternal", String.class, int.class,
                IBinder.class, String.class).invoke(am, name, 0, token, "rokid-ring");
        if (holder == null) throw new IllegalStateException("Missing Advance Settings");
        try {
            Object provider = holder.getClass().getField("provider").get(holder);
            AttributionSource shell = new AttributionSource.Builder(2000).setPackageName("com.android.shell").build();
            Bundle result = (Bundle) Class.forName("android.content.IContentProvider")
                    .getMethod("call", AttributionSource.class, String.class, String.class, String.class, Bundle.class)
                    .invoke(provider, shell, name, restore ? "recover" : "connect", null, null);
            providerPid = result.getInt("pid");
            return result.getBinder("pointer");
        } finally {
            api.getMethod("removeContentProviderExternal", String.class, IBinder.class).invoke(am, name, token);
        }
    }

    private int report(IBinder channel, int state) throws RemoteException {
        return report(channel, state, false);
    }

    private int report(IBinder channel, int state, boolean acceptCenter) throws RemoteException {
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInt(state);
            data.writeBoolean(acceptCenter);
            if (!channel.transact(IBinder.FIRST_CALL_TRANSACTION, data, reply, 0))
                throw new RemoteException("Ring service unavailable");
            int result = reply.readInt();
            keepActive = reply.readBoolean();
            return result;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    private static int cursor(RingMotion m) {
        return (m.visible ? 1 << 30 : 0) | (m.x << 15) | m.y;
    }

    // Android 12 shell input APIs. Resolve before grabbing so unsupported
    // firmware falls back to Android's original mouse automatically.
    private RingHelper() throws ReflectiveOperationException {
        Object binder = Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "input");
        Class<?> api = Class.forName("android.hardware.input.IInputManager");
        input = Class.forName(api.getName() + "$Stub").getMethod("asInterface", IBinder.class)
                .invoke(null, binder);
        inject = api.getMethod("injectInputEvent", InputEvent.class, int.class);
        setButton = MotionEvent.class.getMethod("setActionButton", int.class);
    }

    private void session(IBinder channel) throws Exception {
        while (true) {
            int flags = report(channel, -1);
            if (flags < 0) {
                Thread.sleep(1000);
                continue;
            }
            int width = flags >>> 16, height = (flags >>> 4) & 4095;
            if (width < 320 || width > 4095 || height < 400) return;
            int fd = grab();
            if (fd < 0) {
                report(channel, fd);
                Thread.sleep(1000);
                continue;
            }
            RingMotion m = new RingMotion(width, height);
            int[] frame = new int[7];
            try {
                while (true) {
                    flags = report(channel, cursor(m), !touch && pressed == 0);
                    if (flags < 0) break;
                    perform(ButtonAction.read(flags, ButtonAction.CENTER), m);
                    int result = readFrame(fd, frame, (flags & ButtonAction.CUSTOM_CENTER) != 0 ? 35 : 250);
                    if (result < 0) break;
                    if (result == 0) continue;
                    // The owner may have switched off the helper during poll().
                    flags = report(channel, cursor(m));
                    if (flags < 0) break;
                    if (frame[5] != 0) key(frame[5], frame[6]);
                    RingMotion.Action action = m.update(frame, flags, SystemClock.uptimeMillis());
                    if (action == RingMotion.Action.START || action == RingMotion.Action.WHEEL) {
                        // Tell the overlay to hide before dispatching the first scroll event.
                        if (report(channel, cursor(m)) < 0) break;
                    }
                    dispatch(action, m);
                    frame[0] = frame[1] = frame[2] = frame[3] = frame[5] = frame[6] = 0;
                }
            } finally {
                release(fd);
                if (touch || pressed != 0) motion(m, ACTION_CANCEL, 0, 0);
                touch = false;
                pressed = 0;
            }
            report(channel, -1);
        }
    }

    private void dispatch(RingMotion.Action action, RingMotion m) throws Exception {
        switch (action) {
            case BUTTON -> perform(m.button, m);
            case START -> {
                touch = true;
                motion(m, ACTION_DOWN, 0, 0);
                m.advance();
                motion(m, ACTION_MOVE, 0, 0);
            }
            case SWIPE -> motion(m, ACTION_MOVE, 0, 0);
            case END, CANCEL -> {
                motion(m, action == RingMotion.Action.END ? ACTION_UP : ACTION_CANCEL, 0, 0);
                touch = false;
            }
            case MOUSE, WHEEL -> {
                int changed = pressed ^ m.buttons;
                for (int bit = 1; bit <= 16; bit <<= 1) {
                    if ((changed & bit) != 0 && (pressed & bit) != 0)
                        motion(m, ACTION_BUTTON_RELEASE, m.buttons, bit);
                }
                if (pressed == 0 && m.buttons != 0) motion(m, ACTION_DOWN, m.buttons, 0);
                if (pressed != 0 && m.buttons == 0) motion(m, ACTION_UP, 0, 0);
                for (int bit = 1; bit <= 16; bit <<= 1) {
                    if ((changed & bit & m.buttons) != 0)
                        motion(m, ACTION_BUTTON_PRESS, m.buttons, bit);
                }
                pressed = m.buttons;
                if (action == RingMotion.Action.WHEEL) motion(m, ACTION_SCROLL, pressed, 0);
                else if (changed == 0) motion(m, pressed == 0 ? ACTION_HOVER_MOVE : ACTION_MOVE, pressed, 0);
            }
            case NONE -> { }
        }
    }

    private void perform(ButtonAction action, RingMotion m) throws Exception {
        if (action == ButtonAction.CLICK) {
            // An explicit click is always primary, even with Invert buttons on.
            m.buttons = BUTTON_PRIMARY;
            dispatch(RingMotion.Action.MOUSE, m);
            m.buttons = 0;
            dispatch(RingMotion.Action.MOUSE, m);
            return;
        }
        int code = switch (action) {
            case BACK -> KeyEvent.KEYCODE_BACK;
            case SELECT -> KeyEvent.KEYCODE_DPAD_CENTER;
            case UP -> KeyEvent.KEYCODE_DPAD_UP;
            case DOWN -> KeyEvent.KEYCODE_DPAD_DOWN;
            default -> KeyEvent.KEYCODE_UNKNOWN;
        };
        if (code != KeyEvent.KEYCODE_UNKNOWN) {
            KeyEvent press = keyboardEvent(KeyEvent.ACTION_DOWN, code);
            send(press);
            send(KeyEvent.changeAction(press, KeyEvent.ACTION_UP));
        }
    }

    private static KeyEvent keyboardEvent(int action, int code) {
        // The two-argument constructor leaves eventTime at zero. Android
        // can discard those events as stale before the focused app sees them.
        long now = SystemClock.uptimeMillis();
        return new KeyEvent(now, now, action, code, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD);
    }

    private void motion(RingMotion m, int action, int buttons, int button) throws Exception {
        long now = SystemClock.uptimeMillis();
        if (action == ACTION_DOWN) down = now;
        PointerProperties pointer = new PointerProperties();
        pointer.id = 0;
        pointer.toolType = touch ? TOOL_TYPE_FINGER : TOOL_TYPE_MOUSE;
        PointerCoords point = new PointerCoords();
        point.x = touch ? m.swipeX : m.x;
        point.y = touch ? m.swipeY : m.y;
        point.pressure = (touch && action != ACTION_UP && action != ACTION_CANCEL) || buttons != 0 ? 1 : 0;
        if (action == ACTION_SCROLL) {
            point.setAxisValue(AXIS_VSCROLL, m.vertical);
            point.setAxisValue(AXIS_HSCROLL, m.horizontal);
        }
        MotionEvent event = MotionEvent.obtain(down, now, action, 1,
                new PointerProperties[]{pointer}, new PointerCoords[]{point},
                0, buttons, 1, 1, 0, 0, touch ? InputDevice.SOURCE_TOUCHSCREEN : InputDevice.SOURCE_MOUSE, 0);
        try {
            if (button != 0) setButton.invoke(event, button);
            send(event);
        } finally {
            event.recycle();
        }
    }

    private void send(InputEvent event) throws Exception {
        if (!Boolean.TRUE.equals(inject.invoke(input, event, 0)))
            throw new IllegalStateException("Android rejected ring input");
    }

    private void key(int scan, int value) throws Exception {
        int code = switch (scan) {
            case 28 -> KeyEvent.KEYCODE_ENTER;
            case 103 -> KeyEvent.KEYCODE_DPAD_UP;
            case 105 -> KeyEvent.KEYCODE_DPAD_LEFT;
            case 106 -> KeyEvent.KEYCODE_DPAD_RIGHT;
            case 108 -> KeyEvent.KEYCODE_DPAD_DOWN;
            case 139 -> KeyEvent.KEYCODE_MENU;
            case 158 -> KeyEvent.KEYCODE_BACK;
            default -> KeyEvent.KEYCODE_UNKNOWN;
        };
        if (code != KeyEvent.KEYCODE_UNKNOWN)
            send(keyboardEvent(value == 0 ? KeyEvent.ACTION_UP : KeyEvent.ACTION_DOWN, code));
    }
}
