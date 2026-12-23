<p align="center"><img src="images/hero.webp" alt="PonyDroidOS R on the KYF42, open with the lock screen and closed with the clock on the outer screen" width="900"></p>

<p align="center">
<b><a href="https://jecka22lr.github.io/PonyDroidOS/">Website</a></b> &nbsp;|&nbsp;
<b><a href="https://github.com/jecka22lr/PonyDroidOS/releases">Download</a></b> &nbsp;|&nbsp;
<b><a href="INSTALL.md">Install</a></b> &nbsp;|&nbsp;
<b><a href="https://discord.gg/qkkRQFtv8z">Discord</a></b> &nbsp;|&nbsp;
<b><a href="https://ko-fi.com/jecka22lr">Ko-fi</a></b>
</p>

PonyDroidOS R is a custom ROM for the Kyocera GRATINA KYF42, an au flip phone from Japan. It is based on crDroid (Android 11) and the system applications work entirely without the pointer.

This is a work in development. Here be ponies, bugs, and possibly a couple annoyances. The first prerelease is for testers: see [Releases](https://github.com/jecka22lr/PonyDroidOS/releases).

## Themes

Kisekae is a theming app with themes based on Android 1.6 to 13, on Japanese phones from 2005 and 2010, and Flipped, which looks like the project's website. A theme changes the icons, status bar, lock screen, home screen and font.

<p align="center"><img src="images/icons.png" alt="App icons of the 1.6, 2.3, 4.4, 5.1, 2005 and 2010 themes" width="640"></p>

## The outer screen

<img src="images/spin.gif" alt="The phone turns, closes and shows the clock on its outer screen" width="280" align="right">

Outer Lab puts the small screen on the lid to use. With the lid closed, everything is controlled with the side key:

- clocks, music and lyrics
- a timer and a voice recorder
- 14 games
- the camera's viewfinder

<img src="images/subdisplay.png" alt="Outer screen clocks and charging screen" width="500">

<br clear="right">

## Apps

| App | What it does |
|---|---|
| **Pony Camera** | Camera and gallery made for the keypad, based on Open Camera. |
| **Pony Pointer** | A mouse pointer for apps that need touch, based on C9. |
| **Tweaks** | Change what each key does, sound profiles, torch gesture. |
| **Pony Conky** | A home screen widget with clock, battery, memory, weather and more, inspired by conky. |
| **EquestrianT9** | TT9, slimmed down and now with a proper writing engine for Japanese users, as Japanese input is largely inspired by Google's open implementation and OpenWnn. |
| **Files** and **Reader** | Files unpacks archives, Reader opens documents such as PDF, Word and Markdown. |
| **Everyday apps** | Contacts, Messages, Phone, Music, Clock, Calendar, Calculator and Recorder: small, made for the keypad, and they follow the theme. |

<p align="center"><img src="images/apps.png" alt="Kisekae, the theme list and Outer Lab" width="750"></p>

## Known issues

- After a clean install of prerelease 1 or its hotfix 1, charging stops at 85%. To charge to 100%, open Tweaks > Battery, turn "Battery care: stop at 85%" on, then off again. This will be fixed in the next release.
- VoLTE works on the one carrier it has been tested with. Others are untested. Without it, calls need a 3G or 2G network.
- VoWiFi (Wi-Fi calling) is an inconclusive WIP as of right now.
- The phone only supports 4G bands 1, 3, 17 and 18. In Europe that means no band 20 or 28, so 4G can be weak indoors. This is a limit of the phone, not of the ROM.
- SELinux is permissive and verified boot is off, so apps are less strictly separated than on a normal phone.
- The internal storage isn't encrypted.
- The phone shows a warning about the unlocked bootloader at every start.
- There is no automatic brightness, because the phone has no light sensor.

## Installation

Follow [INSTALL.md](INSTALL.md). It erases the phone, and it needs a full dump first. Downloads are on the [Releases](https://github.com/jecka22lr/PonyDroidOS/releases) page.

If you have a KYF42, make a full dump of it now, even if you don't install anything. The dump contains your IMEI and radio calibration, which can't be recovered from anywhere else.

Kyocera's ringtones, wallpapers and stickers are not included. You can extract them from your own dump with the [ripper](ripper/).

## Contributing

- [Translating](TRANSLATING.md)
- [Bug reports and code](CONTRIBUTING.md)
- [Building](docs/BUILDING.md)

## Credits

- [crDroid](https://crdroid.net) and [LineageOS](https://lineageos.org)
- Mark Harman: [Open Camera](https://opencamera.org.uk)
- Austin Auyeung: [C9](https://github.com/austinauyeung/C9)
- Dimo Karaivanov: [Traditional T9](https://github.com/sspanak/tt9)
- Dimowner: [Audio Recorder](https://github.com/Dimowner/AudioRecorder)
- StarX-2401: kyf42-subdisplay
- Coffixinie: pony artwork

The full list is in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

This project was a mix of vibecoding, LLM-assisted code, and human code review and creation. It is not affiliated with Kyocera, KDDI or Google. I will more than gladly accept any and all replacements for AI generated assets or poor AI code with better, human-made assets and code (provided it is actually better).

## License

GPL 3.0 or later for our own code. Third-party parts keep their own licenses. See [LICENSING.md](LICENSING.md).
