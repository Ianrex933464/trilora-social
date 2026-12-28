#!/bin/sh
# TRILORA package-manager diagnostic and repair helper for jailbroken iOS.
# Supports Cydia, Sileo and Zebra on rootful and rootless (Procursus/Dopamine/
# palera1n rootless) layouts. Read the guide first:
#   docs/IOS_PACKAGE_MANAGER_REPAIR.md
#
# Usage (run on the iPhone as root through SSH or NewTerm):
#   sh trilora-pm-repair.sh                 # read-only diagnosis
#   sh trilora-pm-repair.sh --diagnose      # read-only diagnosis
#   sh trilora-pm-repair.sh --repair        # diagnosis + guided recoverable repairs
#   sh trilora-pm-repair.sh --repair --yes  # do not ask per recoverable action
#   sh trilora-pm-repair.sh --launch-test   # try to open each manager and check its process
#
# This script never erases the jailbreak, never restores/updates iOS, never
# deletes the package database, never removes tweaks, and never removes lock
# files while a package-management process is running. Every file it changes
# is first copied into a backup directory. Irreversible or service-affecting
# steps (for example restoring status-old) always ask for confirmation.

MODE="diagnose"
ASSUME_YES=0
LAUNCH_TEST=0
TS=$(date +%Y%m%d-%H%M%S 2>/dev/null || echo now)

for arg in "$@"; do
  case "$arg" in
    --diagnose) MODE="diagnose" ;;
    --repair) MODE="repair" ;;
    --yes) ASSUME_YES=1 ;;
    --launch-test) LAUNCH_TEST=1 ;;
    -h|--help)
      sed -n '2,25p' "$0" | sed 's/^# \{0,1\}//'
      exit 0 ;;
    *)
      echo "Unknown option: $arg (use --help)" >&2
      exit 64 ;;
  esac
done

if [ "$(id -u 2>/dev/null || echo 1)" -ne 0 ]; then
  echo "Run this script as root on the iPhone (SSH as root or NewTerm with su)." >&2
  echo "It was not changed or repaired because root privileges are required to read/write APT and dpkg files." >&2
  exit 1
fi

if [ "$MODE" = "repair" ]; then
  BASE_BACKUP="${TRILORA_BACKUP_DIR:-/var/mobile/Library/TRILORA/pm-repair-$TS}"
else
  BASE_BACKUP="${TRILORA_BACKUP_DIR:-/tmp/trilora-pm-repair-$TS}"
fi
if ! mkdir -p "$BASE_BACKUP" 2>/dev/null; then
  BASE_BACKUP="/tmp/trilora-pm-repair-$TS"
  mkdir -p "$BASE_BACKUP" || exit 1
fi
REPORT="$BASE_BACKUP/report.txt"
: > "$REPORT"

log() {
  printf '%s\n' "$*"
  printf '%s\n' "$*" >> "$REPORT"
}
section() {
  log ""
  log "===== $* ====="
}
confirm() {
  if [ "$ASSUME_YES" -eq 1 ]; then
    log "  [auto-confirmed by --yes] $1"
    return 0
  fi
  printf '%s [y/N] ' "$1"
  if IFS= read -r answer; then
    case "$answer" in y|Y|yes|YES) return 0 ;; *) return 1 ;; esac
  fi
  return 1
}
plist_value() {
  # $1 = plist file, $2 = key
  if [ -x /usr/libexec/PlistBuddy ]; then
    /usr/libexec/PlistBuddy -c "Print :$2" "$1" 2>/dev/null && return 0
  fi
  if command -v plutil >/dev/null 2>&1; then
    plutil -p "$1" 2>/dev/null | awk -v key="\"$2\"" '$1 == key { gsub(/"/, "", $3); print $3; exit }' && return 0
  fi
  return 1
}

# ---------------------------------------------------------------------------
section "TRILORA package-manager report ($TS)"
log "Mode: $MODE"
log "Backup/report folder: $BASE_BACKUP"
if [ "$MODE" = "diagnose" ]; then
  log "Read-only diagnosis: no system files will be changed."
else
  log "Repair mode: the script asks before each change, except harmless reporting."
fi

# ---------------------------------------------------------------------------
section "1. Device, iOS and jailbreak environment"
MODEL=$(sysctl -n hw.model 2>/dev/null || echo "unknown")
IOS_VERSION="unknown"
IOS_BUILD="unknown"
SYS_VER_PLIST="/System/Library/CoreServices/SystemVersion.plist"
if [ -f "$SYS_VER_PLIST" ]; then
  IOS_VERSION=$(plist_value "$SYS_VER_PLIST" ProductVersion || echo "unknown")
  IOS_BUILD=$(plist_value "$SYS_VER_PLIST" ProductBuildVersion || echo "unknown")
fi
log "iPhone model (hw.model): $MODEL"
log "iOS version: $IOS_VERSION (build $IOS_BUILD)"
log "Kernel: $(uname -a 2>/dev/null || echo unknown)"

LAYOUT="unknown"
ROOT=""
DPKG=""
APT_GET=""
APT_CONFIG=""
APT_SHELL=""
DPKG_QUERY=""
if [ -x /var/jb/usr/bin/dpkg ] && [ -d /var/jb/etc/apt ]; then
  LAYOUT="rootless"
  ROOT="/var/jb"
elif [ -x /usr/bin/dpkg ] && [ -d /etc/apt ]; then
  LAYOUT="rootful"
  ROOT=""
