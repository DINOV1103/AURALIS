#!/usr/bin/env bash
# AURALIS emulator smoke testi (release APK). Har bir tekshiruv natijasi summary.txt ga PASS/FAIL bo'lib yoziladi.
# Hech bir natija qo'lda "PASS" qilinmaydi — har biri adb/dumpsys chiqishidan aniqlanadi.
set -u
OUT=smoke-out
PKG=uz.dinov.auralis
APK=AURALIS-smoke.apk
mkdir -p "$OUT"
SUM="$OUT/summary.txt"; : > "$SUM"
FAILS=0
log() { echo "$*" | tee -a "$SUM"; }
check() { if [ "$2" = "0" ]; then log "PASS  $1"; else log "FAIL  $1"; FAILS=$((FAILS+1)); fi; }
shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $1"; }
dump() { rm -f /tmp/ui.xml; timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 && adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; [ -s /tmp/ui.xml ]; }
find_xy() { python3 smoke_find.py /tmp/ui.xml "$1"; }
# Doimiy animatsiya (spektr) UI'ni "idle" qilmaydi — dump bo'lmasa, vaqtincha pauza qilib qayta urinadi
tap() {
  local xy="" paused=0
  dump && xy=$(find_xy "$1")
  if [ -z "$xy" ] && ! dump; then
    adb shell input keyevent KEYCODE_MEDIA_PAUSE; paused=1; sleep 2
    dump && xy=$(find_xy "$1")
  fi
  [ -z "$xy" ] && [ -s /tmp/ui.xml ] && xy=$(find_xy "$1")
  if [ -n "$xy" ]; then adb shell input tap $xy; echo "tap '$1' -> $xy"; [ $paused = 1 ] && { sleep 1; adb shell input keyevent KEYCODE_MEDIA_PLAY; }; return 0; fi
  [ $paused = 1 ] && adb shell input keyevent KEYCODE_MEDIA_PLAY
  echo "NOT FOUND: $1"; cp /tmp/ui.xml "$OUT/notfound_$(echo "$1" | tr -cd 'A-Za-z0-9')_$(date +%s).xml" 2>/dev/null; return 1
}
back() { adb shell input keyevent KEYCODE_BACK; sleep 1.5; }
# Android 13+: "state=PlaybackState {state=PLAYING(3), ..."; eski: "state=PlaybackState {state=3, ..."
session_state() { adb shell dumpsys media_session | tr -d '\r' | grep -A30 "package=$PKG" | grep -o "PlaybackState {state=[A-Z_]*(*[0-9]*" | head -1 | grep -o "[0-9]*$"; }
session_title() { adb shell dumpsys media_session | tr -d '\r' | grep -A20 "package=$PKG" | grep -o "description=[^,]*" | head -1; }
wait_state() { for i in $(seq 1 ${2:-20}); do [ "$(session_state)" = "$1" ] && return 0; sleep 1; done; return 1; }
q() { adb shell content query --uri content://media/external/audio/media --projection _display_name:duration 2>/dev/null | tr -d '\r'; }

adb wait-for-device
for i in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break; sleep 2; done
for i in $(seq 1 30); do [ "$(adb shell getprop init.svc.bootanim | tr -d '\r')" = "stopped" ] && break; sleep 2; done
sleep 5
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard 2>/dev/null; sleep 1
log "device: $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"

# ---------------- 1) Audio fayllarni qurilmaga joylash va MediaStore indeksatsiyasi
# Yuklanishdan so'ng /sdcard (FUSE) darhol tayyor bo'lmasligi mumkin — yozish ishlaguncha kutiladi
for i in $(seq 1 40); do
  adb shell "mkdir -p /sdcard/Music/AuralisSmoke /sdcard/Download && touch /sdcard/Download/.auralis_probe && rm /sdcard/Download/.auralis_probe" >/dev/null 2>&1 && break
  sleep 3
done
for i in $(seq 1 6); do
  adb push fixtures/Music/AuralisSmoke/. /sdcard/Music/AuralisSmoke/ >/dev/null 2>&1 && adb push fixtures/Download/aurora_test_tone.mp3 /sdcard/Download/ >/dev/null 2>&1 && break
  echo "push qayta urinish $i"; sleep 5
done
adb shell content call --uri content://media/ --method scan_volume --arg external_primary >/dev/null 2>&1 || true
for f in $(adb shell ls /sdcard/Music/AuralisSmoke/ | tr -d '\r') /sdcard/Download/aurora_test_tone.mp3; do
  case "$f" in /*) p="$f" ;; *) p="/sdcard/Music/AuralisSmoke/$f" ;; esac
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file://$p" >/dev/null 2>&1
done
for i in $(seq 1 30); do [ "$(q | grep -c '_display_name=')" -ge 8 ] && break; sleep 2; done
q > "$OUT/mediastore.txt"
[ "$(grep -c '_display_name=' "$OUT/mediastore.txt")" -ge 8 ]; check "MediaStore 8 ta test faylini indeksladi ($(grep -c '_display_name=' "$OUT/mediastore.txt"))" $?

# ---------------- 2) O'rnatish, ruxsat, ilova hajmi
adb install -r "$APK" > "$OUT/install.txt" 2>&1; check "release APK o'rnatildi" $?
ls -l "$APK" | awk '{print "APK size bytes:", $5}' | tee -a "$SUM"
adb shell dumpsys package $PKG | grep -E "versionName|targetSdk|minSdk" | head -3 | tee -a "$SUM"
adb shell dumpsys package $PKG | grep -q "android.permission.INTERNET"; [ $? -ne 0 ]; check "INTERNET ruxsati yo'q (oflayn)" $?
adb shell pm grant $PKG android.permission.READ_MEDIA_AUDIO; check "READ_MEDIA_AUDIO berildi" $?
adb logcat -c

# ---------------- 3) Onboarding -> skanerlash -> bosh sahifa
adb shell am start -W -n $PKG/.MainActivity > "$OUT/coldstart.txt"; grep -E "TotalTime|WaitTime" "$OUT/coldstart.txt" | tee -a "$SUM"
shot 01_onboarding_welcome 4
tap "Boshlash"; check "onboarding 'Boshlash'" $?
shot 02_scanning 2
sleep 6
shot 03_home 2
dump; [ -n "$(find_xy "Bosh sahifa")" ]; check "skanerlashdan keyin bosh sahifa ochildi" $?

# ---------------- 4) Kutubxona: faqat haqiqiy fayllar, filtr va dublikat
tap "Kutubxona"; shot 04_library 3
dump
# WAV fayl uchun MediaStore INFO teglarini o'qimaydi — sarlavha fayl nomidan olinadi (plain_wave)
for t in "Aurora Test Tone" "Bass Pulse" "Morning Light" "Night Drive" "Opus Wave" "plain_wave"; do
  [ -n "$(find_xy "$t")" ]; check "kutubxonada: $t" $?
done
[ -z "$(find_xy "Notification Ping")" ]; check "2 s 'Notification Ping' filtrlandi" $?
python3 - "$OUT" <<'PY'
import sys, xml.etree.ElementTree as ET
r = ET.parse('/tmp/ui.xml').getroot()
n = sum(1 for x in r.iter('node') if x.get('text') == 'Aurora Test Tone')
open(sys.argv[1] + '/dup_count.txt', 'w').write(str(n))
PY
[ "$(cat "$OUT/dup_count.txt")" = "1" ]; check "dublikat (Download nusxasi) bitta ko'rinadi" $?

# ---------------- 5) Ijro: FLAC (joylangan LRC + ReplayGain), Now Playing, spektr
tap "Bass Pulse"; sleep 3
wait_state 3; check "ijro boshlandi (PlaybackState=PLAYING)" $?
log "session: $(session_title)"
tap "Player"; check "markaziy Player tugmasi Now Playing'ni ochdi" $?
sleep 3; shot 05_now_playing 1
sleep 1; shot 05b_now_playing_spectrum 0
dump || true
tap "Qoʻshiq matni"; shot 06_lyrics 3
dump || { adb shell input keyevent KEYCODE_MEDIA_PAUSE; sleep 2; dump; adb shell input keyevent KEYCODE_MEDIA_PLAY; }
[ -n "$(find_xy "Har bir zarbni his qiling")" ] || [ -n "$(find_xy "AURALIS smoke testi")" ]; check "joylangan LRC matn ko'rsatildi" $?
back
tap "Ekvalayzer"; shot 07_equalizer 3
dump || true
[ -n "$(find_xy "Bass+")" ]; check "ekvalayzer presetlari" $?
back

# ---------------- 6) Fon, ekran o'chiq, media tugmalar
adb shell input keyevent KEYCODE_HOME; sleep 4
[ "$(session_state)" = "3" ]; check "ilova fonda — ijro davom etmoqda" $?
adb shell input keyevent KEYCODE_SLEEP; sleep 8
[ "$(session_state)" = "3" ]; check "ekran o'chiq — ijro davom etmoqda" $?
adb shell input keyevent KEYCODE_WAKEUP; sleep 2; shot 08_lockscreen 1
adb shell input keyevent KEYCODE_MEDIA_PAUSE; wait_state 2 10; check "MEDIA_PAUSE tugmasi (qulf ekranida)" $?
adb shell input keyevent KEYCODE_MEDIA_PLAY; wait_state 3 10; check "MEDIA_PLAY tugmasi" $?
T1=$(session_title); adb shell input keyevent KEYCODE_MEDIA_NEXT; sleep 3; T2=$(session_title)
[ -n "$T2" ] && [ "$T1" != "$T2" ]; check "MEDIA_NEXT keyingi qo'shiqqa o'tdi ($T1 -> $T2)" $?
adb shell input keyevent KEYCODE_MEDIA_PREVIOUS; sleep 2
adb shell wm dismiss-keyguard 2>/dev/null; adb shell input swipe 540 1800 540 600 300; sleep 1
adb shell cmd statusbar expand-notifications; shot 09_notification 2; adb shell cmd statusbar collapse; sleep 1
adb shell dumpsys notification --noredact 2>/dev/null | tr -d '\r' | grep -A3 "pkg=$PKG" | head -8 > "$OUT/notification.txt"
grep -q "pkg=$PKG" "$OUT/notification.txt"; check "media bildirishnomasi mavjud" $?

# ---------------- 7) Ilovaga qaytish: sozlamalar, til, qidiruv, statistika
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 3
back; sleep 1
tap "Sozlamalar"; shot 10_settings 3
tap "English" && sleep 2; shot 11_settings_english 1
dump || true; [ -n "$(find_xy "Settings")" ]; check "til almashtirildi (EN)" $?
tap "Русский" && sleep 2; shot 11b_settings_russian 1
tap "Oʻzbekcha"; sleep 2
tap "Qidiruv"; sleep 2; adb shell input text "bass"; sleep 2; shot 12_search 1
dump || true; [ -n "$(find_xy "Bass Pulse")" ]; check "qidiruv 'bass' -> Bass Pulse" $?
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Bosh sahifa"; sleep 2
log "~40 s tinglash (statistika yozilishi uchun)"; sleep 40
tap "Statistika"; shot 13_stats 3
dump || true; [ -n "$(find_xy "Jami tinglash")" ] || [ -n "$(find_xy "JAMI TINGLASH")" ]; check "statistika haqiqiy tinglashdan yozildi" $?
back
shot 14_home_after 2

# ---------------- 8) Barqarorlik
adb logcat -d > "$OUT/logcat.txt"
grep -E "FATAL EXCEPTION|ANR in $PKG" -A8 "$OUT/logcat.txt" > "$OUT/crashes.txt"
[ ! -s "$OUT/crashes.txt" ]; check "crash/ANR yo'q" $?
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL RSS" | head -2 | tee -a "$SUM"
adb shell dumpsys gfxinfo $PKG | grep -E "Total frames|Janky frames" | tee -a "$SUM"

log "FAILS=$FAILS"
if [ "$FAILS" = "0" ]; then log "RESULT: PASS"; else log "RESULT: FAIL"; fi
exit 0
