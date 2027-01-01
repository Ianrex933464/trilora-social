#!/usr/bin/env python3
"""Update the Smart TV package entries on the downloads page (versions 2.1.0 / 1.1.0)."""
import pathlib
import sys

path = pathlib.Path("src/pages/InfoPages.tsx")
s = path.read_text(encoding="utf-8")
if "fileName: 'trilora-androidtv-1.1.0.apk'" in s and "TRILORA-Tizen-2.1.0.wgt" in s:
    print("InfoPages already updated.")
    sys.exit(0)

start = s.index("const TV_PACKAGES = {")
end = s.index("type TvFile =")
new_tv = """const TV_PACKAGES = {
  orsay: {
    version: '2.1.0',
    releasedAt: '2027-01-01',
    files: [
      {
        fileName: 'TRILORA_USB.zip',
        sizeBytes: 0,
        sha256: '',
        href: 'downloads/TRILORA_USB.zip',
      },
    ],
    guide: 'https://github.com/Ianrex933464/trilora-social/blob/main/smart-tv/samsung-2013/docs/TUTORIAL.md',
  },
  tizen: {
    version: '2.1.0',
    releasedAt: '2027-01-01',
    files: [
      {
        fileName: 'TRILORA_TIZEN_USB.zip',
        sizeBytes: 0,
        sha256: '',
        href: 'downloads/TRILORA_TIZEN_USB.zip',
      },
      {
        fileName: 'TRILORA-Tizen-2.1.0.wgt',
        sizeBytes: 0,
        sha256: '',
        href: 'downloads/TRILORA-Tizen-2.1.0.wgt',
      },
    ],
    guide: 'tizen-usb-tutorial.html',
  },
  androidTv: {
    version: '1.1.0',
    releasedAt: '2027-01-01',
    files: [
      {
        fileName: 'trilora-androidtv-1.1.0.apk',
        sizeBytes: 0,
        sha256: '',
        href: 'downloads/trilora-androidtv-1.1.0.apk',
      },
    ],
  },
};

"""
s = s[:start] + new_tv + s[end:]

old_render = """            <span>{file.fileName} · {formatBytes(file.sizeBytes, locale)}</span>
            <code className="release-hash">{file.sha256}</code>"""
new_render = """            <span>{file.fileName}{file.sizeBytes > 0 ? ` · ${formatBytes(file.sizeBytes, locale)}` : ''}</span>
            {file.sha256 && <code className="release-hash">{file.sha256}</code>}"""
if old_render in s:
    s = s.replace(old_render, new_render)

s = s.replace("TRILORA-Tizen-2.0.0.wgt", "TRILORA-Tizen-2.1.0.wgt")
s = s.replace("trilora-androidtv-1.0.0.apk", "trilora-androidtv-1.1.0.apk")

additions = [
    (
        "          en ? 'Version 2.0.0 adds Profil (sign in, profile song, members), the comments panel (DOWN in the player, ENTER in the image viewer) and the same interface as Tizen and Android TV.' : 'Versiunea 2.0.0 adaugă Profil (intrare în cont, melodia profilului, membri), panoul de comentarii (JOS în player, ENTER în vizualizatorul de imagini) și aceeași interfață ca Tizen și Android TV.',",
        "          en ? 'Version 2.1.0: the TV video player plays the new TRILORA H.264/AAC videos and shows a clear message for old codecs. The USB package was rebuilt and published.' : 'Versiunea 2.1.0: playerul video al televizorului redă noile videoclipuri TRILORA H.264/AAC și afișează un mesaj clar pentru codecuri vechi. Pachetul USB a fost recompilat și publicat.',",
    ),
    (
        "          en ? 'The WGT in this box is not signed (no Tizen certificate exists in this build). Tizen TVs require a Tizen/Samsung signature; Tizen Studio signs it.' : 'Fișierul WGT din această casetă nu este semnat (nu există certificat Tizen în această compilare). Televizoarele Tizen cer o semnătură Tizen/Samsung; Tizen Studio îl semnează.',",
        "          en ? 'Version 2.1.0: the TV video player plays the new TRILORA H.264/AAC videos and shows a clear message for old codecs. The packages were rebuilt and published.' : 'Versiunea 2.1.0: playerul video al televizorului redă noile videoclipuri TRILORA H.264/AAC și afișează un mesaj clar pentru codecuri vechi. Pachetele au fost recompilate și publicate.',",
    ),
    (
        "          en ? 'The APK uses the same HTML/CSS/JS files as the Tizen and Orsay packages inside an Android WebView, so the interface is 1:1.' : 'APK-ul folosește aceleași fișiere HTML/CSS/JS ca pachetele Tizen și Orsay într-un WebView Android, deci interfața este 1:1.',",
        "          en ? 'Version 1.1.0: the TV video player plays the new TRILORA H.264/AAC videos and shows a clear message for old codecs. The APK was rebuilt and published.' : 'Versiunea 1.1.0: playerul video al televizorului redă noile videoclipuri TRILORA H.264/AAC și afișează un mesaj clar pentru codecuri vechi. APK-ul a fost recompilat și publicat.',",
    ),
]
for anchor, extra in additions:
    if anchor in s and extra not in s:
        s = s.replace(anchor, anchor + "\n" + extra)

path.write_text(s, encoding="utf-8")
print("InfoPages TV entries updated.")
