# Contributing

**Before you start:** open an issue for anything bigger than a fix.

**Every change:**
- does one thing, and says what and why
- was tested on a real KYF42, or says clearly that it wasn't
- works with the keypad alone, with visible focus
- uses DeviceDefault styles and the accent colour, so themes apply
- says what it costs in RAM if it keeps running
- names the source and licence of any code, art, font or sound it adds

**Bug reports:** build name, steps, what you expected, what happened, and logs. Check logs for private data first.

**Translations** are welcome from people who speak the language. Say which lines you checked.

**Licence:** what you send in goes under the same licence as the part you change, GPL 3.0 or later for our own work ([details](LICENSING.md)). You keep your copyright.

## Commits

We use [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/): `<type>(<scope>): <subject>`. The scope is optional. Keep the subject short and in the present tense.

| Type | For |
| --- | --- |
| `feat` | something new for users |
| `fix` | a bug fix |
| `docs` | documentation only |
| `style` | formatting, same behaviour |
| `refactor` | code change, no feature or fix |
| `test` | tests only |
| `chore` | dependencies, tooling, cleanup |

Examples: `feat(outerlab): add a sleep timer`, `fix(systemui): keep focus in the shade`, `chore(kernel): update the defconfig`

One commit, one kind of change. If two types fit, make two commits.

Details go in a body, after a blank line: what was wrong and why this fixes it. Footers such as `Fixes:` and `Signed-off-by:` come last, after another blank line.

A change that breaks something people rely on (a setting, a package name, a flash step) gets a `!` before the colon, or a `BREAKING CHANGE:` footer that says what to do about it: `feat(kisekae)!: move themes to a new folder`.

Sign off every commit with `git commit -s`. It adds `Signed-off-by: Your Name <you@example.com>`, and that address is public.

Bug fixes name the issue in the message: `Fixes: #123` or `Closes: #123`.

## Forks and modified builds

The licences let you change and share the code. They don't make your build an official PonyDroidOS build. If you share a modified build:

- **Use your own identity:** another name, logo and, for apps, another package name.
- **Say it's modified:** who changed it and when, where users can see it.
- **Don't overwrite ours** unless the user chooses that.
- **Handle your own support.** Reports about modified builds get closed here and pointed to you.
- **Keep the licences:** notices stay in, and the source goes out where the licence requires it.

Official builds are only the ones on our releases page.
