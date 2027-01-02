#!/bin/sh
# Install the signed release on the television and compile it ahead of time.
#
# usage: tools/tv-install.sh [apk]
#   no apk: builds the release from the working tree first
#   apk:    installs that file as it is, e.g. dist/v0.3.14/Mytube-0.3.14.apk
#           (use this when the working tree holds unfinished work)
#
# # Checklist
#
# 1. On the TV: Settings → System → Developer options → Wireless debugging on.
#    The Mac is already paired (the TV lists it as lucnguyen@mytube.local), so
#    no pairing code is needed. Only a TV that has forgotten the Mac needs
#    "Pair device with pairing code"; then run, while that dialog is still
#    open:  adb -P 5038 pair <ip>:<pairing port> <code>
# 2. Run this script. It finds the connect port itself: the port changes
#    every time wireless debugging is turned on, and the TV announces it over
#    mDNS (_adb-tls-connect._tcp). The TV is 10.25.113.114 (TV_HOST to
#    override).
# 3. It ends by printing the installed version and `status=speed`.
# 4. Press the microphone on the real remote: Mytube must open, listening. The
#    script reads the role back, but only the remote proves the button.
#
# # The remote's microphone
#
# The Chromecast sends its remote's microphone button to the television's
# assistant, never to the app in front (measured 2026-12-20). The household
# made Mytube that assistant, so the button opens the search agent listening;
# this script grants the microphone and keeps the role on every install. To
# give the button back to Google:
#   adb -P 5038 shell cmd role add-role-holder android.app.role.ASSISTANT com.google.android.katniss
#
# A Xiaomi TV's remote sends that button as MENU instead, which the TV hands
# to whatever is in front (measured 2026-12-22, Android 11, low-RAM). There
# the script also switches on Mytube's key filter (RemoteMicrophoneKeys, an
# accessibility service), beside any the TV already runs, so the button opens
# the agent from the TV's home too. Being the assistant still matters there:
# with Google's, the TV takes the button for Google Assistant.
#
# # Why its own adb server
#
# The Mac's long-running adb server on 5037 (not started from here) answered
# `adb connect` with "No route to host" while `nc` reached the same port
# (2026-12-19), most likely macOS's Local Network privacy for that process.
# A server of our own on 5038 connects; it is stopped at the end, and the
# one on 5037 is left alone.
#
# # Why the compile
#
# `adb install` leaves the app at `status=verify`: every method interpreted or
# JIT-compiled as it is first run, until the television's nightly maintenance
# compiles it — and every install starts that wait again. The Play Store
# compiles at install from the baseline profile; a sideloaded APK gets nothing.
# Measured on the household's Chromecast, Home's first scroll after a cold
# start: 52% janky frames and a 350ms frame at p99 before, 31% and 89ms once
# compiled; the first Down in the player, 350ms → 57ms. What was reported as
# "slow for a moment, then fine" was the interpreter.
#
# `speed` rather than `speed-profile`: the profile covers the libraries'
# hot paths and none of this app's own code until it has been run, which is
# the slowness being removed.
#
# Installed over the existing app (`-r`), never uninstalled first: the
# household's profile choice and settings live in its data.
set -eu

here=$(cd "$(dirname "$0")/.." && pwd)
. "$here/env.sh" >/dev/null 2>&1 || true

host=${TV_HOST:-10.25.113.114}
export ANDROID_ADB_SERVER_PORT=5038
adb=${ANDROID_HOME:-/Volumes/Data2/dev/android-sdk}/platform-tools/adb

