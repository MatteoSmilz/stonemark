#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"
OUTPUT_DIR="../app/src/main/assets/glyphs"
WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

FONTS_URL="https://github.com/google/fonts/raw/main/ofl/barlowcondensed"

declare -A FONTS=(
    [BarlowCondensed-SemiBold]=barlow-condensed-semibold
    [BarlowCondensed-Medium]=barlow-condensed-medium
    [BarlowCondensed-MediumItalic]=barlow-condensed-medium-italic
)

rm -rf "$OUTPUT_DIR"
mkdir -p "$OUTPUT_DIR"

for font in "${!FONTS[@]}"; do
    name="${FONTS[$font]}"
    mkdir -p "$WORK_DIR/$name/font"
    curl -fsSL "$FONTS_URL/$font.ttf" -o "$WORK_DIR/$name/font/$font.ttf"
    build_pbf_glyphs "$WORK_DIR/$name/font" "$WORK_DIR/$name/glyphs"
    mv "$WORK_DIR/$name/glyphs/"*/ "$OUTPUT_DIR/$name"
    echo "Creato $name"
done

du -sh "$OUTPUT_DIR"