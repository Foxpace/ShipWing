# ShipWing on Google Play

This pack covers the main listing for `com.tomasrepcik.shipwing`. The English and Slovak listing files and the PNGs in `assets` are the inputs to Fastlane. Review the [English listing](listing-en-US.md), [Slovak listing](listing-sk.md), [graphics and rights](asset-notes.md), [privacy policy](https://tomasrepcik.dev/shipwing/privacy-policy), [Console answers](play-console-answers.md), and [Google requirements](policy-references.md).

## Regenerate and validate

Run these commands from the repository root. The scripts resolve their own paths.

| Task | Command |
| --- | --- |
| Validate both listings and stage the reviewed PNGs | `python3 store/google_play/metadata.py` |
| Rebuild the PNGs from the committed captures and stage the metadata | `store/google_play/prepare.sh` |
| Capture both languages, then rebuild and validate | `ANDROID_SERIAL=emulator-5580 store/google_play/capture.sh` |
| Check the existing Gradle release outputs | `python3 store/google_play/audit.py` |

Use Python 3, ImageMagick 7 (`magick`) and `resvg` for asset preparation. The CI staging step needs only Python. Keep the character counts in each listing heading accurate. The script checks the exact text in each block, including paragraph breaks. It rejects placeholders and validates the dimensions, PNG color format and size of each named graphic. Staged files go under `build/google-play/metadata`.

For fresh captures, use the project's Android SDK, JDK and Gradle setup, with `adb` on PATH. Start a dedicated Pixel 10 emulator with a 1080 × 2424 display, 420 dpi, standard font size and Android 13 or later. Set `ANDROID_SERIAL` to its actual serial. The script installs debug and test packages, sets the app language to English and then Slovak, and runs four offline fixtures per locale. Inspect both sets before committing new images. Never use a device with real accounts for this task.

## Release automation

The [release workflow](../../.github/workflows/release.yml) builds with the following command using the selected release version and GitHub run number.

```bash
./gradlew --no-daemon :app:assembleRelease :app:bundleRelease \
  -PshipwingVersionName="$VERSION" -PshipwingVersionCode="$GITHUB_RUN_NUMBER"
```

The workflow audits the bundle, signs the outputs and publishes the GitHub release. On a push to `master`, it stages the listing and runs `bundle exec fastlane android internal` with Ruby 4.0, Bundler 4.0.20 and Fastlane 2.243.0. Pull requests also check the listing inputs.

The [Fastlane lane](../../fastlane/Fastfile) uploads the signed AAB as an internal testing draft and updates the **main store listing** for both locales. Listing changes apply at app level. The lane compares image hashes and synchronizes the ordered phone screenshots, replacing any different remote images in those sets. Keep the reviewed local files in sync with Console. The lane skips changelogs. The developer account must already have the app set up and the service account must have release and store listing access.

## Before submission

- Replace all bracketed placeholders in the drafts. Confirm the publisher identity, support and privacy contacts, rights, target age groups, pricing and distribution.
- Enter the [published privacy policy](https://tomasrepcik.dev/shipwing/privacy-policy) in Play Console and verify the link in Settings on the signed build.
- Provide working reviewer access in Play Console and verify it against the Play-signed app. Use a separate, restricted review account. Keep private keys and credentials outside the repository.
- Confirm eligibility for `REQUEST_INSTALL_PACKAGES` and complete the permission declaration. Review all SDK data handling, Data safety, content rating and the other live forms. Verify the final signed bundle and screenshots together.

The declarations are drafts for publisher review. Fastlane sends only the listing fields and graphics alongside the bundle. Entering the policy URL, answering the forms, providing review access and sending a release for review require publisher action.
