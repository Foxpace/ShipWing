<p align="center">
  <img src="artwork/shipwing-app-icon.svg" width="132" alt="ShipWing logo">
</p>

<h1 align="center">ShipWing</h1>

<p align="center">
  Google Play test builds, delivered to the Android device that needs them.
</p>

<p align="center">
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&amp;logoColor=white">
  <img alt="Kotlin 2.4.10" src="https://img.shields.io/badge/Kotlin-2.4.10-7F52FF?logo=kotlin&amp;logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&amp;logoColor=white">
</p>

## See it in use

<table>
  <tr>
    <td width="33%"><img src="artwork/screenshots/applications-light.png" alt="ShipWing store apps in light mode"></td>
    <td width="33%"><img src="artwork/screenshots/build-light.png" alt="ShipWing build details in light mode"></td>
    <td width="33%"><img src="artwork/screenshots/settings-dark.png" alt="ShipWing settings in dark mode"></td>
  </tr>
  <tr>
    <td align="center"><sub>Browse every accessible app across connected accounts.</sub></td>
    <td align="center"><sub>Check compatibility, release notes, and install options.</sub></td>
    <td align="center"><sub>Control privacy, notifications, network use, and storage.</sub></td>
  </tr>
</table>

## The idea

QA work should not require moving between Play Console, browser downloads, and device settings just to test another release. ShipWing turns that into one local flow:

```text
Add account -> find app -> choose build -> download -> verify -> install
```

Connect an authorized Google or service account, browse the builds it can access, and install a compatible build on the current device. ShipWing is read-only toward Google Play. It cannot upload APKs, edit tracks, manage testers, or publish releases.

There is no ShipWing backend. Credentials, metadata, encrypted APKs, settings, and installation history stay on the device.

## What it does

- Connects multiple Google and service accounts
- Discovers internal, closed, open, custom, and production tracks
- Searches, filters, sorts, groups, and favorites applications across accounts
- Looks up a package or known version code when discovery is incomplete
- Downloads standalone APKs and compatible split APK sets
- Verifies package identity, version, splits, device compatibility, digests, and signing certificates
- Installs, updates, reinstalls, and performs user-confirmed downgrades
- Reports incompatible or unavailable builds instead of hiding them
- Sends configurable new-build notifications by track and application
- Protects the UI with an optional biometric or device-credential lock
- Supports system, light, and dark appearance in English and Slovak

## Local data policy

Downloads are encrypted in app-private storage, and Android confirms every install or uninstall. Stored credentials are encrypted before they enter the SQLCipher database.

> [!IMPORTANT]
> ShipWing currently favors a clean schema over upgrade compatibility. A database schema change may clear all local app data, including connected accounts, downloads, settings, and history. Reconnect the account and download the required builds again after such an update.

Dynamic-feature delivery and Play Asset Delivery are outside the supported install path. Google may also stop serving obsolete APKs, so an old build can remain in history after its APK is no longer available.

The complete behavior and security model live in [PRODUCT.md](PRODUCT.md).

## Build it

You need JDK 17 or newer and an Android SDK with API 37 installed. ShipWing supports Android 10 and newer.

```bash
git clone https://github.com/Foxpace/ShipWing.git
cd ShipWing
./gradlew :app:assembleDebug
```

Install the debug build on a connected device:

```bash
./gradlew :app:installDebug
```

Interactive Google authorization in a fork requires OAuth configuration for that fork's package name and signing certificate. Service-account import remains available through a JSON file.

Run the local checks before opening a pull request:

```bash
./gradlew check
```

Device-level tests need a connected device or emulator:

```bash
./gradlew connectedDebugAndroidTest
```

## Refresh the README screenshots

The three screenshots above use fixed fixture data rendered through the production Compose screens.

```bash
./scripts/generate-readme-screenshots.sh
```

The script uses a connected Android device or starts the `Medium_Phone_API_36` emulator without a window. Set `SHIPWING_AVD` to select another installed emulator.

## How it is built

Every screen has a root, immutable UI state, typed user actions, a ViewModel, and Compose content. Compose renders state and sends actions to the ViewModel. The ViewModel owns screen orchestration and delegates multi-step intentions to focused use cases. Root screens handle navigation and Android UI effects.

Koin constructs repositories, ViewModels, use cases, clocks, dispatchers, the application-owned coroutine scope, and Android adapters. Retrofit talks to Google APIs. Room and SQLCipher own local data. Encrypted files hold complete APK sets, while transient download and installation work stays in memory instead of being persisted as a queue.

## Project map

| Path | Purpose |
| --- | --- |
| `app/src/main/java/.../core` | Shared models, security, database, diagnostics, and design system |
| `app/src/main/java/.../feature` | Screen roots, state, ViewModels, use cases, and feature data sources |
| `app/src/test` | JVM behavior and state tests using hand-written fakes |
| `app/src/androidTest` | Device-level database, security, and Compose tests |
| `artwork` | Launcher icon source and generated README screenshots |
| `scripts` | Reproducible project tooling |

ShipWing is built with Kotlin, Jetpack Compose, Material 3, Navigation Compose, Room, SQLCipher, Retrofit, WorkManager, Koin, coroutines, and Detekt. [architecture.md](architecture.md) documents the dependency rules and ownership boundaries.
