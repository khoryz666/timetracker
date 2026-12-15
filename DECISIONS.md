# Decisions

Choices the spec left open, and every dependency added beyond the spec's allowlist (spec
section 1, "Rules for the implementing agents"). Newest last.

## Phase 0

- **Built in the `timer` repo on branch `feat/waypoint-v3`.** The spec reuses this repo's
  flake, direnv, CI and release workflows; all v2 sources were deleted rather than ported
  file by file. The timer service is re-implemented from v2's code in `timer/`.
- **New release keystore, not v2's.** v2's keystore was committed to the repo with its
  password, so it can't be the key Google OAuth trusts. v3 is a new package with a fresh
  install, so nothing depends on the old key. See `docs/signing.md`.
- **Unsigned release builds without secrets.** `assembleRelease` signs only when
  `WAYPOINT_KEYSTORE` (+ passwords) is set via environment or `~/.gradle/gradle.properties`.
  CI on push has no secrets and checks that the release build compiles; the tag workflow
  fails fast if the keystore secret is missing.
- **v2's self-updater from GitHub Releases is dropped.** The spec doesn't mention it and
  says to delete everything v2-specific. Updates are installed by downloading the APK.
- **JDK 17** in the flake and CI, as the spec says (v2 used 21).
- **Dependency: `androidx.room:room-testing`** (tests only). Part of Room; needed for the
  migration tests spec 10.3 requires (`MigrationTestHelper`).
- **Dependency: `kotlinx-coroutines-android`.** Part of the allowlisted "Coroutines + Flow";
  provides `Dispatchers.Main` on Android.
- **English-only UI strings.** The app ships one English string set; the Chinese
  translation was removed in the 4.0.1 cleanup.
- **Room schemas ship in debug assets.** Robolectric reads merged debug assets, not test
  assets, so `MigrationTest` can only find the exported schemas there. Release builds don't
  include them.
- **Lint: `CredManMissingDal` and `AppBundleLocaleChanges` disabled.** The backup passphrase
  is an app-only credential with no website to link; releases are APKs, not app bundles.

## Phases 1–4

### LLM
- **Default prices are DeepSeek's CNY peak rates** (checked 2026-10-30): `deepseek-flash`
  0.04 / 2 / 8, `deepseek-v4-pro` 0.30 / 9 / 27 per 1M tokens (hit / miss / output). Peak
  rates make the budget cap err on the safe side.
- **Thinking is explicitly disabled for Flash calls.** DeepSeek enables thinking by default;
  only reviews and "think harder" enable it, with a larger `max_tokens`.
- **Pro/thinking calls don't send `response_format`.** Its interaction with thinking mode is
  undocumented, so the prompt asks for JSON and the reply is decoded from its outermost
  `{...}`, with the same one-retry rule.
- **Cache layout:** the system message is `system_core.md` + the prompt file (identical per
  prompt type); the user message is profile → track → recent logs → input, as spec 8.3.
  Context blocks are templates too (`block_*.md`) so golden tests cover them.
- **Reading suggestions come from `review_week`** (a `suggestions` field), not a separate
  prompt, so they cost nothing extra and only appear in the weekly review.
- **Comment NEXT line:** `comment_log` ends with `NEXT: step | when` when the next step
  changes; it is hidden while streaming. Exercise logs take their next step from
  `exercise_next` instead.
- **Math photo checks** run inside the comment call: when a math log lists problems to check,
  its (already downscaled) photos are attached to `comment_log`.

### Input
- **Screenshots sent with the chip on Auto go to `parse_sleep_image`.** To log a fitness
  screenshot or math photos, pick the track first; they then go to `parse_input` with images.
- **Money shortcuts save immediately** (no confirm card) and show the receipt with Undo.
- **Balance entries get no LLM comment**, so entry notes never leave the device (spec 6.3).
- **Net change sums DELTA entries only.** A SET corrects drift and is never income or
  spending; reviews show the balance as start → end.
