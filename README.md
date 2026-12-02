# Settings for Rokid AI Glasses

Settings is an Android launcher app for the display-equipped Rokid AI Glasses
(RV101). The green gear opens the glasses' Android system Settings.

## Set up swipe navigation

1. Open **Settings** from the glasses' app launcher to go directly to Android Settings.
2. In **Accessibility**, turn on **Settings touchpad navigation** and confirm
   access in the Android dialog. This is a one-time setup.

Swipe forward or backward with one finger to move the green selection by one
option. Tap to activate the selected option. Double-tap to go back. The panel
shows the selected option and the adjacent rows so you can read them in one
place while browsing.

Swipe back from the first option and tap **Display position**. Swipe backward
to raise the panel or forward to lower it. Tap to save, or double-tap to cancel.

Swipe navigation follows the settings and controls exposed by the firmware. The
service reads controls in the system Settings window to populate the panel and
activate your selection. It keeps no history and has no network permission.
Turn off **Settings touchpad navigation** in Android Accessibility to remove
the swipe controls.

## Build

Use JDK 17 and Android SDK 35. On Windows, run
`.\gradlew.bat assembleDebug lintDebug`. The installable APK is at
`app/build/outputs/apk/debug/Settings.apk`.
