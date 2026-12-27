<p align="center"><img src="images/hero.webp" alt="PonyDroidOS R on the KYF42, open with the lock screen and closed with the clock on the outer screen" width="900"></p>

<p align="center">
<b><a href="https://jecka22lr.github.io/PonyDroidOS/">Website</a></b> &nbsp;|&nbsp;
<b><a href="https://github.com/jecka22lr/PonyDroidOS/releases">Download</a></b> &nbsp;|&nbsp;
<b><a href="INSTALL.md">Install</a></b> &nbsp;|&nbsp;
<b><a href="https://discord.gg/qkkRQFtv8z">Discord</a></b> &nbsp;|&nbsp;
<b><a href="https://ko-fi.com/jecka22lr">Ko-fi</a></b>
</p>

PonyDroidOS R is a custom ROM for the Kyocera GRATINA KYF42, an au flip phone from Japan. It is based on crDroid (Android 11) and the system applications work entirely without the pointer.

This is a work in development. Here be ponies, bugs, and possibly a couple annoyances. VoLTE works on the one carrier it has been tested with. Others are untested. Without it, calls need a 3G or 2G network. The first prerelease is for testers: see [Releases](https://github.com/jecka22lr/PonyDroidOS/releases).

## Themes
Settings > Themes is a grid of 45 themes with the colours of real phones, from Classic Blue to Aquarium, Halloween and Blue Paris. OK puts one on. A theme changes colours and pictures; where things are and how the phone works stays the same.

A theme is a folder with a `theme.txt` and pictures, so you can bring your own: put it (or a zip of it) in the folder `Themes` of the phone, or choose another folder under Settings > Themes. The folder is read again each time that list opens: what is new there appears, what is gone leaves. The pictures and sounds of the original phones belong to their makers and are not in this repository. A public build has the colours; its menu shows the apps' own icons, its lists only names, and the status bar keeps Android's marks.

Settings > Wallpaper has photos of Japan from the 2000s ([credits](device/ponydroidos/wallpapers/CREDITS.md)) and takes your own.

Settings > Lock screen clock has eight clocks of old phones. A public build has only the plain one.

Plugged into a PC, the phone shows its files (Themes, Music, Movies, DCIM) without asking. With a PIN set, unlock it first.

## The outer screen

<img src="images/spin.gif" alt="The phone turns, closes and shows the clock on its outer screen" width="280" align="right">

The small screen on the lid is there to be used. With the lid closed, everything is controlled with the side key:

- clocks, music and lyrics
- a timer and a voice recorder
- 14 games
- the camera's viewfinder

<img src="images/subdisplay.png" alt="Outer screen clocks and charging screen" width="500">

<br clear="right">

## Keys and pointer
The keys around the d-pad do what is printed on them, as in [Kyocera's guide](https://www.kyocera.co.jp/prdct/telecom/consumer/support/kyf42/guide/01/guide01.html):

| Key | Press | Hold |
|---|---|---|
| Book | Phone book | New contact |
| Camera | Camera | Files |
| Mail | Messages | New message |
| Browser | Browser | Tools, all other apps |
| End | Closes, then the lock screen | The important settings, press End again to close them |

On the lock screen the three bottom keys open an app of your choice; hold one to choose it. Hold OK in a page to scroll with the d-pad.

The bar at the bottom says what the four keys around the d-pad and OK do in the app you are in, as on Kyocera's phones. It leaves only for full screen video. In web pages and apps made for a touchscreen an arrow appears by itself: the d-pad moves it, OK taps, holding OK switches to scrolling and back. Holding F3 switches it on or off anywhere. Bar and pointer are part of the system, not an app.

## What is not in it
Of Android only what apps and calls need is left. Gone: its home screen, setup wizard, backup, printing, work profiles, all languages but English and Japanese, most ring tones, earthquake and tsunami alerts from the network, and the tools for tracing and debugging Android itself.

## Apps

| App | What it does |
|---|---|
| **Pony Camera** | Camera and gallery made for the keypad, based on Open Camera. |
| **Tweaks** (in Settings) | Change what each key does, sound profiles. |
| **EquestrianT9** | TT9, slimmed down and now with a proper writing engine for Japanese users, as Japanese input is largely inspired by Google's open implementation and OpenWnn. |
| **Files** and **Reader** | Files unpacks archives, Reader opens documents such as PDF, Word and Markdown. |
| **Everyday apps** | Contacts, Messages, Phone, Music, Clock, Calendar, Calculator and Recorder: small, made for the keypad, and they follow the theme. |

<p align="center"><img src="images/apps.png" alt="Themes and Outer Lab" width="750"></p>

## Known issues

- VoWiFi (Wi-Fi calling) is an inconclusive WIP as of right now.
- SELinux is permissive and verified boot is off, so apps are less strictly separated than on a normal phone.
- The internal storage isn't encrypted.
- The phone shows a warning about the unlocked bootloader at every start.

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
- Austin Auyeung: [C9](https://github.com/austinauyeung/C9), the pointer of earlier versions
- Dimo Karaivanov: [Traditional T9](https://github.com/sspanak/tt9)
- Dimowner: [Audio Recorder](https://github.com/Dimowner/AudioRecorder)
- StarX-2401: kyf42-subdisplay
- Coffixinie: pony artwork

The full list is in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

This project was a mix of vibecoding, LLM-assisted code, and human code review and creation. It is not affiliated with Kyocera, KDDI or Google. I will more than gladly accept any and all replacements for AI generated assets or poor AI code with better, human-made assets and code (as long as it is not a straight reupload or recolor of copyrighted assets).

## License

GPL 3.0 or later for our own code. Third-party parts keep their own licenses. See [LICENSING.md](LICENSING.md).
