# Settings for Rokid AI Glasses

Settings is an Android launcher app for the display-equipped Rokid AI Glasses
(RV101). It presents the actual top-level Android Settings options on the
glasses with a touchpad-friendly selection panel.

## Browse Settings

Open the gear and select **Enable touchpad navigation** in Settings setup.
Turn on **Settings touchpad navigation**, confirm Android's prompt, and go
back. The app then opens the compact menu directly.

Categories, order, option names, and subtitles come from the live Android
Settings screen. The compact view adds green category icons and shows the
selected option and its neighbors. Swipe to move, tap to open the native row,
and double-tap to go back. Android handles text entry and system dialogs.
**All Android settings**, the final item, opens the standard Android screen.

Swipe backward toward the start of the list and tap **Display position**.
Swipe backward to raise the menu or forward to lower it. Tap to save, or
double-tap to cancel.

Developer options lives in Android's **System** menu when enabled. Settings
setup also offers a shortcut to the Developer options screen. If Developer
options is off, choose **Enable Developer options** in Settings setup. With touchpad navigation
enabled, setup scrolls through **About device** and taps the visible **Build
number** row. Complete Android's confirmation if prompted. Setup opens
Accessibility first when the service is off.
Turn on **Settings touchpad navigation** and choose **Allow**. Setup continues
automatically after Android approves access.
The app keeps no navigation history and has no network permission.

## Build

Use JDK 17 and Android SDK 35. On Windows, run
`.\gradlew.bat assembleDebug lintDebug`. The installable APK is at
`app/build/outputs/apk/debug/Settings.apk`.
