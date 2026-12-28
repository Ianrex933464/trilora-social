#!/usr/bin/env bash
# Build the TRILORA Cydia/Sileo/Zebra package and the flat APT repository served by GitHub Pages.
#
# Repository URL: https://ianrex933464.github.io/trilora-social/repo/
#
# The package installs a Home Screen Web Clip on jailbroken iOS 5+ devices.
# The icon opens the hosted TRILORA web app in full screen. The hosted URL is
# used on purpose: iOS blocks Supabase API calls from file:// pages.
# It does not contain a compiled binary: no iOS toolchain exists on this machine.
#
# Output (committed to the repository, copied to dist/web by Vite):
#   public/repo/debs/com.trilora.webclip_1.2.0_iphoneos-arm.deb
#   public/repo/Packages
#   public/repo/Packages.gz
#   public/repo/Release
#   public/repo/CydiaIcon.png
#   public/repo/index.html
#   public/repo/app/trilora-app.tar.gz
#
# Run `npm run build` first so dist/web holds the latest website build.
# Then run this script and `npm run build` again.
#
# Usage: ./build.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$ROOT/../.." && pwd)"
OUT="$REPO/public/repo"
DEB_DIR="$OUT/debs"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

PKG="com.trilora.webclip"
VERSION="1.3.0"
ARCH="iphoneos-arm"
DEB_NAME="${PKG}_${VERSION}_${ARCH}.deb"
CLIP_ID="A1B2C3D4E5F6478899AABBCCDDEEFF01"
SITE_URL="https://ianrex933464.github.io/trilora-social/"
REPO_URL="https://ianrex933464.github.io/trilora-social/repo/"
APP_URL="${REPO_URL}app/trilora-app.tar.gz"
ICON="$ROOT/../ios/Icons/Icon@2x.png"

mkdir -p "$DEB_DIR" "$OUT/app" "$OUT/repair"
cp -f "$ROOT/repair/trilora-pm-repair.sh" "$OUT/repair/trilora-pm-repair.sh"
chmod 0755 "$OUT/repair/trilora-pm-repair.sh"
echo "[cydia] Repair helper: $OUT/repair/trilora-pm-repair.sh"

# --- App bundle that the tweak downloads ------------------------------------
if [ -f "$REPO/dist/web/index.html" ]; then
  tar --exclude='./repo' --exclude='./cydia' --exclude='./downloads' \
    -czf "$OUT/app/trilora-app.tar.gz" -C "$REPO/dist/web" .
  echo "[cydia] App bundle: $OUT/app/trilora-app.tar.gz"
else
  echo "[cydia] dist/web is missing. Run npm run build first." >&2
  exit 1
fi
APP_SHA256=$(sha256sum "$OUT/app/trilora-app.tar.gz" | awk '{print $1}')

# --- Web Clip data ----------------------------------------------------------
CLIP="$WORK/data/var/mobile/Library/WebClips/${CLIP_ID}.webclip"
mkdir -p "$CLIP"
cp "$ICON" "$CLIP/icon.png"
cat > "$CLIP/Info.plist" <<EOF
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
	<key>ClassicMode</key>
	<false/>
	<key>FullScreen</key>
	<true/>
	<key>IconIsPrecomposed</key>
	<true/>
	<key>IconIsScreenShotBased</key>
	<true/>
	<key>IsEnabled</key>
	<true/>
	<key>Scale</key>
	<real>0.32653060555458069</real>
	<key>ScrollPoint</key>
	<dict>
		<key>x</key>
		<real>0.0</real>
		<key>y</key>
		<real>0.0</real>
	</dict>
	<key>Title</key>
	<string>TRILORA</string>
	<key>UIStatusBarStyle</key>
	<string>UIStatusBarStyleBlackOpaque</string>
	<key>URL</key>
	<string>${SITE_URL}</string>
</dict>
</plist>
EOF

# Web Clips belong to the mobile user (uid/gid 501 on iOS).
tar --format=gnu --owner=501 --group=501 --numeric-owner -czf "$WORK/data.tar.gz" -C "$WORK/data" var

# --- Control files ----------------------------------------------------------
mkdir -p "$WORK/control"
DATA_SIZE_KB=$(( ( $(wc -c < "$WORK/data.tar.gz") + 1023 ) / 1024 + 8 ))
cat > "$WORK/control/control" <<EOF
Package: ${PKG}
Name: TRILORA
Version: ${VERSION}
Architecture: ${ARCH}
Maintainer: TRILORA
Author: TRILORA
Section: Web
Priority: optional
Homepage: ${SITE_URL}
Depends: firmware (>= 5.0)
Description: TRILORA app for iOS 5 and newer
 Adds a TRILORA icon to the Home Screen.
 The icon opens the TRILORA web app in full screen.
 Works on jailbroken iOS 5, iOS 6 and newer with Cydia, Sileo or Zebra.
