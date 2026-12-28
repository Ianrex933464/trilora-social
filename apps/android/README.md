# TRILORA for Android

> **Expansion status (v1.3.0, 2026-12-28):** The shared Supabase backend now
> provides 59 genres, 26 video / 24 image categories, 19 radio stations and
> playlists. The current native APK (1.2.3) does **not** yet include radio,
> playlist or new-category screens; it was not rebuilt for this release. Use the
> hosted website in the phone browser for those features until an Android build
> is implemented and tested. See [`docs/EXPANSION.md`](../../docs/EXPANSION.md).

Native Java application for Android 4.0+ (minSdk 14, targetSdk 34). No WebView, no AndroidX, no
Kotlin, no Gradle dependency. It talks directly to the TRILORA Supabase project: Auth, RPC
(`app_state`, `trilora_*` actions), Storage and the `app_releases` catalog.

- Built APK: `../../dist/android/trilora-android-1.1.0.apk` (also copied to `../../server/downloads/`
  and `../../public/downloads/`)
- Size: 121,254 bytes · SHA-256 `672db72a714031d5199f5d791966cdefc778f32cdf26315dea776bb9352b2134`
- Backend: `https://gsgtjmlaaegvapowklgz.supabase.co`, hardcoded and locked. The app has no server
  settings screen and ignores any old saved server URL. Only the public publishable key is embedded;
  never add a secret key.
- Package `ro.trilora.mobile`, version `1.1.0`

## Screens in the app

- Green splash screen with the TRILORA wordmark and “Powered by TRILORA” badge.
- Home feed with green action bar, Feed / Friends / Account tabs, white cards, round upload button
  and bottom All / Video / Music / Images filter.
- Friends grid and profile cover with recent uploads.
- Profile song on every profile (own and friends): a free 30-second Deezer preview starts when the
  profile opens. The owner can search a song or paste a Spotify / Deezer link, or remove the song.
  Same gateway (`trilora-tv`) and same data as the website and the TV apps.
- Dark media page with stage, simulated play timeline, like, follow, comments, tags and similar clips.
- Image posts show the whole picture (fit center, never cropped). Tap an image in the feed or on the
  media page to open the full-screen viewer; tap again or press Back to close it.
- Native upload screen (Gallery, Camera, Audio, Video) with title, description, category and duration.
- Sign in with username or email / create account (no demo account, no server settings).
- FAQ, DOWNLOADS, RULES, account summary and language in the MENU.

## Build

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk-17
./build.sh
```

Full toolchain, signing, publishing, device install steps and known limitations are in
[`docs/BUILD_ANDROID.md`](../../docs/BUILD_ANDROID.md).

## Verification status

The APK was compiled, aligned, signed and verified in this workspace (`apksigner verify` reports v1,
v2 and v3 signatures; `aapt2 dump badging` shows minSdk 14 / targetSdk 34). **It was not installed or
run on an emulator or a physical device**, because none was available in the Linux build VM. Runtime
behavior on a real Android 4.0+ phone still needs to be checked.

English and Romanian are supported; the interface follows the reference screenshots (green bars,
white cards, dark media page, round upload button) without reusing original Trilulilu assets.