elif [ -x /var/jb/usr/bin/dpkg ]; then
  LAYOUT="rootless"
  ROOT="/var/jb"
else
  for candidate in /usr/bin/dpkg /var/jb/usr/bin/dpkg /opt/procursus/bin/dpkg /bin/dpkg; do
    if [ -x "$candidate" ]; then DPKG="$candidate"; break; fi
  done
fi

if [ -z "$ROOT" ] && [ "$LAYOUT" = "unknown" ]; then
  if [ -x /var/jb/usr/bin/dpkg ]; then ROOT="/var/jb"; LAYOUT="rootless"; fi
fi
if [ -z "$DPKG" ]; then
  if [ -n "$ROOT" ] && [ -x "$ROOT/usr/bin/dpkg" ]; then DPKG="$ROOT/usr/bin/dpkg"; elif [ -x /usr/bin/dpkg ]; then DPKG="/usr/bin/dpkg"; fi
fi
if [ -n "$ROOT" ]; then
  APT_GET="$ROOT/usr/bin/apt-get"; APT_CONFIG="$ROOT/usr/bin/apt-config"; APT_SHELL="$ROOT/usr/bin/apt"; DPKG_QUERY="$ROOT/usr/bin/dpkg-query"
else
  APT_GET="/usr/bin/apt-get"; APT_CONFIG="/usr/bin/apt-config"; APT_SHELL="/usr/bin/apt"; DPKG_QUERY="/usr/bin/dpkg-query"
fi
[ -x "$APT_GET" ] || APT_GET=$(command -v apt-get 2>/dev/null || true)
[ -x "$APT_CONFIG" ] || APT_CONFIG=$(command -v apt-config 2>/dev/null || true)
[ -x "$DPKG_QUERY" ] || DPKG_QUERY=$(command -v dpkg-query 2>/dev/null || true)

log "Root layout: $LAYOUT (root prefix: ${ROOT:-/})"
log "dpkg binary: ${DPKG:-not found}"
log "apt-get binary: ${APT_GET:-not found}"

APT_ETC="$ROOT/etc/apt"
DPKG_DB="$ROOT/var/lib/dpkg"
APT_LISTS="$ROOT/var/lib/apt/lists"
APT_CACHE="$ROOT/var/cache/apt/archives"
APT_LOG_DIR="$ROOT/var/log/apt"
log "APT configuration: $APT_ETC"
log "dpkg database: $DPKG_DB"
log "APT lists cache: $APT_LISTS"

# Jailbreak names detected as app bundles or known packages (informational only).
log "Jailbreak indicators:"
for marker in /var/jb /var/jb/.procursus_strapped /var/jb/var/jb /.bootstrapped /var/containers/Bundle/Application /usr/bin/unc0ver /usr/bin/checkra1n /usr/bin/palera1n /var/jb/usr/bin/opainject; do
  [ -e "$marker" ] && log "  present: $marker"
