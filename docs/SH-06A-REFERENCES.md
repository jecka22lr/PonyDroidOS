# SH-06A reference inventory

What we know about the interface of the NTT docomo **Sharp SH-06A** (2009), where it comes from, and what is missing.
It is the design reference for PonyDroidOS on the KYF42. The reference files themselves belong to Sharp, docomo and the
press sites: they are **not** in this repository and never go into a ROM.

Three labels are used here and in the source:

- **Original**: measured from Sharp's or docomo's own material.
- **Recreated**: drawn by us after a picture of the phone.
- **New**: the SH-06A has no such thing, or no picture shows it. Drawn by us to match.

## Sources

| # | Source | What it proves |
|---|---|---|
| S1 | Sharp, "SH-06A" customisation guide for content makers, 15 pages, 2009-05-01 | Sizes of every replaceable picture, one full 480x854 menu screen, the status marks, the digits |
| S2 | docomo, SH-06A manual, 589 pages | Marks and their meaning (p. 28-34), key guide, outer display (p. 28, 105), all settings |
| S3 | ITmedia, 2009-05-19, 23 photos of the SH-06A **NERV** edition | Submenus, lists, dialogs, the theme tool. Colours there belong to the special edition |
| S4 | Mynavi, 2009-05, 10 photos of the normal SH-06A | Status row, touch menu, mail editor, the lit outer display |
| S5 | HowardForums: "Sharp SH-06A Research Compilation" (3 pages), "Some questions about my sh-06a", "923sh flash wallpaper question" | Owners' reports, see below |

HowardForums is mostly about unlocking and networks. What it gives for the interface: turning the screen over opens the
function chosen in the settings (menu, camera or clock); no service shows 圏外 where the bars are; Sharp phones of that
time with 480x854 screens letterbox Flash wallpapers made for another shape. No screenshots or theme files are left there.

## Screen

The main display is **480x854, the same as the KYF42**, so everything below is used 1:1.

| Area | Original size | Source |
|---|---|---|
| Status marks | 480x80 at the top, transparent over the picture | S1 p. 5 |
| App area | 480x694 | S1 p. 5 |
| Key guide | 480x80 at the bottom, transparent over the picture | S1 p. 5 |
| Outer display | 96x39 dots, one colour OLED (KYF42: 128x36) | S2 |

## Main menu (original, S1 p. 4 and 7)

- 3 columns x 4 rows, pitch 152x152, first cell at x 12, y 92.
- Icon canvas 152x152. Name area: 132 wide, two lines of 26, 10 from the left, 8 from the bottom.
- Name plate: x 14-161 in the first cell, y 206-236, corners cut by about 6. Not selected `#4A82D6` with white text;
  selected white with black text. Heavy geometric sans, about 24 high.
- Not selected: grey glossy pictogram with a 3 px white outline. The upper half is light grey, the lower half dark, with a hard edge.
- Selected: the same shape in colour, plus its Japanese name in red or colour over the lower edge. 2 or 3 frames, about 80 ms each.
- Background: blue, `#1037D4` top left, `#B4D4FD` middle, `#2761DE` bottom, with fine dark blue arcs.
- Key guide: left きせかえ, middle 決定 with four arrows, right サブメニュー, lower right カスタム呼出.
  Buttons `#52AAFE` to `#5286FE`, 1 px dark edge `#2169A5`.

| Cell | Name | Artwork x, y (screen) | Selected look | Ours stands for |
|---|---|---|---|---|
| 1 | i-mode | 62-113, 115-196 | teal, original | Internet |
| 2 | i-αppli | 203-283, 124-192 | not shown | Apps |
| 3 | Camera | 350-437, 117-195 | green, original | Camera |
| 4 | Mail | 45-130, 271-336 | not shown | Messages |
| 5 | Settings | 200-283, 265-344 | not shown | Settings |
| 6 | Phone | 367-417, 262-343 | not shown | Phone |
| 7 | Osaifu-Keitai | 50-138, 422-503 | not shown | (no such service) |
| 8 | Data box | 193-286, 413-476 | orange folder, original | Files |
| 9 | i-concier | 354-432, 418-496 | not shown | Calendar |
| 10 | 1Seg | 43-131, 574-646 | not shown | (no tuner) |
| 11 | LifeKit | 198-285, 570-652 | not shown | Tools |
| 12 | MUSIC | 348-437, 572-647 | not shown | Music |

The colours of the nine other selected icons are only visible on the touch menu (S4), which draws them differently. They will be **recreated**.

