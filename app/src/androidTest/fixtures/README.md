# Installation fixture

`../assets/install-fixture.apk` contains only the manifest in this directory. It has no application code, network permissions, or data collection. Android supplies its Activity and icon.

Regenerate it with Android SDK build-tools 35.0.0:

```sh
aapt2 link -o /tmp/install-fixture-unsigned.apk --manifest AndroidManifest.xml -I "$ANDROID_HOME/platforms/android-35/android.jar"
apksigner sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android --key-pass pass:android --out ../assets/install-fixture.apk /tmp/install-fixture-unsigned.apk
```

Run `AndroidPackageInstallerTest` on a disposable emulator. The test grants ShipWing install-source permission, installs the fixture through the normal Android confirmation, checks its system icon, then reinstalls it, updates it with `update-fixture.apk` to version 2, and removes the fixture. The update fixture uses the same manifest and signing key with versionCode 2 and versionName 2.0. If Play Protect offers to scan the unfamiliar fixture, the test chooses the local installation option. It never uploads the APK.

Reset the install-source permission after instrumentation finishes with `adb shell appops set com.tomasrepcik.shipwing REQUEST_INSTALL_PACKAGES default`. Resetting it inside a test terminates the instrumented process on Android.
