#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"
for tool in magick resvg python3; do
    command -v "$tool" >/dev/null || { echo "Install $tool to prepare Play assets" >&2; exit 1; }
done

artwork=../../artwork/shipwing-app-icon.svg
mkdir -p assets/phone assets/phone-sk

# Google Play rounds the corners. Extend the original gradient to the square edges.
sed 's/ rx="18"//' "$artwork" | resvg --resources-dir ../../artwork -w 512 -h 512 - -c |
    magick png:- -strip PNG32:assets/app-icon-512.png

# Keep the winged package centered inside the feature graphic's crop area.
sed '/<rect /d' "$artwork" | resvg --resources-dir ../../artwork -w 660 -h 660 - -c |
    magick -size 1024x500 gradient:'#213C63-#091528' \
        -fill '#409DFF24' -draw 'polygon 0,38 0,110 332,236 332,206' \
        -fill '#38E0C026' -draw 'polygon 0,132 0,194 332,275 332,250' \
        -fill '#409DFF24' -draw 'polygon 1024,38 1024,110 692,236 692,206' \
        -fill '#38E0C026' -draw 'polygon 1024,132 1024,194 692,275 692,250' \
        png:- -gravity center -composite -strip PNG24:assets/feature-graphic-1024x500.png

for locale in en-US sk; do
    destination=assets/phone
    if [[ "$locale" == sk ]]; then destination=assets/phone-sk; fi
    for screen in applications-light build-light add-account-light settings-dark; do
        input="source/$locale/$screen.png"
        [[ $(magick identify -format '%wx%h' "$input") == 1080x2424 ]] ||
            { echo "Expected a 1080x2424 Pixel 10 capture at $input" >&2; exit 1; }
        case "$screen" in
            applications-light) output=01-apps ;;
            build-light) output=02-builds ;;
            add-account-light) output=03-access ;;
            settings-dark) output=04-settings ;;
        esac
        magick "$input" -crop 1080x1920+0+126 +repage -strip "PNG24:$destination/$output.png"
    done
done

python3 metadata.py