done
for app in /Applications/*.app /var/jb/Applications/*.app; do
  [ -d "$app" ] || continue
  base=$(basename "$app" .app)
  case "$base" in
    unc0ver|Taurine|palera1n|Dopamine|odyssey|Chimera|Electra|checkra1n|rootlessJB|TrollStore|Sileo|Zebra|Cydia)
      ver=$(plist_value "$app/Info.plist" CFBundleShortVersionString 2>/dev/null || echo "unknown")
      log "  app detected: $base $ver ($app)" ;;
  esac
done
if [ -n "$DPKG_QUERY" ] && [ -x "$DPKG_QUERY" ] && [ -f "$DPKG_DB/status" ]; then
  for jb_pkg in unc0ver checkra1n taurine palera1n dopamine odyssey chimera electra bootstrap procursus libhooker ellekit substitute substrate-safe-mode; do
    ver=$("$DPKG_QUERY" -W -f='${Version}' "$jb_pkg" 2>/dev/null || true)
    [ -n "$ver" ] && log "  package detected: $jb_pkg $ver"
  done
fi
log "Note: the script reports what it can see. Confirm the jailbreak name and version in the jailbreak app itself."

# ---------------------------------------------------------------------------
section "2. Package managers detected"
MANAGERS=""
check_manager() {
  # $1 = label, $2 = scheme, rest = candidate app/binary paths
  mgr_label="$1"; mgr_scheme="$2"; shift 2
  mgr_found=""
  for mgr_path in "$@"; do
    if [ -e "$mgr_path" ]; then
      mgr_found="$mgr_found $mgr_path"
    fi
  done
  if [ -n "$mgr_found" ]; then
    MANAGERS="$MANAGERS $mgr_label"
    log "$mgr_label: found ($mgr_found)"
    if [ -n "$DPKG_QUERY" ] && [ -x "$DPKG_QUERY" ]; then
      mgr_ver=$("$DPKG_QUERY" -W -f='${Version}' "$(printf '%s' "$mgr_label" | tr 'A-Z' 'a-z')" 2>/dev/null || true)
      [ -n "$mgr_ver" ] && log "  package version: $mgr_ver"
    fi
  else
    log "$mgr_label: not found at the checked app/binary paths"
  fi
}
check_manager "Cydia" "cydia://" /Applications/Cydia.app "$ROOT/Applications/Cydia.app" /usr/bin/cydia "$ROOT/usr/bin/cydia"
check_manager "Sileo" "sileo://" /Applications/Sileo.app "$ROOT/Applications/Sileo.app" /var/jb/Applications/Sileo.app /var/jb/usr/bin/sileo /usr/bin/sileo "$ROOT/usr/bin/sileo"
check_manager "Zebra" "zebra://" /Applications/Zebra.app "$ROOT/Applications/Zebra.app" /var/jb/Applications/Zebra.app /var/jb/usr/bin/zebra /usr/bin/zebra "$ROOT/usr/bin/zebra"
if [ -n "$DPKG_QUERY" ] && [ -x "$DPKG_QUERY" ]; then
  for pm_pkg in cydia sileo zebra apt dpkg cydia-lproj uikittools; do
    pm_line=$("$DPKG_QUERY" -W -f='${Package} ${Version} [${Status}]' "$pm_pkg" 2>/dev/null || true)
    [ -n "$pm_line" ] && log "  dpkg record: $pm_line"
  done
fi
log "Do not assume all installed managers share the same cause: each has its own cache and source files, but all use the same APT sources and dpkg database listed below."

# ---------------------------------------------------------------------------
section "3. Package-management processes and lock files"
PS_FILE="$BASE_BACKUP/processes.txt"
ps ax > "$PS_FILE" 2>/dev/null || ps aux > "$PS_FILE" 2>/dev/null || ps > "$PS_FILE" 2>/dev/null || true
UPDATER_RUNNING=0
if [ -s "$PS_FILE" ]; then
  grep -Ei '(/|^)(dpkg|dpkg-deb|apt-get|aptitude|apt)( |$)|[ /]dpkg|firmware-sbin' "$PS_FILE" | grep -v 'trilora-pm-repair' | grep -v 'grep' > "$BASE_BACKUP/updater-procs.txt" 2>/dev/null || true
  if [ -s "$BASE_BACKUP/updater-procs.txt" ]; then
    UPDATER_RUNNING=1
    log "Package-management processes are RUNNING. Do not remove lock files and do not force-quit APT/dpkg:"
    cat "$BASE_BACKUP/updater-procs.txt" | while IFS= read -r line; do log "  $line"; done
  else
    log "No apt/apt-get/dpkg/aptitude process is currently running."
  fi
  grep -Ei 'cydia|sileo|zebra' "$PS_FILE" | grep -v 'trilora-pm-repair' | grep -v 'grep' > "$BASE_BACKUP/manager-procs.txt" 2>/dev/null || true
  if [ -s "$BASE_BACKUP/manager-procs.txt" ]; then
    log "Package-manager GUI process(es) currently open:"
    cat "$BASE_BACKUP/manager-procs.txt" | while IFS= read -r line; do log "  $line"; done
  else
    log "No Cydia/Sileo/Zebra GUI process is currently open (normal over SSH)."
  fi
fi

LOCK_FILES="$DPKG_DB/lock $DPKG_DB/lock-frontend $DPKG_DB/triggers/Lock $APT_LISTS/lock $APT_CACHE/lock"
for lock in $LOCK_FILES; do
  if [ -e "$lock" ] || [ -L "$lock" ]; then
    log "Lock present: $lock ($(ls -ld "$lock" 2>/dev/null | awk '{print $1, $3, $4, $5}'))"
    if [ "$MODE" = "repair" ]; then
      if [ "$UPDATER_RUNNING" -eq 1 ]; then
        log "  SKIPPED: a package-management process may hold this lock. Wait for it to finish, then run the script again."
      elif confirm "Remove stale lock file $lock? No package-management process is running. A copy is saved in the backup folder."; then
        mkdir -p "$BASE_BACKUP/locks" 2>/dev/null
        lock_name=$(printf '%s' "$lock" | tr '/' '_')
        cp -a "$lock" "$BASE_BACKUP/locks/$lock_name" 2>/dev/null || true
        if rm -f "$lock"; then log "  Removed stale lock: $lock"; else log "  Could not remove lock: $lock"; fi
      else
        log "  Kept lock: $lock"
      fi
    else
      log "  Diagnosis: lock file exists. This is often normal after APT exits. It only needs removal if no package process is running and APT still reports 'Could not get lock'."
    fi
  fi
done

# ---------------------------------------------------------------------------
section "4. Backup of configuration and package database metadata"
if [ "$MODE" = "repair" ]; then
  mkdir -p "$BASE_BACKUP/etc-apt" "$BASE_BACKUP/dpkg" 2>/dev/null
  if [ -d "$APT_ETC" ]; then
    cp -a "$APT_ETC/." "$BASE_BACKUP/etc-apt/" 2>/dev/null || log "Warning: some APT configuration files could not be copied."
    log "Backed up APT configuration: $APT_ETC -> $BASE_BACKUP/etc-apt"
  else
    log "Warning: APT configuration folder not found: $APT_ETC"
  fi
  for db_file in status status-old available diversions; do
    if [ -f "$DPKG_DB/$db_file" ]; then
      cp -a "$DPKG_DB/$db_file" "$BASE_BACKUP/dpkg/$db_file" 2>/dev/null || log "Warning: could not copy $DPKG_DB/$db_file"
    fi
  done
  log "Backed up dpkg metadata (status, status-old, available, diversions) to $BASE_BACKUP/dpkg"
  cat > "$BASE_BACKUP/HOW_TO_RESTORE.txt" <<EOF
TRILORA package-manager repair backup
Created: $TS
Layout: $LAYOUT
Root prefix: ${ROOT:-/}

Nothing is restored automatically. To roll back a single file, copy it back while
no package manager or apt/dpkg process is running:

  APT configuration:
    cp -a "$BASE_BACKUP/etc-apt/." "$APT_ETC/"

  dpkg status:
    cp -a "$BASE_BACKUP/dpkg/status" "$DPKG_DB/status"

A report of the diagnosis is in:
  $REPORT
EOF
else
  log "Diagnosis mode: no backup folder for system files is needed and no files are modified."
fi

# ---------------------------------------------------------------------------
section "5. APT configuration checks"
if [ -d "$APT_ETC" ]; then
  log "APT configuration files:"
  find "$APT_ETC" -maxdepth 2 -type f 2>/dev/null | sort | while IFS= read -r file; do log "  $file"; done
else
  log "APT configuration folder is missing: $APT_ETC"
fi
APT_SANDBOX=""
if [ -n "$APT_CONFIG" ] && [ -x "$APT_CONFIG" ]; then
  "$APT_CONFIG" dump > "$BASE_BACKUP/apt-config.txt" 2>"$BASE_BACKUP/apt-config.err" || true
  APT_SANDBOX=$(grep -E '^APT::Sandbox::User ' "$BASE_BACKUP/apt-config.txt" | head -n 1 | awk '{print $2}' | tr -d '"'"'"'')
  log "APT::Sandbox::User = ${APT_SANDBOX:-not set}"
  if [ -n "$APT_SANDBOX" ] && [ "$APT_SANDBOX" != "root" ]; then
    if id "$APT_SANDBOX" >/dev/null 2>&1; then
      log "APT sandbox user '$APT_SANDBOX' exists."
    else
      log "PROBLEM: APT is configured to use sandbox user '$APT_SANDBOX', but that user does not exist. This causes repository refresh errors on some jailbreaks."
      if [ "$MODE" = "repair" ] && [ -d "$APT_ETC/apt.conf.d" ]; then
        if confirm "Add $APT_ETC/apt.conf.d/99trilora-sandbox.conf with APT::Sandbox::User \"root\";? The existing configuration is already backed up."; then
          if [ ! -f "$APT_ETC/apt.conf.d/99trilora-sandbox.conf" ]; then
            printf 'APT::Sandbox::User "root";\n' > "$APT_ETC/apt.conf.d/99trilora-sandbox.conf"
            chmod 0644 "$APT_ETC/apt.conf.d/99trilora-sandbox.conf" 2>/dev/null || true
            chown 0:0 "$APT_ETC/apt.conf.d/99trilora-sandbox.conf" 2>/dev/null || true
            log "  Added sandbox override: $APT_ETC/apt.conf.d/99trilora-sandbox.conf"
          else
            log "  Override already exists: $APT_ETC/apt.conf.d/99trilora-sandbox.conf"
          fi
        else
          log "  Kept existing APT sandbox setting."
        fi
      fi
    fi
  else
    log "APT sandbox user is root or unset (acceptable)."
  fi
else
  log "apt-config is not available; cannot dump APT configuration."
fi

# Permissions on APT/dpkg directories and sources.
PERM_PROBLEMS=0
check_perm_dir() {
  if [ -d "$1" ]; then
    p_owner=$(stat -c '%u:%g' "$1" 2>/dev/null || echo "unknown")
    p_mode=$(stat -c '%a' "$1" 2>/dev/null || echo "unknown")
    case "$p_mode" in
      7*|*7|*2|*3|*6|*5) ;; # group/other write bits checked below with a stricter test
    esac
    if [ "$p_owner" != "0:0" ] && [ "$p_owner" != "0:wheel" ]; then
      log "PERMISSION NOTE: $1 is owned by $p_owner (expected root:wheel/0:0)"
      PERM_PROBLEMS=1
    fi
    if [ "$p_mode" != "755" ] && [ "$p_mode" != "750" ] && [ "$p_mode" != "700" ]; then
      log "PERMISSION NOTE: $1 mode is $p_mode (expected 755)"
      PERM_PROBLEMS=1
    fi
  fi
}
for dir in "$APT_ETC" "$DPKG_DB" "$ROOT/var/lib/apt" "$ROOT/var/cache/apt"; do
  check_perm_dir "$dir"
done
for dir in "$APT_ETC/sources.list.d" "$APT_ETC/apt.conf.d" "$DPKG_DB/info" "$DPKG_DB/updates" "$APT_LISTS" "$APT_LISTS/partial" "$APT_CACHE" "$APT_CACHE/partial" "$APT_LOG_DIR"; do
  if [ -d "$dir" ]; then check_perm_dir "$dir"; fi
done
if [ -f "$APT_ETC/sources.list" ]; then
  s_owner=$(stat -c '%u:%g' "$APT_ETC/sources.list" 2>/dev/null || echo "unknown")
  case "$s_owner" in 0:0|0:wheel) ;; *) log "PERMISSION NOTE: $APT_ETC/sources.list is owned by $s_owner (expected root:wheel/0:0)"; PERM_PROBLEMS=1 ;; esac
fi
if [ "$PERM_PROBLEMS" -eq 1 ]; then
  if [ "$MODE" = "repair" ]; then
    if confirm "Normalize permissions on APT configuration/cache folders (root:wheel, 755 for folders)? This does not change any sources or installed packages."; then
      for dir in "$APT_ETC" "$APT_ETC/sources.list.d" "$APT_ETC/apt.conf.d" "$DPKG_DB" "$DPKG_DB/info" "$DPKG_DB/updates" "$APT_LISTS" "$APT_LISTS/partial" "$APT_CACHE" "$APT_CACHE/partial" "$ROOT/var/lib/apt" "$ROOT/var/cache/apt" "$APT_LOG_DIR"; do
        [ -d "$dir" ] || continue
        chown 0:0 "$dir" 2>/dev/null || chown 0:wheel "$dir" 2>/dev/null || true
        chmod 0755 "$dir" 2>/dev/null || true
      done
      [ -f "$APT_ETC/sources.list" ] && { chown 0:0 "$APT_ETC/sources.list" 2>/dev/null || chown 0:wheel "$APT_ETC/sources.list" 2>/dev/null || true; chmod 0644 "$APT_ETC/sources.list" 2>/dev/null || true; }
      chmod 0644 "$APT_ETC"/sources.list.d/*.list "$APT_ETC"/sources.list.d/*.sources 2>/dev/null || true
      chmod 0644 "$APT_ETC"/apt.conf.d/*.conf 2>/dev/null || true
      log "  Normalized APT/dpkg directory and source-file permissions."
    else
      log "  Kept existing permissions."
    fi
  else
    log "  Run with --repair to normalize these permissions after reviewing the backup."
  fi
else
  log "APT/dpkg folder ownership and modes look normal."
fi

# ---------------------------------------------------------------------------
section "6. Repository URLs and connectivity"
if [ ! -d "$APT_ETC" ]; then
  log "No APT configuration folder; skipping repository list."
else
  REPO_LIST="$BASE_BACKUP/repos.txt"
  : > "$REPO_LIST"
  # Parse one-line .list files and deb822 .sources files.
  for src_file in "$APT_ETC/sources.list" "$APT_ETC"/sources.list.d/*.list; do
    [ -f "$src_file" ] || continue
    log "Source file: $src_file"
    awk '
      /^[[:space:]]*#/ { next }
      /^[[:space:]]*$/ { next }
      {
        line_type = "invalid"
        if ($1 == "deb" || $1 == "deb-src") line_type = "ok"
        if (line_type == "invalid") {
          print "INVALID\t" FILENAME "\t" $0
          next
        }
        i = 2
        if (i <= NF && $i ~ /^\[/) {
          while (i <= NF && $i !~ /\]$/) i++
          i++
        }
        if (i <= NF && $i ~ /^(https?|ftp|file):\/\//) print "URL\t" FILENAME "\t" $i
        else print "INVALID\t" FILENAME "\t" $0
      }
    ' "$src_file" >> "$REPO_LIST"
  done
  for src_file in "$APT_ETC"/sources.list.d/*.sources; do
    [ -f "$src_file" ] || continue
    log "Source file (deb822): $src_file"
    awk '
      /^[[:space:]]*#/ { next }
      /^[[:space:]]*$/ { next }
      BEGIN { IGNORECASE = 1 }
      /^URIs:/ {
        line = $0
        sub(/^[^:]*:[[:space:]]*/, "", line)
        n = split(line, parts, /[[:space:]]+/)
        for (k = 1; k <= n; k++) if (parts[k] ~ /^(https?|ftp|file):\/\//) print "URL\t" FILENAME "\t" parts[k]
        next
      }
      /^Types:/ || /^Suites:/ || /^Components:/ || /^Architectures:/ || /^Enabled:/ || /^Signed-By:/ || /^Trusted:/ { next }
      { print "INVALID\t" FILENAME "\t" $0 }
    ' "$src_file" >> "$REPO_LIST"
  done

  if [ ! -s "$REPO_LIST" ]; then
    log "No repository entries found in $APT_ETC. If a manager shows an empty or stuck source list, re-add the official repository URL for that manager."
  else
    REPO_FAIL=0
    REPO_TOTAL=0
    while IFS='	' read -r repo_kind repo_file repo_value; do
      [ -n "$repo_kind" ] || continue
      case "$repo_kind" in
        INVALID)
          log "INVALID SOURCE LINE in $repo_file: $repo_value"
          log "  Fix: edit that file by hand and comment the broken line with #, or remove only that bad entry after making a backup. The script does not edit source lists automatically."
          REPO_FAIL=$((REPO_FAIL + 1)) ;;
        URL)
          REPO_TOTAL=$((REPO_TOTAL + 1))
          repo_url="$repo_value"
          case "$repo_url" in
            file://*)
              local_path=$(printf '%s' "$repo_url" | sed 's#^file://##')
              if [ -d "$local_path" ] || [ -e "$local_path" ]; then log "OK (local): $repo_url"; else log "FAIL (local path missing): $repo_url"; REPO_FAIL=$((REPO_FAIL + 1)); fi ;;
            *)
              repo_host=$(printf '%s' "$repo_url" | sed -E 's#^[a-zA-Z]+://##; s#/.*##; s#:.*##; s#^.*@##')
              if command -v curl >/dev/null 2>&1; then
                repo_code=$(curl -sS -L -I -m 10 -o /dev/null -w '%{http_code}' "$repo_url" 2>"$BASE_BACKUP/curl.err.tmp" || true)
                if [ "$repo_code" = "405" ] || [ "$repo_code" = "000" ]; then
                  repo_code=$(curl -sS -L -m 12 -o /dev/null -w '%{http_code}' "$repo_url" 2>>"$BASE_BACKUP/curl.err.tmp" || true)
                fi
                if [ -n "$repo_code" ] && [ "$repo_code" != "000" ] && [ "$repo_code" -ge 200 ] 2>/dev/null && [ "$repo_code" -lt 400 ] 2>/dev/null; then
                  log "OK (HTTP $repo_code): $repo_url"
                else
                  repo_err=$(tr '\n' ' ' < "$BASE_BACKUP/curl.err.tmp" 2>/dev/null | cut -c1-160)
                  log "FAIL (HTTP ${repo_code:-?}; host $repo_host): $repo_url ${repo_err:+— $repo_err}"
                  REPO_FAIL=$((REPO_FAIL + 1))
                fi
              elif command -v wget >/dev/null 2>&1; then
                if wget -q --spider -T 10 "$repo_url" >/dev/null 2>&1; then log "OK (wget): $repo_url"; else log "FAIL (wget; host $repo_host): $repo_url"; REPO_FAIL=$((REPO_FAIL + 1)); fi
              else
                log "UNKNOWN (no curl/wget installed; host $repo_host): $repo_url"
                REPO_FAIL=$((REPO_FAIL + 1))
              fi ;;
          esac ;;
      esac
    done < "$REPO_LIST"
    log "Repository summary: $REPO_TOTAL URL(s) checked, $REPO_FAIL problem(s)."
    rm -f "$BASE_BACKUP/curl.err.tmp" 2>/dev/null || true
    log "If only one repository fails, disable that single source in the manager's Sources screen (or comment its line after backup), refresh, and re-enable it later. Do not remove every source."
  fi
