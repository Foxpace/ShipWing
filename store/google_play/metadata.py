"""Validate the reviewed listing and assemble the files Fastlane Supply reads."""

import re
import shutil
import struct
from pathlib import Path

PACK = Path(__file__).resolve().parent
ASSETS = PACK / "assets"
METADATA = PACK.parents[1] / "build/google-play/metadata"
FIELDS = (
    ("App name", "title", 30),
    ("Short description", "short_description", 80),
    ("Full description", "full_description", 4000),
)
SCREENS = ("01-apps.png", "02-builds.png", "03-access.png", "04-settings.png")


def listing(locale):
    source = (PACK / f"listing-{locale}.md").read_text(encoding="utf-8")
    fields = {}
    for label, name, limit in FIELDS:
        pattern = rf"^## {label} \((\d+)/{limit}\)\n\n```text\n(.+?)\n```$"
        matches = re.findall(pattern, source, re.MULTILINE | re.DOTALL)
        if len(matches) != 1:
            raise SystemExit(f"{locale}: expected one {label} block")
        count, value = matches[0]
        if value != value.strip() or "[" in value or "]" in value:
            raise SystemExit(f"{locale}: check whitespace and placeholders in {label}")
        if len(value) != int(count) or not 0 < len(value) <= limit:
            raise SystemExit(f"{locale}: {label} has {len(value)} characters, expected {count}/{limit}")
        fields[name] = value
    return fields


def validate_png(path, size, channels, max_mib):
    with path.open("rb") as image:
        header = image.read(26)
    if header[:16] != b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR":
        raise SystemExit(f"Invalid PNG: {path}")
    width, height, depth, color = struct.unpack(">IIBB", header[16:])
    if (width, height) != size or depth != 8 or color != channels:
        raise SystemExit(f"Unexpected dimensions or color format: {path}")
    if path.stat().st_size > max_mib * 1024 * 1024:
        raise SystemExit(f"Image exceeds {max_mib} MiB: {path}")


def prepare_locale(locale, phone):
    fields = listing(locale)
    if fields["title"] != "ShipWing":
        raise SystemExit(f"Unexpected app name for {locale}")
    images = METADATA / locale / "images"
    screenshots = images / "phoneScreenshots"
    screenshots.mkdir(parents=True, exist_ok=True)
    for name, value in fields.items():
        (images.parent / f"{name}.txt").write_text(value, encoding="utf-8")
    shutil.copyfile(ASSETS / "app-icon-512.png", images / "icon.png")
    shutil.copyfile(ASSETS / "feature-graphic-1024x500.png", images / "featureGraphic.png")
    for name in SCREENS:
        source = ASSETS / phone / name
        validate_png(source, (1080, 1920), 2, 8)
        shutil.copyfile(source, screenshots / name)
    if {path.name for path in screenshots.iterdir()} != set(SCREENS):
        raise SystemExit(f"Unexpected staged screenshots in {screenshots}")
    print(f"Prepared {locale} with {len(SCREENS)} phone screenshots")


if __name__ == "__main__":
    validate_png(ASSETS / "app-icon-512.png", (512, 512), 6, 1)
    validate_png(ASSETS / "feature-graphic-1024x500.png", (1024, 500), 2, 15)
    prepare_locale("en-US", "phone")
    prepare_locale("sk", "phone-sk")
