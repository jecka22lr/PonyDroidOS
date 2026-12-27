# PonyDroidOS architecture

How the ROM is put together, and what the SH-06A interface work ([inventory](docs/SH-06A-REFERENCES.md)) reuses, changes, replaces or removes.
Read from the source on 2026-12-26 (branch `keitai-ux`). Anything not measured on a phone says so.

## Base

- Android 11 (API 30), crDroid 11.0 on LineageOS 18.1. Product `lineage_kyf42`, built as `userdebug`.
- This repository is not a full Android tree. It holds the device folder (`device/`, goes to `device/kyocera/kyf42`), two Gradle apps (`apps/`)
  and one patch per changed Android project (`patches/`, with the exact commit each fits in `patches/series.txt`).
- Kyocera KYF42: Qualcomm QM215 (built as msm8937), 64-bit with 32-bit apps, 1 GB RAM, 480x854 at density 240, no touch,
  outer OLED 128x36, keys F1/F2/F3, d-pad, number keys, side key. Kernel 4.9 from its own repository, `kyf42_defconfig`.

## Partitions

| Partition | Size, bytes | Format | Image now | Published release |
|---|---|---|---|---|
| boot | 33,554,432 | header v1, system-as-root | 33,554,432 | 33,554,432 |
| system | 1,048,576,000 | squashfs, lz4 | 586,305,960 | 633,356,724 |
| vendor | 471,859,200 | ext4 | 274,657,512 | 274,686,184 |
| product | 608,174,080 | ext4 | 324,235,520 | 366,076,172 |
| vbmeta | | flags 3 (checks off) | 8,192 | 8,192 |

The image columns are the flashable files (vendor and product sparse). Recovery, dtbo, modem, persist and calibration partitions are never written.
Data is f2fs, not encrypted. No A/B slots.

## Boot

1. Bootloader starts `boot`; init mounts system from the kernel command line, then vendor and product.
2. `ponyfailsafe` (from `early-fs`) watches the start. If it fails it shows a red screen and offers the logs as a USB drive, PONYLOGS.
3. Hardware services (no motion sensors, on purpose): light, vibrator (own small HALs), thermal-engine, vm_bms, gatekeeper, keymaster, Qualcomm audio, camera and radio from the phone's own files.
4. Zygote is 64-bit; the 32-bit one starts only when an app needs it (`ZygoteProcess`, `PONY_SECOND_ON_DEMAND`).
5. PonyOuterLab is persistent, PonyMenu is the home app. `ponydefaults` runs once the start is complete.

## Updates and recovery

Updates are flashed with fastboot (`INSTALL.md`). PonyUpdate only looks for new releases and links to them; it installs nothing.
The recovery partition keeps Kyocera's own recovery. The way back is the owner's dump.

## Interface

| Part | Where | What it is |
|---|---|---|
| Home, main menu, Tools | `device/PonyMenu` | own app, 3x4 cells, no background service |
| Look | `device/PonyLook` | colours, plates, key bar; compiled into every own app and SystemUI |
| Status bar, notifications, End-key panel, lock screen | `patches/frameworks_base.patch` | crDroid's SystemUI with PonyMarks, PonyShade, PonyQuick, PonyPanel, PonyLock, PonyLockHost |
| Settings | `patches/packages_apps_Settings.patch` | Android's Settings, reworked; five classes and the texts of crDroid's pages are in it, the rest of crDroidSettings isn't built |
| Themes, first start | `device/PonySetup` | writes overlays and settings |
| Outer screen | `device/PonyOuterLab` | draws the 128x36 panel straight to the driver; one persistent service |
| Recents | `patches/frameworks_base.patch` | PonyRecents in SystemUI; Launcher3 is not in the ROM |
| Key guide, pointer | `patches/frameworks_base.patch` | `PonyKeys` in system_server: one small window and one surface, no process. Apps say their keys through the window title (`KeyBar`) |
| Removed parts of Android | `device/removepackages/Android.mk`, `ponydroidos-nohw.xml`, `PRODUCT_LOCALES`, `PONY_KEEP_SOUNDS` | each can be put back by deleting its name |
| Calls | PonyPhone (`CallService`, `CallScreen`); `packages/apps/Dialer` only when chosen in the phone's settings | Android's call screen can record |
| Own apps | `device/Pony*`, `apps/` | messages, contacts, phone, music, clock, calendar, files, reader, calculator, recorder, keyboard and others |

## Resource overlays

- Build time: `overlay`, `overlay-lineage`, `overlay-public`.
- Switched while running: `PonyAccent*` (colours), `PonySbSize*` (status bar height), PonyWifiOverlay,
  CarrierConfig, Tethering and Wifi.

- Always on: `PonyParts` replaces what Android draws itself in every app: tick boxes, switches, buttons, fields, lists, menus, waiting marks.
- The status bar is one view (`PonyMarks`) that draws the theme's own marks and the clock. Every list of ours is a `PonyList`. The system font is M PLUS Rounded 1c (`base/data/fonts/fonts.xml`).

## Performance work already there

`go_defaults`, `low_ram`, tuned lmkd (kills by memory pressure), zram 1 GB, jemalloc set for small memory (`MALLOC_SVELTE`), blur off,
32-bit zygote on demand, animator scales 0, boot boost and pruning scripts, no SecureElement/WAPPush/QuickAccessWallet.

## Changed Android projects

Files changed per patch: frameworks/base 142, Settings 92, lineage-sdk 52,
SettingsIntelligence 12, Dialer 10, Telephony 7, then 16 projects with 1 to 6 files each.

## Building

Ubuntu 20.04 (a chroot is enough). `lunch lineage_kyf42-userdebug`, then `bootimage systemimage vendorimage productimage vbmetaimage`.
Stock files come from the owner's dump (`tools/get_stock_files.py`), patches go in with `tools/apply_patches.sh`. Full steps: `docs/BUILDING.md`.
Two apps in `apps/`, plus Pony Camera, are built with Gradle beforehand. Everything is signed with the build's platform key;
a build signed with another key than the installed one was accepted without a wipe on our phone.

## Verdict for the SH-06A interface

| Part | Verdict | Why |
|---|---|---|
| Kernel, HALs, radio, sound, failsafe, performance settings | reuse | nothing to do with the look |
| PonyLook | modified (done) | one place that reaches every own app, SystemUI, the browser and the camera |
| PonyMenu | modified (done) | 3 x 4 grid with the pictures of the theme |
| SystemUI Pony* classes | modified (done) | marks, clock and lists of the theme |
| Settings | modified (done) | numbered lists with a full-width bar |
| Menu icons, ten themes | replaced (done) | 23 themes with pictures of their own |
| `PonyIcons*` battery and signal packs | removed (done) | the marks are pictures in the theme folder |
| Outer clock faces | replaced (done) | 46 faces became the SH-06A's five |
| Launcher3 | removed (done) | recents are our own |
| Theme changing the outer clock | removed (done) | it overwrote the owner's choice |

## Before and after

| | Published release | 2026-12-26 build | After the SH-06A work |
|---|---|---|---|
| system + product image | 999,432,896 | 910,541,480 | to be measured |
| Outer screen app, Java lines | 10,723 | 8,112 | 7,298 after the clock change |
| Free RAM after start, idle drain | not measured | not measured | needs USB debugging on the phone |
