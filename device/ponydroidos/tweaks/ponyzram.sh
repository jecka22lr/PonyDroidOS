#!/system/bin/sh
# PonyDroidOS: zram size, compression and writeback at boot.
#   Tweaks -> Performance: pony_zram_mb (size), pony_zram_wb (1 = swap to storage for heavy apps)
#   persist.sys.ponydroidos.zram_size / zram_comp still work as overrides
Z=/sys/block/zram0
S=/data/system/users/0/settings_system.xml
[ -e $Z/disksize ] || exit 0
val() { sed -n "s/.*name=\"$1\" value=\"\([^\"]*\)\".*/\1/p" $S 2>/dev/null | head -1; }
mb=$(val pony_zram_mb); [ -z "$mb" ] && mb=$(getprop persist.sys.ponydroidos.zram_size); [ -z "$mb" ] && mb=1024
wb=$(val pony_zram_wb); [ -z "$wb" ] && wb=1
want_size=$((mb * 1024 * 1024))
cur_size=$(cat $Z/disksize)
cur=$(sed -n 's/.*\[\([a-z0-9-]*\)\].*/\1/p' $Z/comp_algorithm)
want=$(getprop persist.sys.ponydroidos.zram_comp); [ -z "$want" ] && want=$cur
grep -qw "$want" $Z/comp_algorithm || want=$cur
cur_bd=$(cat $Z/backing_dev 2>/dev/null); [ -z "$cur_bd" ] && cur_bd=none
want_bd=none
if [ "$wb" = "1" ] && [ -e $Z/backing_dev ]; then
  F=/data/vendor/ponyswap/zram_wb
  mkdir -p /data/vendor/ponyswap
  [ -s $F ] || fallocate -l 512M $F 2>/dev/null || dd if=/dev/zero of=$F bs=1048576 count=512 2>/dev/null
  if [ "$cur_bd" != "none" ]; then want_bd=$cur_bd
  else want_bd=$(losetup -f -s $F 2>/dev/null); [ -z "$want_bd" ] && want_bd=$(losetup -f --show $F 2>/dev/null); [ -z "$want_bd" ] && want_bd=none
  fi
fi
[ "$want" = "$cur" ] && [ "$want_size" = "$cur_size" ] && [ "$want_bd" = "$cur_bd" ] && exit 0
swapoff /dev/block/zram0 || exit 0
echo 1 > $Z/reset
[ "$want_bd" != "none" ] && echo "$want_bd" > $Z/backing_dev
echo "$want" > $Z/comp_algorithm
echo "$want_size" > $Z/disksize
if [ "$want_bd" != "none" ]; then echo 1 > $Z/writeback_limit_enable; echo 131072 > $Z/writeback_limit; fi
mkswap /dev/block/zram0 > /dev/null && swapon /dev/block/zram0
log -t ponyzram "zram: $cur $((cur_size / 1048576)) MB -> $want $mb MB, writeback: $want_bd"
