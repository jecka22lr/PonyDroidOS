# Installing PonyDroidOS R

> **This is a prerelease for testers.** It has been used on one phone. Things will break. Don't install it on a phone you need for emergencies.

Only for the **Kyocera GRATINA KYF42**. Not for the KYF31, KYF39, KYF43 or any other model.

Installing **erases everything on the phone**, and you do it at your own risk.

## You need

- a KYF42 with a charged battery
- a computer with [Google's platform tools](https://developer.android.com/tools/releases/platform-tools) (`adb` and `fastboot`)
- a USB cable that carries data
- a microSD card formatted as FAT32, and a card reader
- 8 GB of free space for the backup, 4 GB for the ROM

## 1. Make a full dump first

Don't skip this. The dump holds your phone's IMEI and radio calibration. They exist nowhere else, and it is your only way back to the original software.

Follow the [dump guide](ripper/README.md), let it check the file, and keep a second copy somewhere safe. Never share it.

## 2. Unlock the bootloader

This erases the phone too.

1. In the phone's settings, turn on developer options (press OK on the build number seven times) and switch on **OEM unlocking**.
2. Put a text file named `FASTBOOT`, without an ending such as `.txt`, in the main folder of the microSD card. It contains one line:

   ```
   DEVKEYDL
   ```

   Remove the `NOTPUSH` file from the dump step, if it's still there.
3. Turn the phone off. The card slot is under the battery: take the battery out, put the card in, put the battery back. Connect the cable and turn the phone on. The screen can stay blank. Check that the computer sees the phone:

   ```
   fastboot devices
   ```

4. Unlock it:

   ```
   fastboot oem unlock-go
   ```

From now on the phone shows a warning at every start. That is normal. If the phone restarts by itself, get back to fastboot with the card before you go on.

**Never lock the bootloader again while PonyDroidOS is installed.** Nobody has tested it, and the phone might not start any more.

## 3. Install

Unpack the ROM and open a terminal in its folder. Check that the download is complete:

```
sha256sum -c SHA256SUMS
```

(On Windows, `certutil -hashfile system.img SHA256` prints one checksum to compare.)

With the phone in fastboot, run these one at a time and wait for each `OKAY`. If one fails, stop and ask.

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
fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img
```

```
fastboot flash splash splash.img
```

This one erases your data. It is needed the first time, because the original system encrypts its data differently:

```
fastboot -w
```

Take the battery and the microSD card out, or delete the `FASTBOOT` file on it, otherwise the phone goes back to fastboot. Put the battery back and turn the phone on. (If the file is already gone, `fastboot reboot` does it too.)

The first start takes a few minutes.

## Updating later

The same steps without `fastboot -w`. Your data stays.

## Going back to the original software

Write your full dump back with [ky-edl](https://github.com/shuumaku/ky-edl). Use only the dump of this very phone.

## If it doesn't start

After a few failed starts the phone shows a red screen and saves its logs. Attach them to an issue, but read them first: logs can contain personal details.
