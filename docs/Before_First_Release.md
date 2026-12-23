# Before the first public release

Found on Dec 21 while preparing the public build. In order of how much trouble each can cause.

1. **Signing keys.** Made on Dec 21, in `~/crdroid/vendor/lineage-priv/keys` (folder readable by Jecka only, never in Git). Public builds use them automatically; other builds with `PONY_KEYS=true`. Still to do:
   - Two encrypted backups in different places: `bash ~/kyf42-hal/publish/backup-keys.sh /path/to/usb-stick`. Losing the keys means nobody can update without a factory reset. Leaking them means anyone can make apps with system rights.
   - Try the change of keys on Jecka's phone before testers get a build. Android 11 accepts new keys for system apps and keeps the data (PackageManagerService, "signature changed; retaining data"), so it should work without a factory reset. Untested. Back up the phone first.
   - Before that, remove the copies of our apps installed over adb: they carry the old key. On her phone on Dec 21: Launcher3 and accent.ink.
   - After each public build: `python3 tools/image_certs.py` must say "no public keys".
2. **Your computer's adb key.** It's in the device tree and in your own images. Public builds leave it out since K10h. The file must not go into the public repository either.
3. **adb asks first.** Public builds show "Allow USB debugging?" again since K10h. Yours keep skipping it.
4. **SELinux is permissive.** Fine for us, weak for others. Make it enforcing, or say so clearly. The README draft says so.
5. **Kyocera's files.** Out of public builds since K10h (`PONY_PUBLIC=true`). They're still in the device tree's folders and must stay out of the public repository. Vendor drivers are the usual grey area: most ROMs keep them in a separate repository, extracted with a script.
6. **Kernel source.** GPL 2.0: publish the exact source of each kernel we ship.
7. ~~Licence~~ Done Dec 21: GPL 3.0 or later for our own work (Jecka: nothing closed), see `LICENSING.md`.
8. **Installation guide**, tried by someone other than Jecka, with the full-dump step first.
9. **Never build public and private into the same output without cleaning.** Leftover files stay in the image. A public build needs `m installclean` first, then a check that nothing of Kyocera's is in it.
10. **Fonts** with brand names (Google Sans, Samsung One, Nokia Pure): check or drop.
11. **Commit email:** use GitHub's noreply address.
12. **StarX-2401's permission.** Outer Lab builds on their kyf42-subdisplay, used with permission. Ask whether that covers publishing the source, and doing so under GPL 3.0.
13. **Build `user`, not `userdebug`.** `userdebug` leaves adb root and `ro.debuggable=1` on. Never tried on this phone yet: test it before the release. See `docs/KERNEL-SECURITY.md`.

14. **Boot screen.** `splash-ponydroid.img` has to be in the release next to the other images, with its own flash line. Without it a phone keeps showing GRATINA first. The file is 1.2 MB of our own picture behind the 512 byte header of the stock one.
15. **Statistics to crDroid** are off since K10x. Check on a fresh install that nothing asks for them.

## On the day

1. Answer the open points above. Add `LICENSE`.
2. Settings > General > Change visibility > Public, for PonyDroidOS, PonyCamera and PonyPointer.
3. Settings > Security: switch on private vulnerability reporting. The conduct and security pages point there, and it only exists on public repositories.
4. Settings > General > Features: tick Sponsorships, so the Ko-fi button shows.
5. Settings > Branches: protect `main`.
6. Fill in "Installation" in the README and publish the release with checksums.
7. Post about the first prerelease on XDA Developers (Jecka, Dec 22). Claude drafts it, Jecka posts it: features, VoLTE (works, depends on the carrier), known issues (4G bands, no Wi-Fi calling), what a dump is and why to make one first, flashing steps, screenshots, credits, links to the source. A ROM with a kernel needs its kernel source linked. Read XDA's current forum rules before writing it, and look for a KYF42 or Kyocera section.

Tell buyers before they install: the KYF42 reports 4G bands 1, 3, 17 and 18 only. In Europe that means 1800 and 2100 MHz, no band 20 or 28, so 4G (and VoLTE) can be weak indoors.

## Verified boot (dm-verity), checked Dec 23, 2026

Off on purpose: `vbmeta.img` is built with flags 3 (`BoardConfig.mk:146`), the phone reports `verifiedbootstate=orange` (unlocked). The kernel supports it and the build already adds the hash trees to the images. Turning it on would mean: `vbmeta` has to be flashed together with every system, vendor or product image, any change to those partitions (root by editing files too) stops the phone from starting normally, and reading gets a bit slower. With an unlocked bootloader someone can replace `vbmeta` as well, so the gain is small. Say in the public text that it is off. Never tell people to lock the bootloader with our ROM on it: whether Kyocera's bootloader accepts our own key was never tested, and a refusal could leave the phone unable to start.
