# Settings for Rokid AI Glasses

Settings is an Android launcher app for the display-equipped Rokid AI Glasses
(RV101). It presents the actual top-level Android Settings options on the
glasses with a touchpad-friendly selection panel.

## Browse shortcuts

Open the gear to browse grouped shortcuts. Swipe through a category, tap to
open it, and double-tap to go back. Direct shortcuts open Android pages even
while the touchpad navigation service is off.

For the compact view of individual Android settings, open **Accessibility →
Touchpad navigation access**, turn on **Settings touchpad navigation**, and
confirm Android's prompt.

**Browse every setting** presents the firmware's Android Settings hierarchy
in the compact view, including rows without separate shortcuts. Tap a row
to open or activate the original setting. Android handles text entry and
system dialogs. **All Android settings**, the final item, opens Android's
original menu in its standard layout.

Swipe backward toward the start of the list and tap **Display position**.
Swipe backward to raise the menu or forward to lower it. Tap to save, or
double-tap to cancel.

Open **Developer options → Browse Developer options** to find controls such as
Wireless debugging. With touchpad navigation on, that page and its submenus use
the compact view at your saved display position. If Developer options is off,
choose **Enable Developer options** in that category. With touchpad navigation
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
