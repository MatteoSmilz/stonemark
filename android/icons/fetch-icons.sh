#!/usr/bin/env bash
# Scarica da Lucide le icone elencate in icons.txt, alla versione indicata qui sotto.
# Gli SVG finiscono in svg/, con i nomi già pronti per le risorse Android (ic_nome.svg).
set -euo pipefail
cd "$(dirname "$0")"

LUCIDE_VERSION="1.72.0"
BASE="https://raw.githubusercontent.com/lucide-icons/lucide/$LUCIDE_VERSION/icons"

mkdir -p svg
while read -r icon || [ -n "$icon" ]; do
    [ -z "$icon" ] && continue
    curl -fsSLo "svg/ic_${icon//-/_}.svg" "$BASE/$icon.svg"
    echo "ok: $icon"
done < icons.txt

sed -i 's/currentColor/#000000/g' svg/*.svg