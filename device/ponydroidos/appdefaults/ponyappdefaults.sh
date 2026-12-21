#!/system/bin/sh
# PonyDroidOS K6b: first-launch defaults for a few apps (NewPipe & co: 480p, the screen's own size).
# Runs after every install; writes an app's settings only if it has none yet, and only once.
D=/system/etc/ponydroidos/appdefaults
for t in $D/*.xml; do
  [ -f "$t" ] && [ ! -L "$t" ] || continue
  pkg=$(basename "$t" .xml)
  case "$pkg" in *[!A-Za-z0-9_.]*|"") continue ;; esac
  dir=/data/data/$pkg
  [ -d "$dir" ] && [ ! -L "$dir" ] || continue
  [ -e "$dir/.pony_defaults" ] || [ -L "$dir/.pony_defaults" ] && continue
  [ -L "$dir/shared_prefs" ] && continue
  dst=$dir/shared_prefs/${pkg}_preferences.xml
  [ -L "$dst" ] && continue
  uid=$(stat -c %u "$dir"); gid=$(stat -c %g "$dir")
  if [ ! -e "$dst" ] && [ ! -L "$dst" ]; then
    mkdir -p "$dir/shared_prefs" || continue
    [ -L "$dir/shared_prefs" ] && continue
    cp "$t" "$dst" || continue
    [ -L "$dst" ] && continue
    chown -h "$uid:$gid" "$dir/shared_prefs" "$dst"
    chmod 771 "$dir/shared_prefs"; chmod 660 "$dst"
    restorecon -R "$dir/shared_prefs" 2>/dev/null
    log -t ponyappdefaults "$pkg: defaults written"
  fi
  [ -L "$dir/.pony_defaults" ] || { touch "$dir/.pony_defaults" && chown -h "$uid:$gid" "$dir/.pony_defaults"; }
done
