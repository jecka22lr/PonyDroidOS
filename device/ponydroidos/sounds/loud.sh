#!/bin/bash
# loud.sh <out dir> <sound...>: the same sound as loud as this phone's small speaker can play it. Needs ffmpeg.
# The speaker plays nothing below 200 Hz, so that goes; quiet parts come up, a limiter keeps the peaks clean.
mkdir -p "$1"; O=$1; shift
for f in "$@"; do
  C="highpass=f=200,acompressor=threshold=0.05:ratio=5:attack=3:release=80"
  m=$(ffmpeg -hide_banner -i "$f" -af "$C,volumedetect" -f null - 2>&1 | sed -n 's/.*mean_volume: \(-*[0-9]*\).*/\1/p'); g=$((-9 - ${m:--20})); [ $g -gt 18 ] && g=18; [ $g -lt 0 ] && g=0
  t="$O/$(basename "$f")"; case $f in *.ogg) c="-c:a libvorbis -q:a 4";; *.mp3) c="-c:a libmp3lame -q:a 4";; *) c="-c:a pcm_s16le";; esac
  ffmpeg -v error -y -i "$f" -vn -map_metadata 0 -map_metadata:s:a 0:s:a -af "$C,volume=${g}dB,alimiter=limit=0.95:level=false" $c "$t.${f##*.}" && mv "$t.${f##*.}" "$t" || echo "failed: $f"
done
