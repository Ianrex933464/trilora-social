# TRILORA Tizen compatibility

| Item | Value |
| --- | --- |
| Platform | Samsung Tizen TV (web app, HTML/CSS/ES5 JavaScript) |
| Package | `TRILORA-Tizen-2.0.0.wgt` (zip, unsigned here) |
| Tizen API version | 2.3 (2015 models) and newer |
| Screen | 1920×1080, 16:9, remote only |
| Permissions | `internet`, `tv.inputdevice`, `application.launch` |
| Network | HTTPS to the TRILORA gateway `trilora-tv` (Supabase Edge Function) |
| Keys | arrows, Enter, Return (10009), Exit (10182), media keys (registered with `tizen.tvinputdevice`) |
| UI | Same shared app as Orsay 2013 and Android TV (identical HTML/CSS/JS) |

## Tested

- Package zip structure (`config.xml`, `index.html` at the root).
- JavaScript syntax (`node --check`) of every script.
- Same UI files as the Orsay edition (one source).
- Gateway replies (music search, setmusic, state with profile music).

## Not tested

- No Tizen TV, Tizen emulator or Tizen Studio was available in the build
  environment. Install, playback and remote control on a real Tizen TV are
  unverified.
- The package is not signed with a Tizen certificate; Tizen TVs require a
  signature to install.
- USB `userwidget` loading works only on part of the 2015–2019 Tizen models and
  needs Developer Mode. Samsung does not document or support USB installation of
  `.wgt` files.
- Tizen 2020+ models may refuse both developer sideload paths; use TizenBrew or
  Media Station X (Path C in INSTALL.md).
