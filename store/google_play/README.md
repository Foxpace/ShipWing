# ShipWing listing and artwork

[English listing](listing-en-US.md) · [Slovak listing](listing-sk.md) · [Asset notes](asset-notes.md)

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
