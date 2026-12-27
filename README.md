<!--suppress HtmlDeprecatedAttribute -->
<div align="center">
  <img src="artwork/shipwing-app-icon.svg" width="132" alt="ShipWing app icon">
  <h1>ShipWing</h1>
  <p>Google Play test builds, delivered to the Android device that needs them.</p>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&amp;logoColor=white">
  <img alt="Kotlin 2.5.0" src="https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&amp;logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&amp;logoColor=white">
</div>

## See it in use

| Apps                                                | App details                                         | Settings                                           |
| --------------------------------------------------- | --------------------------------------------------- | -------------------------------------------------- |
| ![Apps](artwork/screenshots/applications-light.png) | ![App details](artwork/screenshots/build-light.png) | ![Settings](artwork/screenshots/settings-dark.png) |
| Find every app your accounts can access.            | Check a build before it reaches the installer.      | Control privacy, appearance, and storage.          |

## The idea

Testing another Play build should not mean bouncing through Play Console, browser downloads, and device settings.

```text
Add account -> find app -> choose build -> download -> verify -> install
```

ShipWing puts that flow on the target device. It reads Google Play data but cannot upload APKs, edit tracks, manage testers, or publish releases. There is no ShipWing backend.

## What it does

- Connects multiple Google and service accounts
- Finds internal, closed, open, custom, and production tracks
- Searches apps in a list grouped by account
- Downloads standalone APKs and compatible split APK sets
- Verifies the package, version, splits, device targeting, digests, and signing certificate
- Installs updates, reinstalls, and user-confirmed downgrades
- Reports builds that are incompatible or no longer available
- Notifies about new builds on each installed app's selected track
- Locks the UI with biometrics or the device credential

ShipWing stores credentials, cached metadata, encrypted APKs, settings, and installation history on the device. It sends authorized requests to Google for account access, build information, and downloads. Android confirms every install or uninstall.

## When an account shows no apps

Play Store testing invitations and Play Console permissions are separate. Ask a Play Console admin to open **Users and permissions**, add your Google or service account email, or select the existing user. Under **App permissions**, choose the app and grant **View app information (read-only)**. Save the change or send the invitation. Accept any invitation with the same account, then refresh ShipWing. [Google’s permission guide](https://support.google.com/googleplay/android-developer/answer/9844686?hl=en) covers both app and account access.

## How it is built

ShipWing uses MVVM with a unidirectional MVI screen contract. Compose screens render immutable state and send typed actions to a ViewModel. Routes handle navigation and Android callbacks. ViewModels delegate multistep work to use cases and call repositories directly for simple reads and writes.

Koin supplies repositories and Android adapters. Retrofit talks to Google APIs. Room and SQLCipher store local data, while WorkManager checks for new builds.

| Path                                          | Purpose                                                                 |
| --------------------------------------------- | ----------------------------------------------------------------------- |
| `app/src/main/java/.../accounts`              | Account connection, authorization, and removal                          |
| `app/src/main/java/.../storeapps`             | App overview, details, metadata refresh, and installation workflow      |
| `app/src/main/java/.../downloads`             | APK transfer, verification, encrypted storage, and Android installation |
| `app/src/main/java/.../settings`              | Settings and privacy lock                                               |
| `app/src/main/java/.../diagnostics`           | Local error recording and diagnostic screens                            |
| `app/src/main/java/.../notifications`         | New-build notification rules and delivery                               |
| `app/src/main/java/.../history`               | Installation-attempt recording                                          |
| `app/src/main/java/.../platform`              | Shared security, database, network, and UI contracts                    |
| `app/src/main/java/.../app`                   | Startup, navigation, and dependency injection                           |
| [JVM tests](app/src/test/README.md)           | JVM behavior and state tests                                            |
| [Device tests](app/src/androidTest/README.md) | Device-level database, security, and UI tests                           |

[architecture.md](architecture.md) documents the dependency rules. [PRODUCT.md](PRODUCT.md) defines the behavior and security model.

## Build it

ShipWing supports Android 10 and newer. Install Android SDK Platform 37.1 and JDK 25 to match CI. Use the included [Gradle wrapper](gradle/wrapper/gradle-wrapper.properties) for builds and tests.

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Interactive Google sign-in in a fork needs OAuth configuration for that fork's package name and signing certificate. Service-account import works from a JSON file.

## Distribute ShipWing through Google Play

Every push to `master` runs [Release ShipWing](.github/workflows/release.yml), including documentation changes. Gradle builds the APK and AAB. The workflow signs and verifies both files, publishes them on GitHub, then uploads the AAB as an **internal testing draft**. Fastlane also updates the English and Slovak main store listings. The Android app keeps read-only Play access.

See the [Google Play submission pack](store/google_play/README.md) for the listing, graphics, regeneration commands and outstanding declarations. Settings opens the [ShipWing privacy policy](https://tomasrepcik.dev/shipwing/privacy-policy).

Set the GitHub Actions secret `GOOGLE_PLAY_SERVICE_ACCOUNT_BASE64` to the base64-encoded JSON key of a service account with release and store listing access to `com.tomasrepcik.shipwing`. The AAB must be signed with the upload key registered in Play Console.

Release versions use the commit's UTC date and hour followed by the GitHub Actions run number. A retry reuses the same version. A new run gets a new version even for the same commit.

The [Fastlane lane](fastlane/Fastfile) decodes the key in memory. Only push releases publish to Play. If delivery fails, rerun the failed job to reuse the signed bundle.
