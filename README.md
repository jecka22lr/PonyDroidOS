# PonyDroidOS R

**Android 11 for the Kyocera GRATINA KYF42**, the au flip phone. 64-bit, fully driven by the keypad, and dressed up as any Android you like.

> **Work in progress.** There's no public download yet. When there is, it will be on this repository's Releases page and nowhere else.

## What's in it

**Kisekae**, the dress-up app. Themes from Android 1.6 to 13, the KYF42's own look and two garakei styles. Each brings its icons, status bar, switches, toasts, font, lock screen and home screen. Mix them if you like. Third-party icon packs work.

**Outer Lab**, for the little screen on the lid. Clock faces, charging animations, now playing with lyrics, a visualizer, a timer, a recorder and 14 games, all on the side key.

**Pony Camera.** A mode dial on the d-pad, number shortcuts, a document mode, an editor, stickers, a gallery. Close the lid and the outer screen is the viewfinder.

**Pony Pointer.** A mouse pointer on the d-pad for apps that expect touch.

**Tweaks.** What every key does, sound profiles, chop twice for the torch.

**Failsafe screen.** If Android can't start, you get a readable screen and saved logs instead of a boot loop. New, still being tested.

## What works

| | |
| --- | --- |
| Calls and SMS over 3G or 2G, mobile data, Wi-Fi, Bluetooth, camera, GPS, both screens, side light | yes |
| VoLTE, VoWiFi | not yet |
| Automatic brightness | no working light sensor in our build |
| SELinux | permissive for now, so less protected than stock |

Without VoLTE there are no calls where only 4G is left. In Japan that is most places by now.

## Help out

- **Translate** in your browser: [TRANSLATING.md](TRANSLATING.md)
- **Report a bug or send a change:** [CONTRIBUTING.md](CONTRIBUTING.md)
- **Support the project:** Ko-fi, **LINK TO FILL IN**

## The stock ringtones, wallpapers and stickers

They belong to Kyocera, so public builds don't have them. If you have a dump of your own KYF42, [ripper](ripper/) takes them out of it for you.

## Installing

Not written yet: it comes with the first release. Until then, do one thing: **make a full dump of your phone while it works.** Your IMEI and radio calibration are in it and exist nowhere else.

## Thanks

- [crDroid](https://crdroid.net) and [LineageOS](https://lineageos.org), which this is built on
- Coffixinie, who drew the art behind the silhouette. The character belongs to Jecka
- Mark Harman, for Open Camera, which Pony Camera is a modified version of
- Austin Auyeung, for C9, which Pony Pointer is a modified version of
- StarX-2401, for kyf42-subdisplay, which got the outer screen going
- everyone who sends translations, bug reports and coffee

Not affiliated with Kyocera, KDDI or Google.

## Licence

**TO DECIDE** for our own code. Every other part keeps its own licence.
