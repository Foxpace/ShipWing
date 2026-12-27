#!/usr/bin/env bash
set -euo pipefail

pack="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$pack/../.."
export ANDROID_SERIAL="${ANDROID_SERIAL:?Set ANDROID_SERIAL to a disposable Android 13+ phone emulator}"
[[ "$ANDROID_SERIAL" == emulator-* ]] || { echo "Use a dedicated emulator" >&2; exit 1; }

app=com.tomasrepcik.shipwing
tests="$app.testing.ReadmeScreenshotTest,$app.testing.StoreScreenshotTest"
runner="$app.test/$app.testing.ShipWingTestRunner"
gradle_command=gradle
if [[ -x ./gradlew ]]; then gradle_command=./gradlew; fi
"$gradle_command" :app:installDebug :app:installDebugAndroidTest

for locale in en-US sk; do
    adb shell cmd locale set-app-locales "$app" --user 0 --locales "$locale"
    marker=/data/local/tmp/shipwing-store-start
    adb shell touch "$marker"
    result=$(adb shell am instrument -w -e class "$tests" "$runner")
    echo "$result"
    [[ "$result" == *"OK (4 tests)"* ]] || exit 1

    destination="$pack/source/$locale"
    mkdir -p "$destination"
    for screen in applications-light build-light add-account-light settings-dark; do
        # MediaStore adds a numeric suffix when older captures still exist.
        source=$(adb shell "find /sdcard/Pictures/ShipWing -name '$screen*.png' -newer '$marker' -size +0c" | tr -d '\r')
        [[ -n "$source" && "$source" != *$'\n'* ]] || { echo "Expected one fresh $screen capture" >&2; exit 1; }
        adb pull "$source" "$destination/$screen.png"
    done
done

"$pack/prepare.sh"
