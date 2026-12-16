# NetShell Launcher

A simple Android home screen for the NetShell family. It keeps Phone2Net and NetConnect as separate
apps, with a direct tile for each at the top. Below the tiles are only the apps you add yourself.
There is no app drawer.

## What it does

- **Works as the home screen.** It declares the `HOME` role, so Android can use it in place of the
  stock launcher.
- **Two direct tiles.** One tile opens Phone2Net and one opens NetConnect. If an app is not
  installed, its tile opens that app's release page. The launcher does not copy their screens,
  status checks or pairing logic; each app stays separate and handles its own work.
  - Phone2Net: <https://github.com/theskysanctum/Phone2Net>
  - NetConnect (repository `netshell-connect`): <https://github.com/theskysanctum/netshell-connect>
- **Home apps.** Tap **Add apps** to open a checklist of the phone's launchable apps. Tick the apps
  you want and tap **Done**. They appear in a list below the tiles, with the app icon on the right.
  - Tap an app to open it.
  - Long-press an app for **Remove from home**, **App info**, and **Uninstall** (user-installed
    apps only; Android asks you to confirm the uninstall).
  - Pinned apps are saved on the phone. If an app is removed from the phone, its row disappears
    from the home screen on the next refresh.
- **Theme colour.** Tap the round mark in the header to pick one of NetShell's 128 theme colours
  (16 colour families, each in 8 tones). One colour sets the accent and a deeper secondary; the
  shades, glows and gradients come from that colour, and the backdrop stays black. The choice is
  saved on the phone.
- **Clock and date** at the top.

## Install

Build the APK and install it on an Android 8 (API 26) or newer phone:

```sh
adb install -r android/NetShellLauncher.apk
```

Then press Home and choose **NetShell Launcher** as the default home app (Settings → Apps → Default
apps → Home app on most phones). NetConnect and Phone2Net are optional installs. Each top tile opens
the app when it is installed, or the release page when it is not.

## Run on Windows (one step)

Open PowerShell in the project folder and run:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup-windows.ps1
```

The script downloads JDK 17 and the Android SDK into `%LOCALAPPDATA%\NetShellLauncher`, installs
`platforms;android-34`, `build-tools;34.0.0`, the emulator and an Android 14 x86_64 system image,
builds the APK, creates an Android virtual device, opens a normal emulator window, installs the
launcher and starts it. Run it again to rebuild and reopen the emulator. The first run needs an
internet connection and a few hundred MB of disk space. The emulator needs CPU virtualization; if
no hypervisor is found, the script tries to install Google's AEHD driver and Windows asks for
administrator permission.

## Build

The project has no Gradle and no third-party libraries. It needs JDK 17 and the Android SDK with
`platforms;android-34` and `build-tools;34.0.0`:

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
bash scripts/build-android.sh
```

The script uses `aapt2`, `javac`, `d8`, `zipalign` and `apksigner`, and writes
`android/NetShellLauncher.apk`. If `android/debug.keystore` is missing, it creates the throwaway
debug key (store and key password `android`) so later builds install over earlier ones. The key is
not a secret and not a publisher identity.

The GitHub Actions workflow (`.github/workflows/apk.yml`) runs the same build on every push and pull
request and uploads the APK as the `netshell-launcher` artifact.

## Project layout

- `android/src/com/netshell/launcher/MainActivity.java` — home screen, direct tiles, pinned apps,
  Add apps picker, theme picker and long-press actions.
- `android/src/com/netshell/launcher/Theme.java` — NetShell's 128 palette colours and the derived
  accent, secondary, shades and fills.
- `android/res/` — layouts, dark NetShell theme, vectors and adaptive launcher icon.
- `android/AndroidManifest.xml` — `HOME` role, launcher entry, package visibility for the two
  NetShell apps and the permission that opens the system uninstall screen.
- `scripts/build-android.sh` — SDK-only build script.
- `scripts/setup-windows.ps1` — one-step Windows setup: installs JDK, Android SDK and emulator,
  builds the APK and opens the launcher in an emulator window.

## Integration notes

- The launcher uses package `com.netshell.launcher`.
- NetConnect is queried as `com.netshell.netconnect`; Phone2Net is queried as
  `com.example.usbnetworkadapter` (Phone2Net's existing application ID).
- The launcher opens each app through its normal launcher intent. It does not read another app's
  storage and does not need network permissions.
- Pinned home apps are stored in the launcher's own preferences as component names.
