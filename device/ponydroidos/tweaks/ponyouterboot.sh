#!/system/bin/sh
# PonyDroidOS K9g: the Handshake boot animation on the outer screen (128x36, fb2), until Outer Lab takes the panel.
LOG=$(getprop persist.sys.ponydroid.bootlog)   # K9y: the boot log goes here too, instead of the Handshake
[ "$LOG" = "1" ] || [ "$(getprop persist.sys.ponydroid.bootanim)" = "handshake" ] || exit 0
[ "$(getprop sys.boot_completed)" = "1" ] && exit 0
D=/product/media/bootanimations
# orientation like Outer Lab: flip pref XOR (auto-flip AND lid open); at boot the lid is taken as open
fp=0; ap=1
x=$(cat /data/data/org.ponydroidos.outerlab/shared_prefs/*.xml 2>/dev/null)
case "$x" in *'name="flip" value="true"'*) fp=1 ;; esac
case "$x" in *'name="autoflip" value="false"'*) ap=0 ;; esac
if [ "$LOG" = "1" ]; then
    [ $((fp ^ ap)) = 1 ] && exec /system/bin/ponyouterlog flip
    exec /system/bin/ponyouterlog
fi
F=$D/handshake-outer.raw
[ $((fp ^ ap)) = 1 ] && F=$D/handshake-outer-flip.raw
[ -f "$F" ] || exit 0
FB=/dev/graphics/fb2; S=/sys/class/graphics/fb2
echo 0 > $S/blank
n=$(( $(stat -c %s "$F") / 9216 ))
i=0; page=0; t=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ -z "$(pidof org.ponydroidos.outerlab)" ] && [ $t -lt 2400 ]; do
    if [ $i -lt $n ]; then
        page=$((1 - page))
        dd if="$F" of=$FB bs=9216 skip=$i seek=$page count=1 conv=notrunc 2>/dev/null
        echo "0,$((page * 36))" > $S/pan
        i=$((i + 1)); sleep 0.083; t=$((t + 1))
    else
        sleep 0.5; t=$((t + 6))   # the last frame (the name) stays
    fi
done
log -t ponyouterboot "outer handshake done after $i frames"