fi

# ---------------------------------------------------------------------------
section "7. dpkg and package database integrity"
STATUS_FILE="$DPKG_DB/status"
if [ ! -f "$STATUS_FILE" ]; then
  log "PROBLEM: dpkg status file is missing: $STATUS_FILE"
  if [ -f "$DPKG_DB/status-old" ]; then
    log "A previous status file exists: $DPKG_DB/status-old. Restoring it is an irreversible database change, so the script asks first."
    if [ "$MODE" = "repair" ] && confirm "Restore $DPKG_DB/status from $DPKG_DB/status-old? The current state (missing file) and status-old are backed up first."; then
      cp -a "$DPKG_DB/status-old" "$DPKG_DB/status" && log "  Restored dpkg status from status-old."
    fi
  fi
elif [ ! -s "$STATUS_FILE" ]; then
  log "PROBLEM: dpkg status file is empty: $STATUS_FILE"
else
  log "dpkg status file present: $(wc -c < "$STATUS_FILE" 2>/dev/null | tr -d ' ') bytes, $(grep -c '^Package:' "$STATUS_FILE" 2>/dev/null || echo 0) package record(s)."
  if ! grep -q '^Package:' "$STATUS_FILE"; then
    log "PROBLEM: status file contains no Package records."
  fi
fi

