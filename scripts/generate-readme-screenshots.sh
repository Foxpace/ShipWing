#!/usr/bin/env bash

set -euo pipefail

repository_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
android_sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
adb_command="$android_sdk/platform-tools/adb"
emulator_command="$android_sdk/emulator/emulator"
avd_name="${SHIPWING_AVD:-Medium_Phone_API_36}"
test_class="com.tomasrepcik.shipwing.testing.ReadmeScreenshotTest"
output_directory="$repository_root/artwork/screenshots"
started_emulator=false

if [[ ! -x "$adb_command" ]]; then
    echo "Android adb was not found at $adb_command" >&2
    exit 1
fi

device_serial="${ANDROID_SERIAL:-}"
if [[ -z "$device_serial" ]]; then
    device_serial="$($adb_command devices | awk 'NR > 1 && $2 == "device" { print $1; exit }')"
fi

if [[ -z "$device_serial" ]]; then
    echo "Starting $avd_name for README screenshots..."
    "$emulator_command" -avd "$avd_name" -no-window -no-audio -no-boot-anim -no-snapshot-save \
        -gpu swiftshader_indirect >"${TMPDIR:-/tmp}/shipwing-readme-emulator.log" 2>&1 &
    emulator_pid=$!
    started_emulator=true
    trap 'if [[ "$started_emulator" == true ]]; then kill "$emulator_pid" 2>/dev/null || true; fi' EXIT
    $adb_command wait-for-device
    device_serial="$($adb_command devices | awk 'NR > 1 && $2 == "device" { print $1; exit }')"
    for _ in $(seq 1 120); do
        if [[ "$($adb_command -s "$device_serial" shell getprop sys.boot_completed | tr -d '\r')" == "1" ]]; then
            break
        fi
        sleep 1
    done
fi

export ANDROID_SERIAL="$device_serial"
mkdir -p "$output_directory"

capture_start="/data/local/tmp/shipwing-readme-start"
"$adb_command" -s "$device_serial" shell touch "$capture_start"

"$repository_root/gradlew" :app:connectedDebugAndroidTest \
    -Pandroid.testInstrumentationRunnerArguments.class="$test_class"

for screenshot in applications-light.png build-light.png settings-dark.png; do
    screenshot_stem="${screenshot%.png}"
    device_screenshot="$($adb_command -s "$device_serial" shell \
        "find /sdcard/Pictures/ShipWing -type f -newer '$capture_start' -name '${screenshot_stem}*.png' -size +0c -print" \
        | tr -d '\r')"
    if [[ -z "$device_screenshot" || "$device_screenshot" == *$'\n'* ]]; then
        echo "Expected one fresh, non-empty screenshot: $screenshot" >&2
        exit 1
    fi
    temporary_screenshot="$(mktemp "${TMPDIR:-/tmp}/shipwing-screenshot.XXXXXX")"
    "$adb_command" -s "$device_serial" pull "$device_screenshot" \
        "$temporary_screenshot" >/dev/null
    if [[ ! -s "$temporary_screenshot" ]]; then
        echo "Generated screenshot is empty: $screenshot" >&2
        exit 1
    fi
    mv "$temporary_screenshot" "$output_directory/$screenshot"
    echo "Wrote artwork/screenshots/$screenshot"
done

if [[ "$started_emulator" == true ]]; then
    "$adb_command" -s "$device_serial" emu kill >/dev/null 2>&1 || true
    started_emulator=false
fi
