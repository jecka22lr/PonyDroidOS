# Everything still untested (K10g, Dec 21)

One list for the K10g flash. It replaces the older checklists. Left out: what you ticked, what I checked on the phone myself, and what a later round replaced.
Mark a line `[x]`, or write what went wrong. Start with part 1, the rest in any order.

If something crashes:
```bash
T=~/crdroid/out/host/linux-x86/bin; $T/adb logcat -d -b crash > ~/kyf42-hal/crash.txt
```

## 1. Right after the flash
1. [ ] Normal boot, no red screen. SIM PIN comes up by itself.
2. [ ] App list says "Pony Pointer", and your pointer keys still work.
3. [ ] Battery: Settings > Network > Mobile network > Preferred network type: LTE / 3G / 2G, not LTE only. Leave the lid closed overnight, plug in USB in the morning and tell me.

## 2. Failsafe screen (new)
4. [ ] microSD in, then run the line below. Red frame within a minute, "just a test", saved to the microSD. Photo please.
```bash
~/crdroid/out/host/linux-x86/bin/adb shell setprop debug.pony.failsafe screen
```
5. [ ] After 5 minutes the light goes off, any key brings it back.
6. [ ] OK restarts, and the phone boots normally.
7. [ ] The card has `FATALlogs/<date>/` with logs, an app list and a service list.
8. [ ] Again without a card: saved to internal storage. End powers off.
9. [ ] Last, with nothing unsaved: a real kernel crash. It restarts by itself, and internal storage gets `FATALlogs/<date>-kernel/`.
```bash
~/crdroid/out/host/linux-x86/bin/adb shell setprop debug.pony.failsafe panic
```

## 3. Pony Pointer (C9)
10. [ ] Standard cursor > Skin: pick a few. It changes at once and clicks land at the tip.
11. [ ] Android 4.0 skin follows the accent colour (turn the pointer off and on after changing it).
12. [ ] Show clickable spots on: a hand over buttons.
13. [ ] Skin Drawn, then Colour: one from the list, then Other with `FF69B4`.
14. [ ] Own cursor icons > Cursor icon: your picture, then back to default.
15. [ ] Speed changes it. Key picker sets a key, Back cancels.
16. [ ] Auto-hide > Select apps: it hides in the ticked app.
17. [ ] The bottom of its page, Camera > About and Tweaks > Help > Credits say what is modified.

## 4. KYF42 lock screen (new)
18. [ ] Kisekae > lock screen style > KYF42 classic. Lock, wake: big time, date, "Press [Center key] to start". OK unlocks.
19. [ ] USB in: "Charging, N%" top right. Alarm set: shown top left.
20. [ ] Notifications waiting: white list, down / up picks in the accent colour, OK opens. With nothing picked, OK unlocks.
21. [ ] Hold * there: torch.
22. [ ] With a screen PIN and hidden contents: "Contents hidden", and an Information card on the PIN screen.
23. [ ] Back to your own style: nothing left over.

## 5. Other lock screens
24. [ ] Each style in the list, then lock: 1.6, 2.2, 2.3, 3.2, 4.0, 4.4, 5.1, 7.1. OK plays its movement and unlocks.
25. [ ] 2.2 / 2.3: right switches sound and vibrate. 4.0: left opens the camera. 5.1 / 7.1: left phone, right camera.
26. [ ] Style Android 11: your old clock is back.
27. [ ] A call and an alarm while locked behave.

## 6. Themes, icons, dialogs
28. [ ] Kisekae > Controls > Buttons and dialogs: 3.2 and 4.0 have slanted switches, 2.3 has ticks and yellow bars with Gingerbread orange.
29. [ ] Any other accent colours the ticks, sliders and dialog titles, in every style.
30. [ ] From dark mode, apply 7.1: goes light, still asks about the wallpaper, readable everywhere.
31. [ ] Delete a photo: the question has the era look, and the d-pad reaches both buttons.
32. [ ] Switch style: your pick wins over the era's.
33. [ ] USB in, screenshot, download, in the themes 1.6, 2.3, 4.4, 7.1, 9, 10, 13 and KYF42: right icons, nothing invisible.
34. [ ] Garakei 2005 and 2010: pixel icons and smooth white ones, volume and power menu too.
35. [ ] Toasts per theme: right frame, readable text. (Settings > About phone > Build number once.)
36. [ ] Pick your wallpaper again, switch the status bar pack and back: it stays.
37. [ ] Third-party icon pack: listed at the bottom of App icons with a preview, works, and an era pack brings the normal icons back.

