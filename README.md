# Settings for Rokid AI Glasses

Settings is an Android launcher app for the display-equipped Rokid AI Glasses
(RV101). The green gear opens **Settings shortcuts**.

## Use Settings shortcuts

Swipe forward or backward with one finger to move the green selection by one
row. Tap to open the selected Android Settings page. Double-tap to go back.
The shortcuts menu works without Accessibility access.

**Developer options** is selected when available. Tap it to go to the Android
page that contains **Wireless debugging**. If Developer options is disabled,
open **About device** and tap **Build number** seven times. **Accessibility**
is always shown and opens the native Android Accessibility page when available.
Other Android shortcuts appear when the current firmware provides their pages.

Swipe backward to **Display position** and tap. Swipe backward to raise the
menu or forward to lower it. Tap to save, or double-tap to cancel.

Specific shortcuts open the native pages. **All Android settings** opens the
system home page, with an optional swipe panel if **Settings touchpad
navigation** is turned on in Android Accessibility. The service keeps no
history and has no network permission.

## Build

Use JDK 17 and Android SDK 35. On Windows, run
`.\gradlew.bat assembleDebug lintDebug`. The installable APK is at
`app/build/outputs/apk/debug/Settings.apk`.
