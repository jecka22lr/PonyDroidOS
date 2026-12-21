#!/system/bin/sh
# PonyDroidOS K6b: first-launch defaults for a few apps (NewPipe & co: 480p, the screen's own size).
# Runs after every install; writes an app's settings only if it has none yet, and only once.
D=/system/etc/ponydroidos/appdefaults
for t in $D/*.xml; do
  [ -e "$t" ] || continue
  pkg=$(basename "$t" .xml)
  dir=/data/data/$pkg
  [ -d "$dir" ] || continue
  [ -e "$dir/.pony_defaults" ] && continue
  dst=$dir/shared_prefs/${pkg}_preferences.xml
  uid=$(stat -c %u "$dir"); gid=$(stat -c %g "$dir")
  if [ ! -e "$dst" ]; then
    mkdir -p "$dir/shared_prefs"
    cp "$t" "$dst"
    chown $uid:$gid "$dir/shared_prefs" "$dst"
    chmod 771 "$dir/shared_prefs"; chmod 660 "$dst"
    restorecon -R "$dir/shared_prefs" 2>/dev/null
    log -t ponyappdefaults "$pkg: defaults written"
  fi
  touch "$dir/.pony_defaults"; chown $uid:$gid "$dir/.pony_defaults"
done
