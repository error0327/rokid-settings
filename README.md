# Advance Settings for Rokid AI Glasses

Open the gear to start at **Network & internet**. Swipe once to select the next or previous row, tap to open it, and use Back to return to the same selection. Swipe backward from **Search settings** to wrap to **All Android settings**, or forward from **All Android settings** to wrap to **Search settings**. Tap **All Android settings** to open the original Android homepage.

The home screen follows the 17 categories observed on the Rokid glasses. The app loads category icons from the installed system Settings package and uses local alternatives when the firmware has different artwork. Battery percentage, available storage, location status, and device name come from the device.

The app owns the main menu and one level of shortcuts. For example, **Connected devices → Connection preferences** and **System → Developer options** open the native Android pages. Apps, Battery, Storage, Wallpaper, Passwords & accounts, and About phone open directly in Android. A control embedded in a larger Android page opens that page and requests a highlight on the control. When the firmware exposes no direct destination, the app offers the containing menu or the Android homepage.

[Main menu on the glasses](docs/screenshots/settings-home.png) · [Connected devices submenu](docs/screenshots/settings-connected.png)

### Browse Developer option

Choose **Developer option** just above **All Android settings** on the main menu. This shortcut lists the controls on the audited Rokid firmware in their original order, with a short explanation for each. Swipe once per control or use **Search settings** to find one by name.

Tap **System Tracing** to open its Android page. With **Settings touchpad navigation** enabled, tapping an embedded control such as **USB debugging** activates its exact switch once. Android handles any confirmation it requires. If touchpad navigation is off, the app explains how to enable it before opening the control. Back returns to the selected shortcut. **System → Developer options** still opens the original Android menu directly.

[Developer option on the glasses](docs/screenshots/developer-option.png)

[One-tap control prompt when touchpad navigation is off](docs/screenshots/native-control-access.png)

### When touchpad Accessibility is needed

The app handles swipes and taps on its main menu and first-level submenus. You can browse both with **Settings touchpad navigation** turned off. Activating an embedded developer control inside Android requires the service. Shortcuts to dedicated Android pages work without it.

Enable **Settings touchpad navigation** in Android Accessibility if you want to use the optional compact browser for the original Android menus. The service lets the browser read Android’s menu rows, highlight one row per swipe, and open the selected row with a tap.

### Enable Developer options with the Hi Rokid remote

You can use the Hi Rokid remote for these steps even with touchpad Accessibility turned off.

1. On your phone, open **Hi Rokid** and open the remote control for your glasses.
2. Use the remote to open **Advance Settings → About phone** on the glasses. This opens Android’s device information page.
3. Scroll to **Build number**. Use the remote to click that row **seven times**. If Android asks for your device PIN, enter it on the device to finish.
4. Go back to the main **Advance Settings** menu on the glasses and open **System → Developer options**. You’ll find **Wireless debugging** there.

### Display position and optional tools

Tap the **Advance Settings** heading or hold the selected row to open **Settings setup**. Under **Display position**, swipe to raise or lower the panel, then tap to save. Setup also contains the optional Accessibility-based browser and guided Developer options setup.

### Build

Use JDK 17 and Android SDK 35. On Windows, run `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug`. The installable file is `app/build/outputs/apk/debug/Advance Settings.apk`.
