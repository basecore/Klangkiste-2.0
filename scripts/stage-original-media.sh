#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
src="$tmp/original"
res=app/src/main/res
assets=app/src/main/assets/klangkiste-original

# Keep the source revision in sync with .github/workflows/android-debug.yml.
git clone --quiet --no-checkout https://github.com/basecore/klangkiste.git "$src"
git -C "$src" checkout --quiet --detach 0254612a8293485f0c63a40bf0b6fd4e51632298

install -d "$assets/assets" "$assets/example" "$res/drawable-nodpi" "$res/raw"
cp -a "$src/assets/." "$assets/assets/"
cp -a "$src/example/." "$assets/example/"
install -m 0644 "$src/assets/img/hintergrund.jpg" "$res/drawable-nodpi/kids_background.jpg"
install -m 0644 "$src/assets/icons/note_sleeping_small.png" "$res/drawable-nodpi/note_sleeping_small.png"
install -m 0644 "$src/assets/icons/icon512_maskable.png" "$res/drawable-nodpi/klangkiste_icon.png"
rm -f "$res/drawable-nodpi/background_sleep.webp"
install -m 0644 "$src/assets/img/background_sleep.png" "$res/drawable-nodpi/background_sleep.png"
install -m 0644 "$src/assets/gutenacht.mp3" "$res/raw/gutenacht.mp3"
install -m 0644 "$src/assets/limit.mp3" "$res/raw/limit.mp3"
