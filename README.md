# NetShell Launcher

A simple Android home screen for the NetShell family. The whole screen is one local WebView page
(HTML, CSS and JavaScript packed in the APK); Java only hosts the WebView and provides a small
bridge to Android. Layout, colours and dialogs live in `android/assets`, so changes to the look
need no native Android XML.

It keeps Phone2Net and NetConnect as separate apps. A NetStar banner sits at the top; tap it to
open a short menu with Adapter (Phone2Net), Escapes and Remote (NetConnect). Below the banner are
only the apps you add yourself. There is no app drawer.

## What it does

- **Works as the home screen.** It declares the `HOME` role, so Android can use it in place of the
  stock launcher.
- **NetStar menu.** Tap the NetStar banner at the top to open a menu in alphabetical order:
  Adapter, Escapes, Remote. Adapter opens Phone2Net, Escapes opens the NetShell Escapes Android
  app (`com.netshell.escapes`), and Remote opens NetConnect. If an app is not installed, its menu
  item opens that app's release page. The launcher does not copy their screens, status checks or
  pairing logic; each app stays separate and handles its own work.
  - Phone2Net: <https://github.com/theskysanctum/Phone2Net>
  - NetConnect (repository `netshell-connect`): <https://github.com/theskysanctum/netshell-connect>
  - Escapes (Android app `netshell-escapes-android`): <https://github.com/theskysanctum/netshell-escapes-android/releases/latest>
- **Escapes wallpaper behind home.** While the NetShell Escapes live wallpaper is set as the phone
  wallpaper, the home window turns transparent and the banner, app rows and dialogs sit on it as
  dark glass panels. With any other wallpaper the launcher stays dark and opaque.
- **Home apps.** Tap **Add apps** to open a checklist of the phone's launchable apps. Tick the apps
  you want and tap **Done**. They appear in a list below the banner, with the app icon on the right.
  - Tap an app to open it.
  - Long-press an app (hold about half a second) for **Remove from home**, **App info**, and
    **Uninstall** (user-installed apps only; Android asks you to confirm the uninstall).
  - Pinned apps are saved on the phone. If an app is removed from the phone, its row disappears
    from the home screen on the next refresh.
- **Theme colour.** Tap the round mark in the header to pick one of NetShell's 128 theme colours
  (16 colour families, each in 8 tones). One colour sets the accent and a deeper secondary; the
  shades, glows and gradients come from that colour, and the backdrop stays black. The choice is
  saved on the phone.
- **Settings.** Tap the gear in the top right to open Settings. Turn on **Allow notifications** to let
  NetShell show notifications pushed to it, and tap **Send test notification** to check. Android 13
  and newer asks for notification permission the first time.
- **Cached app list.** The app list and icons are built once and kept in memory. Returning Home
  reuses them without rebuilding rows; the list refreshes only after an app is installed, removed
  or replaced.
- **Clock and date** at the top. Back closes an open dialog, then stays on the home screen.

## Install

Build the APK and install it on an Android 8 (API 26) or newer phone:

```sh
adb install -r android/NetShellLauncher.apk
```

Then press Home and choose **NetShell Launcher** as the default home app (Settings → Apps → Default
apps → Home app on most phones). NetConnect, Phone2Net and NetShell Escapes are optional installs.
Each NetStar menu item opens the app when it is installed, or the release page when it is not.

## Run on Windows (one step)

Open PowerShell in the project folder and run:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup-windows.ps1
```

The script downloads JDK 17 and the Android SDK into `%LOCALAPPDATA%\NetShellLauncher`, installs
`platform-tools`, `platforms;android-34`, `build-tools;34.0.0`, the emulator and an Android 14
x86_64 system image, builds the APK, creates an Android virtual device, opens a normal emulator
window, installs the launcher, unlocks it, sets NetShell Launcher as the emulator's home app and
opens it. Run it again to rebuild and reopen the emulator. The first run needs an internet
connection and about 1.8 GB of disk space. The emulator needs CPU virtualization; if no hypervisor
is found, the script tries to install Google's AEHD driver and Windows asks for administrator
permission.

## Build

The project has no Gradle and no third-party libraries. It needs JDK 17 and the Android SDK with
`platforms;android-34` and `build-tools;34.0.0`:

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
bash scripts/build-android.sh
```

