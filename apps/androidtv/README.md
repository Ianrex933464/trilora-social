# TRILORA for Android TV

Android TV 5.0 (API 21) and newer. The APK hosts the **same HTML/CSS/ES5
JavaScript TV app** as the Samsung Orsay 2013 and Samsung Tizen editions inside
an Android WebView (`assets/tv/`). The interface, layout and remote-control
behaviour are therefore 1:1 identical: Video, Muzică, Imagini, Profil and Caută.

## Build

Needs JDK 8+ (17 works), Android SDK platform `android-34` and build-tools
`34.0.0`:

```bash
JAVA_HOME=/path/to/jdk ANDROID_SDK_ROOT=/path/to/sdk bash apps/androidtv/build.sh
```

Output: `dist/androidtv/trilora-androidtv-1.0.0.apk` (also copied to
`public/downloads/`). The APK is signed with a local development key.

## How it works

- `MainActivity.java` hosts the shared TV app in a full-screen `WebView` and
  adds a small JS bridge `AndroidTV.exit()` that closes the app when the user
  presses Back on the home screen.
- `dispatchKeyEvent` maps the remote control keys to the app's key handler
  `Main.hardwareKey(action)`: D-pad → `up/down/left/right`, OK/Enter →
  `enter`, Back/Escape → `return`, media keys → `play/pause/stop/ff/rw`.

## Status

- Built and verified: APK Signature Scheme v1/v2/v3, manifest badging (package
  `ro.trilora.tv`, minSdk 21, targetSdk 34, LEANBACK_LAUNCHER + LAUNCHER), and
  the shared `assets/tv/` files inside the APK.
- **Not tested** on a real Android TV device or emulator: the build environment
  has neither. Remote-control input, playback and installation are unverified on
  hardware.
- Signed with a development key. No Google Play listing is used.