## 7. Power menu and volume
38. [ ] Kisekae > Power menu and volume > Style: pictures, "Follow the theme" by default.
39. [ ] Era power menus: d-pad, OK, Back. Airplane mode says ON after switching. Up to 4.4, Power off asks first.
40. [ ] 1.6 to 2.3 Silent mode, 3.2 to 4.4 the three sound buttons.
41. [ ] Volume key: every slider, up / down picks, left / right changes, OK on the ringer switches it. Also in a landscape app and during music.
42. [ ] Style Android 11: the old ones are back.

## 8. Homes
43. [ ] Change the accent a few times, then End: no "Home keeps stopping" (2.3, 4.0, 7.1).
44. [ ] Switch themes with a home open: no crash. Switch era homes and back: new apps still show.
45. [ ] Standard home: the all-apps button shows its focus.
46. [ ] 4.4: New folder and Put in folder.
47. [ ] 5.1: # > Wallpapers doesn't crash. Does the dock vanish afterwards?
48. [ ] 7.1: up from the icons reaches the Search bar. # lands on Widgets. Remove works without a crash.
49. [ ] 4.0 and 4.4: the app list uses the theme's icons. 7.1: icons follow the pack.
50. [ ] Hold OK on a widget > Resize: arrows change it, OK keeps, Back undoes, and it survives a restart of the home.
51. [ ] Widgets: a clock shows the right time and opens the alarms. Power control switches things. Search finds apps and contacts. Big Music can be entered and left.
52. [ ] RAM widgets update, and OK opens Pony Checkup.

## 9. Camera
53. [ ] After a restart, lid closed, outer launcher > Photo: opens on the first try. Same for Video. If not:
```bash
T=~/crdroid/out/host/linux-x86/bin; $T/adb logcat -d -b all | grep -iE "CameraService|opencamera|Camera2" > ~/kyf42-hal/camera.txt
```
54. [ ] Lid closed: tap shoots or starts / stops video, hold leaves and the phone sleeps. The outer screen flashes white per photo.
55. [ ] Hold OK: a photo about every 1.5 s, only a white flash each time.
56. [ ] Key 9 turns the outer viewfinder off and on. Off, then close the lid: it comes on by itself.
57. [ ] The shutter is louder with the lid closed, silent in Silent and Vibrate.
58. [ ] Document mode, first time: asks "Only the document" or "Keep both".
59. [ ] Wallpaper picker from Settings, Gallery and Kisekae: framing, then Home / Lock / Both. Live wallpapers too.

## 10. Torch, screenshots, Recents, sound
60. [ ] Torch key: white screen at full brightness, any key turns it off, your brightness comes back. The tile works too.
61. [ ] Lid closed, outer launcher > Torch: light and white outer screen, tap toggles, hold goes back.
62. [ ] Torch gesture: give a key "Torch gesture", press it, then chop twice.
63. [ ] Screenshot: flash and a louder click on Normal, a buzz on Vibrate, no white in the picture.
64. [ ] Recents: X closes one, star keeps one, "Clear all but the star" keeps only that one.
65. [ ] Boot chime per sound profile: Normal, Loud, Vibrate (a buzz), Silent. It starts with the picture.
66. [ ] Shutdown animation plays to the end on both screens.
67. [ ] Boot log on top: both screens show it. Turn it off again.

## 11. Needs another person or time
68. [ ] A call: turn the phone face down, the ring stops. Another: pick it up, the ring gets quieter. The switches in Outer Lab > Gestures turn these off.
69. [ ] MMS arrives. (Calls and MMS need 3G or 2G coverage, see 3.)
70. [ ] Lid open, get a notification, leave it 10 minutes, close the lid: the card still plays.
71. [ ] 5 minutes lid closed in the camera, then Pony Checkup: tell me the drain.
72. [ ] Settings > Battery shows real numbers after a few hours.

## 12. K10h (after it's flashed)
See `k10h/TESTING-k10h.md`, 13 points: every text in our apps moved into translatable files, nothing should look different.