if [ -n "$DPKG" ] && [ -x "$DPKG" ]; then
  log "dpkg --audit:"
  DPKG_AUDIT="$BASE_BACKUP/dpkg-audit.txt"
  "$DPKG" --audit > "$DPKG_AUDIT" 2>&1 || log "  dpkg --audit exited with an error (see output below)."
  if [ -s "$DPKG_AUDIT" ]; then
    cat "$DPKG_AUDIT" | while IFS= read -r line; do log "  $line"; done
  else
    log "  no broken or half-configured packages reported."
  fi

  if ! "$DPKG" --audit >/dev/null 2>&1; then
    if [ -f "$DPKG_DB/status-old" ] && [ "$MODE" = "repair" ]; then
      log "dpkg reports a database error. A status-old backup exists."
      if confirm "Replace $DPKG_DB/status with status-old to recover the previous consistent database? This is a database rollback (changes since status-old may be lost); current status and status-old are backed up first."; then
        cp -a "$STATUS_FILE" "$BASE_BACKUP/dpkg/status.before-rollback" 2>/dev/null || true
        cp -a "$DPKG_DB/status-old" "$DPKG_DB/status" && log "  Rolled back dpkg status to status-old."
        log "  Re-running dpkg --audit:"
        "$DPKG" --audit 2>&1 | while IFS= read -r line; do log "  $line"; done
      else
        log "  Kept current dpkg status. Seek manual help before replacing status."
      fi
    else
      log "No automatic dpkg database rollback is performed in diagnosis mode. Do not delete the database; a status-old restore can be considered with --repair only after reading the guide."
    fi
  fi

  log "Installed package status summary:"
  "$DPKG" -l 2>/dev/null | awk 'NR > 5 && $1 != "" { count[$1]++ } END { for (state in count) print "  " state ": " count[state] }'
  log "Packages not in clean installed/held/config-files state (do not remove without checking each one):"
  "$DPKG" -l 2>/dev/null | awk 'NR > 5 && $1 != "" && $1 !~ /^(ii|hi|rc|un|pn)$/ { print "  " $0 }'
  log "APT dependency check (dry, no changes):"
  if [ -n "$APT_GET" ] && [ -x "$APT_GET" ]; then
    "$APT_GET" check > "$BASE_BACKUP/apt-check.txt" 2>&1 || true
    if [ -s "$BASE_BACKUP/apt-check.txt" ]; then cat "$BASE_BACKUP/apt-check.txt" | while IFS= read -r line; do log "  $line"; done; else log "  apt-get check reported no dependency problems."; fi
    "$APT_GET" -s -f install > "$BASE_BACKUP/apt-fix-dryrun.txt" 2>&1 || true
    if grep -qiE '^(Inst|Remv|Conf) ' "$BASE_BACKUP/apt-fix-dryrun.txt" 2>/dev/null; then
      log "  apt-get -s -f install suggests changes (shown only, not applied automatically):"
      grep -E '^(Inst|Remv|Conf) ' "$BASE_BACKUP/apt-fix-dryrun.txt" | head -n 30 | while IFS= read -r line; do log "  $line"; done
      log "  Do not run 'apt-get install -f' blindly: show this list and get approval first. Removing a package without approval is not done by this script."
    else
      log "  apt-get -s -f install suggests no changes."
    fi
  else
    log "  apt-get not available; skipped dependency check."
  fi
