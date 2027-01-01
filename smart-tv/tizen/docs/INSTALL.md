# Install TRILORA on Samsung Tizen Smart TVs

**Step-by-step USB tutorial:** [`TUTORIAL_USB.md`](TUTORIAL_USB.md) — also online at
<https://ianrex933464.github.io/trilora-social/tizen-usb-tutorial.html>.

TRILORA Tizen is the **same app and the same interface** as the TRILORA Orsay
2013 edition: Video, Muzică, Imagini, Profil (account + profile song) and Caută.
Tizen TVs use a modern WebKit browser, so the app runs without the 2013
compatibility mode. One package targets Tizen 2.3 (2015) and newer, so it covers
Samsung Tizen TVs from 2015 to the newest models.

## Honest limits (read first)

- Samsung officially says a `.wgt` **cannot be installed from USB** on Tizen
  TVs: <https://developer.samsung.com/smarttv/develop/faq/application-installation.html>.
  Tizen only installs apps that are **signed** with a Tizen/Samsung certificate.
- Many 2015–2019 Tizen TVs still load an unpacked widget from a USB stick named
  `userwidget/` once **Developer Mode** is on. The `usb/` folder in this project
  is built for that path. It does not work on every model and firmware.
- The `.wgt` built here is **not signed** (this workspace has no Tizen author
  certificate). Sign it with Tizen Studio before installing by Tizen Studio or a
  TV that checks signatures.
- No Tizen TV was available to test on. The build, files and package structure
  were checked; the TV run is unverified. See `COMPATIBILITY.md`.

## Path A — USB package (2015–2019 Tizen TVs, Developer Mode)

1. Build: `bash smart-tv/tizen/tools/build.sh` (outputs `usb/` and `dist/`).
2. Format a USB stick as **FAT32**.
3. Copy the **contents** of `smart-tv/tizen/usb/` to the USB root:
   `userwidget/TRILORA/…`, `TRILORA.wgt`, `docs/`, `START_HERE.txt`.
4. On the TV: **Smart Hub → Apps → press 1 2 3 4 5** on the remote.
5. Turn **Developer Mode** to **On** and reboot the TV (hold Power 2 s).
6. Insert the USB stick. Open **Apps / My Apps**.
7. Wait for **TRILORA** to appear in the app list; select it and press **Enter**.
8. Keep Developer Mode on. Turning it off removes sideloaded apps.

If the USB folder is not picked up, use Path B.

## Path B — Tizen Studio (all Tizen TVs with Developer Mode)

1. Install **Tizen Studio** with the TV extension and open **Certificate
   Manager**. Create a certificate profile (Tizen, or Samsung if your TV asks
   for a Samsung certificate; a Samsung account is needed for the Samsung type).
2. Sign the package on a computer:

   ```bash
   tizen package -t wgt -s <certificate-profile> -- smart-tv/tizen/build/TRILORA
   ```

   Or import the project folder `smart-tv/tizen/build/TRILORA` in Tizen Studio and
   choose **Build Signed Package**.
3. On the TV: **Smart Hub → Apps → 1 2 3 4 5 → Developer Mode = On**, enter the
   **Host PC IP** (the IP of your computer) and reboot.
4. On the computer:

   ```bash
   sdb connect <TV-IP>:26101
   tizen install -n TRILORA-Tizen-2.1.0.wgt -t <device-name>
   ```

5. Start **TRILORA** from the TV app list.

## Path C — No sideload: TizenBrew / Media Station X (all Tizen TVs)

If your TV blocks sideloaded packages (some 2020+ models), you can still open
TRILORA as a web app on the TV with **TizenBrew** or **Media Station X** from the
Samsung store. Add the TRILORA website address
`https://ianrex933464.github.io/trilora-social/`. This runs the website UI, not
the TV package.

## Controls

Arrow keys: move. Enter: open / play / select. Return: back (exits at top).
Media keys: play, pause, stop, rewind, fast-forward.

## Features

- Video, Muzică, Imagini with the same 2009 navy/green layout as Orsay.
- **Profil**: sign in with the same TRILORA account as the website, pick a
  profile song (free 30-second Deezer preview; Spotify and Deezer links work on
  the website), and set it. When another member opens your profile, the preview
  plays automatically.
- **Caută**: users, videos, music, images. Press Enter on a user to open their
  profile; their profile song plays automatically.
