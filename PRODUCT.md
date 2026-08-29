# ShipWing Product Specification

## Vision

ShipWing is a local-only, open-source Android application for QA teams and other employees. It connects to Google Play accounts, discovers accessible applications and testing releases, and installs a selected build on the current device.

ShipWing is read-only toward Google Play Console. It never uploads APKs, changes tracks, manages testers, or publishes releases.

## Target users

- QA engineers testing multiple applications and versions
- Developers, designers, product managers, and other authorized employees
- Users with access through a Google Play Console account or service account

## Supported platform

- Android 10 (API 29) and newer
- Phones and tablets
- English and Slovak UI, selected from the device or per-app language setting, with English as the fallback
- No ShipWing-operated backend
- All credentials, metadata, settings, downloads, and history remain on the device
- Keep the system splash screen visible until secure local storage and startup settings are ready; do not show an intermediate in-app loading screen.
- ShipWing does not preserve local data across database schema changes during active development. An update may clear accounts, credentials, metadata, downloads, settings, and history; the user then reconnects and downloads builds again.

## Core user journey

```text
Add account -> discover apps -> select app -> select track/build
    -> download compatible APK set -> verify -> install
```

Users can install a new app, update it, reinstall the current version, or downgrade to an older available version.

## Accounts and authentication

ShipWing supports multiple independent account profiles.

An account identity is unique by account type and email address. Authorizing or
importing the same account again reconnects and updates the existing profile
without creating a duplicate, while preserving its local data.

### Google account

- Authenticate interactively using Google OAuth.
- Request the Android Publisher and Play Developer Reporting scopes.
- The official build uses the ShipWing project's shared Google Cloud OAuth configuration.
- Forks and differently signed builds provide their own OAuth configuration.

Required scopes:

```text
https://www.googleapis.com/auth/androidpublisher
https://www.googleapis.com/auth/playdeveloperreporting
```

### Service account

- Import credentials using a JSON file picker or direct JSON paste.
- Validate the credential structure before saving it.
- Show the service-account email as the default account label.

### Local security

- Encrypt the Room database with SQLCipher as defined in `architecture.md`.
- Protect the SQLCipher passphrase with an Android Keystore key.
- Encrypt stored credentials and tokens with a Keystore-backed key before database persistence.
- Never log credentials or include them in diagnostics.
- Support an optional global biometric privacy lock with device PIN/password fallback.
- Require successful biometric or device-credential verification before enabling or disabling the privacy lock.
- Lock after ShipWing has remained in the background for 10 minutes.
- Hide sensitive UI from the recent-apps preview while locked.
- The privacy lock must not prevent background metadata refresh.

### Account lifecycle

Users can:

- view, but not edit, the account email address;
- remove an account and all of its credentials, metadata, favorites, downloads, settings, and history;
- erase all ShipWing data from Settings.

Removing a Google account first revokes ShipWing's Google authorization. Removing a service account deletes its local
credential but cannot revoke the key in Google Cloud.

## Application discovery

- Discover all applications accessible to each account using the Play Developer Reporting API.
- Allow manual package-name entry when discovery is unavailable or incomplete.
- Treat `(accountId, packageName)` as the application identity.
- Show the same package separately when multiple accounts expose it.
- Display the installed version and latest known release information.

The default application list is alphabetical across all accounts. Every row shows its account label.

Users can:

- search by application name or package name;
- mark applications as favorites;
- filter by account, favorite, installed state, or new-build availability;
- sort or group by name, package name, account, installed state, update availability, or recently updated.

## Tracks and releases

Show releases from:

- internal testing;
- closed testing, including custom tracks;
- open testing;
- production.

Production releases are installable, not comparison-only.

For every returned build, display:

- application and account;
- track;
- release name;
- version code;
- lifecycle status;
- installed/downloaded state;
- compatibility state;
- release notes.

Release notes use the device locale, then English, then the first available locale. The UI always contains a release-notes section. If Google supplies no notes, show `No release notes provided`; never generate or invent notes.

Google may return only active or non-obsolete releases. ShipWing therefore provides manual version-code lookup and retains previously discovered metadata locally. A lookup that Google can no longer serve returns a clear unavailable result.

## Build states

A build can be:

- `Available`
- `Downloading`
- `Downloaded`
- `Installed`
- `Update`
- `Reinstall`
- `Downgrade`
- `Incompatible`
- `Unavailable`
- `Failed`

Incompatible and unavailable builds remain visible with an explanation whenever it can be determined, including:

- unsupported Android version;
- unsupported ABI or screen density;
- missing required APK split;
- unsupported dynamic feature or asset delivery;
- signing certificate mismatch;
- APK file no longer available from Google.

## Downloads

- Download only after an explicit user action.
- Never pre-download APK files during background refresh.
- Allow up to three concurrent downloads.
- Keep APKs encrypted in app-private storage; do not provide export or sharing.
- Retain a download for 14 days after its most recent successful use.
- Delete expired files using periodic cleanup.
- Allow manual deletion and show storage usage.
- Delete downloads associated with an account when that account is removed.

### Network policy

- Metadata refresh may use Wi-Fi or mobile data.
- Settings provides a switch to allow or block metadata refresh on mobile data; it is enabled by default.
- APK downloads are Wi-Fi-first.
- On mobile data, show the known download size and require `Download once` or `Cancel` confirmation.
- A one-time cellular approval applies only to the selected download.

