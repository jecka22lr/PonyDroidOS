# Kernel privacy and security notes

The KYF42 runs a 4.9.227 kernel (Qualcomm msm8937/QM215 tree) with the PonyDroidOS
patch in `patches/kernel_kyocera_kyf42.patch`. Linux 4.9 is end-of-life, so it
does not receive upstream security fixes and cannot be made "secure" from the
device tree alone. Treat the phone as a device for trusted apps and trusted
storage, and keep the remaining work below on the list.

## What the patch adds

- PSI for lmkd, zstd zram and zram writeback.
- The arter97 exFAT 5.8.2 backport (`CONFIG_EXFAT_FS=y`).
- USB host (`CONFIG_USB_STORAGE`, `CONFIG_USB_HID`, `CONFIG_HID_GENERIC`) and
  dual-role Type-C support.
- PonyDroidOS sysfs nodes: `pony_rgb`, `pony_current`, `pony_brightness`,
  `pony_boost` and `pony_thermal_uevents`.
- A smaller kcjlog reserved area for ramoops, and less chatty LED/thermal code.

## Hardening in this tree

- `device/ponydroidos/init/ponydroidos-hardening.sh` runs at boot completed and
  sets, when the kernel exposes them: `kptr_restrict=1`, `dmesg_restrict=1`,
  `perf_event_paranoid=3`, `unprivileged_bpf_disabled=1`, `bpf_jit_harden=2`,
  `yama.ptrace_scope=2`, `randomize_va_space=2`, protected hardlinks/symlinks,
  `suid_dumpable=0` and `kexec_load_disabled=1`.
- `CONFIG_IPC_LOGGING` is off, `CONFIG_ANDROID_LOW_MEMORY_KILLER` is off in
  favour of lmkd, and USB host is restricted to the DRP path the charger
  driver enables.
- The root helpers that copy user files reject symlinks before touching them.

## Still open

- **SELinux is permissive** (`androidboot.selinux=permissive` in
  `device/BoardConfig.mk`). This is the largest remaining hole: the sysctls and
  file checks above are defence in depth, not a replacement for enforcing
  SELinux.
- **AVB verification is disabled** (`BOARD_AVB_MAKE_VBMETA_IMAGE_ARGS += --flags 3`).
  The bootloader will not detect a modified system/product image. Release
  builds also still use the public test keys and the AOSP test recovery key.
- **Release builds should not be userdebug.** `device/SETUP.md` uses
  `lineage_kyf42-userdebug`, which keeps `ro.debuggable=1` and adb root. A
  public release should be a `user` build with its own signing keys.
- **Old kernel and old parsers.** The exFAT 5.8.2 driver, USB storage/HID and
  the vendor drivers are not getting 4.9 backports. A malicious SD card or USB
  device is a kernel attack surface; prefer your own cards and devices. The
  `CONFIG_SLUB_DEBUG=y` option was added for slabinfo and can be dropped from
  production builds if nothing needs it.
- **Debug information.** `/sys/kernel/debug` is mounted 0755 by `init.qcom.rc`,
  `CONFIG_IKCONFIG_PROC=y` exposes the kernel config, and `CONFIG_KALLSYMS_ALL=y`
  keeps all symbols in the image. `kptr_restrict` limits pointer leaks, but
  debugfs and config.gz are still readable by unprivileged processes on a
  permissive system.
- **Crash logs contain private data.** pstore/ramoops, kcjlog and the failsafe
  mode can save dmesg/logcat and package lists to `FATALlogs/` on storage.
  Those files are meant for bug reports; check them before sharing.
- **microG is supplied as an APK.** Verify the GmsCore and FakeStore APKs come
  from the official microG release and match its checksums/signature. The
  build does not download or verify them.
