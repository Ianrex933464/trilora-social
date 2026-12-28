# TRILORA for Android TV

> **Expansion status (v1.3.0, 2026-12-28):** Radio, playlists and the new
> genre/category library are live in the shared backend and website, but the TV
> web app assets were **not** updated for this release. No Android TV APK was
> produced. See [`docs/EXPANSION.md`](../../docs/EXPANSION.md).

Android TV 5.0 (API 21) and newer. The APK hosts the **same HTML/CSS/ES5
JavaScript TV app** as the Samsung Orsay 2013 and Samsung Tizen editions inside
an Android WebView (`assets/tv/`). The interface, layout and remote-control
  behaviour are therefore 1:1 identical: Video, Muzică, Imagini, Profil and Caută.
  This edition also has the profile song and the comments panel (DOWN in the
  player or ENTER in the image viewer).

## Build

Needs JDK 8+ (17 works), Android SDK platform `android-34` and build-tools
`34.0.0`:

```bash
JAVA_HOME=/path/to/jdk ANDROID_SDK_ROOT=/path/to/sdk bash apps/androidtv/build.sh
```

Output: `dist/androidtv/trilora-androidtv-1.0.0.apk` (also copied to
`public/downloads/`). Size: 157,147 bytes · SHA-256
`4f2110669b56be7e79470da7b5bb3884332b836ec936d13f91d61f68b79507a8`. The APK is signed with a local development key
(`~/.trilora-android-release.keystore`, alias `trilora`, password
`trilora-dev-pass`, created on first build if missing).

## How it works

- `MainActivity.java` creates a full-screen `WebView`, enables JavaScript, DOM
  storage and media playback without a user gesture, loads
  `file:///android_asset/tv/index.html` and adds a small JS bridge
  `AndroidTV.exit()` that closes the app when the user presses Back on the home
  screen.
- `dispatchKeyEvent` maps the remote control keys to the app's key handler
  `Main.hardwareKey(action)`: D-pad → `up/down/left/right`, OK/Enter →
  `enter`, Back/Escape → `return`, media keys → `play/pause/stop/ff/rw`.
- `assets/tv/js/platform.js` sets `window.TRILORA_PLATFORM = 'androidtv'`, which
  turns off the 2013 Orsay compatibility mode and enables the Android exit hook.

## Install on a TV

1. Copy `trilora-androidtv-1.0.0.apk` to the TV with **Send Files to TV** or
   **Downloader**, or run `adb install trilora-androidtv-1.0.0.apk`.
2. Allow installation from unknown sources if Android TV asks.
3. Open **TRILORA** from the Android TV home screen.

## Status

- Built and verified here: resource compilation, Java compilation, dex, apk
  alignment, APK Signature Scheme v1/v2/v3 verification, manifest badging
  (package `ro.trilora.tv`, minSdk 21, targetSdk 34, LEANBACK_LAUNCHER +
  LAUNCHER), and the shared `assets/tv/` files inside the APK.
- **Not tested** on a real Android TV device or emulator: the build environment
  has neither. Remote-control input, playback and installation are unverified on
  hardware.
- Signed with a development key, not a Play Store upload key. No Google Play
  listing is used.