- **Units a log names that aren't in the outline are added and marked DONE.**
- **`minutes` in a log is informational.** Focus time comes only from timer sessions;
  retro-logged time becomes a session.
- **The timer tracks focus on a track only; there is no Joy timer** (user's call, departs from
  spec 5.5). The unreleased v1 schema was edited in place.
- **Money is not a track domain** (user's call, departs from spec 3). Like sleep, it lives on
  the Foundation tab, with one optional savings goal (amount, optional date) in the profile.
  The sleep goal is edited there too. "Fundamentals" is shown as "Basics"; the enum keeps its original
  name.
- **Sleep:** a night's bed time from 12:00 onwards belongs to the evening before the wake
  date. The noon reminder checks for a record with today's wake date (last night).

### Learning and reviews
- **The weekly review replaces the spec 7.2 checklist** (user's call): no pillars, auto
  questions or Markdown import. DeepSeek writes 3-5 one-line questions from the active tracks
  the first time Review opens with a track, and again on "New questions"; without the API,
  one plain question per track. Questions can be edited. Answers are stored with the question
  text, so past reviews keep their wording. Onboarding drops the checklist step (7 steps).
- **The first revision is scheduled when a unit is marked DONE**, so a skipped recall check
  still gets revised. A grade then reschedules it.
- **Without the API (no key, 401/402, budget), revisions still work:** a plain "explain X
  from memory" question and self-grading buttons.
- **Streaks evaluate past days against today's active tracks.** Per-track targets for a
  track paused since then drop out of past days too.
- **The weekly review refreshes every active track's rolling summary** after submit (8.4).
- **Monthly/yearly reviews are on demand** from the Review tab; their reminders only notify.
- **Starter day types are Moderate, Deep and Light with no weekdays assigned** (the user picks);
  Light has nudges off. Targets are set in Settings once tracks exist.
- **Ownership checks are generated after a commit sync** (every 3 h and at app open), at most
  one per day.

### Backup
- **No Credential Manager sign-in step.** `AuthorizationClient` with `drive.appdata` picks the
  account itself and needs no web OAuth client ID, so `docs/google-setup.md` stays at the two
  Android clients. Credential Manager is used only for the passphrase.
- **The cached key is salt + derived key.** Routine backups reuse the salt; restoring caches
  the backup's key so the chain continues; "New passphrase" starts a new chain (older files
  then need the old passphrase).
- **Backup file names use UTC; retention groups days in the device zone.**

### UI
- **Compose screens use string resources; notification and receipt text uses `Lang`.**
  Receipts are built in pure `domain/` code, which can't read resources.
- **The UI is English only.** The old language override (`ui/Locales.kt`) and translation
  resources were removed.
- **Strings are generated** by `tools/strings.py` from one English table; slice strings live in
  their own resource files.
### Feedback after 3.0.0 (2026-10-31)
- **Track setup is goal, current status, breakdown, deadline, checkpoints** (user's call).
  Goal criteria and plan notes are gone from the handoff and the form. Checkpoints are stored
  in the existing `goalCriteria` column (label = what, target = by when), so no migration;
  old pastes with `goalCriteria` still parse, and old tracks still show their plan notes.
- **"Ask about this track" is removed** (user's call, drops spec 6.8): a clearly defined
  track shouldn't need it. Past answers stay in the `feedback` table but aren't shown.
- **"Copy prompt & open DeepSeek" is one button.** The app is launched with `CLEAR_TASK` so it
  restarts at a new chat instead of the last conversation.
- **The camera button uses the system camera app** (`TakePicture` + a cache `FileProvider`),
  so the app needs no CAMERA permission.

### Not verified on a real phone
Everything above passed unit tests and a walkthrough on an API 35 emulator (onboarding,
track creation, timer + notification, money shortcut, offline queue, Foundation, Review, Settings,
UI). The device checks in spec 10.2 — a real DeepSeek paste, real sleep screenshots,
Drive restore after reinstall, private-repo sync, a week of use — are still open.

## Upgrade to 4.0.0 (feat/offline-first)

- **Approved wireframes win on navigation, layout, look and copy** (rule 5, exception to
  "recorded decisions win"). Old screens without a wireframe stay, restyled to the new tokens.
  Recall opens from Route; sleep and spending history open from the Life cards.
- **Extend the existing tables instead of duplicating them.** `tracks` are goals, `units` are
  steps (now with proof, after, place, minutes, scheduledFor), `sessions` are focus time,
  `balance_events` are spending, `sleep_records` are nights, `logs` keep parsed entries.
  New tables in schema v2: `proofs`, `coach_messages`, `private_notes`. `reviews` gains
  `writtenBy`, `whatWorked`, `whatGotInWay`, `change`. One transaction migration 1→2 keeps all
  data; a goal without steps asks for its first step.
- **Local entry parser** lives in `domain/LocalEntryParser.kt`; its rules and fixed "now" are
  pinned by `testdata/parser-cases.json`, shared with the JS twin in `docs/`.
- **DeepSeek model name** lives at `llm/AiClient.kt` (`DEEPSEEK_MODEL = "deepseek-flash"`).
  The AI contract is `llm/AiClient.kt`; the existing `DeepSeekClient` stays the HTTP stack.
- **AI is off until turned on**, with the 18+ / guardian confirmation stored as booleans (no
  birth date). Existing keys remain stored and encrypted.
- **Only the orchestrator edits shared files** listed in the brief. Agents add strings in their
  own `strings_<slice>.xml` files and request shared edits in their report.
- **Offline check-in** uses a WorkManager one-off job at the user's chosen time (default 21:00),
  only when the next step is open; no usage/overlay permission.
- **Notification scope follows rule 9.** The old idle nudge and the automatic daily-close, sleep,
  weekly/late review and monthly/yearly review notifications are retired because none has a
  switch on 14 Nudges. The evening check-in is the only timed notification; Daily close and
  Review stay reachable manually. The "N-day streak" line is removed from timer receipts too.
- **Privacy copy stays truthful to the code.** The wireframe says "Never photos or your full
  log"; the app can still send attached photos on legacy AI-assisted parses and recent log
  summaries, so 15-Privacy and AI settings say "Your message, recent logs and short summaries.
  Photos only when you attach them. Never your full log." AI entry fallback sends only the
  entry text; no photo goes with it. Log image attachments in the new Log screen are not yet
  persisted to Room (known gap after the verifier pass).
- **Legacy settings and daily close stay reachable** from Privacy -> More settings / End of day,
  restyled only lightly, so no existing feature disappears in the redesign. Removed old
  unreachable screens were deleted in polish; old generated string keys remain in
  `tools/strings_table.py` and slice strings live in `strings_<slice>.xml`.

- **Verifier fixes (Slice H pass).** Distress unsure phrases now use CareGate at every AI
  entry point; LlmService refuses calls unless AI is enabled and the age gate was accepted;
  legacy reminder jobs are cancelled on start and old ReminderWorker jobs are no-ops;
  Instrument Sans weights use FontVariation; currency mismatches become Uncertain cards;
  Coach evidence counts sessions/sleep/spending rows; MigrationTest covers units, logs,
  sleep, balance and reviews; Life edits targets; twin copy/favicon/idle toggle fixed.

- **English only, and the twin lives at docs/ root.** The Chinese UI resources, language
  picker, locale override, Chinese prompt, docs/zh site and string-table translations were
  removed; old stored language tags read back as English. Chinese phrase matching in the
  distress gate stays for safety detection only. GitHub Pages serves docs/ directly, so the
  digital twin moved from pages/ to docs/ with no mirror copy; the workflow only tests its
  shared parser cases.
