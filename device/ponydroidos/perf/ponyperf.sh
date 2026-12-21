#!/system/bin/sh
# PonyDroidOS K6a/K6b/K6g: performance mode.
#   $1 = package now on top (set by the framework on every app switch), or install-start / install-end / boot
#   Settings (Tweaks): pony_perf_apps = apps that get it, pony_install_boost = 1 for installs
# On: closes cached background apps once, CPU minimum frequency raised to its maximum.
# Off: CPU minimum back to normal.
# K6g: while on, lmkd waits longer before last-resort kills (heavy apps grind through instead of dying).
# Every run reads the current state from properties while holding a lock, so quick app switches or an
# install finishing at the same moment cannot leave the CPU pinned at max with perf_on=0 (or the reverse).
S=/data/system/users/0/settings_system.xml
LOCK=/dev/ponyperf.lock

cleanup() { rmdir "$LOCK" 2>/dev/null; }
acquire() {
  i=0
  while ! mkdir "$LOCK" 2>/dev/null; do
    i=$((i + 1))
    if [ "$i" -ge 100 ]; then
      rm -rf "$LOCK" 2>/dev/null
      i=0
      continue
    fi
    sleep 0.05
  done
  trap cleanup 0
  trap 'cleanup; exit 1' INT TERM HUP
}

# K6g: lmkd patience. Empty = the build's normal values.
lmk() {
  [ "$(getprop persist.device_config.lmkd_native.psi_complete_stall_ms)" = "$1" ] &&
  [ "$(getprop persist.device_config.lmkd_native.thrashing_limit)" = "$2" ] && return
  setprop persist.device_config.lmkd_native.psi_complete_stall_ms "$1"
  setprop persist.device_config.lmkd_native.thrashing_limit "$2"
  setprop ctl.restart lmkd
}
val() { sed -n "s/.*name=\"$1\" value=\"\([^\"]*\)\".*/\1/p" "$S" 2>/dev/null | head -1; }
listed() {
  [ -n "$1" ] || return 1
  case ",$(val pony_perf_apps)," in *",$1,"*) return 0;; esac
  return 1
}
cpu_min() {
  # $1: scaling_max_freq for on, cpuinfo_min_freq for off
  for p in /sys/devices/system/cpu/cpufreq/policy*; do
    [ -r "$p/$1" ] && cat "$p/$1" > "$p/scaling_min_freq" 2>/dev/null
  done
  for c in /sys/devices/system/cpu/cpu[0-9]*; do
    [ -r "$c/cpufreq/$1" ] && cat "$c/cpufreq/$1" > "$c/cpufreq/scaling_min_freq" 2>/dev/null
  done
}
on() {
  if [ "$(getprop sys.ponydroidos.perf_on)" != "1" ]; then
    setprop sys.ponydroidos.perf_on 1
    cpu_min scaling_max_freq
    # K6b: move idle swapped memory out to storage first (if zram writeback is set up), then close cached apps
    if [ "$(cat /sys/block/zram0/backing_dev 2>/dev/null)" != "none" ] && [ -e /sys/block/zram0/writeback ]; then
      echo all > /sys/block/zram0/idle 2>/dev/null
      echo idle > /sys/block/zram0/writeback 2>/dev/null
    fi
    /system/bin/am kill-all > /dev/null 2>&1
    log -t ponyperf "on ($1)"
  fi
  lmk 1500 100
}
off() {
  if [ "$(getprop sys.ponydroidos.perf_on)" = "1" ]; then
    setprop sys.ponydroidos.perf_on 0
    cpu_min cpuinfo_min_freq
    log -t ponyperf "off"
  fi
  lmk "" ""
}
apply() {
  top=$(getprop sys.ponydroidos.top)
  if listed "$top" || [ "$(getprop sys.ponydroidos.perf_install)" = "1" ]; then
    on "$top"
  else
    off
  fi
}

acquire
case "$1" in
  boot)          lmk "" ""; apply ;;   # K6g: never start the day with patient lmkd left over
  install-start) [ "$(val pony_install_boost)" = "1" ] && setprop sys.ponydroidos.perf_install 1; apply ;;
  install-end)   setprop sys.ponydroidos.perf_install 0
                 /system/bin/sh /system/etc/ponyappdefaults.sh   # K6b: first-launch defaults (NewPipe 480p...)
                 apply ;;
  *)             apply ;;
esac