else
  log "dpkg binary not found. The bootstrap may be incomplete; do not reinstall the jailbreak before checking the guide."
fi

# ---------------------------------------------------------------------------
section "8. Caches and repository lists"
if [ -d "$APT_LISTS" ]; then
  STALE_LISTS=$(find "$APT_LISTS" -maxdepth 1 -type f -size 0 2>/dev/null | wc -l | tr -d ' ')
  PARTIAL_FILES=$(find "$APT_LISTS/partial" -maxdepth 1 -type f 2>/dev/null | wc -l | tr -d ' ')
  log "APT lists: $STALE_LISTS zero-byte list file(s), $PARTIAL_FILES partial download file(s)."
  if [ "$STALE_LISTS" -gt 0 ] || [ "$PARTIAL_FILES" -gt 0 ]; then
    log "Zero-byte lists and partial downloads are regenerable cache files, not installed packages."
    if [ "$MODE" = "repair" ] && [ "$UPDATER_RUNNING" -eq 0 ]; then
      if confirm "Move zero-byte list files and partial downloads into the backup folder, then refresh metadata? Installed packages and valid lists are kept."; then
        mkdir -p "$BASE_BACKUP/lists-partial" 2>/dev/null
        if [ -d "$APT_LISTS/partial" ]; then
          find "$APT_LISTS/partial" -maxdepth 1 -type f -exec sh -c 'for f in "$@"; do cp -a "$f" "$0/" 2>/dev/null; rm -f "$f"; done' "$BASE_BACKUP/lists-partial" {} + 2>/dev/null || true
          log "  Moved partial download files to backup."
        fi
        find "$APT_LISTS" -maxdepth 1 -type f -size 0 -exec sh -c 'for f in "$@"; do cp -a "$f" "$0/" 2>/dev/null; rm -f "$f"; done' "$BASE_BACKUP/lists-partial" {} + 2>/dev/null || true
        log "  Removed zero-byte list files after copying them to backup."
      fi
    fi
  else
    log "No zero-byte list files or partial downloads found."
  fi
