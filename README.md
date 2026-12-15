<p align="center"><img src="docs/brand/mark.svg" width="88" alt=""></p>

<h1 align="center">Waypoint</h1>

<p align="center">One goal. One small step today.</p>

<p align="center">
  <a href="https://khoryz666.github.io/waypoint/">Website</a> ·
  <a href="https://khoryz666.github.io/waypoint/demo.html">Try it in your browser</a> ·
  <a href="https://github.com/khoryz666/waypoint/releases/latest">Download</a>
</p>

Waypoint is an Android app that turns one goal into small daily steps. It works offline, with no account and no API key.

## What it does

| Tab | What you do there |
|---|---|
| **Today** | See one next step, start a focus timer, add proof. One step a day: the next one waits for tomorrow. |
| **Route** | See every step in order, edit them, or make today's step smaller. |
| **Log** | Write what you did in plain words. |
| **Coach** | Get findings from your week and open the weekly review. **Hard day** is always linked here, and **Rest today** moves the step to tomorrow. |
| **Life** | Track sleep and spending. Money is in RM. |

Log reads plain text on the phone.

| You type | Waypoint saves |
|---|---|
| `goal: publish one small game` | a new goal |
| `45 min on the game` | 45 focus minutes |
| `lunch RM 9.50` | RM 9.50 spent on lunch |
| `slept 11pm to 6:30` | 7 h 30 m of sleep |
| `bus 3` | nothing yet, it asks you to check first |
| `lunch $9.50` | nothing yet, a different currency is checked first |

Clear entries save at once and offer **Undo**. Unclear ones open a card to check before anything is saved.

![Flow: choose a goal, make steps, do today's step, add proof, then review the week. Logging saves clear entries at once and asks about unclear ones.](docs/diagrams/waypoint-flow.drawio.svg)

## Privacy

Your data stays on your phone. Only two optional features send anything out.

- **DeepSeek AI** is off until you add your own key. It gets only the entry, message or week summary it needs, never photos or the key. Nothing it suggests is saved without your say.
- **Google Drive backup** is encrypted on the phone with your passphrase before upload. If you lose the passphrase, nobody can restore the backup.

**Your data** (the gear on Today) also exports everything as JSON or deletes it all.

## Install

1. Download `Waypoint-<version>.apk` from [Releases](https://github.com/khoryz666/waypoint/releases/latest). It needs Android 10 or newer.
2. To update, install the new APK over the old one. Your data stays. Do not uninstall first.

## Build

The Nix dev shell provides JDK 17 and the Android SDK.

```sh
nix develop
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

| Path | What it holds |
|---|---|
| `app/` | The Android app (Kotlin, Compose, Room). |
| `testdata/parser-cases.json` | Log parser cases shared by the app and the web demo. |
| `docs/` | The website on GitHub Pages, plus setup notes. |

To change the parser, add a case to `testdata/parser-cases.json`. The Kotlin tests and `node docs/test/parser.test.js` both run it.

![Architecture: Compose UI, ViewModels, repositories, Room, local parser and WorkManager on the phone. DeepSeek and Google Drive are optional and outside.](docs/diagrams/waypoint-architecture.drawio.svg)

![Database schema: every Room table with its columns and links.](docs/diagrams/waypoint-erd.drawio.svg)

## Release

1. Set `waypoint.version` in `gradle.properties`.
2. Add a matching `## [x.y.z]` section to `CHANGELOG.md`.
3. Push a `vx.y.z` tag. The Release workflow builds the signed APK and publishes it.

Signing keys are in [docs/signing.md](docs/signing.md). Drive backup needs a Google sign-in client, set up in [docs/google-setup.md](docs/google-setup.md).
