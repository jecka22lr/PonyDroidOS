# SIM card status

Settings, About phone, SIM card status. It does what Kyocera's own page on the KYF42 does: it asks KDDI whether the SIM lock of this
phone may go, and hands their signed answer to the modem. KDDI decides. There is no way around the lock here, and none is wanted.

Read from the stock system (`KcSimLockManagement`, `libril-qc-hal-qmi.so`, `libqmiservices.so`), nothing of it is copied.

**Question**, HTTPS POST to `slcs.device.kddi.ne.jp/SIM/servlet/SimServlet/`: byte 0x10, short length, byte 34, IMEI and "0" as 16 letters,
short 0, 1318 bytes of filling.

**Answer**: byte, short, int status, short + words, then short + lock, short + seal. The seal has 14 bytes head, version (short, 2 bytes,
short + certificate, byte), short + signature. The signature (RSA, SHA-256) is over
`SHA256( SHA256(version) + SHA256( lock from byte 20 to its last field but two + first 14 digits of the IMEI + head ) )`.
`SimPolicy.java` checks it, with a test beside it in `PonyTweaks/test`. An answer that isn't signed for this phone is never used.

**Modem**, QMI service 11 (UIM), `/vendor/bin/ponysim`: 0x84 reads carrier, state and name (field 1: slot, one byte; answer in field 0x10:
byte, byte, byte + name). 0x83 sets the lock (field 1: short + data, at most 2048 bytes). Both are Kyocera's and in no other library.

Not tried yet with a phone KDDI has approved.