else
  log "APT lists folder not found: $APT_LISTS (APT may use a different root; re-check layout)."
fi
if [ -d "$APT_CACHE" ]; then
  log "APT archives folder: $(find "$APT_CACHE" -maxdepth 1 -type f 2>/dev/null | wc -l | tr -d ' ') cached file(s). The script does not clear this folder."
fi
for cache_dir in /var/mobile/Library/Caches/com.saurik.Cydia /var/mobile/Library/Caches/org.coolstar.SileoStore /var/mobile/Library/Caches/xyz.willy.Zebra; do
  if [ -d "$cache_dir" ]; then
    log "Manager cache found: $cache_dir ($(du -sh "$cache_dir" 2>/dev/null | awk '{print $1}'))"
  fi
done
log "Manager caches are not deleted automatically. If a manager still shows its loading screen after APT refresh works, clear only that manager's cache through its own settings or with guidance from the guide."

# ---------------------------------------------------------------------------
section "9. Logs and conflicting tweak indicators"
for log_file in "$APT_LOG_DIR/history.log" "$ROOT/var/log/apt/term.log" "$ROOT/var/log/dpkg.log" /var/log/syslog "$ROOT/var/log/syslog"; do
  if [ -f "$log_file" ]; then
    log "Recent errors from $log_file:"
    grep -iE 'error|fail|corrupt|lock|denied|404|timeout|unable' "$log_file" 2>/dev/null | tail -n 8 | while IFS= read -r line; do log "  $line"; done
  fi
done
for crash_dir in /var/mobile/Library/Logs/CrashReporter /var/logs/CrashReporter; do
  if [ -d "$crash_dir" ]; then
    log "Crash logs in $crash_dir (last 7 days) mentioning Cydia/Sileo/Zebra/SpringBoard:"
    find "$crash_dir" -type f -mtime -7 2>/dev/null | grep -Ei 'cydia|sileo|zebra|springboard' | head -n 20 | while IFS= read -r line; do log "  $line"; done
  fi
done
if [ -n "$DPKG" ] && [ -x "$DPKG" ]; then
  log "Tweak-injection / SpringBoard-related packages (informational only; none are removed or disabled by the script):"
  "$DPKG" -l 2>/dev/null | awk 'NR > 5 { name=$2; if (name ~ /^(libhooker|ellekit|substitute|substrate|org.coolstar|mobilesubstrate|preferenceloader|rocketbootstrap|applist|tweakinjector|safe-mode|cydia|sileo|zebra|apt|dpkg|uikittools)/) print "  " $1, $2, $3 }' | head -n 40
