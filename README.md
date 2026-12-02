# Settings for Rokid AI Glasses

Settings is an Android launcher app for the display-equipped Rokid AI Glasses
(RV101). The green gear opens the glasses' Android system Settings.

## Set up swipe navigation

1. Open **Settings** from the glasses' app launcher.
2. Choose **Enable swipe navigation** and turn on **Settings touchpad navigation**
   in Android Accessibility. Android asks you to confirm access.
3. Return to the launcher and reopen **Settings**. With navigation enabled,
   the gear opens Android Settings directly.

Swipe forward or backward with one finger to move the green highlight by one
option. Tap to open or activate the highlighted option. Double-tap to go back.
You can also choose **Open Android Settings** during setup to skip enabling the
service.

Swipe navigation follows the settings and controls exposed by the firmware. The
service reads controls in the system Settings window to place the highlight and
activate your selection. It keeps no history and has no network permission.
Turn off **Settings touchpad navigation** in Android Accessibility to remove
the swipe controls.

## Build

Use JDK 17 and Android SDK 35. On Windows, run
`.\gradlew.bat assembleDebug lintDebug`. The installable APK is at
`app/build/outputs/apk/debug/app-debug.apk`.
