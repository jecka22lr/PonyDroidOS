#!/bin/bash
# Applies our changes to a synced crDroid 11 tree. Usage: tools/apply_patches.sh ~/crdroid
set -u
T=$(cd "$(dirname "$0")/.." && pwd); C=${1:?where is the crDroid tree?}
SERIES="$T/patches/series.txt"
[ -f "$SERIES" ] || { echo "missing: $SERIES"; exit 1; }
status=0
while IFS=$'\t' read -r p d base; do
    case "$p" in ''|'#'*) continue ;; esac
    [ -n "$d" ] || { echo "bad series line: $p"; status=1; break; }
    [ -f "$T/patches/$p" ] || { echo "missing patch: $p"; status=1; break; }
    [ -d "$C/$d" ] || { echo "missing: $d"; status=1; break; }
    r=$(git -C "$C/$d" rev-parse --show-toplevel) || { echo "missing: $d"; status=1; break; }
    if ! git -C "$r" apply --check "$T/patches/$p" 2>/dev/null; then
        echo "doesn't fit: $d (made for ${base:0:10}, you have $(git -C "$r" rev-parse --short HEAD), or already applied)"
        status=1; break
    fi
    git -C "$r" apply --whitespace=nowarn "$T/patches/$p" && echo "ok: $d" || { status=1; break; }
done < <(grep -v '^[[:space:]]*#' "$SERIES")
exit "$status"
