<p align="center">
  <img src="artwork/shipwing-app-icon.svg" width="132" alt="ShipWing app icon">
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
    <td width="33%"><img src="artwork/screenshots/applications-light.png" alt="ShipWing applications"></td>
    <td width="33%"><img src="artwork/screenshots/build-light.png" alt="ShipWing build details"></td>
    <td width="33%"><img src="artwork/screenshots/settings-dark.png" alt="ShipWing settings"></td>
  </tr>
  <tr>
    <td align="center"><sub>Find every app your accounts can access.</sub></td>
    <td align="center"><sub>Check a build before it reaches the installer.</sub></td>
    <td align="center"><sub>Control privacy, notifications, and storage.</sub></td>
  </tr>
</table>

## The idea

Testing another Play build should not mean bouncing through Play Console, browser downloads, and device settings.

```text
Add account -> find app -> choose build -> download -> verify -> install
```

ShipWing puts that flow on the target device. It reads Google Play data but cannot upload APKs, edit tracks, manage testers, or publish releases. There is no ShipWing backend.

## What it does

- Connects multiple Google and service accounts
- Finds internal, closed, open, custom, and production tracks
- Searches, filters, groups, and favorites applications across accounts
- Downloads standalone APKs and compatible split APK sets
- Verifies the package, version, splits, device targeting, digests, and signing certificate
- Installs updates, reinstalls, and user-confirmed downgrades
- Reports builds that are incompatible or no longer available
- Sends configurable new-build notifications
- Locks the UI with biometrics or the device credential

Credentials, metadata, encrypted APKs, settings, and installation history stay on the device. Android confirms every install or uninstall.

## How it is built

Each feature has a root, immutable state, typed actions, a ViewModel, and Compose content. ViewModels delegate multi-step work to use cases. Koin supplies repositories and Android adapters. Retrofit talks to Google APIs. Room and SQLCipher store local data, while WorkManager checks for new builds.

| Path | Purpose |
| --- | --- |
| `app/src/main/java/.../core` | Security, database, diagnostics, and design system |
| `app/src/main/java/.../feature` | Screens, state, use cases, and feature data |
| `app/src/test` | JVM behavior and state tests |
| `app/src/androidTest` | Device-level database, security, and UI tests |

[architecture.md](architecture.md) documents the dependency rules. [PRODUCT.md](PRODUCT.md) defines the behavior and security model.

## Build it

You need JDK 17 and an Android SDK with API 37. ShipWing supports Android 10 and newer.

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
./gradlew check
```

Interactive Google sign-in in a fork needs OAuth configuration for that fork's package name and signing certificate. Service-account import works from a JSON file.
