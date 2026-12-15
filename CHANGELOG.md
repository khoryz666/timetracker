# Changelog

All notable changes to this project are documented here.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).
v2 (`timer`) history is in git before the `feat/waypoint-v3` branch.

## [Unreleased]

## [4.0.0] - 2026-12-15

The offline-first redesign. Every feature except Drive backup works with no AI key and no network.

- New look from the approved wireframes: Instrument Sans, ink and accent tokens, five tabs
  (Today, Route, Log, Coach, Life), welcome flow that turns a wish into a goal with small
  steps, proof and weekly review.
- Local entry parser runs first. Clear entries save at once with Undo; uncertain ones open an
  editable confirm card. DeepSeek is optional and only helps with uncertain or unparsed text.
- Coach tab with on-device findings and typed actions; AI is off until turned on with an age
  confirmation.
- Evening check-in, hard day screen with local distress check and crisis contacts, nudge
  switches and a plain data/privacy screen.
- Schema v2 keeps every existing goal, step, log, sleep night, balance entry and review.
- Sleep and spending history open from Life; recall quizzes open from Route.
- Digital twin in docs/ (served by GitHub Pages) and operating guide in README with three diagrams.
- Removed previous-version features and screens; Log photos are stored with their entry and shown on Today; simpler English-only release.
- English-only UI and website; Chinese translation files and pages removed.


## [3.1.1] - 2026-10-31

- Dark mode: onboarding text is readable, and the colours are calmer.
- Simpler setup: no time zone box, steps count from 1, and notifications are asked for after setup.
- Anything you can fill in says **Set** instead of "None" or "—".
- A goal's page labels its final status, starting point and deadline.
- A cleaner app icon: the whale tail now rises out of the wave.
- The keyboard no longer pushes the screen up; the input box sits right above it.
- Dates read naturally everywhere (Oct 31, 2026), and counts read right for one ("To check: 1").
- Timer taps shorter than a minute are dropped instead of listed as 0m.

## [3.1.0] - 2026-10-31

- Plain words everywhere: tracks are now **Goals**, Foundation is **Life**, and outline units are **steps**.
- New goals: name one and AI drafts the final status, steps, deadline and checkpoints. Or plan it in DeepSeek with one tap.
- A progress bar on active goals.
- Logs save on their own, each with its own Undo.
- **Today's plan** (at least / ideally) replaces day types; set it from Today.
- Pick dates and times instead of typing them.
- Attach a photo or take one from the input box.
- A simpler Settings screen, with expert options under Advanced.
- Removed "Ask about this track".

## [3.0.0] - 2026-10-31

Waypoint replaces the v2 timer app. It's a new app, so nothing carries over from v2.

- Tracks for your goals, with a focus timer in the notification bar.
- One input box for text and screenshots; DeepSeek turns them into logs.
- Foundation tab for sleep and money, with sleep and savings goals.
- A short weekly review with questions DeepSeek writes from your tracks.
- Encrypted backup to your own Google Drive.
- English only.
