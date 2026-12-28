# TRILORA Cydia / Sileo / Zebra package (iOS 5+)

A native iOS app needs macOS, Xcode and an Apple signing certificate. This
project is built on Linux, so no signed IPA exists. On jailbroken devices,
Cydia, Sileo or Zebra can install this package instead.

## Repository URL

Add this source in Cydia, Sileo or Zebra:

```
https://ianrex933464.github.io/trilora-social/repo/
```

The repository is a flat APT repository stored in `public/repo/` and served by
GitHub Pages. The direct package file is
`public/repo/debs/com.trilora.webclip_1.3.0_iphoneos-arm.deb`.

## Expansion status (v1.3.0)

The Web Clip opens the hosted TRILORA website, so it gets the expanded genres,
categories, radio and playlists on devices whose WebKit supports the site. No
native tweak binary is included. The website build is tested on Linux; the
package is not device-tested.

## Cydia / Sileo / Zebra stuck on the dotted loading screen

Use the on-device helper and guide:

- Script: `repair/trilora-pm-repair.sh` (also published at
  `public/repo/repair/trilora-pm-repair.sh`)
- Guide: [`docs/IOS_PACKAGE_MANAGER_REPAIR.md`](../../docs/IOS_PACKAGE_MANAGER_REPAIR.md)

Run `sh trilora-pm-repair.sh` first for a read-only diagnosis, then
`sh trilora-pm-repair.sh --repair` for guided repairs. It backs up APT and dpkg
configuration, never erases the jailbreak, never deletes the package database,
never removes tweaks, and never removes locks while a package process is running.
The script passed `sh -n` on Linux but has not been run on an iPhone.

## What the package does

- Package: `com.trilora.webclip` version 1.3.0
- Architecture: `iphoneos-arm`
- Minimum firmware: iOS 5.0 (`Depends: firmware (>= 5.0)`)
- It installs a **TRILORA** Home Screen Web Clip.
- The icon opens the hosted TRILORA web app at
  `https://ianrex933464.github.io/trilora-social/` in full screen.
- The post-install script fixes ownership for the mobile user (uid 501),
  refreshes the icon cache and reloads SpringBoard, so the icon appears at once.

Version 1.3.0 updates the bundled website archive to the expanded library
(genres, categories, radio, playlists) and publishes the repair helper.

Version 1.2.0 fixed the "does not work" problem in 1.0.0 / 1.1.0:
the old package opened a local `file://` page. iOS blocks network requests from
`file://` pages, so sign-in and the feed stayed empty. The Web Clip now opens
the hosted HTTPS site, which can reach Supabase.

## Build

```bash
npm run build              # latest website in dist/web
./apps/cydia/build.sh      # .deb and repo files in public/repo
npm run build              # copy public/repo into dist/web/repo
```

## Test status

The package was built and checked on Linux with `dpkg-deb --info` and
`dpkg-deb --contents`. It was not installed on an iOS device in this workspace.