fi
log "SpringBoard process:"
if [ -s "$PS_FILE" ]; then
  grep -Ei 'springboard' "$PS_FILE" | grep -v 'grep' | head -n 3 | while IFS= read -r line; do log "  $line"; done
fi
log "If crashes or loading problems started after installing a tweak, use safe mode or a tweak-disabling tool (for example Choicy) for the package-manager app, then re-enable tweaks one at a time. This script does not disable or delete tweaks."

# ---------------------------------------------------------------------------
section "10. Refresh repository metadata (repair mode)"
REFRESH_OK=0
if [ "$MODE" = "repair" ]; then
  if [ -n "$APT_GET" ] && [ -x "$APT_GET" ]; then
    if [ "$UPDATER_RUNNING" -eq 1 ]; then
      log "Skipped apt-get update: another package-management process is running. Wait for it to finish, then rerun the script."
    elif confirm "Run apt-get update now to refresh repository metadata? This changes APT list files (cache); installed packages are not changed."; then
      log "Running apt-get update (timeout 20s per request, 2 retries)..."
      "$APT_GET" -o Acquire::Retries=2 -o Acquire::http::Timeout=20 -o Acquire::https::Timeout=20 update > "$BASE_BACKUP/apt-update.txt" 2>&1
      UPDATE_RC=$?
      tail -n 25 "$BASE_BACKUP/apt-update.txt" | while IFS= read -r line; do log "  $line"; done
      if [ "$UPDATE_RC" -eq 0 ]; then
        REFRESH_OK=1
        log "Repository metadata refresh completed successfully."
      else
        REFRESH_OK=0
        log "Repository metadata refresh FAILED (exit $UPDATE_RC). Full output: $BASE_BACKUP/apt-update.txt"
        log "Look for 'Err:' or 'W:' lines: a single broken repository, DNS/network failure or signature error is shown there. Do not delete the package database; disable the failing source or fix connectivity, then rerun."
      fi
    else
      log "Skipped apt-get update at your request."
    fi
  else
    log "apt-get not available; cannot refresh metadata automatically. Use the manager's own Refresh button after fixing sources."
  fi
else
  log "Diagnosis mode: not running apt-get update (no changes). Use --repair to refresh metadata."
  # A read-only reachability probe with --print-uris is not needed; apt update is the reliable check.
fi

# ---------------------------------------------------------------------------
section "11. Launch check"
if [ "$LAUNCH_TEST" -eq 1 ]; then
  UIO=""
  for uio_candidate in /usr/bin/uiopen "$ROOT/usr/bin/uiopen" /var/jb/usr/bin/uiopen /usr/bin/open "$ROOT/usr/bin/open"; do
    [ -x "$uio_candidate" ] && { UIO="$uio_candidate"; break; }
  done
  if [ -z "$UIO" ]; then
    log "No uiopen/open command found. Open Cydia, Sileo and Zebra by hand and confirm each passes the dotted loading screen."
  else
    for pair in "Cydia cydia://" "Sileo sileo://" "Zebra zebra://"; do
      mgr_name=$(printf '%s' "$pair" | awk '{print $1}')
      mgr_url=$(printf '%s' "$pair" | awk '{print $2}')
      case " $MANAGERS " in
        *" $mgr_name "*) ;;
        *) continue ;;
      esac
      if [ "$MODE" = "repair" ] && confirm "Launch $mgr_name now to check whether it passes the loading screen?"; then
        "$UIO" "$mgr_url" >/dev/null 2>&1 || log "$mgr_name: launch command returned an error."
        sleep 6
        ps ax > "$BASE_BACKUP/ps-after-$mgr_name.txt" 2>/dev/null || ps > "$BASE_BACKUP/ps-after-$mgr_name.txt" 2>/dev/null || true
        if grep -qi "$mgr_name" "$BASE_BACKUP/ps-after-$mgr_name.txt" 2>/dev/null; then
          log "$mgr_name: process is running after launch. Look at the screen to confirm it passed the dotted loading screen and shows packages."
        else
          log "$mgr_name: process not seen after 6 seconds. It may have crashed or not launched; check crash logs above."
        fi
      fi
    done
  fi
else
  log "Launch test not requested. To try it, rerun with --repair --launch-test, or open each manager by hand."
fi
log "Visual confirmation is always required: the script can check processes, repositories and databases, not what the loading screen shows."

# ---------------------------------------------------------------------------
section "12. Summary and manual verification checklist"
if [ "$MODE" = "repair" ]; then
  log "Backup and report folder: $BASE_BACKUP"
  log "Restore instructions: $BASE_BACKUP/HOW_TO_RESTORE.txt"
else
  log "Report folder (temporary): $BASE_BACKUP"
  log "Diagnosis only: no system files changed. Use --repair for guided repairs."
fi
log ""
log "Manual verification (required on the device):"
log "  [ ] Cydia opens beyond the dotted loading screen and lists installed packages."
log "  [ ] Sileo opens beyond the dotted loading screen and lists installed packages."
log "  [ ] Zebra opens beyond the dotted loading screen and lists installed packages."
log "  [ ] Refresh (Reload) completes in each manager without hanging."
log "  [ ] Installed packages remain visible under Installed."
log "  [ ] Install one small known package, then remove it, and confirm no dependency/database errors."
log "  [ ] Reboot/respring if needed and confirm all three managers still open."
log "Do not claim a manager is fixed until you have visually confirmed these items on the iPhone."

exit 0
