# Translating PonyDroidOS

All our apps read their texts from Android resource files, so a new language needs no code. English is the source. Translators work in the browser with Weblate and never touch Git; their work reaches GitHub as commits.

## What can be translated

| App | English file |
| --- | --- |
| Kisekae, Tweaks, Outer Lab, Pony Checkup, System updates, Pony Widgets, GPS Test | `<app folder>/res/values/texts.xml` |
| Pony Pointer (own repository) | `app/src/main/res/values/texts.xml` |
| Pony Camera (own repository) | `app/src/main/res/values/pony_texts.xml` |
| The era homes, six of them | `PonyLaunchers/<home>/res/values/pony_texts.xml` |

Not in here, on purpose:

- **The outer screen's own texts.** Its pixel fonts have Latin letters only. They stay English until there are fonts for more scripts.
- **Failsafe mode.** It runs before Android and its texts are drawn into the program. Send those as an issue.
- **Texts Android, Open Camera and the old AOSP homes already bring.** Those have their own translations.
- **Names:** app names, fonts, themes, brands.

## For translators

- `%1$s`, `%2$s` are blanks the phone fills in. Keep every one. Their order may change. The comment above a text says what goes in.
- `%%` is a percent sign.
- The screen is 480 pixels wide and shows about 30 letters per line. Say it short.
- Keys are named by what's printed on the phone or by their job: OK, d-pad, Back.
- Plurals: fill in every form your language has. Weblate shows them all.
- Machine suggestions are first drafts. Read them, fix them, and only then save. Leave a text you're unsure of marked "Needs editing".

## Setting up Weblate

This needs a public repository first. The licence is done (GPL 3.0). Weblate then hosts public libre projects for free (the "Libre plan": 160,000 texts, counted once per language; we have about 1,800, so roughly 85 languages fit).

1. Make an account on hosted.weblate.org, start a project called PonyDroidOS and apply for the Libre plan.
2. Add the first component by hand, with these settings:

| Setting | Value |
| --- | --- |
| Source code repository | the device tree's address |
| File mask | `PonySetup/res/values-*/texts.xml` |
| Monolingual base language file | `PonySetup/res/values/texts.xml` |
| Template for new translations | empty |
| File format | Android String Resource |

3. Repeat for the other apps, sharing the first one's repository (`weblate://ponydroidos/kisekae`). The "Component discovery" add-on can do it in one go. Pattern for the apps: `(?P<component>Pony[^/]*)/res/values-(?P<language>[^/]*)/texts\.xml`, base file `{{ component }}/res/values/texts.xml`.
4. Pony Pointer and Pony Camera are components of the same project with their own repositories.
5. Turn on "Suggest" review: machine text must not be saved as finished by itself.
6. Commits have to follow our rules. Commit message: `chore(i18n): update {{ language_name }} translation`, and switch on the add-on that adds a sign-off line.

LibreTranslate can be added under the project's Automatic suggestions. Its public server needs an API key; our own copy needs none. Check on hosted.weblate.org whether it's offered there.

## Before a release

```
python3 tools/check_translations.py
```

It lists broken blanks, texts that no longer exist in English, and how complete each language is. A language with broken blanks can't crash an app (it shows the text without the filled-in part), but fix it anyway.