## APK compatibility and verification

ShipWing supports:

- directly uploaded APK releases;
- APKs generated by Google Play from an Android App Bundle;
- compatible split-APK sets installed in one PackageInstaller session.

The MVP excludes applications that require dynamic-feature delivery or Play Asset Delivery.

Before installation, verify:

- requested and downloaded package names match;
- version codes match;
- every required split is present;
- the APK set matches the device SDK, ABI, and density;
- signing certificates are internally consistent;
- signing is compatible with the currently installed application when updating or reinstalling.

Verification failure must stop installation and produce a diagnostic `AppError`.

## Installation

Only one Android installation can be active at a time. Additional ready builds wait in an installation queue.

### New installation and update

- Request Android's user-confirmed package installation.
- Never attempt silent installation.

### Reinstall

- Permit reinstalling the currently installed version when Android and signing constraints allow it.

### Downgrade

Installing a lower version requires uninstalling the current app first. Show a destructive confirmation dialog:

> Installing this older build requires uninstalling the current app. All locally stored app data may be deleted. ShipWing cannot undo this action.

After confirmation:

1. request uninstall;
2. wait for confirmed package removal;
3. request installation of the selected build.

Cancellation or failed uninstall must stop the flow. ShipWing must not attempt to downgrade or uninstall its own package because it could not complete the operation after removal.

## Metadata refresh

- Refresh metadata on app launch.
- Support pull-to-refresh.
- Schedule inexact background refresh every six hours using WorkManager.
- Background work updates metadata only.
- Preserve cached data when offline and show its last refresh time.
- Establish a baseline on first refresh without producing new-build notifications.

## Appearance

- Let users choose `System`, `Light`, or `Dark` appearance in Settings.
- Apply appearance changes immediately and preserve the selection across restarts.

## Notifications

- Request Android notification permission only when the user explicitly enables a notification rule; account setup must not request it.
- Notify only for version codes first discovered after the initial baseline.
- Let the user select which tracks produce notifications.
- Initially enable notifications for testing tracks and disable production notifications.
- Each track has an explicit enabled or disabled notification status.
- Each application either inherits the global track statuses or uses its own custom statuses.
- Support global settings and per-application overrides.
- Do not repeat a notification for the same `(account, package, track, versionCode)`.
- Include account label, application, track, release, and version code.
- Open the referenced build when the notification is tapped.

## Installation history

Keep up to 100 entries for at most 90 days. Record successful, failed, and cancelled attempts.

Each entry contains:

- account and application identity;
- version code, track, and release name;
- timestamp;
- action: install, update, reinstall, or downgrade;
- result: completed, cancelled, or failed;
- diagnostic `AppError` for a failure.

History is local, contains no analytics, and is removed with its account or by a complete reset.

## Screens

1. **Account onboarding** — choose Google OAuth or service-account import/paste.
2. **Applications** — combined searchable list, favorites, filters, sorting, and grouping.
3. **Application details** — installed version, tracks, releases, and manual version lookup.
4. **Build details** — release notes, compatibility, download state, and install action.
5. **Downloads** — active queue, downloaded APK files, expiry, storage usage, and deletion.
6. **History** — recent installation attempts and safe diagnostics.
7. **Accounts** — email address, provider, account icon, refresh, disconnect, and removal.
8. **Settings** — biometric lock, notification rules, data usage, storage, and erase all data.

## Diagnostics

- Use the unified `AppResult` and `AppError` contract defined in `architecture.md`.
- Provide actionable messages to users and keep technical diagnostics separate.
- Redact credentials, tokens, personal data, and response bodies.
- Preserve safe operation, package, version, HTTP status, and underlying cause information where useful.

## MVP exclusions

- Uploading or publishing releases
- Editing tracks or tester lists
- Managing Play Console permissions
- Silent installation
- Preserving target-app data during downgrade
- Dynamic-feature modules and Play Asset Delivery
- APK export or sharing
- Cross-device refresh
- ShipWing accounts, cloud storage, analytics, or backend services

## Acceptance criteria

The MVP is complete when a user can:

- add Google and service-account profiles and remove them with their local data;
- discover accessible apps and distinguish accounts using labels;
- browse testing and production releases with release notes;
- manually look up a known version code;
- understand why a build is incompatible or unavailable;
- download a compatible standalone or split APK set under the network policy;
- install, update, reinstall, and confirm a destructive downgrade;
- receive configurable notifications for newly discovered builds;
- use favorites, sorting, grouping, downloads, and local history;
- protect the UI with the optional biometric/device-credential lock;
- reset all local ShipWing data;
- complete these workflows without ShipWing modifying Play Console state or using a backend.

## Google API references

- [Google Play Developer API authorization](https://developers.google.com/android-publisher/authorization)
- [Search accessible applications](https://developers.google.com/play/developer/reporting/reference/rest/v1alpha1/apps/search)
- [Fetch tracks and serving releases](https://developers.google.com/play/developer/reporting/reference/rest/v1beta1/apps/fetchReleaseFilterOptions)
- [List non-obsolete track releases](https://developers.google.com/android-publisher/api-ref/rest/v3/applications.tracks.releases/list)
- [List generated APKs](https://developers.google.com/android-publisher/api-ref/rest/v3/generatedapks/list)
