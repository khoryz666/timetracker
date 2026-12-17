<p align="center"><img src="site/brand/mark.svg" width="88" alt=""></p>

<h1 align="center">Waypoint</h1>

<p align="center">Where does your day go?</p>

<p align="center">
  <a href="https://khoryz666.github.io/waypoint/">Website</a>,
  <a href="https://github.com/khoryz666/waypoint/releases/latest">Download</a>,
  <a href="https://khoryz666.github.io/waypoint/privacy.html">Privacy</a>
</p>

<p align="center">
  <img src="site/shots/today.png" width="195" alt="Today: work is running for 45 minutes">
  <img src="site/shots/edit.png" width="195" alt="Fixing a block by dragging its ends">
  <img src="site/shots/week.png" width="195" alt="Past: this week, ahead of last week">
  <img src="site/shots/month.png" width="195" alt="Past: work in December">
</p>

Waypoint is an Android app with three buttons: **Work**, **Self** and **Sleep**. One runs. You
see your whole day as one strip, and how much of it went to scrolling.

## How it works

| | |
|---|---|
| **A day** | Runs from waking up to the next waking up. Sleep closes the day, also after midnight. |
| **Untimed time** | Counts as Self, in a lighter shade. |
| **Scrolling** | Counted by itself in the apps you pick. It is taken out of whatever was running. |
| **The nudge** | After 10 minutes of scrolling: "Work 10 min". Once more at 30, then quiet for 2 hours. Near bedtime it offers Sleep. |
| **Nights** | Filled in from when the phone lay still. You say yes, or fix it. |
| **Mistakes** | Tap a block. Drag, change, split or delete it. Undo is always there. |
| **Past** | Week, month and year. Work is compared with last week, up to the same point. |

![Flow: wake up, check the night, use three buttons, sleep. Scrolling leads to a nudge, which leads to 10 minutes of work, or to sleep near bedtime.](site/diagrams/waypoint-flow.drawio.svg)

## Privacy

Your data stays on your phone. Two things are optional:

- **Usage access** shows Waypoint which app is open, never what is in it.
- **Google Drive** gets a copy of the whole history every night, in a private app folder. It has
  no passphrase of its own.

## Limits

- **TalkBack** has not been tried. Every button has a name for screen readers, but the reading
  order and the gestures are untested.

## Install

Download the APK from [Releases](https://github.com/khoryz666/waypoint/releases/latest). It needs
Android 10 or newer.

## Build

The flake has everything: Kotlin, the JDK and the Android SDK. The app has no libraries, and there
is no Gradle.

```sh
nix build                          # tests, then result/waypoint-unsigned.apk
nix develop                        # or direnv allow
./build.sh test                    # tests, about 15 seconds
./build.sh shots                   # pictures of every screen in out/shots
./build.sh install                 # build, sign and install on your phone
```

| Path | What it holds |
|---|---|
| `src/core/` | Plain Kotlin: the day, statistics, reminders and every screen. Runs without a phone. |
| `src/app/` | Android: database, drawing, service, notifications, widgets and Drive. |
| `test/` | Tests for the core. They tap real screens. |
| `site/` | The website, plus setup notes. |

![Architecture: the app part holds the view, notifications, widgets, service and Drive around one Hub. The core holds screens, actions, rules and statistics on top of the day model.](site/diagrams/waypoint-architecture.drawio.svg)

![Database: label names sessions, app was open in scroll stretches, and settings stand alone.](site/diagrams/waypoint-erd.drawio.svg)

## Release

1. Set the version in `VERSION`.
2. Add a `## [x.y.z]` section to `CHANGELOG.md`.
3. Push a `vx.y.z` tag. The Release workflow builds, signs and publishes the APK.

Signing keys: [site/signing.md](site/signing.md). Drive needs a Google client:
[site/google-setup.md](site/google-setup.md).

The font is [Gabarito](https://github.com/naipefoundry/gabarito), under the
[SIL Open Font License](assets/OFL.txt).
