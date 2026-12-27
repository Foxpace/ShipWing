<img src="artwork/shipwing-app-icon.svg" width="132" alt="ShipWing app icon">

# ShipWing

Google Play test builds, delivered to the Android device that needs them.

<p>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&amp;logoColor=white">
  <img alt="Kotlin 2.5.0" src="https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&amp;logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&amp;logoColor=white">
</p>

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

Credentials, metadata, encrypted APKs, settings, and installation history stay on the device. Android confirms every install or uninstall.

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

You need JDK 17 and Android SDK Platform 37.1. ShipWing supports Android 10 and newer. If your checkout has no `gradlew`, run `gradle wrapper` with the [pinned Gradle version](gradle/wrapper/gradle-wrapper.properties) first.

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Interactive Google sign-in in a fork needs OAuth configuration for that fork's package name and signing certificate. Service-account import works from a JSON file.

## GitHub Actions

The [pull request workflow](.github/workflows/tests.yml) runs the JVM suite when a PR opens, reopens, or receives new commits. Device and live Play tests remain opt-in.

Every push to `master`, including a merged PR, starts [Release ShipWing](.github/workflows/release.yml). It builds the commit at the tip of that push, signs and verifies the APK, stores it with the Actions run, and attaches it to a new GitHub release.

The version name uses the UTC time when the job selects a version in `YYYY.mm.dd.H` format. Three releases during the same hour produce tags such as `v2026.12.27.9`, `v2026.12.27.9.2`, and `v2026.12.27.9.3`.

The Android `versionCode` and the build number in the release title both use the release workflow's `GITHUB_RUN_NUMBER`. Failed or skipped runs can leave gaps. Reruns keep the original number and skip publication if the commit already has a release tag.

Before the first release, add these repository secrets under **Settings → Secrets and variables → Actions**. Keep the same signing key for future updates and register its certificate for Google sign-in.

| Secret              | Value                                                |
| ------------------- | ---------------------------------------------------- |
| `KEYSTORE_BASE64`   | Base64-encoded release keystore, without line breaks |
| `KEYSTORE_PASSWORD` | Keystore password                                    |
| `KEY_ALIAS`         | Alias of the signing key                             |
| `KEY_PASSWORD`      | Password for that key                                |

With GitHub CLI authenticated in this checkout, you can set the keystore secret directly from a file outside the repository.

```bash
base64 < /path/to/shipwing.jks | tr -d '\n' | gh secret set KEYSTORE_BASE64
```
