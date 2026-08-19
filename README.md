# ShipWing

ShipWing is a local-only Android app for browsing and installing Google Play testing releases. It keeps accounts, build metadata, downloads, and installation history encrypted on the device.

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

## What it does

- Connects Google or service accounts with Google Play Console access.
- Finds internal, closed, open, and production releases.
- Downloads compatible APK sets to encrypted app-private storage.
- Verifies and installs new, updated, reinstalled, or downgraded builds with Android confirmation.

ShipWing does not upload artifacts or change Google Play Console data. See [PRODUCT.md](PRODUCT.md) for the complete behavior and security model.

## Development

```shell
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest detektMain detektTest
```

## Refresh the screenshots

```shell
./scripts/generate-readme-screenshots.sh
```

The script uses a connected Android device or starts the `Medium_Phone_API_36` emulator headlessly. Set `SHIPWING_AVD` to use another installed emulator. It renders fixed fixture data through the production Compose screens and replaces all three files in `artwork/screenshots/`.
