#!/system/bin/sh
# PonyDroidOS K6a/K6b/K6g: performance mode.
#   $1 = package now on top (set by the framework on every app switch), or install-start / install-end
#   Settings (Tweaks): pony_perf_apps = apps that get it, pony_install_boost = 1 for installs
# On: closes cached background apps once, CPU minimum frequency raised to its maximum.
# Off: CPU minimum back to normal.
# K6g: while on, lmkd waits longer before last-resort kills (heavy apps grind through instead of dying).
S=/data/system/users/0/settings_system.xml
# K6g: lmkd patience. Empty = the build's normal values.
lmk() {
  setprop persist.device_config.lmkd_native.psi_complete_stall_ms "$1"
  setprop persist.device_config.lmkd_native.thrashing_limit "$2"
  setprop ctl.restart lmkd
}
val() { sed -n "s/.*name=\"$1\" value=\"\([^\"]*\)\".*/\1/p" $S 2>/dev/null | head -1; }
on() {
  [ "$(getprop sys.ponydroidos.perf_on)" = "1" ] && return
  setprop sys.ponydroidos.perf_on 1
  for p in /sys/devices/system/cpu/cpufreq/policy*; do cat $p/scaling_max_freq > $p/scaling_min_freq 2>/dev/null; done
  for c in /sys/devices/system/cpu/cpu[0-9]*; do cat $c/cpufreq/scaling_max_freq > $c/cpufreq/scaling_min_freq 2>/dev/null; done
  # K6b: move idle swapped memory out to storage first (if zram writeback is set up), then close cached apps
  if [ "$(cat /sys/block/zram0/backing_dev 2>/dev/null)" != "none" ] && [ -e /sys/block/zram0/writeback ]; then
    echo all > /sys/block/zram0/idle 2>/dev/null; echo idle > /sys/block/zram0/writeback 2>/dev/null
  fi
  /system/bin/am kill-all > /dev/null 2>&1
  lmk 1500 100
  log -t ponyperf "on ($1)"
}
off() {
  [ "$(getprop sys.ponydroidos.perf_on)" = "1" ] || return
  setprop sys.ponydroidos.perf_on 0
  for p in /sys/devices/system/cpu/cpufreq/policy*; do cat $p/cpuinfo_min_freq > $p/scaling_min_freq 2>/dev/null; done
  for c in /sys/devices/system/cpu/cpu[0-9]*; do cat $c/cpufreq/cpuinfo_min_freq > $c/cpufreq/scaling_min_freq 2>/dev/null; done
  lmk "" ""
  log -t ponyperf "off"
}
listed() { case ",$(val pony_perf_apps)," in *",$1,"*) return 0;; esac; return 1; }
case "$1" in
  boot)          lmk "" "" ;;   # K6g: never start the day with patient lmkd left over
  install-start) [ "$(val pony_install_boost)" = "1" ] && { setprop sys.ponydroidos.perf_install 1; on install; } ;;
  install-end)   setprop sys.ponydroidos.perf_install 0
                 /system/bin/sh /system/etc/ponyappdefaults.sh   # K6b: first-launch defaults (NewPipe 480p...)
                 listed "$(getprop sys.ponydroidos.top)" || off ;;
  *)             if listed "$1"; then on "$1"
                 elif [ "$(getprop sys.ponydroidos.perf_install)" != "1" ]; then off; fi ;;
esac