The script uses `aapt2`, `javac`, `d8`, `zipalign` and `apksigner`, and writes
`android/NetShellLauncher.apk`. `aapt2 link -A android/assets` packs the WebView page into the
APK. If `android/debug.keystore` is missing, the script creates the throwaway debug key (store and
key pass `android`) so later builds install over earlier ones. The key is not a secret and not a
publisher identity.

The GitHub Actions workflow (`.github/workflows/apk.yml`) runs the same build on every push and pull
request and uploads the APK as the `netshell-launcher` artifact.

## Project layout

- `android/assets/index.html` — the WebView page: NetStar banner, header, home apps list, modal root.
- `android/assets/netstar.svg` — the NetStar banner picture.
- `android/assets/style.css` — all layout and styling. Colours use CSS variables set by the theme.
- `android/assets/theme.js` — the 128 palette colours and colour maths.
- `android/assets/ui.js` — rendering, NetStar menu, Add apps picker, theme picker, Settings, long-press menu.
- `android/assets/data.js` — Android bridge calls, cached data, clock and startup.
- `android/src/com/netshell/launcher/MainActivity.java` — WebView host and JavaScript bridge:
  cached app list with icons, pinned list storage, palette storage, tile launches, app info,
  uninstall, notification permission and test notification.
- `android/src/com/netshell/launcher/Notifications.java` — notification channel and posting.
- `android/src/com/netshell/launcher/NotificationReceiver.java` — accepts pushed notifications.
- `android/AndroidManifest.xml` — `HOME` role, launcher entry, package visibility for the
  NetShell apps, notification permission and the permission that opens the system uninstall screen.
- `android/res/` — app icon, dark window style and colours. No native screen layouts.
- `scripts/build-android.sh` — SDK-only build script.
- `scripts/setup-windows.ps1` — one-step Windows setup: installs JDK, Android SDK and emulator,
  builds the APK and opens the launcher in an emulator window.

## Integration notes

- The launcher uses package `com.netshell.launcher`.
- NetConnect is queried as `com.netshell.netconnect`; Phone2Net is queried as
  `com.example.usbnetworkadapter` (Phone2Net's existing application ID); NetShell Escapes is
  queried as `com.netshell.escapes`.
- When the current live wallpaper belongs to `com.netshell.escapes`, the launcher makes its
  window transparent so the wallpaper shows behind the glass panels (`show-wallpaper` class on
  the page). It checks again every time Home is shown.
- The launcher opens each app through its normal launcher intent. It does not read another app's
  storage and does not need network permissions. The WebView loads only files from the APK's
  assets; web links open in the phone's browser.
- Pinned home apps and the theme colour are stored in the launcher's own preferences (`home`).
- The WebView bridge is exposed as `window.NetShell`. Methods: `getApps`, `getAppsVersion`,
  `getPinned`, `setPinned`, `getPalette`, `setPalette`, `isInstalled`, `isEscapesWallpaperActive`,
  `is24Hour`, `openTile`, `launchApp`, `appInfo`, `uninstall`, `toast`, `notificationsEnabled`,
  `requestNotificationPermission`, `openNotificationSettings`, `sendTestNotification`.
- Push a notification from adb or another NetShell app (the notification appears only after the
  user allows notifications in Settings):

  ```sh
  adb shell am broadcast -n com.netshell.launcher/.NotificationReceiver \
    -a com.netshell.launcher.PUSH_NOTIFICATION --es title NetConnect --es text "Connected to your computer"
  ```

  From another app, send the `com.netshell.launcher.PUSH_NOTIFICATION` intent with
  `setPackage("com.netshell.launcher")` and the string extras `title` and `text` (or `message`).
