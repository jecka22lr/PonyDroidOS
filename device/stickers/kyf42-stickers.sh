#!/system/bin/sh
# Copies the stock KYF42 stickers into the user's Pictures once.
[ "$(getprop persist.vendor.kyf42.stickers)" = "1" ] && exit 0
SRC=/product/media/stickers
DST=""
i=0
while [ $i -lt 90 ]; do
    for d in /storage/emulated/0 /mnt/user/0/emulated/0; do
        if [ -d "$d/Pictures" ] || [ -d "$d/Download" ]; then DST="$d/Pictures/Stickers"; break 2; fi
    done
    i=$((i+1)); sleep 2
done
[ -z "$DST" ] && { log -t kyf42_stickers "storage not ready, will retry next boot"; exit 0; }
[ -L "$DST" ] && { log -t kyf42_stickers "refusing symlinked $DST"; exit 0; }
mkdir -p "$DST" || exit 0
[ -L "$DST" ] && { log -t kyf42_stickers "refusing symlinked $DST"; exit 0; }
cp -r "$SRC/." "$DST/" \
    && setprop persist.vendor.kyf42.stickers 1 \
    && log -t kyf42_stickers "copied stickers to $DST"
