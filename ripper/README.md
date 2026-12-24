# KYF42 dump scripts

Two Python scripts for the Kyocera KYF42. They need Python 3.8 or newer. Dumping the phone has only been tested on Linux so far, see [Windows](#windows) below.

## Download

Get both files, because the first one uses the second. On Windows, type these in PowerShell:

```
curl.exe -LO https://raw.githubusercontent.com/jecka22lr/PonyDroidOS/main/ripper/kyf42_firmware.py
curl.exe -LO https://raw.githubusercontent.com/jecka22lr/PonyDroidOS/main/ripper/kyf42_resources.py
```

On macOS and Linux, use `curl` instead of `curl.exe`. Run the commands below from the folder the files are in.

## Firmware: kyf42_firmware.py

Saves the phone's whole flash memory to one file and checks it. Reading the phone is done by [ky-edl](https://github.com/shuumaku/ky-edl), so download that first, with its `edl` folder, and install what it needs:

```
python3 -m pip install pyusb usblib
```

Then start the dump. If the scripts are in the same folder as `ky-edl.py`, you can leave out `--ky-edl`.

```
python3 kyf42_firmware.py dump kyf42_full.img --ky-edl /path/to/ky-edl.py
```

The phone has to be in EDL mode: phone off, microSD card (FAT32) with a file named `NOTPUSH` (containing `DEVKEYDL`) inserted, then connect the cable. The LED turns green. To leave EDL mode, take the card out and restart the phone.

You need 8 GB of free space. If it stops halfway, run the same command again and it continues.

```
python3 kyf42_firmware.py check kyf42_full.img
python3 kyf42_firmware.py split kyf42_full.img
```

`check` tests whether a dump is complete. `split` writes one file per partition and keeps the ones that belong to your phone only (IMEI, radio calibration, keys) in a separate folder.

A dump contains your files, accounts and IMEI. Don't share it.

### Windows

To make the microSD file, type this in PowerShell, with your card's letter instead of `E:`. The name must be exactly `NOTPUSH`, without `.txt`.

```
Set-Content -Encoding ascii -Path E:\NOTPUSH -Value DEVKEYDL
```

ky-edl was written with Linux in mind and we haven't tested it on Windows. It should need two more things:

- `libusb-1.0.dll` from [libusb](https://libusb.info), in a folder that is on your PATH.
- The WinUSB driver for the phone, installed with [Zadig](https://zadig.akeo.ie) while the LED is green. Pick `KYOCERA_Android` in the list, nothing else.

If it keeps saying "Waiting for device", one of these is missing. Starting the computer from a Linux USB stick avoids both.

## Resources: kyf42_resources.py

Takes the stock ringtones, wallpapers, stickers, menu icons, pointers, system sounds and boot animation out of your own dump, for PonyDroidOS R.

```
python3 kyf42_resources.py kyf42_full.img --install
```

This makes `kyf42-resources.zip` and copies it to the phone's Download folder (needs adb). Without `--install`, copy the zip yourself. Then on the phone: Kisekae > Kyocera files > Import.

The phone can also import a `system.img` or a full dump directly, without this script. Put it on the phone or a microSD card and pick it in the same place.

It accepts a full dump, a `system.img` (raw or sparse) or a folder with the unpacked system. `--folder NAME` writes separate files instead of a zip. Only the listed files are read, from the system partition. Your personal data is never opened.

These files belong to Kyocera, so PonyDroidOS doesn't include them. Please don't share them.