## Status marks (original, S1 p. 7)

| Mark | Cell | States |
|---|---|---|
| Signal | 48x40 | 圏外, antenna with 0, 1, 2, 3 bars; white with a black outline |
| Battery | 48x40 | 0 to 5; five vertical cells, contact on the left; purple on the retail phone (S4) |
| Small clock | digits 18x40, colon 8x40 | angular LCD-like digits, top right |

The other marks (alarm, silent, headset, SD, lock, Bluetooth, mail) are listed with small pictures in S2 p. 31-33.

## Standby screen (original, S1 p. 8)

One line at the bottom: `5/ 1 Fri 12:34`. Date digits 28x80, weekday 64x80, time digits 48x80, colon 24x80, slanted light humanist digits.
Announcement picture 424x84. Call picture 480x288, mail sending 480x336, mail received 480x288.

### The other lock screen clocks

Figures are original unless noted; the place on the screen is ours. Private build only.

| Clock | Figures from | Not original |
|---|---|---|
| Sharp | none: drawn after the slanted figures in the SH-06A guide (S1) | all of it; the place and order are Sharp's |
| Seven strokes | docomo standby screen "Metal Background" (Flash, 480x854) | colon, stroke |
| Red LED | the clock app of this phone's stock software | |
| Round | "Kuman" | colon, stroke |
| Split flap | "Kuman" | the leaves are ours |
| Liquid crystal, Dot matrix, Pixel | none | ours, after displays of the time |
| Hands, Calendar | none | ours, drawn by PonyFace, after the usual standby screens of 2006 |

The standby screens come from the Keitai Archive's "I-Mode Other Media Q3 2025". They were read as data, never run.

## Lists, submenus, dialogs (S3, special edition; layout is common, colours are not)

- Title line with the menu number at the right, then rows `[1] name` to `[9] name`; the number key opens the row.
- The selected row is a full-width bar with a vertical gradient. No rounded cards, no icons in deep settings lists.
- Question: a framed box with はい and いいえ as two bars under each other; date and time stay in one line at the bottom.

## Outer display (S2 p. 28 and 105, S4)

Five clock styles exist: 縦・特大 (upright, extra large) and 横・特大 (sideways, extra large) show the time only;
縦・大 and 横・大 show time and marks; 小 shows date, weekday, time and marks.

**Digits, original.** The manual's drawing resolves to single dots: 18 wide, 14 high, uprights 4, bars 2, the outer corner
dot removed, colon two blocks of 4x4, one digit every 20 dots. The middle bar lies in rows 5 and 6.
0, 1 and 5 come from the manual, 2 and 3 from photo S4. **4, 6, 7, 8 and 9 are recreated** by the same rules: no picture shows them.

On the KYF42 the panel is a third wider and slightly lower, so the digits are 26x20 with uprights 6 and bars 3 (the same proportions).
Two digits of 18 dots plus a gap are 38, which fits the 39 dot width: the upright styles are **recreated** as hours over minutes on that basis.
Marks: antenna and battery are original shapes. Mail, missed call and silent are recreated.

The NERV edition has other, segmented digits (S3). Not used.

## Missing

- Theme packages (`.ucm`) of the SH-06A, and any extracted system picture.
- The main and small text font. The menu names look like a geometric sans, the lists use Sharp's LC font. Neither can be shipped.
- Screens of the normal edition's settings, submenus, custom menu, music and phone book.
- Pictures of the outer display styles other than the two sideways ones.
- Any recording of the menu change animation that shows its timing.

## The other themes
Backgrounds, wallpapers, battery and signal marks come from the makers' own theme files (Keitai Archive, "I-Mode Other Media Q3 2025", archive.org)
and are **original**; they are in `private/`, never in this repository. Their app icons are docomo's own marks from the F-03C's Night Map theme, in the
theme's colours: **original shapes, recreated colours**. Colours in `theme.txt` are **ours**, chosen from those pictures.
Without marks of their own (the archive has none we can read) these use those of Drape or Night Map: Chocolate, Halloween, Macaron, Snow Parade,
Robot World, Moon, Constellations, Night Butterfly, Hibiscus, Forest, Ink Peony, Hannya, Crown, Blue Flowers. Night Butterfly's page is one
picture used twice, Explorer's wallpaper is one of our photos, and small pictures (240 dots wide) are enlarged: Hibiscus, Blue Paris, Berry Tart, Breakfast,
Honeycomb, Ink Peony, Blue Flowers. Themes with cartoon or film characters are left out.
