#!/system/bin/sh
# PonyDroidOS K8k/K8l: the user's own app icons and names. Kisekae > Icons and shapes > Load my icons sets
# sys.pony.icons.import=1; this copies /sdcard/PonyDroidOS/icons/<pack>/<package>.png to /data/ponyicons/<pack>/,
# where android.content.pm.PonyIcons looks first. K8l: a labels.txt (package=Name lines) there renames apps. <pack> is a pack id (android22, kyf42, ...) or "all" for every pack.
# Runs only when asked, so no app with storage access can swap another app's icon behind the user's back.

SRC=/data/media/0/PonyDroidOS/icons
DST=/data/ponyicons
PACKS="all android16 android22 android23 android32 android40 android44 android51 android71 kyf42"

# never follow a link planted in shared storage or in the icon store
for p in /data/media/0/PonyDroidOS "$SRC" "$DST"; do
    [ -L "$p" ] && { log -t ponydroidos "user icons: refusing symlinked $p"; setprop sys.pony.icons.import "done:0"; exit 0; }
done

# folders for the user to fill, owned like the rest of their storage
# K10z: no right to ignore owners anymore: open the source for our group, own the target while working (given back below)
chmod 0775 /data/media/0/PonyDroidOS 2>/dev/null; chmod -R g+rwX "$SRC" 2>/dev/null
[ -d "$DST" ] && chown -hR 0:0 "$DST"
for p in $PACKS; do
    [ -L "$SRC/$p" ] && continue
    if [ ! -d "$SRC/$p" ]; then
        mkdir -p "$SRC/$p" && chown 1023:1023 "$SRC" "$SRC/$p" && chmod 0775 "$SRC" "$SRC/$p"
    fi
done
chown 1023:1023 /data/media/0/PonyDroidOS 2>/dev/null

# K10d: x_* folders are third-party icon packs Kisekae copied: keep them (but never a symlink)
mkdir -p "$DST"
for d in "$DST"/* "$DST"/.[!.]*; do
    [ -e "$d" ] || [ -L "$d" ] || continue
    if [ -L "$d" ]; then rm -f "$d"; continue; fi
    case "$(basename "$d")" in x_*) ;; *) rm -rf "$d" ;; esac
done
n=0
# K10i: the menu icons imported in Kisekae > Kyocera files; the user's own PNGs go over them
if [ -d /data/ponystock/icons/kyf42 ]; then mkdir -p "$DST/kyf42"; cp /data/ponystock/icons/kyf42/*.png "$DST/kyf42/"; fi
for srcp in "$SRC"/*; do
    [ -d "$srcp" ] && [ ! -L "$srcp" ] || continue
    p=$(basename "$srcp")
    # x_* is Kisekae's namespace for third-party icon packs; the user import must not replace those
    case "$p" in *[!a-z0-9_]*|""|x_*) continue ;; esac
    labels="$srcp/labels.txt"
    if [ -f "$labels" ] && [ ! -L "$labels" ] && [ "$(stat -c %s "$labels")" -le 65536 ]; then   # K8l: era names
        mkdir -p "$DST/$p"; cp "$labels" "$DST/$p/labels.txt" && n=$((n + 1))
    fi
    for f in "$srcp"/*.png; do
        [ -f "$f" ] && [ ! -L "$f" ] || continue
        b=$(basename "$f")
        case "$b" in *[!A-Za-z0-9_.]*) continue ;; esac
        [ "$(stat -c %s "$f")" -le 1048576 ] || continue
        mkdir -p "$DST/$p"
        cp "$f" "$DST/$p/$b" && n=$((n + 1))
    done
done
chown -R 1000:1000 "$DST"
chmod -R a+rX,go-w "$DST"
log -t ponydroidos "user icons: $n copied"
setprop sys.pony.icons.import "done:$n"
