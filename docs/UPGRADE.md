# Upgrade baseline (v3.1.1 → v4.0.0)

Recorded before the redesign work started on branch `feat/offline-first`.
Tag `pre-upgrade` marks the starting commit. `docs/BRIEF.md` is the upgrade brief.

## Existing screens and features

| v3.1.1 screen / feature | What it does now | Where |
|---|---|---|
| Onboarding | Profile, language, currency, sleep goal, API key, backup setup | `ui/onboarding/OnboardingScreen.kt` |
| Today | Day targets, streak, input bar, confirm cards, recall cards, timer card, daily close entry | `ui/today/TodayScreen.kt` |
| Tracks / Goals | List goals, open, finish/end early/start next level | `ui/tracks/TracksScreen.kt` |
| New goal | Goal, current status, breakdown, deadline, checkpoints; AI draft or DeepSeek handoff paste | `ui/tracks/NewTrackScreen.kt` |
| Track detail | Steps, logs, focus sessions, recall, plan notes | `ui/tracks/TrackDetailScreen.kt` |
| Life (Foundation) | Sleep chart/goal, balance chart/savings goal, add night by hand | `ui/foundation/FoundationScreen.kt` |
| Review | Week/month/year stats, questions, answers, AI narrative, one thing to fix, top 3 | `ui/review/ReviewScreen.kt` |
| Settings | Language, currency, API key, model, budget, GitHub, backup, reminders | `ui/settings/SettingsScreen.kt` |
| Daily target | Minimum/ideal targets per goal | `ui/settings/DailyTargetScreen.kt` |
| Daily close | Tomorrow's most important thing, commit roll-up | `ui/DailyCloseScreen.kt` |
| Focus timer | Foreground service with notification controls, survives app close and reboot | `timer/TimerService.kt`, `Tracker.kt` |
| Input pipeline | Text/photo/screenshot into `logs`; DeepSeek parses when key set, otherwise waits | `ingest/InputRepository.kt`, `Parser.kt` |
| Money shortcuts | `-42.50 lunch`, `+350`, `=4210` save to `balance_events` immediately | `ingest/ReceiptBuilder.kt` |
| Sleep | Screenshot parsing or manual night record | `ingest/Parser.kt`, `ui/foundation` |
| Recall and revision | Spaced revision questions and grades from done steps | `domain/Revision.kt`, `ui/today` |
| DeepSeek | Chat client, prompts, strict response models, budget cap, usage table | `llm/` |
| Drive backup | Encrypted backup to Google Drive `appDataFolder`, retention, restore | `backup/` |
| GitHub commit sync | Optional commit log sync (off without token) | `github/` |
| Reminders | Daily close, sleep, weekly/late review, monthly/yearly | `work/Reminders.kt` |
| Themes and languages | Light/dark theme; English and Simplified Chinese generated from `tools/strings_table.py` | `ui/theme`, `tools/` |

## Room at the starting point

- Version: **1** (`app/schemas/com.khoryz666.waypoint.data.AppDatabase/1.json`).
- Export is on and schemas ship in debug assets for `MigrationTest`.
- Tables: `tracks`, `units`, `logs`, `feedback`, `next_steps`, `sessions`, `day_types`,
  `day_assignments`, `sleep_records`, `balance_events`, `reviews`, `usage_records`,
  `review_questions`, `commits`.

## Requirement status at the starting point

Legend: done = already satisfies the brief, partly = exists but needs changes, missing = not built.

| Brief rule | Status | Notes |
|---|---|---|
| 1 No-key parity | broken | Pending text waits for DeepSeek; parse is AI-only |
| 2 Entry parsing (local first, 3 results, confirm card, Undo) | partly | Confirm card and Undo exist for AI results; no local parser; only back-end types |
| 3 DeepSeek client, errors, key storage, validation | partly | Client, encrypted key (`SecretStore`), and budget exist; error states are not mapped to the five UI states; no age gate; AI not off by default |
| 4 Room migrations, encrypted Drive backup | partly | Encrypted backup with PBKDF2 600k / AES-256-GCM exists; schema v1; restore imports atomically after decrypt; need v2 migration and whole-file validation before replace / newer-local warning |
| 5 Approved redesign (tokens, Instrument Sans, 15 screens) | missing | Old Material theme and 4-tab bar |
| 6 Screen behaviours | partly | Timer (06) and charts exist; wireframe flows, pause, hard day, life summaries, nudges, privacy are missing; recall quizzes move to Route |
| 7 Coach | missing | Weekly review narrative exists; no Coach tab, local findings, or typed actions |
| 8 Hard day screen | missing | Nothing |
| 9 Honest by design | partly | No streaks copy in UI? Old Today shows a streak count — must be removed. No ads |
| 10 Backup/restore tests | partly | Round trip and wrong passphrase tests exist; tamper test exists in `BackupTest`; Drive uses MockWebServer? check existing |

## Baseline check

- `./gradlew assembleDebug testDebugUnitTest` on `pre-upgrade` builds and passes; see the
  checkpoint commit for the exact output recorded in the session.
- The upgrade baseline APK is kept outside the repo at `/tmp/opencode/waypoint-pre-upgrade.apk`
  for the install-over upgrade test.
