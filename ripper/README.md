# KYF42 dump scripts

Two Python scripts for the Kyocera KYF42. They need Python 3.8 or newer. On Windows, read [Windows](#windows) below first.

## Download

Get both files, because the first one uses the second. On Windows, type these in PowerShell:

```
curl.exe -LO https://raw.githubusercontent.com/jecka22lr/PonyDroidOS/main/ripper/kyf42_firmware.py
curl.exe -LO https://raw.githubusercontent.com/jecka22lr/PonyDroidOS/main/ripper/kyf42_resources.py
```

On macOS and Linux, use `curl` instead of `curl.exe`. Run the commands below from the folder the files are in.

## Firmware: kyf42_firmware.py

Saves the phone's whole flash memory to one file and checks it. Reading the phone is done by [ky-edl](https://github.com/shuumaku/ky-edl), so download the whole repository first ([zip](https://github.com/shuumaku/ky-edl/archive/refs/heads/main.zip)), not just `ky-edl.py`, and install what it needs:

```
python3 -m pip install pyusb
```

(ky-edl's readme also lists `usblib`. That isn't a pip package, it's a file inside ky-edl, so leave it out.)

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
[IO.File]::WriteAllText("E:\NOTPUSH", "DEVKEYDL`n")
```

ky-edl was written with Linux in mind, but a tester has made a full dump with it on Windows. It needs `libusb-1.0.dll`, which these two commands install and add to the PATH. The second one only lasts until you close the PowerShell window:

```
python3 -m pip install pyusb libusb-package
$env:PATH += ";" + (python3 -c "import libusb_package; print(libusb_package.get_library_path().parent)")
```

If it keeps saying "Waiting for device" or "Device not found", look at the phone first:

- **No green LED:** it isn't in EDL mode. Check the file on the card, and take the battery out before you try again.
- **Green LED:** it needs the WinUSB driver. Open [Zadig](https://zadig.akeo.ie), choose Options > List All Devices, and pick the entry with USB ID `0482 0A7F`. Set the driver to WinUSB and install it. Don't touch `0482 0A74`, that is the phone's normal adb connection.

Starting the computer from a Linux USB stick avoids the driver.

## Resources: kyf42_resources.py

Takes the stock ringtones, wallpapers, stickers, menu icons, pointers, system sounds and boot animation out of your own dump, for PonyDroidOS R.

```
python3 kyf42_resources.py kyf42_full.img --install
```

This makes `kyf42-resources.zip` and copies it to the phone's Download folder (needs adb). Without `--install`, copy the zip yourself. Then on the phone: Kisekae > Kyocera files > Import.

The phone can also import a `system.img` or a full dump directly, without this script. Put it on the phone or a microSD card and pick it in the same place.

It accepts a full dump, a `system.img` (raw or sparse) or a folder with the unpacked system. `--folder NAME` writes separate files instead of a zip. Only the listed files are read, from the system partition. Your personal data is never opened.

These files belong to Kyocera, so PonyDroidOS doesn't include them. Please don't share them.