Installed-Size: ${DATA_SIZE_KB}
EOF

cat > "$WORK/control/postinst" <<EOF
#!/bin/sh
# Make sure the Web Clip belongs to the mobile user (uid 501).
chown -R 501:501 /var/mobile/Library/WebClips 2>/dev/null || true
chmod -R 0755 /var/mobile/Library/WebClips 2>/dev/null || true
find /var/mobile/Library/WebClips -type f -exec chmod 0644 {} \; 2>/dev/null || true

# Refresh the icon cache where available, then reload SpringBoard.
if command -v uicache >/dev/null 2>&1; then
  uicache -a >/dev/null 2>&1 || true
fi
if command -v killall >/dev/null 2>&1; then
  killall -HUP SpringBoard 2>/dev/null || true
fi
exit 0
EOF
chmod 0755 "$WORK/control/postinst"
tar --format=gnu --owner=0 --group=0 --numeric-owner -czf "$WORK/control.tar.gz" -C "$WORK/control" ./control ./postinst
printf '2.0\n' > "$WORK/debian-binary"

# --- Assemble .deb ----------------------------------------------------------
DEB_PATH="$DEB_DIR/$DEB_NAME"
rm -f "$DEB_PATH"
( cd "$WORK" && ar rc "$DEB_PATH" debian-binary control.tar.gz data.tar.gz )
dpkg-deb --info "$DEB_PATH" >/dev/null
dpkg-deb --contents "$DEB_PATH" >/dev/null

# --- Flat Cydia repository --------------------------------------------------
cp "$ICON" "$OUT/CydiaIcon.png"
DEB_SIZE=$(wc -c < "$DEB_PATH" | tr -d ' ')
DEB_MD5=$(md5sum "$DEB_PATH" | awk '{print $1}')
DEB_SHA256=$(sha256sum "$DEB_PATH" | awk '{print $1}')

cat > "$OUT/Packages" <<EOF
Package: ${PKG}
Name: TRILORA
Version: ${VERSION}
Architecture: ${ARCH}
Maintainer: TRILORA
Author: TRILORA
Section: Web
Priority: optional
Homepage: ${SITE_URL}
Depends: firmware (>= 5.0)
Description: TRILORA app for iOS 5 and newer
 Adds a TRILORA icon to the Home Screen.
 The icon opens the TRILORA web app in full screen.
 Works on jailbroken iOS 5, iOS 6 and newer with Cydia, Sileo or Zebra.
Installed-Size: ${DATA_SIZE_KB}
Filename: debs/${DEB_NAME}
Size: ${DEB_SIZE}
MD5sum: ${DEB_MD5}
SHA256: ${DEB_SHA256}
EOF

gzip -9 -c "$OUT/Packages" > "$OUT/Packages.gz"
PKG_SIZE=$(wc -c < "$OUT/Packages" | tr -d ' ')
PKG_MD5=$(md5sum "$OUT/Packages" | awk '{print $1}')
PKG_SHA256=$(sha256sum "$OUT/Packages" | awk '{print $1}')
PKGZ_SIZE=$(wc -c < "$OUT/Packages.gz" | tr -d ' ')
PKGZ_MD5=$(md5sum "$OUT/Packages.gz" | awk '{print $1}')
PKGZ_SHA256=$(sha256sum "$OUT/Packages.gz" | awk '{print $1}')

cat > "$OUT/Release" <<EOF
Origin: TRILORA
Label: TRILORA
Suite: stable
Version: ${VERSION}
Codename: ios
Architectures: ${ARCH}
Description: TRILORA tweaks and apps for iOS 5 and newer
MD5Sum:
 ${PKG_MD5} ${PKG_SIZE} Packages
 ${PKGZ_MD5} ${PKGZ_SIZE} Packages.gz
SHA256:
 ${PKG_SHA256} ${PKG_SIZE} Packages
 ${PKGZ_SHA256} ${PKGZ_SIZE} Packages.gz
EOF

echo "[cydia] Package:  $DEB_PATH (${DEB_SIZE} bytes, SHA-256 ${DEB_SHA256})"
echo "[cydia] Repo files written to $OUT"
echo "[cydia] Add this source in Cydia, Sileo or Zebra: ${REPO_URL}"
