#!/usr/bin/env bash
# Records the baseline profile again: starts an emulator without a window, runs :baselineprofile on it
# alone, shuts the emulator down and shows what changed. Commit the two files it changes.
#
# Recording needs the JIT on, so it uses an emulator: a phone that compiles every app ahead of time
# records nothing. The emulator runs read-only, so the AVD's own data and snapshots stay as they were.
# Recording runs as st.misa.menzomat.profile and never touches a real app or its stored card.
#
# Usage: tools/record-baseline-profile.sh <avd>
#   tools/record-baseline-profile.sh Pixel_9_API_36
# Without an AVD it lists them. Needs the Android SDK from local.properties or ANDROID_HOME, and JDK 17
# for Gradle (JAVA_HOME). An emulator next to Gradle needs about 6 GB of free memory: close Android Studio
# and the browser. The emulator's temporary files take about 4 GB of disk space under build/ meanwhile.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
port=5580
serial="emulator-$port"
profiles=androidApp/src/main/generated/baselineProfiles

# Same order as Gradle: local.properties first, then ANDROID_HOME.
sdk=""
if [[ -f "$root/local.properties" ]]; then
  sdk="$(sed -n 's/^sdk\.dir=//p' "$root/local.properties")"
fi
sdk="${sdk:-${ANDROID_HOME:-}}"
emulator="$sdk/emulator/emulator"
adb="$sdk/platform-tools/adb"
if [[ ! -x "$emulator" || ! -x "$adb" ]]; then
  echo "No emulator or adb under the Android SDK ('$sdk'); set sdk.dir in local.properties or ANDROID_HOME." >&2
  exit 1
fi

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 <avd>  (API 28 or later)" >&2
  echo "AVDs on this machine:" >&2
  "$emulator" -list-avds >&2
  exit 2
fi
avd="$1"

if "$adb" devices | grep -q "^$serial"; then
  echo "$serial is already running; stop it first ($adb -s $serial emu kill)." >&2
  exit 1
fi

# Built before the emulator starts, and by a Gradle that exits afterwards, so that the compilers and the
# emulator never need their memory at the same time.
echo "Building…"
cd "$root"
./gradlew :androidApp:assembleNonMinifiedRelease :baselineprofile:assembleNonMinifiedRelease \
  --no-daemon --no-parallel --max-workers=2

# A read-only emulator writes its disk changes (about 3 GB) to temporary files. /tmp is often kept in
# memory, where they once filled it up, so they go to the disk.
mkdir -p "$root/build"
emulator_tmp="$(mktemp -d "$root/build/baseline-emulator.XXXXXX")"
trap 'rm -rf "$emulator_tmp"' EXIT

echo "Starting $avd as $serial…"
ANDROID_TMP="$emulator_tmp" "$emulator" -avd "$avd" -port "$port" -read-only -no-snapshot -no-window -no-audio -no-boot-anim \
  >"${TMPDIR:-/tmp}/record-baseline-profile-emulator.log" 2>&1 &
emulator_pid=$!
stop_emulator() {
  "$adb" -s "$serial" emu kill >/dev/null 2>&1 || kill "$emulator_pid" 2>/dev/null || true
  wait "$emulator_pid" 2>/dev/null || true
  rm -rf "$emulator_tmp"
}
trap stop_emulator EXIT

"$adb" -s "$serial" wait-for-device
for _ in $(seq 1 60); do
  if [[ "$("$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then
    break
  fi
  if ! kill -0 "$emulator_pid" 2>/dev/null; then
    echo "The emulator stopped while starting (too little disk space?):" >&2
    tail -n 5 "${TMPDIR:-/tmp}/record-baseline-profile-emulator.log" >&2
    exit 1
  fi
  sleep 5
done
if [[ "$("$adb" -s "$serial" shell getprop sys.boot_completed | tr -d '\r')" != 1 ]]; then
  echo "$avd did not finish starting in 5 minutes." >&2
  exit 1
fi
if [[ "$("$adb" -s "$serial" shell getprop dalvik.vm.usejit | tr -d '\r')" == false ]]; then
  echo "$avd has the JIT off, so it would record an empty profile; use another AVD." >&2
  exit 1
fi
"$adb" -s "$serial" shell input keyevent KEYCODE_WAKEUP
"$adb" -s "$serial" shell wm dismiss-keyguard

echo "Recording…"
# One build at a time and few workers: Gradle shares the memory with the emulator.
ANDROID_SERIAL="$serial" ./gradlew :androidApp:generateBaselineProfile --no-parallel --max-workers=2

echo
git -c color.ui=always diff --stat -- "$profiles"
echo "Commit $profiles if it changed."
