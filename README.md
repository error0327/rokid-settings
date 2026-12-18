# Advance Settings for Rokid AI Glasses

Advance Settings is a touchpad-friendly shortcut menu for Android settings on Rokid AI Glasses with a display. It gives you a way to reach About phone, Developer options, and other system pages from the glasses.

### Install on the glasses

1. Download **Advance Settings.apk** from the [GitHub release](https://github.com/error0327/rokid-settings/releases/latest) to the phone paired with your glasses.
2. In **Hi Rokid**, open **Toolbox → Glasses app management → Install a new app** and select the APK. Menu labels can vary by Hi Rokid version.
3. Open **Advance Settings** using its gear icon on the glasses.

### Browse settings

Open the gear to start at **Network & internet**. Swipe once to select the next or previous row, tap to open it, and use Back to return to the same selection. Swipe backward from **Search settings** to wrap to **All Android settings**, or forward from **All Android settings** to wrap to **Search settings**. Tap **All Android settings** to open the original Android homepage.

The home screen follows the 17 categories observed on the Rokid glasses. The app loads category icons from the installed system Settings package and uses local alternatives when the firmware has different artwork. Battery percentage, available storage, location status, and device name come from the device.

The app owns the main menu and shortcut lists. For example, **Connected devices → Connection preferences** and **System → Developer options** open the native Android pages. Apps, Battery, Storage, Wallpaper, Passwords & accounts, and About phone open directly in Android. A control embedded in a larger Android page opens that page and requests a highlight on the control. When the firmware exposes no direct destination, the app offers the containing menu or the Android homepage.

[Main menu on the glasses](docs/screenshots/settings-home.png) · [Connected devices submenu](docs/screenshots/settings-connected.png)

### Choose a Wi-Fi network

Open **Network & internet → Wi-Fi** or search for **wifi**. Android calls this page **Internet**. Select a network to connect, or tap the gear beside the connected network to open **Network details**. Scroll down to **Frequency** to see the current band. On the tested Rokid Android 12 firmware this value is read-only. The pencil opens the network editor, where **Advanced options** includes metering, proxy and IP settings.

**Wi-Fi preferences** opens Android’s **Network preferences** page. **Saved networks** opens the Wi-Fi list and requests a highlight on the saved networks row. Scroll down and tap that row if needed. This route avoids a crash in the firmware’s standalone saved networks activity. These shortcuts work without a background service or an ADB grant.

### Use a D06 Pro ring mouse across apps

Open **Mouse** below **Connected devices**. Set each option separately. Choices are saved even when **Ring controls** is off.

* **Invert → Movement** reverses both pointer axes for a ring worn rotated 180°.
* **Invert → Buttons** swaps ordinary primary and secondary mouse clicks. Explicit button assignments keep their chosen action.
* **Invert → Scrolling** reverses vertical swipes and wheel direction.
* **Button actions** lets you change what each physical press does. Left and right are from your perspective with the ring rotated 180°. Tap a row to cycle through Original, Click, Android Back, Select focused, Up one step, Down one step and Disabled. **Click** presses at the pointer's position. **Select focused** activates the item selected by keyboard navigation.
* **Pointer size** cycles through Standard (30 px), Small (19 px) and Extra small (12 px).
* **Hide on scroll** starts on. The pointer stays at its previous location and reappears on movement. The D06 sends a drag followed by a return trip. The helper converts recognized drags to centered touch swipes and suppresses the return trip. A real wheel event scrolls at the pointer.
* **Keep active** is optional. Turn it on to reconnect the running helper if Android frees the Settings process while you use another app. You can leave Advance Settings once **Ring controls** shows **Active**.

| Physical control with ring reversed | Initial action |
| --- | --- |
| Right button | Android Back |
| Left button | Click |
| Center press | Original (Enter on the tested glasses) |

The D06 Pro reports side presses as horizontal drags. The helper recognizes the two 16-step sequences and consumes the return movement. Choosing **Original** restores the horizontal swipe on that side. A gesture producing the exact same sequence cannot be distinguished from a physical button press. Vertical scrolling stays independent. For the center button, the Accessibility service handles the ring's two-key sequence only if you choose a custom action.

#### Start or stop the helper

This is an experimental feature for the D06 Pro on Rokid Android 12. It needs **Settings touchpad navigation** in Accessibility for its pointer overlay and an owner-started ADB helper to handle the mouse. **Only use a trusted APK and script.** The helper runs with shell privileges, which include input injection across apps. It uses Android internal APIs that may change on other firmware. No root or secure-settings grant is needed for mouse control.

1. Install the APK and pair the ring. Follow the wireless debugging steps below and verify the glasses serial and owner user 0.
2. In the project directory, replace `SERIAL` with the glasses serial and run these commands.

```sh
adb -s SERIAL push tools/mouse.sh /data/local/tmp/rokid-mouse.sh
adb -s SERIAL shell sh /data/local/tmp/rokid-mouse.sh
```

3. Turn on **Mouse → Ring controls**. Enable **Settings touchpad navigation** if prompted. Wait for **Active** and move the ring. **Waiting for D06 Pro** means the helper is running but has no mouse. **Start ADB helper** means the app has no live connection. Repeat the second command after reboot, a manual force-stop or an app update.
4. Switch **Ring controls** off with the glasses touchpad to return the mouse to Android. To also stop the idle helper, run the following command.

```sh
adb -s SERIAL shell sh /data/local/tmp/rokid-mouse.sh stop
```

The helper exclusively reads one Bluetooth mouse interface matching D06 Pro, vendor 248a and product 0101. The glasses touchpad remains available. Disconnecting, turning off the service or exiting the helper releases the mouse. Android's original pointer may briefly remain visible after connection until it fades. Apps using pointer capture or custom gesture handling can behave differently.

#### Keep the ring working when Rokid closes Settings

On the tested glasses, Rokid can force-stop a background app and remove its Accessibility service. For recovery in this case, enable **Settings touchpad navigation**, give the [optional recovery grant](#optional-recovery-after-a-force-stop) and turn on **Mouse → Keep active**. The helper must already be running. Recovery can take a few seconds and does not open the menu over the foreground app.

The helper checks the Android exit record for the connected Settings process and matches the stopping process to Rokid's assistant service. Only that match allows automatic restoration of previously enabled touchpad navigation. If the firmware reports no matching reason or the owner manually stops the app, the helper exits. A normal Accessibility switch-off stays off. To disable recovery, switch off **Keep active**. To stop remapping too, switch off **Ring controls**.

### Browse Developer option

Choose **Developer option** just above **All Android settings** on the main menu. The first three controls are **Use developer options**, **Wireless debugging**, and **USB debugging**, in that order. The remaining controls follow the order on the Rokid firmware. Swipe once per control or use **Search settings** to find one by name.

Each debugging shortcut shows **ON** or **OFF** below its name, including in search results. This shows the Android switch state regardless of whether a computer is connected. If Android blocks the reading, the shortcut shows **Status unavailable**.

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

Use JDK 17, Android SDK 35, NDK 28.2.13676358 and CMake 3.22.1. On Windows, run `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug`. The installable file is `app/build/outputs/apk/debug/Advance Settings.apk`.
