# Settings for Rokid AI Glasses

Open the gear to start at **Network & internet**. Swipe once to select the next or previous row, tap to open it, and use Back to return to the same selection. Swipe back from the first category to reach **Search settings**. The last row, **All Android settings**, opens the original Android homepage.

The home screen follows the 17 categories observed on the Rokid glasses. The app loads category icons from the installed system Settings package and uses local alternatives when the firmware has different artwork. Battery percentage, available storage, location status, and device name come from the device.

The app owns the main menu and one level of shortcuts. For example, **Connected devices → Connection preferences** and **System → Developer options** open the native Android pages. Apps, Battery, Storage, Wallpaper, Passwords & accounts, and About phone open directly in Android. A control embedded in a larger Android page opens that page and requests a highlight on the control. When the firmware exposes no direct destination, the app offers the containing menu or the Android homepage.

[Main menu on the glasses](docs/screenshots/settings-home.png) · [Connected devices submenu](docs/screenshots/settings-connected.png)

### Display position and optional tools

Tap the Settings heading or hold the selected row to open **Settings setup**. Under **Display position**, swipe to raise or lower the panel, then tap to save. Setup also contains the optional Accessibility-based browser and guided Developer options setup. The main menu and its shortcuts work with Accessibility off.

### Build

Use JDK 17 and Android SDK 35. On Windows, run `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug`. The installable file is `app/build/outputs/apk/debug/Settings.apk`.
