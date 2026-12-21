# microG

PonyDroidOS ships without Google Play services. microG's GmsCore and FakeStore
are built into `/product/priv-app` instead, with the privileged allowlist that
lets them use signature spoofing on crDroid.

The APKs are not in this repository. Put these two files here before building:

- `GmsCore.apk` — `com.google.android.gms-*.apk` from the [microG releases](https://github.com/microg/GmsCore/releases) (the standard, not `-hw`)
- `FakeStore.apk` — `com.android.vending-*.apk` from the same release

Both are Apache License 2.0. Build with `PONY_MICROG=false` to leave them out.

crDroid 11 supports signature spoofing through `android.permission.FAKE_PACKAGE_SIGNATURE`;
the permission is granted by the allowlist above. Location uses the same package name
(`com.google.android.gms`) that `device/gps/etc/izat.conf` already expects.
