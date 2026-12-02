#!/usr/bin/env bash
# Runs inside the emulator job. Installs the APK, walks through the main screens and takes screenshots.
# Usage: preview.sh <apk> <output-dir>
# Best effort on purpose: a failed tap must not stop the run, the screenshots show what happened.
set -u

APK="$1"
OUT="$2"
PKG="com.hiyako.app"
mkdir -p "$OUT"

log() { echo "[preview] $*" | tee -a "$OUT/steps.txt"; }

shot() {
  adb exec-out screencap -p > "$OUT/$1.png" 2> /dev/null
  log "screenshot $1 ($(wc -c < "$OUT/$1.png") bytes)"
}

dump_ui() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui.xml" > /dev/null 2>&1
}

SIZE=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
W=${SIZE%x*}
H=${SIZE#*x}
log "screen ${W}x${H}"

# clear_anr: the emulator's Pixel Launcher sometimes shows "isn't responding" over the app.
# Press Wait on it (it only hides the dialog) so later taps reach Hiyako.
clear_anr() {
  local i
  for i in 1 2 3; do
    dump_ui
    if ! grep -q "isn't responding" "$OUT/ui.xml" 2> /dev/null; then
      return 0
    fi
    local pos
    pos=$(python3 - "$OUT/ui.xml" <<'PY'
import re, sys
import xml.etree.ElementTree as ET
best = None
for n in ET.parse(sys.argv[1]).iter("node"):
    if n.attrib.get("text", "") == "Wait":
        m = re.findall(r"\d+", n.attrib.get("bounds", ""))
        if len(m) == 4:
            l, t, r, b = map(int, m)
            best = ((l + r) // 2, (t + b) // 2)
if best:
    print(best[0], best[1])
PY
)
    log "ANR dialog found, pressing Wait at ${pos:-unknown}"
    [ -n "$pos" ] && adb shell input tap $pos
    sleep 2
  done
}

# tap_text <label> [<label> ...]: taps the lowest node whose text or description equals one of the labels.
tap_text() {
  clear_anr
  dump_ui
  local pos
  pos=$(python3 - "$OUT/ui.xml" "$@" <<'PY'
import re, sys
import xml.etree.ElementTree as ET
path, labels = sys.argv[1], sys.argv[2:]
best = None
for n in ET.parse(path).iter("node"):
    t = n.attrib.get("text", "")
    d = n.attrib.get("content-desc", "")
    if t in labels or d in labels:
        m = re.findall(r"\d+", n.attrib.get("bounds", ""))
        if len(m) == 4:
            l, t2, r, b = map(int, m)
            c = ((l + r) // 2, (t2 + b) // 2)
            if best is None or c[1] > best[1]:
                best = c
if best:
    print(best[0], best[1])
PY
)
  if [ -n "$pos" ]; then
    log "tap '$*' at $pos"
    adb shell input tap $pos
    return 0
  fi
  log "NOT FOUND: $*"
  return 1
}

# tap_filter: the filter button is an icon without text, so find a small clickable square near the top.
tap_filter() {
  dump_ui
  local pos
  pos=$(python3 - "$OUT/ui.xml" "$H" <<'PY'
import re, sys
import xml.etree.ElementTree as ET
path, h = sys.argv[1], int(sys.argv[2])
found = []
for n in ET.parse(path).iter("node"):
    if n.attrib.get("clickable") != "true":
        continue
    m = re.findall(r"\d+", n.attrib.get("bounds", ""))
    if len(m) != 4:
        continue
    l, t, r, b = map(int, m)
    w, hh = r - l, b - t
    if 60 <= w <= 220 and abs(w - hh) <= 12 and (t + b) // 2 < h * 0.22:
        found.append(((l + r) // 2, (t + b) // 2))
found.sort()
if found:
    print(found[0][0], found[0][1])
PY
)
  if [ -n "$pos" ]; then
    log "tap filter button at $pos"
    adb shell input tap $pos
    return 0
  fi
  log "NOT FOUND: filter button"
  return 1
}

log "install"
adb install -r "$APK" 2>&1 | tee -a "$OUT/steps.txt"
adb logcat -c
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS > /dev/null 2>&1 || true

log "launch"
adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
sleep 4
shot 01_splash_or_home_4s
sleep 18
clear_anr
shot 02_home_after_load

# scroll the Home screen
adb shell input swipe $((W / 2)) $((H * 7 / 10)) $((W / 2)) $((H * 3 / 10)) 400
sleep 2
shot 03_home_scrolled
adb shell input swipe $((W / 2)) $((H * 7 / 10)) $((W / 2)) $((H * 3 / 10)) 400
sleep 2
shot 04_home_scrolled_more

# Library and its filter sheet
tap_text "المكتبة" "Library"
sleep 3
shot 05_library
if tap_filter; then
  sleep 5
  shot 06_filter_open
  adb shell input keyevent KEYCODE_BACK
  sleep 1
fi

# open the first card from the library grid
adb shell input tap $((W / 4)) $((H * 4 / 10))
sleep 4
clear_anr
shot 07_after_tap_card
adb shell input swipe $((W / 2)) $((H * 7 / 10)) $((W / 2)) $((H * 3 / 10)) 400
sleep 2
shot 07b_details_scrolled
adb shell input swipe $((W / 2)) $((H * 7 / 10)) $((W / 2)) $((H * 3 / 10)) 400
sleep 2
shot 07c_details_similar
adb shell input keyevent KEYCODE_BACK
sleep 2

# other tabs
tap_text "قائمتي" "My List"
sleep 3
shot 08_mylist
tap_text "حسابي" "Profile"
sleep 3
shot 09_profile
tap_text "الرئيسية" "Home"
sleep 3
shot 10_home_again

log "logcat"
adb logcat -d -v time > "$OUT/logcat-full.txt" 2> /dev/null
grep -E "FATAL EXCEPTION|AndroidRuntime|com\.hiyako|okhttp|anilist|Catalog|Taxonomy" "$OUT/logcat-full.txt" | tail -300 > "$OUT/logcat-app.txt"
if grep -q "FATAL EXCEPTION" "$OUT/logcat-full.txt"; then
  log "CRASH DETECTED, see logcat-app.txt"
else
  log "no crash in logcat"
fi
log "done"
exit 0
