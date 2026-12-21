# KYF42 ripper

Takes the stock ringtones, wallpapers, stickers, menu icons, pointers and lid sounds out of **your own dump** of a Kyocera KYF42, for use on PonyDroidOS R.

Kyocera owns those files. PonyDroidOS doesn't ship them, and please don't upload or share what this tool gives you.

## Use it

You need Python 3.8 or newer. Nothing else. Windows, macOS and Linux all work.

```
python3 kyf42_rip.py kyf42_full.img
```

That makes a folder called `KYF42 stock`. Copy what's in it to the phone's internal storage, or let the tool do it over USB (needs adb):

```
python3 kyf42_rip.py kyf42_full.img --install
```

It takes a whole-flash dump, a `system.img` (raw or sparse), or a folder with the unpacked system.

## Then, on the phone

| Folder | Where it shows up |
| --- | --- |
| Ringtones, Notifications, Alarms | Settings > Sound |
| Pictures/KYF42 | Gallery and the wallpaper picker |
| Pictures/Stickers | the camera's photo editor |
| PonyDroidOS/icons/kyf42 | Kisekae > Icons and shapes > Load my icons, then pick KYF42 |
| PonyDroidOS/sounds | Tweaks > Sounds, pick a sound file |
| Android/data/org.ponydroidos.c9 | Pony Pointer > Standard cursor > Skin |

## What it reads

Only the files listed in the script, from the system partition. It never writes to the dump and never opens userdata, where your personal files are.
