# ShipWing

**Google Play test builds, on the device that actually needs them.**

ShipWing is an open-source Android client for QA teams and anyone who needs to move between Google Play releases without living in Play Console. Connect an authorized Google or service account, find a build, and install it on the current device.

There is no ShipWing backend. Credentials, metadata, APKs, settings, and installation history stay on the device.

<table>
  <tr>
    <th>Applications</th>
    <th>Build details</th>
    <th>Dark appearance</th>
  </tr>
  <tr>
    <td><img src="artwork/screenshots/applications-light.png" alt="Applications in light mode" width="280"></td>
    <td><img src="artwork/screenshots/build-light.png" alt="Build details in light mode" width="280"></td>
    <td><img src="artwork/screenshots/settings-dark.png" alt="Settings in dark mode" width="280"></td>
  </tr>
</table>

## Why ShipWing

Testing several tracks and versions usually means bouncing between Play Console, browser downloads, and device settings. ShipWing turns that into one flow:

```text
Add account -> find app -> choose build -> download -> verify -> install
```

It supports:

- multiple Google and service accounts;
- internal, closed, open, custom, and production tracks;
- search, favorites, account filters, grouping, and manual package lookup;
- new installs, updates, reinstalls, and confirmed downgrades;
- compatible split APK sets generated from Android App Bundles;
- per-track build notifications and per-app overrides;
- light, dark, and system themes;
- English and Slovak UI.

## Built for real devices

ShipWing checks the package name, version code, required splits, Android version, ABI, screen density, and signing certificates before starting an installation. Incompatible builds remain visible with an explanation instead of disappearing from the catalog.

Downloads live in encrypted app-private storage. A biometric privacy lock can protect the UI, and Android still asks for confirmation before every install or uninstall.

## Boundaries

ShipWing is read-only toward Google Play. It does not upload artifacts, change tracks, manage testers, or publish releases.

Dynamic feature delivery and Play Asset Delivery are currently outside the supported install path. Google may also stop serving obsolete artifacts, so an old version can remain in local history after its APK becomes unavailable.

See [PRODUCT.md](PRODUCT.md) for the complete behavior and security model.

## Requirements

- Android 10 or newer
- access to at least one app in Google Play Console
- Android Publisher and Play Developer Reporting permissions
- approval to install packages from ShipWing when Android requests it

## Build it

```shell
git clone https://github.com/Foxpace/ShipWing.git
cd ShipWing
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. Interactive Google authorization in a fork requires OAuth configuration for that fork's package name and signing certificate. Service-account import remains available through a JSON file.

Run the project checks with:

```shell
./gradlew check
```

## Project shape

ShipWing is a single-activity Kotlin app built with Jetpack Compose, MVI-style screen contracts, coroutines and Flow, Retrofit, Room, SQLCipher, WorkManager, and Android's PackageInstaller APIs.

The source is organized by feature. [architecture.md](architecture.md) documents dependency rules, data ownership, security boundaries, and test conventions.

## Refresh the README screenshots

```shell
./scripts/generate-readme-screenshots.sh
```

The script uses a connected Android device or starts the `Medium_Phone_API_36` emulator without a window. Set `SHIPWING_AVD` to use another installed emulator. It renders fixed fixture data through the production Compose screens and replaces the three files in `artwork/screenshots/`.
