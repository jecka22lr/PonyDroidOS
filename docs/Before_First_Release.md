# Before the first public release

Found on Dec 21 while preparing the public build. In order of how much trouble each can cause.

1. **Own signing keys.** The ROM is signed with Android's public test keys, which anybody can download. An app signed with them gets system rights on every phone that runs our build. Make our own keys once, keep them off GitHub and backed up in two places. Do it before the first release: changing them later means a factory reset for everyone.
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
13. **Build `user`, not `userdebug`.** `device/SETUP.md` currently says `userdebug`, which leaves adb root and `ro.debuggable=1` on. Use a `user` build for releases.
14. **microG APKs.** Check that GmsCore.apk and FakeStore.apk come from the official microG release and match its checksums before shipping them in `/product/priv-app`. See `docs/KERNEL-SECURITY.md`.

## On the day

1. Answer the open points above. Add `LICENSE`.
2. Settings > General > Change visibility > Public, for PonyDroidOS, PonyCamera and PonyPointer.
3. Settings > Security: switch on private vulnerability reporting. The conduct and security pages point there, and it only exists on public repositories.
4. Settings > General > Features: tick Sponsorships, so the Ko-fi button shows.
5. Settings > Branches: protect `main`.
6. Rewrite "Get it" in the README and publish the release with checksums.
