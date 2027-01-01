# TRILORA on Samsung Tizen TV — USB installation tutorial

This tutorial installs TRILORA on a Samsung Tizen Smart TV (2015 or newer) from a
USB flash drive. The app has the same interface as TRILORA on Samsung Orsay
2013 and Android TV.

> **Important:** Samsung does not officially support installing a Tizen app
> (`.wgt`) from USB. The USB method below loads the unpacked `userwidget` app in
> **Developer Mode**. It works on many 2015–2019 Tizen TVs, but not on every
> model or firmware. This package was **not tested on a real Tizen TV** (no TV
> or emulator was available). If your TV does not load the USB folder, use
> **Path B** or **Path C** below.

## What you need

- A Samsung Tizen Smart TV (2015–2019 has the best chance; 2020+ may block it).
- A USB flash drive with **FAT32** format (use a small drive, 2–16 GB is fine).
- A computer to copy the files.
- The **TRILORA_TIZEN_USB.zip** file from the TRILORA website, DOWNLOADS tab,
  "TRILORA for Smart TV" box.

## Step 1 — Prepare the USB stick

1. Insert the USB stick into your computer.
2. Format it as **FAT32**:
   - Windows: right-click the drive → Format → File system: FAT32.
   - macOS: Disk Utility → Erase → Format: MS-DOS (FAT).
   - Linux: `mkfs.vfat -F 32 /dev/sdX1` (replace `sdX1` with your drive).
3. Extract **all the contents** of `TRILORA_TIZEN_USB.zip` straight to the
   **root** of the USB stick. Do not put the files inside an extra folder.
4. Check the USB root. It must contain:
   - `userwidget/` — with `userwidget/TRILORA/index.html` inside
   - `TRILORA.wgt` — copy of the package
   - `docs/` — `INSTALL.md`, `TUTORIAL_USB.md`, `COMPATIBILITY.md`
   - `START_HERE.txt` — short summary of these steps

   Correct: `E:\userwidget\TRILORA\index.html`
   Wrong: `E:\TRILORA_TIZEN_USB\userwidget\TRILORA\index.html`
   Wrong: `E:\TRILORA_TIZEN_USB.zip`
5. Eject the USB stick safely.

## Step 2 — Turn on Developer Mode on the TV

1. Press **Smart Hub** (Home) on the remote.
2. Open **Apps**.
3. On the remote, press the numbers **1 2 3 4 5** one after the other. A
   **Developer mode** window appears.
4. Set **Developer Mode** to **On** and confirm. The TV restarts.
5. After the restart, keep Developer Mode **On**. If you turn it off,
   sideloaded apps are removed.

Note: on some models the 1 2 3 4 5 code opens the Developer page only from the
apps list, not from Smart Hub home. If nothing appears, go back to **Apps** and
try again.

## Step 3 — Install from the USB stick

1. Insert the USB stick into a USB port on the TV.
2. Open **Smart Hub → Apps** (or **My Apps** / **Recently Used**).
3. Wait 10–30 seconds for the TV to scan the stick.
4. Find **TRILORA** in the app list (it has the TRILORA logo).
5. Select it and press **Enter / OK**.

The app starts in the classic TRILORA layout: Video, Muzică, Imagini, Profil,
Caută. Use the arrow keys to move, Enter to open, Return to go back.

Sign in in **Profil** with your normal TRILORA account to get your videos and
your profile song.

## Step 4 — Use the app

- **Arrow keys**: move between items.
- **Enter / OK**: open, play or select.
- **Return**: go back (exit at the top).
- **Media keys**: play, pause, stop, rewind, fast-forward.
- The USB stick is only for the app files. Videos, music, images and the
  profile song come from the TRILORA server over the internet. Keep the TV
  connected to Wi-Fi or LAN.

## If TRILORA does not appear

Try these in order:

1. Check the folder structure again: `userwidget/TRILORA/index.html` must be in
   the USB root. Re-copy the files if needed.
2. Check the format is **FAT32**, not exFAT or NTFS.
3. Reboot the TV with the USB stick still inserted. Hold the Power button for
   2 seconds to restart.
4. Try another USB port on the TV (use the TV's own port, not a hub).
5. Turn Developer Mode off and on again, then restart the TV.
6. Check the TV model year. Tizen TVs from 2015–2019 load the USB folder more
   often than 2020+ models.

## Path B — Tizen Studio (all Tizen TVs with Developer Mode)

Use this if the USB folder does not load. Samsung checks app signatures here,
so you must sign the package first.

1. Install **Tizen Studio** with the **TV extension** on a computer.
2. Open **Certificate Manager** and create a certificate profile (Tizen, or
   Samsung if your TV asks for a Samsung certificate; a Samsung account is
   needed for the Samsung type).
3. Sign the package on the computer:

   ```bash
   bash smart-tv/tizen/tools/build.sh
   tizen package -t wgt -s <certificate-profile> -- smart-tv/tizen/build/TRILORA
   ```

   Or import `smart-tv/tizen/build/TRILORA` in Tizen Studio and choose
   **Build Signed Package**.
4. On the TV: **Apps → 1 2 3 4 5 → Developer Mode = On**, enter the **Host PC
   IP** (your computer's IP address) and reboot the TV.
5. On the computer:

   ```bash
   sdb connect <TV-IP>:26101
   tizen install -n TRILORA-Tizen-2.1.0.wgt -t <device-name>
   ```

6. Start **TRILORA** from the TV app list.

## Path C — TizenBrew or Media Station X (all Tizen TVs)

If your TV blocks sideloading (some 2020+ models), install **TizenBrew** or
**Media Station X** from the Samsung store and add the TRILORA website:

`https://ianrex933464.github.io/trilora-social/`

This opens the website on the TV, not the USB package.

## Package facts

- File: `TRILORA_TIZEN_USB.zip` (contains `TRILORA-Tizen-2.1.0.wgt` and the
  `userwidget/TRILORA` folder).
- Version: 2.1.0. Tizen 2.3 (2015) and newer.
- The `.wgt` inside this package is **not signed** (no Tizen certificate was
  available). Sign it in Tizen Studio before installing through Tizen Studio.
- Not tested on a real Tizen TV in the build environment. Files, package
  structure and JavaScript syntax were checked. See `COMPATIBILITY.md`.
