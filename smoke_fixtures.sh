#!/usr/bin/env bash
# Smoke test uchun audio fayllar: ffmpeg bilan generatsiya qilingan sintetik tovushlar (mualliflik huquqi yo'q).
# Turli formatlar, metama'lumotlar, joylangan LRC matn, qisqa "bildirishnoma" (filtrlanishi kerak) va dublikat.
set -euo pipefail
OUT="${1:-fixtures}"
mkdir -p "$OUT/Music/AuralisSmoke" "$OUT/Download"
M="$OUT/Music/AuralisSmoke"
F="-hide_banner -loglevel error -y"
src() { echo "aevalsrc=$1|$1:s=44100:d=$2"; }
LRC=$'[00:00.50]AURALIS smoke testi\n[00:04.00]Bu qator toʻrtinchi soniyada\n[00:08.00]Bass toʻlqini kuchaymoqda\n[00:12.00]Har bir zarbni his qiling\n[00:16.00]More Than Music\n[00:20.00]Feel Every Beat'

ffmpeg $F -f lavfi -i "$(src '0.30*sin(2*PI*440*t)+0.45*sin(2*PI*55*t)*(0.5+0.5*sin(2*PI*2*t))' 40)" -c:a libmp3lame -b:a 192k -id3v2_version 3 \
  -metadata title="Aurora Test Tone" -metadata artist="AURALIS Lab" -metadata album="Smoke Album" -metadata genre="Electronic" -metadata track=1 -metadata date=2026 \
  -metadata lyrics="$LRC" "$M/aurora_test_tone.mp3"
ffmpeg $F -f lavfi -i "$(src '0.5*sin(2*PI*48*t)*(0.5+0.5*sin(2*PI*1.5*t))+0.2*sin(2*PI*880*t)' 150)" -c:a flac \
  -metadata title="Bass Pulse" -metadata artist="AURALIS Lab" -metadata album="Smoke Album" -metadata genre="Electronic" -metadata track=2 \
  -metadata LYRICS="$LRC" -metadata REPLAYGAIN_TRACK_GAIN="-3.20 dB" "$M/bass_pulse.flac"
ffmpeg $F -f lavfi -i "$(src '0.35*sin(2*PI*220*t)+0.15*sin(2*PI*1320*t)' 35)" -c:a libvorbis -q:a 5 \
  -metadata title="Night Drive" -metadata artist="Test Artist" -metadata album="Night" -metadata genre="Ambient" "$M/night_drive.ogg"
ffmpeg $F -f lavfi -i "$(src '0.4*sin(2*PI*330*t)*(0.6+0.4*sin(2*PI*0.5*t))' 33)" -c:a libopus -b:a 96k \
  -metadata title="Opus Wave" -metadata artist="Test Artist" -metadata album="Night" -metadata genre="Ambient" "$M/opus_wave.opus"
ffmpeg $F -f lavfi -i "$(src '0.3*sin(2*PI*523*t)+0.3*sin(2*PI*659*t)+0.2*sin(2*PI*784*t)' 50)" -c:a aac -b:a 160k \
  -metadata title="Morning Light" -metadata artist="Sevara Test" -metadata album="Tong" -metadata genre="Pop" "$M/morning_light.m4a"
ffmpeg $F -f lavfi -i "$(src '0.4*sin(2*PI*392*t)' 31)" -c:a pcm_s16le \
  -metadata title="Plain Wave" -metadata artist="Sevara Test" -metadata album="Tong" "$M/plain_wave.wav"
# 2 soniyalik "bildirishnoma" — minimal davomiylik filtri tufayli kutubxonada KO'RINMASLIGI kerak
ffmpeg $F -f lavfi -i "$(src '0.5*sin(2*PI*1500*t)' 2)" -c:a libmp3lame -b:a 128k -metadata title="Notification Ping" "$M/notification_ping.mp3"
# Dublikat: bir xil fayl Download'da — kutubxonada bitta ko'rinishi kerak
cp "$M/aurora_test_tone.mp3" "$OUT/Download/aurora_test_tone.mp3"
echo "fixtures OK"
