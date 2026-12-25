# Installing PonyDroidOS R

> **This is a prerelease for testers.** It has been installed on three phones. Things will break. Don't install it on a phone you need for emergencies.

Only for the **Kyocera GRATINA KYF42**. Not for the KYF31, KYF39, KYF43 or any other model.

Installing **erases everything on the phone**, and you do it at your own risk.

## You need

- a KYF42 with a charged battery
- a computer with [Google's platform tools](https://developer.android.com/tools/releases/platform-tools) (`adb` and `fastboot`)
- a USB cable that carries data
- a microSD card formatted as FAT32, and a card reader
- 8 GB of free space for the backup, 4 GB for the ROM

**On Windows,** PowerShell only finds `fastboot` if its folder is on your PATH. If it says that `fastboot` is not recognized, write the full path instead, for example `C:\platform-tools\fastboot.exe devices`.

Copy the commands from this page. Chat apps such as Discord can remove characters from them.

## 1. Make a full dump first

Don't skip this. The dump holds your phone's IMEI and radio calibration. They exist nowhere else, and it is your only way back to the original software.

Follow the [dump guide](ripper/README.md), let it check the file, and keep a second copy somewhere safe. Never share it.

## 2. Unlock the bootloader

This erases the phone too.

**Turn off the SIM lock first,** in the original software's settings. Do it before you install anything: PonyDroidOS keeps the phone's radio software, so a lock that is still on stays on.

1. In the phone's settings, turn on developer options (press OK on the build number seven times) and switch on **OEM unlocking**.
2. Put a text file named `FASTBOOT`, without an ending such as `.txt`, in the main folder of the microSD card. It contains one line:

   ```
   DEVKEYDL
   ```

   Remove the `NOTPUSH` file from the dump step, if it's still there. On Windows, PowerShell can do both, with your card's letter instead of `E:`:

   ```
   Remove-Item E:\NOTPUSH
   [IO.File]::WriteAllText("E:\FASTBOOT", "DEVKEYDL`n")
   ```

3. Turn the phone off. The card slot is under the battery: take the battery out, put the card in, put the battery back. Connect the cable and turn the phone on. The screen can stay blank. Check that the computer sees the phone:

   ```
   fastboot devices
   ```

4. Unlock it:

   ```
   fastboot oem unlock-go
   ```

5. Check that it says `unlocked: yes`. If it doesn't, don't go on:

   ```
   fastboot getvar unlocked
   ```

From now on the phone shows a warning at every start. That is normal. If the phone restarts by itself, get back to fastboot with the card before you go on.

**Never lock the bootloader again while PonyDroidOS is installed.** Nobody has tested it, and the phone might not start any more.

If the phone keeps restarting into a "No command" screen after unlocking, go back to fastboot and run:

```
fastboot format userdata
fastboot format cache
fastboot erase misc
```

### If fastboot stays on "waiting for any device"

- Check the card. The file has to be called exactly `FASTBOOT`, and `NOTPUSH` must be gone, otherwise the phone starts in EDL mode, which fastboot can't see.
- On Windows, the phone may need [Google's USB driver](https://developer.android.com/studio/run/win-usb). In Device Manager, update the phone's driver by hand and pick Android Bootloader Interface.

## 3. Install

Unpack the ROM and open a terminal in its folder. Check that the download is complete:

```
sha256sum -c SHA256SUMS
```

On macOS:

```
shasum -a 256 -c SHA256SUMS
```

On Windows, paste this in PowerShell instead. Every file has to say `OK`:

```
foreach ($line in Get-Content SHA256SUMS) {
  $h = $line.Substring(0, 64)
  $f = $line.Substring(66).Trim()
  if ((Get-FileHash $f).Hash -eq $h) { "$f OK" } else { "$f BAD" }
}
```

With the phone in fastboot, run these one at a time and wait for each `OKAY`. `system` takes the longest. If one fails, stop, leave the phone in fastboot and ask. Don't start the phone with only some of them installed.

```
fastboot flash boot boot.img
```

```
fastboot flash system system.img
```

```
fastboot flash vendor vendor.img
```

```
fastboot flash product product.img
```

```
fastboot flash vbmeta vbmeta.img
```

(Older versions of this guide added `--disable-verity --disable-verification` here. Leave them out: verification is already off in our `vbmeta.img`, and some versions of fastboot fail with `Failed to find AVB_MAGIC at offset: 0` when you use them.)

```
fastboot flash splash splash.img
```

This one erases your data. It is needed the first time, because the original system encrypts its data differently:

```
fastboot -w
```

If it stops with `Sparse mode is only supported for android` and `Cannot generate image for userdata`, your `fastboot` can't format the phone. This happens with the one from Ubuntu's packages. Erase these instead, and PonyDroidOS formats them at the first start:

```
fastboot erase userdata
```

```
fastboot erase cache
```

```
fastboot erase misc
```

Take the battery and the microSD card out, or delete the `FASTBOOT` file on it, otherwise the phone goes back to fastboot. Put the battery back and turn the phone on. (If the file is already gone, `fastboot reboot` does it too.)

The first start takes a few minutes.

## Updating later

The same steps without `fastboot -w`. Your data stays.

## Going back to the original software

Write your full dump back with [ky-edl](https://github.com/shuumaku/ky-edl). Use only the dump of this very phone.

## If it doesn't start

After a few failed starts the phone shows a red screen and saves its logs. Attach them to an issue, but read them first: logs can contain personal details.
