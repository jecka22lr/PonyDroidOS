# Building PonyDroidOS R

You need Linux, about 250 GB of disk, 16 GB of RAM or more, and a **full dump of your own KYF42**. Nobody but us has built from this repository yet, so expect gaps and tell us about them.

1. Sync crDroid 11 into `~/crdroid` (branch `11.0` of [crdroidandroid/android](https://github.com/crdroidandroid/android)).
2. Follow `device/SETUP.md` for the extra repositories and the general Qualcomm files.
3. Get the kernel, [ichigoleite-keitai-works/android_kernel_kyocera_kyf42](https://github.com/ichigoleite-keitai-works/android_kernel_kyocera_kyf42), into `~/crdroid/kernel/kyocera/kyf42`.
4. Put the stock files a build needs in place. They stay on your computer, they're Kyocera's and Qualcomm's:

   ```
   python3 tools/get_stock_files.py kyf42_full.img
   ```

5. Build **Pony Camera** and **Pony Pointer** from their own repositories (`./gradlew assembleRelease`). Save the unsigned APKs as `device/ponydroidos/apps/PonyCamera.apk` and `C9.apk`. [Traditional T9](https://github.com/sspanak/tt9) goes next to them as `TT9.apk`.

   For microG (the default instead of Google Play services), download the standard (not `-hw`) `com.google.android.gms-*.apk` and `com.android.vending-*.apk` from [microG releases](https://github.com/microg/GmsCore/releases) and save them as `device/ponydroidos/microg/GmsCore.apk` and `FakeStore.apk`. Build with `PONY_MICROG=false` to leave microG out.
6. Copy `device/` to `~/crdroid/device/kyocera/kyf42`.
7. Apply our changes to Android:

   ```
   tools/apply_patches.sh ~/crdroid
   ```

   If a project "doesn't fit", check out the commit listed for it in `patches/series.txt`.
8. Build, on Ubuntu 20.04 or in a container of it:

   ```
   cd ~/crdroid && source build/envsetup.sh && breakfast kyf42 && KYF42_INLINE_KERNEL=true mka -j8 systemimage productimage bootimage
   ```

`PONY_PUBLIC` is on here: no Kyocera sounds, wallpapers or icons, no test tools. Don't switch it off, those files aren't in this repository.
