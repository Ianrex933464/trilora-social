#!/usr/bin/env bash
# Build the TRILORA Tizen TV app (.wgt) and the USB deployment folder.
#
# Usage: bash smart-tv/tizen/tools/build.sh
# Output:
#   smart-tv/tizen/build/TRILORA/                 unpacked Tizen web app
#   smart-tv/tizen/dist/TRILORA-Tizen-2.1.0.wgt   Tizen package (NOT signed here)
#   smart-tv/tizen/usb/userwidget/TRILORA/        USB folder for Developer Mode (2015-2019 models)
#   smart-tv/tizen/usb/TRILORA.wgt                USB package copy
#   smart-tv/tizen/dist/TRILORA_TIZEN_USB.zip     zip of the usb/ folder
#
# The UI is the same ES5 app as the Samsung Orsay 2013 edition
# (smart-tv/samsung-2013): one source, one look, three TV platforms.
# A .wgt must be signed with a Tizen/Samsung author certificate before a TV
# accepts it (Tizen policy). Use Tizen Studio or the Tizen CLI:
#   tizen package -t wgt -s <certificate-profile> -- build/TRILORA
# See docs/INSTALL.md.
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="2.1.0"
SRC="../samsung-2013"
OUT="build/TRILORA"
mkdir -p build dist usb/userwidget

rm -rf "$OUT"
mkdir -p "$OUT/js" "$OUT/css" "$OUT/images"
cp "$SRC/index.html" "$OUT/"
cp "$SRC"/css/* "$OUT/css/"
cp "$SRC"/js/* "$OUT/js/"
cp "$SRC"/images/* "$OUT/images/"
cp config.xml "$OUT/"
# Platform marker: Tizen WebKit needs no 2013 Orsay compatibility mode.
printf "window.TRILORA_PLATFORM = 'tizen';\n" > "$OUT/js/platform.js"
# Tizen TV menu icon: 117x87.
if command -v ffmpeg >/dev/null 2>&1; then
  ffmpeg -y -loglevel error -i "$SRC/images/logo.png" -vf "scale=117:87:force_original_aspect_ratio=decrease,pad=117:87:(ow-iw)/2:(oh-ih)/2:color=0x0b2b40" images/icon_117x87.png || true
fi
if [ -f images/icon_117x87.png ]; then cp images/icon_117x87.png "$OUT/images/icon_117x87.png"; fi

# Tizen package: config.xml and index.html at the zip root.
rm -f "dist/TRILORA-Tizen-$VERSION.wgt"
( cd "$OUT" && zip -q -r -X "../../dist/TRILORA-Tizen-$VERSION.wgt" . -x "*.DS_Store" "*__MACOSX*" )
unzip -l "dist/TRILORA-Tizen-$VERSION.wgt" | grep -q " config.xml$"

# USB folder: unpacked app in userwidget/ + package copy + docs.
rm -rf usb/userwidget/TRILORA
mkdir -p usb/userwidget/TRILORA usb/docs
cp -R "$OUT"/. usb/userwidget/TRILORA/
cp "dist/TRILORA-Tizen-$VERSION.wgt" "usb/TRILORA.wgt"
cp docs/INSTALL.md docs/TUTORIAL_USB.md docs/COMPATIBILITY.md usb/docs/ 2>/dev/null || true
cat > usb/START_HERE.txt <<'TXT'
TRILORA for Samsung Tizen Smart TV (2015 and newer)
===================================================

The Tizen app uses the same TRILORA interface as the 2013 Orsay app and the
Android TV app.

IMPORTANT: Samsung does not allow installing a .wgt file from USB on every
Tizen TV. Read the step-by-step tutorial: docs/TUTORIAL_USB.md
(or online: https://ianrex933464.github.io/trilora-social/tizen-usb-tutorial.html).
Two ways:

A) USB package + Developer Mode (many 2015-2019 Tizen TVs)
   1. Format a USB stick as FAT32.
   2. Copy the CONTENTS of this folder to the USB root:
      userwidget\  (folder with TRILORA inside)
      TRILORA.wgt  (package copy)
      docs\ and this file
   3. On the TV: Smart Hub > Apps > press 1 2 3 4 5 on the remote >
      Developer Mode = On > reboot the TV.
   4. Open Smart Hub > Apps (or My Apps) with the USB stick inserted.
   5. TRILORA appears in the app list. Select it and press Enter.
   6. Keep Developer Mode On while you use the app.

B) Tizen Studio (all Tizen TVs with Developer Mode)
   The .wgt must be signed with a Tizen author certificate.
   1. In Tizen Studio: Certificate Manager > create a Tizen/Samsung
      certificate profile.
   2. Sign this app:
      tizen package -t wgt -s <profile> -- build/TRILORA
   3. Connect the TV in Developer Mode (Apps > 1 2 3 4 5 > Developer Mode On,
      Host PC IP = your computer IP).
   4. tizen install -n TRILORA-Tizen-2.1.0.wgt -t <TV-name>

The interface, controls and features are identical to the 2013 edition:
Video, Muzica, Imagini, Profil, Cauta. Use the arrow keys, Enter and Return.
TXT

rm -f dist/TRILORA_TIZEN_USB.zip
( cd usb && zip -q -r -X ../dist/TRILORA_TIZEN_USB.zip . -x "*.DS_Store" "*__MACOSX*" )
SIZE=$(wc -c < "dist/TRILORA-Tizen-$VERSION.wgt")
echo "Built dist/TRILORA-Tizen-$VERSION.wgt ($SIZE bytes)"
echo "Built usb/ and dist/TRILORA_TIZEN_USB.zip ($(wc -c < dist/TRILORA_TIZEN_USB.zip) bytes)"
sha256sum "dist/TRILORA-Tizen-$VERSION.wgt" dist/TRILORA_TIZEN_USB.zip
