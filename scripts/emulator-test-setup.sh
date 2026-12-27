#!/usr/bin/env bash
# Sourced by the two emulator test scripts after changing to the repository root.
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
adb="$sdk/platform-tools/adb"
serial="$("$adb" get-serialno)"
if [[ "$serial" != emulator-* ]]; then
    echo "Select a running Android emulator with ANDROID_SERIAL." >&2
    exit 1
fi
export ANDROID_SERIAL="$serial"

./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
"$adb" install -r app/build/outputs/apk/debug/app-debug.apk
"$adb" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

app=com.tomasrepcik.shipwing
runner="$app.test/$app.testing.ShipWingTestRunner"
mode="$("$adb" shell appops get "$app" REQUEST_INSTALL_PACKAGES)"

if [[ "$mode" == *"REQUEST_INSTALL_PACKAGES: allow"* ]]; then
    original=allow
elif [[ "$mode" == *"default"* ]]; then
    original=default
else
    echo "ShipWing is blocked as an install source. Check Android settings." >&2
    exit 1
fi

current="$original"
set_install_access() {
    if [[ "$1" != "$current" ]]; then
        trap '"$adb" shell appops set "$app" REQUEST_INSTALL_PACKAGES "$original"' EXIT
        "$adb" shell appops set "$app" REQUEST_INSTALL_PACKAGES "$1"
        current="$1"
    fi
}

run_tests() {
    local expected="$1"
    shift
    # ADB can exit successfully even if JUnit failed.
    "$adb" shell am instrument -w "$@" "$runner" |
        awk -v expected="$expected" '{ print } /^OK \(/ && $2 == "(" expected { passed = 1 } END { exit !passed }'
}
