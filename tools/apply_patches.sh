#!/bin/bash
# Applies our changes to a synced crDroid 11 tree. Usage: tools/apply_patches.sh ~/crdroid
T=$(cd "$(dirname "$0")/.." && pwd); C=${1:?where is the crDroid tree?}
grep -v '^#' "$T/patches/series.txt" | while IFS=$'\t' read -r p d base; do
    r=$(git -C "$C/$d" rev-parse --show-toplevel) || { echo "missing: $d"; exit 1; }
    git -C "$r" apply --check "$T/patches/$p" 2>/dev/null || { echo "doesn't fit: $d (made for ${base:0:10}, you have $(git -C "$r" rev-parse --short HEAD), or already applied)"; exit 1; }
    git -C "$r" apply --whitespace=nowarn "$T/patches/$p" && echo "ok: $d"
done
