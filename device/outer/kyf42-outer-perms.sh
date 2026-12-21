#!/system/bin/sh
# PonyDroidOS: hand the outer screen, side key and side LED to uid system.
fb=/sys/class/graphics/fb2
chown system graphics /dev/graphics/fb2 && chmod 0660 /dev/graphics/fb2
for n in blank pan pony_brightness; do [ -e $fb/$n ] && chown system system $fb/$n && chmod 0664 $fb/$n; done
for n in pony_rgb pony_current; do
    [ -e /sys/bus/i2c/devices/5-0040/$n ] && chown system system /sys/bus/i2c/devices/5-0040/$n
done
for e in /sys/class/input/event*; do
    if [ "$(cat $e/device/name 2>/dev/null)" = "gpio-keys" ]; then
        chown system input /dev/input/${e##*/}; chmod 0660 /dev/input/${e##*/}
        log -t kyf42_outer "side key = /dev/input/${e##*/}"
    fi
done
log -t kyf42_outer "outer perms done"