if [ $# -ge 1 ]; then
    apk=$1
    [ -f "$apk" ] || { echo "no such apk: $apk" >&2; exit 1; }
else
    apk=$here/composeApp/build/outputs/apk/release/composeApp-release.apk
    [ -f "$here/keystore.properties" ] || { echo "keystore.properties missing: the release would be unsigned" >&2; exit 1; }
    echo "==> building the release"
    (cd "$here" && ./gradlew :composeApp:assembleRelease -q)
fi

echo "==> finding the TV's adb port over mDNS"
found=$(mktemp)
dns-sd -B _adb-tls-connect._tcp local. >"$found" 2>&1 &
browse=$!
sleep 3
kill "$browse" 2>/dev/null || true; wait "$browse" 2>/dev/null || true
port=""
names=$(sed -n 's/.* Add .*_adb-tls-connect\._tcp\. *//p' "$found" | sort -u)
IFS='
'
for name in $names; do
    dns-sd -L "$name" _adb-tls-connect._tcp local. >"$found" 2>&1 &
    lookup=$!
    sleep 2
    kill "$lookup" 2>/dev/null || true; wait "$lookup" 2>/dev/null || true
    reached=$(sed -n 's/.*can be reached at \(.*\):\([0-9]*\).*/\1 \2/p' "$found" | head -1)
    [ -n "$reached" ] || continue
    ip=$(dscacheutil -q host -a name "${reached% *}" | awk '/^ip_address/ {print $2; exit}')
    # A TV can still announce the port it had before: take one that answers.
    if [ "$ip" = "$host" ] && nc -z -G 2 "$host" "${reached#* }" 2>/dev/null; then port=${reached#* }; break; fi
done
unset IFS
rm -f "$found"
[ -n "$port" ] || { echo "the TV at $host announces no adb port: is wireless debugging on? (checklist step 1)" >&2; exit 1; }
serial=$host:$port

trap '"$adb" kill-server >/dev/null 2>&1 || true' EXIT
echo "==> connecting to $serial (own adb server on 5038)"
"$adb" connect "$serial"
"$adb" -s "$serial" get-state >/dev/null

echo "==> installing $(basename "$apk")"
"$adb" -s "$serial" install -r "$apk"

echo "==> compiling ahead of time (about a minute on a Chromecast)"
"$adb" -s "$serial" shell cmd package compile -m speed -f com.mytube.app
# Opened while that ran, the app runs uncompiled until it is started again:
# 55% of its frames were late (2026-12-27).
# Somebody may have opened it in those minutes, and is watching: leave them be
# (a video was cut short on the Xiaomi, 2027-01-01).
if "$adb" -s "$serial" shell dumpsys activity activities | grep 'ResumedActivity' | grep -q com.mytube.app/; then
  echo "Mytube is on the screen and was not closed: it is fast once it is opened again"
else
  "$adb" -s "$serial" shell am force-stop com.mytube.app
fi

# After the force-stop above, never before it: Android takes the assistant role
# and the key filter from an app that is force-stopped (measured on the Xiaomi,
# 2026-12-28).
echo "==> the remote's microphone: Mytube listens, as the TV's assistant"
"$adb" -s "$serial" shell pm grant com.mytube.app android.permission.RECORD_AUDIO
# The app installs its own updates from here on (Settings, Update), with no
# trip to the TV's "install unknown apps" page.
"$adb" -s "$serial" shell appops set com.mytube.app REQUEST_INSTALL_PACKAGES allow
# Android takes the role away a second after the force-stop, and until then says
# Mytube has it already: given at once, it went back to Google (2027-01-01).
held=""
for _ in 1 2 3; do
  sleep 5
  "$adb" -s "$serial" shell cmd role add-role-holder android.app.role.ASSISTANT com.mytube.app
  sleep 3
  held=$("$adb" -s "$serial" shell dumpsys role | grep -A2 'name=android.app.role.ASSISTANT' | grep com.mytube.app || true)
  [ -z "$held" ] || break
done
[ -n "$held" ] || { echo "Mytube is not the TV's assistant: the remote's microphone will open another" >&2; exit 1; }
if [ "$("$adb" -s "$serial" shell getprop ro.product.manufacturer | tr -d '\r')" = "Xiaomi" ]; then
  keys=com.mytube.app/com.mytube.app.voice.RemoteMicrophoneKeys
  # On, off, on: after a force-stop Android counts the filter as crashed until
  # it sees it switched off, and the force-stop has already taken it from the
  # setting, so there is nothing to switch off until it is written back.
  others=$("$adb" -s "$serial" shell settings get secure enabled_accessibility_services | tr -d '\r' |
    tr ':' '\n' | grep -vxF -e "$keys" -e null | paste -sd: - || true)
  with=$keys${others:+:$others}
  for value in "$with" "${others:-null}" "$with"; do
    "$adb" -s "$serial" shell settings put secure enabled_accessibility_services "$value"
    sleep 1
  done
  "$adb" -s "$serial" shell settings put secure accessibility_enabled 1
  sleep 3
  "$adb" -s "$serial" shell dumpsys accessibility | grep -q 'Service\[label=Mytube' ||
    { echo "the key filter is not running: the remote's microphone will not open Mytube from the TV's home" >&2; exit 1; }
fi

"$adb" -s "$serial" shell dumpsys package com.mytube.app | grep -m2 -E 'versionCode|versionName'
"$adb" -s "$serial" shell dumpsys package dexopt | grep -A2 '\[com.mytube.app\]' | tail -1
