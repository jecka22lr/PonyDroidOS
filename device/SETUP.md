# KYF42 crDroid 11 tree: setup

Device tree for the Kyocera GRATINA KYF42 (QM215, board FUJI05 rev10).
Forked from moto-msm89xx/android_device_motorola_msm8937-common (lineage-18.1).

For the full build steps and required stock files see [docs/BUILDING.md](../docs/BUILDING.md).

## 1. Put the device tree in place

Copy `device/` from this repository to `~/crdroid/device/kyocera/kyf42`:

    mkdir -p ~/crdroid/device/kyocera
    cp -a device ~/crdroid/device/kyocera/kyf42

## 2. Extra repos (local manifest)

Save as `~/crdroid/.repo/local_manifests/kyf42.xml`, then `repo sync -c --no-tags external/bson system/qcom`:

    <?xml version="1.0" encoding="UTF-8"?>
    <manifest>
      <remote name="los" fetch="https://github.com/LineageOS" revision="lineage-18.1" />
      <project path="external/bson" name="android_external_bson" remote="los" />
      <project path="system/qcom" name="android_system_qcom" remote="los" />
    </manifest>

## 3. Generic Qualcomm blobs (64-bit msm8937, Android 11)

TheMuppets' Motorola repo covers every Motorola device, so only check out
the msm8937-common folder:

    cd ~/crdroid/vendor
    git clone --depth 1 --filter=blob:none --sparse -b lineage-18.1 \
        https://github.com/TheMuppets/proprietary_vendor_motorola motorola
    cd motorola && git sparse-checkout set msm8937-common

## 4. Kyocera blobs from your own dump

See README-dump.md: carve system/vendor/product out of kyf42_full.img,
mount them read-only, then from ~/crdroid:

    ./device/kyocera/kyf42/extract-files.sh ~/kyf42-stock

proprietary-files.txt is still a seed list. Send the listing of the stock
vendor image so it can be completed (camera, sensors, outer display, audio).

## 5. Build

Follow docs/BUILDING.md. In short, from the ROM source root:

    source build/envsetup.sh
    breakfast kyf42
    KYF42_INLINE_KERNEL=true mka -j8 systemimage productimage bootimage

## Flashing (later, once it builds)

From fastboot (SD card FASTBOOT trick):

    fastboot flash boot boot.img
    fastboot flash system system.img
    fastboot flash vendor vendor.img
    fastboot flash product product.img
    fastboot --disable-verity --disable-verification flash vbmeta vbmeta.img
    fastboot -w        # format data: stock data is encrypted differently

Keep kyf42_full.img: ky-edl can put the whole phone back.

## Notes

- Kernel: built from `kernel/kyocera/kyf42` with `KYF42_INLINE_KERNEL=true`;
  our changes are in the kernel's own repository, see `patches/KERNEL.md`
  (K11a: it used to be one patch).
- Wi-Fi: prima is built into the kernel, the HAL writes "sta" to
  /sys/module/wlan/parameters/fwpath (no module).
- Legacy system-as-root, exactly like stock (boot.img has no ramdisk).
- SELinux is permissive for bring-up; see `docs/KERNEL-SECURITY.md`.
- Bottom key row = Back / Home / Recents (keylayout/gpio-keys.kl).
