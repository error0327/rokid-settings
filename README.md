# Advance Settings for Rokid AI Glasses

Advance Settings is a touchpad-friendly shortcut menu for Android settings on Rokid AI Glasses with a display. It gives you a way to reach About phone, Developer options, and other system pages from the glasses.

### Install on the glasses

1. Download **Advance Settings.apk** from the [GitHub release](https://github.com/error0327/rokid-settings/releases/latest) to the phone paired with your glasses.
2. In **Hi Rokid**, open **Toolbox → Glasses app management → Install a new app** and select the APK. Menu labels can vary by Hi Rokid version.
3. Open **Advance Settings** using its gear icon on the glasses.

### Browse settings

Open the gear to start at **Network & internet**. Swipe once to select the next or previous row, tap to open it, and use Back to return to the same selection. Swipe backward from **Search settings** to wrap to **All Android settings**, or forward from **All Android settings** to wrap to **Search settings**. Tap **All Android settings** to open the original Android homepage.

The home screen follows the 17 categories observed on the Rokid glasses. The app loads category icons from the installed system Settings package and uses local alternatives when the firmware has different artwork. Battery percentage, available storage, location status, and device name come from the device.

The app owns the main menu and one level of shortcuts. For example, **Connected devices → Connection preferences** and **System → Developer options** open the native Android pages. Apps, Battery, Storage, Wallpaper, Passwords & accounts, and About phone open directly in Android. A control embedded in a larger Android page opens that page and requests a highlight on the control. When the firmware exposes no direct destination, the app offers the containing menu or the Android homepage.

[Main menu on the glasses](docs/screenshots/settings-home.png) · [Connected devices submenu](docs/screenshots/settings-connected.png)

### Browse Developer option

Choose **Developer option** just above **All Android settings** on the main menu. This shortcut lists the controls on the audited Rokid firmware in their original order, with a short explanation for each. Swipe once per control or use **Search settings** to find one by name.

Tap **System Tracing** to open its Android page. With **Settings touchpad navigation** enabled, tapping an embedded control such as **Wireless debugging** activates its row or switch once. Android handles any confirmation it requires. If touchpad navigation is unavailable, choose **Accessibility** to set it up or **Show row** to use the control manually. Back returns to the selected shortcut. **System → Developer options** still opens the original Android menu directly.

[Developer option on the glasses](docs/screenshots/developer-option.png)

### When touchpad Accessibility is needed

The app handles swipes and taps on its main menu and first-level submenus. You can browse both with **Settings touchpad navigation** turned off. Activating an embedded developer control inside Android requires the service. Shortcuts to dedicated Android pages work without it.

Enable **Settings touchpad navigation** in Android Accessibility if you want to use the optional compact browser for the original Android menus. The service lets the browser read Android’s menu rows, highlight one row per swipe, and open the selected row with a tap.

### Optional recovery after a force-stop

Android can remove the service from Accessibility when the glasses force-stop the app. From version 0.7.2, owners who have already enabled touchpad navigation can allow automatic recovery with a one-time ADB grant. **WRITE_SECURE_SETTINGS gives the app broad access to system settings.** Only grant it to a build you trust. Replace `SERIAL` and `OWNER_ID` with the verified glasses serial and numeric owner user ID.

```sh
adb -s SERIAL shell pm grant --user OWNER_ID io.github.error0327.rokidsettings android.permission.WRITE_SECURE_SETTINGS
```

When you select a shortcut that needs touchpad navigation, Advance Settings restores its own previously connected service and waits for Android to connect it. It leaves other services in the list. Moving to another row or leaving the app cancels the pending action. Switching the service off normally in Accessibility stops recovery until you enable it again. To remove the grant, run the same command with `revoke` in place of `grant`.

### Enable wireless debugging with the Hi Rokid remote

You can use the Hi Rokid remote for these steps even with touchpad Accessibility turned off.

1. Put your glasses and computer on the same trusted Wi-Fi network. On your phone, open **Hi Rokid → Toolbox → Remote control**.
2. Use the remote to open **Advance Settings → About phone** on the glasses. This opens Android’s device information page.
3. Scroll to **Build number**. Use the remote to click that row **seven times**. If Android asks for your device PIN, enter it on the device to finish.
4. Return to **Advance Settings → System → Developer options**. Open Android’s **Wireless debugging** page, turn it on, and review any network confirmation. Availability depends on the glasses firmware.
5. Choose **Pair device with pairing code**. On your computer, run `adb pair IP:PAIRING_PORT` with the address and port from the pairing dialog, then enter the code shown on the glasses.
6. Run `adb devices` to verify the connection. If your glasses do not appear automatically, run `adb connect IP:CONNECTION_PORT` using the address on the main Wireless debugging page. The connection port can differ from the pairing port.

Once connected, you can use Android Debug Bridge (ADB) to install test builds and collect app logs over Wi-Fi. Android handles the pairing and confirmations. Turn off Wireless debugging when you finish. [Android’s wireless ADB guide](https://developer.android.com/tools/adb#wireless)

### Display position and optional tools

Tap the **Advance Settings** heading or hold the selected row to open **Settings setup**. Under **Display position**, swipe to raise or lower the panel, then tap to save. Setup also contains the optional Accessibility-based browser and guided Developer options setup.

### Build

Use JDK 17 and Android SDK 35. On Windows, run `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug`. The installable file is `app/build/outputs/apk/debug/Advance Settings.apk`.
