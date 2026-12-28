# Cydia / Sileo / Zebra stuck on the dotted loading screen — diagnosis and safe repair

This guide covers jailbroken iPhones where Cydia, Sileo and/or Zebra stays on the
dotted loading screen. It ships with a read-only diagnostic and guided repair
script:

```
apps/cydia/repair/trilora-pm-repair.sh
```

The script is an on-device helper. It was checked on Linux with `sh -n` and by
reading the code; it has **not** been run on an iPhone or tested against a real
broken jailbreak in this workspace. Treat it as a careful assistant, not as a
guaranteed fix, and confirm every manual verification item on the device.

## 1. Why the loading screen can hang

Cydia, Sileo and Zebra are different front ends over the same package layer on
most jailbreaks (APT + dpkg), but each has its own sources editor, refresh
logic, cache and crash behaviour. Do not assume one cause fits all three.

| Possible cause | How it shows up | Safe response |
| --- | --- | --- |
| Broken repository URL or dead host | Loading never finishes on "Refreshing sources"; one manager may work while another hangs if the bad URL was added only in one app | Check each URL with `curl` (the script does this), comment/remove only the failing source after backup |
| DNS / Wi-Fi / cellular failure | Every HTTP request fails, `ping`/`curl` fails for all hosts | Fix network/DNS first; no package files need changing |
| Bogus repository metadata / missing `Release`/`Packages` | HTTP 200 page that is not an APT repo, or 404 on `Release`/`Packages` | Remove/disable that one source |
| Corrupt `Packages` lists or partial downloads | APT reports `Hash Sum mismatch`, `File has unexpected size`, `Could not read` or hangs during list parse | Move only the zero-byte lists and `lists/partial` files to backup, then `apt-get update`; valid lists and installed packages are kept |
| Corrupt or empty dpkg `status` database | Cydia/Sileo/Zebra never pass loading; `dpkg -l` errors; `dpkg --audit` fails | Back up `status` and `status-old`; only with confirmation try `status-old`; never delete the database |
| Half-installed / broken dependencies | `dpkg --audit` lists packages; `apt-get check` errors | Inspect the packages; repair only with approval, or remove/reinstall the specific broken package |
| Stale APT/dpkg lock with no process | `Could not get lock /var/lib/dpkg/lock` or loading stuck after a crash | Confirm no apt/dpkg/aptitude process is running, back up and remove only the specific stale lock |
| Lock held by a running process | `apt`/`dpkg` appears in `ps` | Wait or let it finish; do not delete the lock and do not force-kill package processes |
| Wrong ownership/mode on `/etc/apt`, `/var/lib/apt/lists`, `dpkg` folders | APT reports permission denied, lists cannot be written, or a manager cannot read sources | Back up, then normalize directories to root:wheel/755 and source files to 644 |
| APT sandbox user `_apt` missing | `apt-get update` warns/errors about `_apt` user or privilege drop | Back up config and add `APT::Sandbox::User "root";` in `apt.conf.d/99trilora-sandbox.conf` |
| Incompatible/conflicting tweak injected into a manager or SpringBoard | Only one manager crashes; crash logs; started after installing a tweak | Use safe mode or a per-app tweak-disabler (for example Choicy) for that app, then re-enable one tweak at a time; do not bulk-delete tweaks |
| SpringBoard/uicache/icon-cache issue | Home screen icon missing or app fails to start | Confirm SpringBoard is running; refresh icons from the jailbreak tool; avoid blind `sbreload` unless needed |
| Incomplete bootstrap or wrong layout | `/var/jb` exists but binaries or APT folders are missing; rootful vs rootless mismatch | Match the repair to the real layout; do not reinstall the jailbreak as a first step |

### Manager-specific notes

- **Cydia** (rootful / legacy rootless): uses APT and dpkg and historically
  stores sources under `/etc/apt/sources.list.d/` (rootful) or
  `/var/jb/etc/apt/sources.list.d/` (rootless). Its cache is usually under
  `/var/mobile/Library/Caches/com.saurik.Cydia`. A dotted loading screen is
  commonly a repository refresh that never completes, a bad source line, or a
  dpkg status read error. Cydia itself is old and may fail TLS to modern hosts;
  test `https://` sources in an SSH `curl` before blaming the database.
- **Sileo** (rootless on modern jailbreaks, also rootful builds): uses the same
  APT sources/dpkg database but its own source format and cache. Modern Sileo
  writes deb822 `.sources` files under `sources.list.d/`; a typo in `URIs:`,
  `Suites:` or `Components:` can hang its refresh while an older manager ignores
  that file. Cache is usually `/var/mobile/Library/Caches/org.coolstar.SileoStore`.
  Sileo also ships its own `libapt`/dpkg wrapper stack; a missing Procursus
  package can affect Sileo alone.
- **Zebra** (rootful and rootless): uses APT underneath with its own source
  editor and refresh code. It reads `.list` and `.sources` files under
  `sources.list.d/` and caches around `/var/mobile/Library/Caches/xyz.willy.Zebra`.
  A malformed Zebra source entry or a repository that returns HTML instead of
  APT metadata can leave its spinner running.

## 2. What the script checks

Run it on the iPhone as root (SSH or NewTerm with `su`). It detects the layout
before choosing paths:

- **Rootful:** prefix `/`, APT `/etc/apt`, dpkg `/var/lib/dpkg`, lists
  `/var/lib/apt/lists`.
- **Rootless (Procursus / Dopamine / palera1n rootless):** prefix `/var/jb`,
  APT `/var/jb/etc/apt`, dpkg `/var/jb/var/lib/dpkg`, lists
  `/var/jb/var/lib/apt/lists`.

