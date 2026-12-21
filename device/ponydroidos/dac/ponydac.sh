#!/system/bin/sh
# PonyDroidOS K6g: bit-perfect volume for USB DACs.
#   $1 = index/max/counter from AudioService (Android's own gain stays at 100% while this works),
#        or reset/0/counter (DAC back to 0 dB, feature off).
# The DAC's own "Playback Volume" control does the attenuation: max = 0 dB, 1 = about -52 dB, 0 = hardware mute.
# On success sys.ponydroidos.dac_ok=1, which is what lets AudioService drop its software gain to unity.
A="$1"; I=${A%%/*}; R=${A#*/}; M=${R%%/*}
# A newer volume request may have replaced this one while we were queued.
[ "$(getprop sys.ponydroidos.dacvol)" = "$A" ] || exit 0
fail() { setprop sys.ponydroidos.dac_ok 0; log -t ponydac "$*"; exit 0; }
N=; U=
AS=${PONY_ASOUND:-/proc/asound}
for c in $AS/card[0-9]*; do [ -e "$c/usbmixer" ] && { N=${c##*card}; U=$c/usbmixer; }; done
[ -n "$N" ] || fail "no USB audio card"
command -v tinymix >/dev/null || fail "tinymix missing"
L=$(tinymix -D $N 2>/dev/null)
pick() { echo "$L" | awk -F'\t' -v w="$1" '{ n = $4; sub(/ +$/, "", n); if (n ~ (w "$")) { print n; exit } }'; }
VOL=$(pick "Playback Volume")
SW=$(pick "Playback Switch")
[ -n "$VOL" ] || fail "no Playback Volume control on card $N"
# control range as tinymix sees it, raw USB range (1/256 dB) from the kernel
RG=$(tinymix -D $N "$VOL" 2>/dev/null | sed -n 's/.*range \(-*[0-9]*\)->\(-*[0-9]*\).*/\1 \2/p')
CMIN=${RG% *}; CMAX=${RG#* }
RAW=$(grep -A2 "name=\"$VOL\"" $U | sed -n 's/.*Volume: min=\(-*[0-9]*\), max=\(-*[0-9]*\).*/\1 \2/p' | head -1)
RMIN=${RAW% *}; RMAX=${RAW#* }
[ -n "$CMIN" ] && [ -n "$CMAX" ] && [ -n "$RMIN" ] && [ -n "$RMAX" ] && [ "$RMAX" != "$RMIN" ] || fail "can't read ranges: [$RG] [$RAW]"
if [ "$I" = "reset" ]; then
  [ -n "$SW" ] && tinymix -D $N "$SW" 1 >/dev/null 2>&1
  tinymix -D $N "$VOL" $CMAX >/dev/null 2>&1
  setprop sys.ponydroidos.dac_ok 0; log -t ponydac "reset to 0 dB"; exit 0
fi
case "$I$M" in *[!0-9]*|"") fail "bad value $A";; esac
if [ "$I" -le 0 ]; then
  [ -n "$SW" ] && tinymix -D $N "$SW" 0 >/dev/null 2>&1 || tinymix -D $N "$VOL" $CMIN >/dev/null 2>&1
  setprop sys.ponydroidos.dac_ok 1; log -t ponydac "mute"; exit 0
fi
[ "$M" -gt 1 ] || M=2
[ "$I" -gt "$M" ] && I=$M
DBC=$(( -(M - I) * 5200 / (M - 1) ))           # centi-dB: 0 at max, -52 dB at 1
T=$(( DBC * 256 / 100 ))                        # in raw 1/256 dB units
[ "$T" -lt "$RMIN" ] && T=$RMIN
V=$(( CMIN + (T - RMIN) * (CMAX - CMIN) / (RMAX - RMIN) ))
[ -n "$SW" ] && tinymix -D $N "$SW" 1 >/dev/null 2>&1
tinymix -D $N "$VOL" $V >/dev/null 2>&1 || fail "tinymix set failed"
setprop sys.ponydroidos.dac_ok 1
log -t ponydac "card $N: $I/$M -> $((DBC / 100)) dB (control $V of $CMIN..$CMAX)"
