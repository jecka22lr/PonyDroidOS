# Building PonyDroidOS R

You need Linux, about 250 GB of disk, 16 GB of RAM or more, and a **full dump of your own KYF42**. Nobody but us has built from this repository yet, so expect gaps and tell us about them.

1. Sync crDroid 11 into `~/crdroid` (branch `11.0` of [crdroidandroid/android](https://github.com/crdroidandroid/android)).
2. Follow `device/SETUP.md` for the extra repositories and the general Qualcomm files.
3. Get the kernel, [jecka22lr/android_kernel_kyocera_kyf42](https://github.com/jecka22lr/android_kernel_kyocera_kyf42) (branch `ponydroidos`), into `~/crdroid/kernel/kyocera/kyf42`.
4. Put the stock files a build needs in place. They stay on your computer, they're Kyocera's and Qualcomm's:

   ```
   python3 tools/get_stock_files.py kyf42_full.img
   ```

5. Build **Pony Camera** from its own repository (`./gradlew assembleRelease`), checked out two folders below this one's root (such as `src/PonyCamera`): it takes the shared look from `device/PonyLook`. Save the unsigned APK as `device/ponydroidos/apps/PonyCamera.apk`. Build the keyboard in `apps/EquestrianT9` the same way and save it as `EquestrianT9.apk`.
6. Copy `device/` to `~/crdroid/device/kyocera/kyf42`.
7. Apply our changes to Android:

   ```
   tools/apply_patches.sh ~/crdroid
   ```

   If a project "doesn't fit", check out the commit listed for it in `patches/series.txt`.

   LineageOS updated two projects for a newer Android core than crDroid 11 has. Take those changes back:

   ```
   git -C packages/services/Mms fetch --depth 12 github lineage-18.1 && git -C packages/services/Mms checkout 24c458e
   git -C packages/providers/ContactsProvider fetch --depth 12 github lineage-18.1 && git -C packages/providers/ContactsProvider revert --no-commit b65cdb8
   ```
8. Build, on Ubuntu 20.04 or in a container of it. The kernel compiler needs a `python` that is Python 2 (`ln -s python2 /usr/bin/python`). With less than 16 GB of RAM, set `ALLOW_NINJA_ENV=true JDK_JAVA_OPTIONS=-Xmx5g`:

   ```
   cd ~/crdroid && source build/envsetup.sh && breakfast kyf42 && KYF42_INLINE_KERNEL=true mka -j8 bootimage vendorimage systemimage productimage vbmetaimage
   ```

A folder `device/ponydroidos/private/` with the original pictures, marks and sounds of the phones is used only with `export PONY_OWN=true`. It is not in this repository, and a build made with it is for your own phone only: don't share those images.