Steps performed:

1. Reads iPhone model (`hw.model`), iOS version/build (`SystemVersion.plist`),
   kernel and jailbreak indicators (app bundles and packages). Confirm the
   jailbreak name/version in the jailbreak app; the script cannot always know
   it.
2. Detects Cydia, Sileo and Zebra from app/binary paths and records package
   versions from dpkg.
3. Lists running apt/dpkg/aptitude and manager processes and every known lock
   file. In repair mode, a lock is removed only after confirming no
   package-management process is running, with a copy saved first.
4. In repair mode, backs up APT configuration and dpkg metadata (`status`,
   `status-old`, `available`, `diversions`) into
   `/var/mobile/Library/TRILORA/pm-repair-<timestamp>/` (fallback `/tmp`) and
   writes `HOW_TO_RESTORE.txt`.
5. Dumps APT config, checks `APT::Sandbox::User`, checks ownership/modes of APT
   and dpkg folders and source files.
6. Parses `.list` and `.sources` repositories, flags invalid lines, resolves and
   probes each URL with `curl` (or `wget`) and reports failing hosts. It does
   **not** rewrite source files automatically: a broken source must be fixed by
   disabling that one entry after backup.
7. Checks dpkg `status`, runs `dpkg --audit`, prints packages not in clean
   `ii`/`hi`/`rc`/`un`/`pn` state, runs `apt-get check` and a dry-run
   `apt-get -s -f install` (shown only, never applied blindly).
8. Counts zero-byte APT list files and partial downloads. In repair mode these
   regenerable cache files can be moved to backup after confirmation; valid
   lists and installed packages are kept.
9. Shows recent errors from APT/dpkg/syslog and recent crash logs mentioning the
   managers or SpringBoard. Lists tweak-injection/SpringBoard-related packages
   for information only.
10. In repair mode, after confirmation, runs `apt-get update` with retries and
    timeouts. Installed packages are not changed.
11. With `--launch-test`, tries `uiopen` for each detected manager and checks
    whether its process is running. **Visual confirmation on the screen is
    still required.**

Every changeable step asks `[y/N]`. Passing `--yes` auto-confirms only the
recoverable steps; it does not bypass the safety rules below.

## 3. Safety rules the script follows

- Does not erase the jailbreak.
- Does not restore or update iOS.
- Does not delete the entire package database.
- Does not remove lock files while a package-management process is running.
- Does not delete or disable installed tweaks.
- Does not overwrite essential system files without copying them to the backup
  folder first.
- Explains each potentially destructive step in the terminal and asks before
  doing it (stale lock removal, restoring `status-old`, moving partial lists,
  `apt-get update`, launch attempts).
- Never runs `apt-get install -f`, package removal, `sbreload`, or jailbreak
  reinstallation automatically.

## 4. Usage

Copy the script to the iPhone (for example `/var/mobile/trilora-pm-repair.sh`)
or clone the repository on the device. From SSH or NewTerm as root:

```sh
# 1. Read-only diagnosis first — changes nothing
sh trilora-pm-repair.sh

# 2. Guided repair — backs up first and asks before each recovery action
sh trilora-pm-repair.sh --repair

# 3. Also try to launch each manager and check its process
sh trilora-pm-repair.sh --repair --launch-test

# 4. Non-interactive recoverable steps (still never removes packages/tweaks)
sh trilora-pm-repair.sh --repair --yes
```

The report is printed on screen and saved to the backup/report folder shown at
the start. In diagnosis mode it is under `/tmp/trilora-pm-repair-<timestamp>/`.

## 5. Information to collect before repairs

If you ask for help, provide:

- Exact iPhone model (`Settings → General → About` or `sysctl -n hw.model`).
- iOS version and build.
- Jailbreak name and version (unc0ver, checkra1n, Taurine, palera1n, Dopamine,
  etc.) and whether it is rootful or rootless.
- Package manager names and versions (Cydia, Sileo, Zebra, `apt`, `dpkg`).
- What is on screen and any error text.
- The script's `report.txt` and `apt-update.txt` from the backup folder if you
  ran `--repair`.
- Recent crash logs for Cydia/Sileo/Zebra/SpringBoard if available.

## 6. Restore from the backup

No restore happens automatically. With no package manager or apt/dpkg process
running:

```sh
# APT configuration
cp -a "<backup>/etc-apt/." "/etc/apt/"            # rootful
cp -a "<backup>/etc-apt/." "/var/jb/etc/apt/"     # rootless

# dpkg status
cp -a "<backup>/dpkg/status" "/var/lib/dpkg/status"         # rootful
cp -a "<backup>/dpkg/status" "/var/jb/var/lib/dpkg/status"  # rootless
```

The exact paths for your device are printed in
`<backup>/HOW_TO_RESTORE.txt`.

## 7. Manual verification after repair

The script cannot see the screen. On the iPhone, check all of these and do not
treat the problem as fixed until they pass:

- [ ] Cydia opens beyond the dotted loading screen.
- [ ] Sileo opens beyond the dotted loading screen.
- [ ] Zebra opens beyond the dotted loading screen.
- [ ] Refresh/Reload completes in each manager without hanging.
- [ ] Installed packages are still visible under Installed.
- [ ] Install one small known package and remove it; confirm no new dependency
      or database errors.
- [ ] After a respring or reboot (if your jailbreak needs one), the managers
      still open and refresh.

If a single manager still hangs while the others work, focus on that manager's
own caches and sources. If all three hang, focus on connectivity, shared APT
sources, permissions, dpkg status and locks. If they crash only after a tweak
update, test in safe mode or disable tweaks for the manager app one at a time.
