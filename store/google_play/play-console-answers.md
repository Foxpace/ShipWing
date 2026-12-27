# Play Console answers for ShipWing

Draft for review against the final signed bundle and the live questionnaire. The Android package is `com.tomasrepcik.shipwing`. The app targets API 37 and supports API 29 and later. The build workflow and the app use separate Google credentials.

## Store setup

| Field | Draft or publisher decision |
| --- | --- |
| App or game | App |
| Category and tags | Tools. Select only relevant testing or developer-tool tags offered by Console. |
| Main listing | English (United States), `en-US`. Slovak translation, `sk`. Confirm the configured default language. |
| Support and privacy | [public support email], [publisher name], [ShipWing privacy policy](https://tomasrepcik.dev/shipwing/privacy-policy), [privacy contact email] |
| Optional contacts | [website and phone if supplied] |
| Distribution and price | [countries or regions], [public or private distribution], [free or paid] |
| Ads and purchases | No ads, ad SDK, billing flow or in-app purchases found. Verify against the signed bundle. |
| Audience | The intended users are QA teams with Play Console permissions. Confirm [target age groups and children’s access]. |
| Special declarations | No health, financial, news, government, gambling or social features found. Review the current forms. The sample app names in the images describe fixtures. |
| Content rating | [rating contact email], [publisher answers to the IARC questionnaire]. Use the utility app category if available. Review package installation and access to third-party apps. The app has no chat, public posting, games or bundled media. Let the rating authorities assign the rating. |
| Publisher confirmations | [developer verification, distribution rights, export declarations and any regional requirements] |

## App access

Select restricted access. A reviewer needs a network connection, a compatible Android 10+ device and a dedicated account with read access to a test app in Play Console. The test app needs at least one compatible build with generated APKs. An ordinary Play Store test invitation alone will not work. No payment, extra hardware or user content is required for the in-app flow.

Provide [review-only sign-in instructions and credentials] privately in Play Console. Use a reusable test identity that works from any location without an expiring code, personal approval or a second device. Verify Google sign-in using the Play app signing certificate and both required scopes. Provide [test app name, package, track and build number]. Keep the test app isolated from private customer data.

Reviewer instructions in English

1. Open ShipWing. Finish or skip the introduction and select Add account.
2. Choose Continue with Google. Select the provided review account and approve the requested permissions. If using a service account, import the dedicated test JSON using Choose file or paste it into the field and select Import.
3. Refresh Apps. Search for the supplied test app, open it and choose the indicated lane. Compare the installed build with the available builds. Use Find build to search by number.
4. Choose Install or Update. Allow installation from ShipWing if Android requests it and return to the app. Notifications are optional. Confirm the Android installer and check the new version in App details.
5. To test an older build, use a disposable test app. Confirm the data-loss warning and the Android uninstall before installing the older version. Use Settings to review the privacy policy, manage accounts and erase local data.

## Permissions declaration

**REQUEST_INSTALL_PACKAGES** is central to the app. ShipWing retrieves a selected APK or split APK set from Google Play using the connected account. It checks compatibility, integrity and signing, then requests Android installation only after a user action. The user must confirm. Background refresh checks metadata only. The app does not silently install packages or update itself.

Confirm [eligible permitted use and Google Play approval] before distribution. Google lists specific permitted categories. A QA installer does not automatically qualify as enterprise device management. The app has no device-owner or fleet-management features. Explain the actual package transfer and installation flow and why a Play Store invitation cannot select an exact older build. Do not select an unrelated category to obtain permission.

| Permission or capability | Actual use |
| --- | --- |
| `REQUEST_DELETE_PACKAGES` | User-confirmed uninstall, including before a downgrade. The app warns of possible local data loss. |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Google authorization, Play metadata and requested APK transfers. Network state controls background refresh and mobile download prompts. |
| `POST_NOTIFICATIONS` | Optional Android notifications for newer builds of installed apps on the selected track. |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | Optional privacy lock through Android authentication. The app receives the authentication result. |
| Launcher intent queries | Android package visibility for launcher apps. Version, icon and signature checks use known package names. No `QUERY_ALL_PACKAGES`. |
| `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` | WorkManager's merged permissions. The app schedules periodic refresh and cleanup. No foreground worker or explicit foreground service type was found. |
| App-specific receiver permission | AndroidX restricts internal broadcasts. The installation receiver is non-exported. |
| File picker | User selects a service account JSON file through Android. No broad storage permission. |

## Data safety

Internal-only testing is exempt from the Data safety form. Prepare the following for closed, open or production distribution. A lack of a publisher backend does not settle collection or sharing. Review all off-device transfers and third-party SDK behavior.

| Data | Evidence and draft treatment |
| --- | --- |
| Email address, account identifiers | Treat Google authorization and service account identity as collection for app functionality pending SDK review. Google returns the account email. Refresh and revocation use the selected identity. Service account requests include the issuer email in a signed assertion. Account access is necessary for the core flow. |
| Authentication | Google Play services handles authorization. The private key remains local. Signed assertions and access tokens go to Google for authorization. Confirm the applicable data types, required or optional status and retention. Do not assume ephemeral processing at Google. |
| App activity and identifiers | Play requests include package names, build numbers and APK identifiers. They can reflect the user's selection. Review whether these are linked to a person and whether Google Play services sends device IDs or interaction data. |
| Installed apps | Android returns installed versions, icons and signing information locally. The code queries Google using Play package identifiers rather than uploading an installed-app inventory. Verify this distinction in the final build. |
| Files, diagnostics and history | Imported key files, encrypted APKs, local diagnostics and installation attempts remain on the device. Android receives selected APKs for installation. The Play reporting request reads build dimensions and does not upload ShipWing crash logs. |
| Sharing | Confirm [Google processing roles, sharing exceptions and background transfers]. User-initiated access alone does not establish an exception for periodic refresh. No ad or analytics sharing was found in the repository. |
| Transport and deletion | Google endpoints use HTTPS. Verify [all SDK traffic and encryption in transit]. Local profiles can be removed or erased in Settings. ShipWing connects existing identities and provides no account creation flow. Confirm [deletion answer for any data held outside the device]. |

## Release evidence

The local release bundle inspected was version `2026.12.27.15`, code 3. It predates the configurable privacy link. The merged bundle manifest and packaged permissions were checked against [the production manifest](../../app/src/main/AndroidManifest.xml). The packaged dependency metadata includes Play services Auth, WorkManager, SQLCipher, Retrofit and OkHttp. Review the final SDK list against the [version catalog](../../gradle/libs.versions.toml), including the Auth SDK separately from the core Play services libraries.

The release job runs `audit.py` against the new bundle. It checks package identity, backup configuration, merged permissions and selected SDK indicators. Review the final signed bundle, all SDK disclosures, permission behavior and the live forms before submitting.
