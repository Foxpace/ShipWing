# Device tests

From the repository root, select a disposable, unlocked English-language emulator with the Android SDK tools on your path.

~~~sh
export ANDROID_SERIAL=emulator-5554
./gradlew :app:connectedDebugAndroidTest
~~~

The [runner](java/com/tomasrepcik/shipwing/testing/ShipWingTestRunner.kt) uses in-memory Room, a test clock and fake Play responses. It skips production startup and scheduled refresh. The suite can install and remove the bundled fixture, grant install-source access and write screenshots. Reset the emulator after the run. Permission denial requires a separate process because revoking access stops the app. Live tests require explicit selection.

For screenshots only, run `./scripts/generate-readme-screenshots.sh` with the emulator selected.

## Read-only Play build history

With the debug app and test APK installed and a connected account, run the opt-in history test for one cached app. It checks Play reports and up to five earlier build numbers, printing counts only. It skips startup refresh, downloads and installation. Add `-e accountLabel 'QA'` if several profiles contain the package.

~~~sh
adb -s "$ANDROID_SERIAL" shell am instrument -w \
  -e class com.tomasrepcik.shipwing.testing.LiveBuildHistoryTest \
  -e liveBuildHistory true -e targetPackage com.example.app \
  com.tomasrepcik.shipwing.test/com.tomasrepcik.shipwing.testing.ShipWingTestRunner
~~~

## Installation scenarios

The optional scripts update ShipWing and its test APK in place, select the emulator with `ANDROID_SERIAL` and restore the original install-source access on exit.

### Repeatable fixture tests

```bash
./scripts/test-install-flows.sh
```

These scenarios use the two [signed test APKs](fixtures/README.md), in-memory Room and fake Play responses. They exercise new installation, cached reinstall while offline, update, cancellation and retry, confirmed downgrade, install-source denial, and recovery after a network error. Only the disposable fixture is uninstalled. The script runs permission denial in its own process before the other scenarios. It also checks account setup and diagnostics navigation.

### Live Play installation

Connect a profile in ShipWing first. The account needs [Play Console access](https://support.google.com/googleplay/android-developer/answer/9844686?hl=en) to the target app. Create `~/.config/shipwing/e2e.properties` outside the checkout with your local values. Use plain text without surrounding quotes. Keep credentials out of this file.

```properties
package=com.example.app
account=QA team
launchText=Welcome
```

Only `package` is required. Set `account` to the exact ShipWing label if more than one profile has the app. A launch check requires an exact visible text or accessibility description. The test verifies it stays in the target package for two seconds and fails on a Google Play redirect. Without a launch label the check ends after verifying the installed version in Android and ShipWing.

```bash
./scripts/test-play-install.sh
SHIPWING_SCENARIO=cached ./scripts/test-play-install.sh
SHIPWING_ACCOUNT_LABEL="QA team" SHIPWING_LAUNCH_TEXT="Home" ./scripts/test-play-install.sh com.example.other
```

A positional package or `SHIPWING_PACKAGE` overrides the file. Changing the package clears the file's account and launch label for that run. Use `SHIPWING_E2E_CONFIG` to select another local file.

| `SHIPWING_SCENARIO` | Required starting state and expected result |
| --- | --- |
| `auto` (default) | Install, update or reinstall the latest build on the selected lane. |
| `fresh` | The target must be absent with no cached copy of the selected build. |
| `cached` | The latest build must be installed and saved. Check that the download ID stays the same. |
| `update` | An older build must be installed. Verify the new version. |
| `cancel` | Cancel Android confirmation and verify the installed version stays unchanged. |
| `permission-denied` | Return from Android Settings without granting access. Verify the version and download stay unchanged. |

Live tests decline the optional notification prompt, refuse downgrades and leave the target installed after successful installation. They never uninstall the configured app to prepare a test. Use the fixture suite for destructive downgrade and simulated network failures.

Internal testing builds prefer the [Play-signed APKs without automatic protection](https://developers.google.com/android-publisher/api-ref/rest/v3/generatedapks/list#GeneratedApksPerSigningKey). ShipWing uses the standard APKs if Play has no compatible alternative or the build belongs to another track. The [Google Play installer check](https://support.google.com/googleplay/android-developer/answer/15621622?hl=en) can redirect standard builds to Play on launch. App-specific integrity checks can also affect launch.
