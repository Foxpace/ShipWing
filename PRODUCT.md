# ShipWing

ShipWing helps QA teams and other authorized employees install Google Play builds on the current Android device. It runs on Android 10+ phones and tablets in English and Slovak. ShipWing has no backend, analytics or cross-device sync. Play access is read-only. Never create edits, publish, upload or manage testers and permissions.

## Introduction

- On the first launch after installation or upgrade to this feature, show a four-step introduction after unlocking. Explain Play Console read access, installed app icons, unknown lanes and why installing older builds can erase local app data.
- Let users go back, skip or finish. Remember dismissal on this device until all data is erased. Replay the introduction from the welcome screen or Settings and return to the same screen. Show the Play Console read permission on Add account even if the introduction was skipped.

## Connect an account

- Support multiple Google and service accounts. Reconnecting the same type and email updates the profile and preserves its data. Show the email as read-only.
- Google sign-in requires Android Publisher and Play Developer Reporting consent. Forks and differently signed builds need their own OAuth configuration.
- Accept service-account JSON by paste or file picker. Validate before saving, limit files to 1,048,576 characters, preserve entered text on failure and use the email as the default label.
- With no accounts, offer Add account. With no accessible apps, explain tester access and show how an admin can grant per-app read access in Play Console. Offer refresh and another account.

## Find a build

- Apps is the home screen. Group the searchable list by account, sort apps alphabetically and keep a separate row for each account and package. Show full wrapping names, installed icons from Android, release labels and build numbers. Show package names when they match a search or distinguish same-name apps within an account. Keep the installed version and lane in App details. Offer Clear search for no matches.
- Refresh from Play on startup, after connection for that profile, on pull-to-refresh and about every six hours. Show the last refresh and specific failures while retaining cached apps offline. Allow mobile refresh by default with a switch in Settings.
- Open App details from the row or notification. Keep its header to one line. Show package, account, installed build number, lane, builds and uninstall. Include the installed version name from Android alongside the number when available, even if Play no longer lists that build. Use the exact chosen track per account and package. Default to production, then the lane with the highest known version code.
- Show the latest build on the selected lane first. List earlier builds below it in descending build number order with their normal install actions. Keep builds that Play stops listing on that lane, mark them as such and exclude them from current builds and notifications. Preserve first-seen dates across refreshes. Never present them as publication dates.
- On opening App details, supplement local history with builds seen in the last 90 days of [Play reports](https://developers.google.com/play/developer/reporting/reference/rest/v1beta1/vitals.crashrate/query). Match each number to current and previously recorded Play tracks for the account and package. Show unmatched builds inline. Never use them to select a lane, choose the latest build or send notifications. Reports can omit older builds and cannot establish APK availability. Respect mobile refresh settings and keep cached builds usable if reporting fails.
- Separate widely different numbering ranges, such as phone and Wear OS, using only confirmed current and past builds for this account and package. If an unknown number falls within a factor of 10 of one lane’s range, omit it from lanes whose ranges are at least 100 times higher or lower. Label a single remaining lane as likely based on the number, otherwise keep “Lane unknown”. These estimates affect only the list and the search for earlier builds. Keep exact searches available across lanes and never change build identity or installation policy based on an estimate.
- When a lane has one build and no earlier numbers from reports or lookups, automatically check the previous five numbers for generated APKs. Let users search earlier ranges of up to 50 numbers at a time and cancel. Skip gaps and known numbers. Add confirmed builds directly to the list and never download APK files during search.
- Open the lookup dialog only for an explicit search by build number. Prefer the selected lane and show the result once below the latest build unless it is itself the latest. A lookup or installation never changes an explicit lane. Explain unavailable or incompatible builds and allow saved downloads to be removed.
- Show the release name and number Play supplies. The read-only [reporting API](https://developers.google.com/play/developer/reporting/reference/rest/v1beta1/apps/fetchReleaseFilterOptions) and [release summaries](https://developers.google.com/android-publisher/api-ref/rest/v3/applications.tracks.releases) omit release notes.

## Install and manage builds

- Offer Install, Update, Reinstall or Install older on each build and for the selected lane on the overview. Show progress in the active button, disable conflicting actions and keep errors on the app. Distinguish cancellation and allow retry.
- Download only on request, up to three transfers at once. Prefer Wi-Fi. On mobile data show the known size and ask for one-time approval. Background refresh never downloads APKs.
- Support signed standalone and split APKs. Only internal testing may prefer compatible Play-signed APKs without automatic protection. Otherwise use standard APKs. Exclude dynamic features and Play Asset Delivery.
- Verify package, version, required splits, device compatibility, digests and signing before installation. Keep rejection reasons across refreshes. Retry with fresh files after rejection.
- Serialize Android package changes. Request install-source permission when needed and require Android confirmation. Recheck the installed version before acting. Stop on failure, cancellation or a five-minute timeout.
- Confirm uninstall. Before a downgrade warn that uninstalling first may permanently delete app data. Install only after successful removal. Never uninstall or downgrade ShipWing itself.
- Keep encrypted downloads private and separate by account, package, lane and version. Expire them 14 days after last successful use. Remove download leaves the installed app and metadata intact. No export or sharing.
- Ask for notification permission during install. Refusal leaves installation available. Establish a silent baseline, then notify once per newly discovered newer build of an installed app on its selected lane. Show account, app, lane, release and build. Revisit undelivered updates on the next successful refresh.

## Settings and privacy

- Show a Privacy policy link in Settings. Open the published policy in the device browser.
- Settings opens Accounts and Local diagnostics. Apply System, Light or Dark appearance immediately and persist the choice. Show storage use.
- Require biometrics or the device credential to change the privacy lock. Lock after ten minutes in the background, hide sensitive previews and keep background refresh working.
- Encrypt local storage. Keep Google access tokens in memory only. Remove previously saved tokens on credential read or reconnection. Never log secrets.
- Removing an account revokes Google authorization where applicable, stops operations and deletes its local data. Service-account keys remain valid in Google Cloud. Erase all clears all ShipWing data.
- Keep up to 100 installation attempts for 90 days, including cancellations and failures. History is internal. Keep redacted diagnostics for 30 days, newest first. Errors offer their own technical details and recovery guidance.
- Keep the splash visible until secure storage and settings are ready. Development schema changes can reset local data. Preserve the database on missing passphrase or other storage failure and offer details and Retry.
