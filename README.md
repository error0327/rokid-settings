# Settings for Rokid AI Glasses

Settings is an Android launcher app for the display-equipped Rokid AI Glasses
(RV101). It presents the actual top-level Android Settings options on the
glasses with a touchpad-friendly selection panel.

## Enable the full Settings menu

Open the gear and tap **Accessibility**. Turn on **Settings touchpad
navigation**, confirm the Android prompt, and go back to the app. Android's
permission lets the app read the Settings home menu and activate its rows.
The first screen stays usable as a shortcuts menu while this service is off.

Swipe forward or backward with one finger to move the green selection by one
option. The options and their order come from the native Settings home page
on the current firmware, including Search and the summaries below each
option. Tap an option to open its original Android page. Use Back from that
page to return to the previous list. Android Settings submenus use the same
green view and saved vertical position. Text entry and system dialogs use
Android's own controls.

Swipe backward toward the start of the list and tap **Display position**.
Swipe backward to raise the menu or forward to lower it. Tap to save, or
double-tap to cancel.

Swipe backward once from the first category to reach **Developer options**.
Tap it to open Android's Developer options page. Turn on **Settings touchpad
navigation** to browse that page in the compact green view at your saved
display position. If Developer options is off,
use **Enable Developer options** in Settings shortcuts. With touchpad navigation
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
