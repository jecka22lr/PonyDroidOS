# KYF42 dump scripts

Two Python scripts for the Kyocera KYF42. They need Python 3.8 or newer and work on Windows, macOS and Linux.

## Firmware: kyf42_firmware.py

Saves the phone's whole flash memory to one file and checks it. Reading the phone is done by [ky-edl](https://github.com/shuumaku/ky-edl), so install that first.

```
python3 kyf42_firmware.py dump kyf42_full.img --ky-edl /path/to/ky-edl.py
```

The phone has to be in EDL mode: phone off, microSD card with a file named `NOTPUSH` (containing `DEVKEYDL`) inserted, then connect the cable. You need 8 GB of free space. If it stops halfway, run the same command again and it continues.

```
python3 kyf42_firmware.py check kyf42_full.img
python3 kyf42_firmware.py split kyf42_full.img
```

`check` tests whether a dump is complete. `split` writes one file per partition and keeps the ones that belong to your phone only (IMEI, radio calibration, keys) in a separate folder.

A dump contains your files, accounts and IMEI. Don't share it.

## Resources: kyf42_resources.py

Takes the stock ringtones, wallpapers, stickers, menu icons, pointers, system sounds and boot animation out of your own dump, for PonyDroidOS R.

```
python3 kyf42_resources.py kyf42_full.img --install
```

This makes `kyf42-resources.zip` and copies it to the phone's Download folder (needs adb). Without `--install`, copy the zip yourself. Then on the phone: Kisekae > Kyocera files > Import.

The phone can also import a `system.img` or a full dump directly, without this script. Put it on the phone or a microSD card and pick it in the same place.

It accepts a full dump, a `system.img` (raw or sparse) or a folder with the unpacked system. `--folder NAME` writes separate files instead of a zip. Only the listed files are read, from the system partition. Your personal data is never opened.

These files belong to Kyocera, so PonyDroidOS doesn't include them. Please don't share them.
