# Waypoint

## What Waypoint does

Waypoint turns one goal into a route of small steps. **Today** shows one next step. You log it, focus on it, add proof, and see your real week in **Review**. It works with no account, no API key and no network.

- **Bottom bar:** Today, Route, Log, Coach, Life. The gear on Today opens **Your data** (Settings).
- **Route and Today:** all steps in order, one current step, split or make smaller, Recall quizzes.
- **Focus:** timer that keeps correct time when the app is closed or the phone restarts. Stopping early keeps the minutes.
- **Proof:** photo, camera, file, link or one written line. No proof is required.
- **Log:** Goal, Focus, Spending and Sleep entries, read by the local parser first.
- **Coach:** local findings and fixed questions with no key; optional DeepSeek answers. Every suggestion is a change you accept or decline. **Hard day** is always linked there and opens automatically when the local distress check matches.
- **Life:** sleep and spending cards, their histories, and a pattern line that needs at least two matching nights and says how few nights it rests on.
- **Nudges:** **Your data → How Waypoint nudges you** lists every method. Each switch turns that nudge off. The evening check-in is once a day at your chosen time (default 9 pm), only if the step is open.
- **Hard day:** fixed offline text. Message a trusted contact you choose, call Befrienders KL 03-7627 2929 and 999 in Malaysia (or findahelpline.com elsewhere), keep a private note on the phone, or move the step to tomorrow.
- **Your data:** AI, backup, nudges, export and delete. Export writes an unencrypted JSON file on the phone and opens the share sheet. Delete asks first, clears every table, saved keys, passphrase and proof files, and resets to first run. Drive backups stay until deleted in Drive.

English and Simplified Chinese are included.

Data is stored on your phone. Only what you send to the AI, and encrypted backups you turn on, leave it.

## Install and update

- **Debug build:** `./gradlew assembleDebug`, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Package: `com.khoryz666.waypoint.debug`.
- **Release build:** install `Waypoint-<version>.apk` from the GitHub Release. Package: `com.khoryz666.waypoint`. Android 10 (API 29) or newer.
- **Update from the previous version:** install the new APK over the old one. Tap the APK on the phone, or run `adb install -r <apk>`. Use a build signed with the same key as the installed app (release over release, debug over debug).
- **Never uninstall or clear app data to update.** The package name and signing setup stay the same. Existing data, settings, saved keys and backups are kept. Room migrates schema 1 to 2 in one transaction.
- People updating with existing data go straight to **Today**. A goal without steps gets **Add first step** there.

## First run

1. **Welcome:** tap **Choose a goal**. **Restore a backup** is also here. No account or key is asked for; AI is optional.
2. **Find a goal:** type **Your idea**. Pick a finish line from local suggestions, or tap **Write my own**. Set or clear **Finish by** (default is 30 days ahead). Tap **Make steps**.
3. **First steps:** suggested steps appear from local templates. Tap a step to edit **Title**, **Done when** (the proof), **After**, **Where** and **Minutes**. Add or delete steps. **Written on this phone. Tap to edit.** Tap **Start**.
4. The goal and its steps are created, the first step is due today, and the app opens **Today**.

## Adding entries

Open **Log** from the bottom bar, or tap **What did you do?** on Today. Type text and tap the arrow. Attach up to seven images or take a photo with the icons in the field. The local parser runs first, with or without a key.

Every example input below is in [`testdata/parser-cases.json`](testdata/parser-cases.json).

### Goal

`goal: publish one small game` — confident. Creates the goal `publish one small game`.

### Focus

- `45 min on the game` — confident. 45 focus minutes on `the game`.
- `focused 1h 30m on reading` — confident. 90 focus minutes on `reading`.

Focus entries save as sessions. A title that matches an active goal is attached to that goal. **Undo** removes the session.

### Spending

- `lunch RM 9.50` — confident. `lunch`, 9.50.
- `spent RM 12 on lunch` — confident. `lunch`, 12.00.
- `-42.50 lunch` — confident. `lunch`, 42.50.
- `yesterday coffee RM 4` — confident. `coffee`, 4.00, dated yesterday.

Spending saves as an expense and shows on Today and Life. **Undo** removes it.

### Sleep

- `slept 11pm to 6:30` — confident. 7 h 30 m, bed 23:00, wake 06:30.
- `slept 7h 10m` — confident. 7 h 10 m.

A night is stored under its wake date. Logging the same wake date again replaces that night; **Undo** restores the previous one. Add or edit a night by hand in **Life → Sleep → Add a night**.

## Undo and the confirm card

- **Confident:** the entry saves at once and shows **Saved.** with **Undo**. Undo removes exactly that row (spending is soft-deleted, sleep restores the previous night).
- **Uncertain or Unparsed:** nothing is saved. An editable confirm card opens: **Is this right?**, **Not saved yet.**, with Goal / Focus / Spending / Sleep tabs and fields for the chosen type. **Save** validates ranges and saves; **Discard** clears it.
- Examples from the shared cases: `bus 3` is uncertain spending (amount without currency); `45 min` is missing its goal; `goal:` is missing its title; `slept 25h`, `900 min on the game` and `lunch RM 0` are out of range; `slept 8h and spent RM 12` matches two types; `asdf qwer` is unparsed.
- **AI fallback:** when AI is on and a key is saved, Uncertain or Unparsed text also asks DeepSeek. Its reply only fills the editable card. It never saves automatically, and any error leaves the local card in place. Confident entries are never sent to AI.
- The local distress check runs before any AI call. If it matches, **Hard day** opens and the text is not sent.

![Waypoint flow: choose a goal, make steps, do today's step, add proof and weekly review, plus logging through Confident (Save, Undo) or Not sure (confirm card) and optional AI fill](docs/diagrams/waypoint-flow.drawio.svg)

## Plans and weekly review

- **Route:** all steps of the active goal in order, with done count and finish date. Tap a step to edit **Title**, **Done when**, **After**, **Where**, **Minutes** and **Scheduled for**, or to delete it. **Add step** adds the next one. On the current step, **Start focus** opens Focus and **Finish step** opens Proof.
- **Make today smaller:** on Route, tap **Make today smaller**. Edit **First step** and **Second step** (titles, proof, minutes) and tap **Save split**. The second half is added right after the first (the next day when the first has a date), and later steps move down one place. Turn this nudge off on the Nudges screen if wanted.
- **Today:** shows one next step with its step count, minutes, **Done when** and place/after cue. **Start** opens Focus. When today's step is done, Today shows **Done for today** and tomorrow's step.
- **Focus:** elapsed time comes from Room. **Finished** stops the timer and opens Proof. **Stop, keep N min** keeps the minutes you did. The foreground service notification keeps the timer correct when the app is closed or the phone restarts.
- **Proof:** choose Photo, Camera, File, Link or Line and add one, or add none. **Done for today** marks the step done and shows the next step under **Tomorrow**. Proof files stay in app-private storage.
- **Recall:** open from Route. Review due steps from memory and grade Solid, Partly or Weak, or Skip.
- **Coach:** without AI the screen shows on-device findings and three questions (Am I on track?, What got in the way?, What should I change?). A reply links **Your log, …** to Review and can show **Try this** with **Add it** (applies the step change) or **I disagree** (recorded and not repeated). With AI on and a key saved, type in **Ask or push back**; the reply is worded from the week summary and checked for invented numbers. Errors fall back to the local reply.
- **Weekly review:** open from the **Weekly review** link at the bottom of Coach, or a Coach reply's **Your log, …** row. The table shows each day's Day, Step, Focus and Slept, with Done, Missed or Free and week totals. Fill or edit **What worked**, **What got in the way** and **This week**. On **Life**, **Edit targets** changes the sleep target, monthly spending limit and savings goal.
  - Without AI the review is labelled **Written on this phone · date**; with AI it is **DeepSeek AI · date**. Both are generated from Room and editable before saving; AI drafts are checked for invented numbers.
  - **Edit** opens the fields; **Cancel** in edit mode reverts them. **Use this** saves to Room and returns to Today. Reopening the review loads the saved text.
  - Too little data shows **Too little in your log this week to write a review.** and invents nothing.

## Optional DeepSeek key

AI is off until you turn it on. Everything else works without it.

1. Open **Your data** from the gear on Today, or the lock icon in Coach. On **AI is off**, tap **Turn AI on**.
2. Confirm you are 18 or over, or that a parent or guardian agreed (**I confirm**). Only the confirmation flag is stored; no birth date.
3. Paste your DeepSeek API key and tap **Save**, or **Test** to check it first. **Remove** deletes it. **Turn AI off** stops AI calls.

- The key field is masked. After saving, the screen shows only the last four characters: **Key saved. Ends in XXXX.**
- The key is encrypted on the phone with an Android Keystore key (AES-256-GCM). It is not in logs, backups, exports or Android auto-backup.
- The default fast model is `deepseek-flash`; the constant lives in [`llm/AiClient.kt`](app/src/main/java/com/khoryz666/waypoint/llm/AiClient.kt) and the editable model names live in [`data/Settings.kt`](app/src/main/java/com/khoryz666/waypoint/data/Settings.kt).
- AI is used only for Uncertain/Unparsed entry fallback, Coach replies and the weekly review draft. Entry fallback sends the entry text plus today's date and currency. Coach sends your message and the week summary. Review sends the week summary. Photos, the key and the backup passphrase are not sent. Nothing from AI is saved without your confirmation.

## Optional Drive backup and restore

Backup is off until you set a passphrase and connect Google Drive.

### Set up

1. Open **Your data → Set up backup** (or **Restore a backup** on Welcome). Tap **Set up backup**.
2. Read the warning: **If you lose this passphrase, the backup cannot be recovered. Not even you can open it without it. Use at least 12 characters.** Tap **I understand**.
3. Enter a passphrase of 12 or more characters and tap **Save passphrase**. The app also offers to save it in Google Password Manager.
4. Tap **Connect Google Drive** and approve access. The app uses only the `drive.appdata` scope and can see only its own hidden `appDataFolder` in your Drive.
5. **Back up now** uploads immediately. After that, backups run automatically about 10 minutes after a change, and once a day. Drive keeps the newest backup of each of the last 7 days and the first backup of each of the last 12 months.

- **Encrypted on the phone before upload:** Room tables to JSON, gzip, then AES-256-GCM with a fresh nonce per file. The key is PBKDF2-HMAC-SHA256 from your passphrase with a random salt and 600,000 iterations. File header: `WPB1 | salt | nonce | ciphertext + tag`.
- Drive receives only ciphertext, named `waypoint-<UTC time>.wpb`. The phone caches the derived key encrypted by Android Keystore so automatic backups need no passphrase. The backup contains no DeepSeek key, GitHub token, OAuth token or passphrase.
- **Lost passphrase:** nobody can decrypt the backups, including you. There is no reset. Keep the passphrase safe. On a new phone or after cleared data, the passphrase is the only way to restore.

### Restore

1. Connect Google Drive, tap **Load backups** and choose a backup.
2. Enter the passphrase for that backup and tap **Check backup**. The app downloads and decrypts it, validates the whole file, and compares it with local data. Older backup schemas are migrated; a backup from a newer app version is refused.
3. **Ready to restore** shows the row count in the backup and on this phone. If local data is newer, it says **Your local data is newer than this backup.** Tap **Replace phone data**, confirm **Replace all phone data?** (which warns again if local is newer), then **Replace**.
4. Restore replaces every table in one Room transaction. If anything fails, local data is untouched. **Backup restored.** appears on success. Cancel before confirming changes nothing.

## What works offline

Everything below works in airplane mode with no key and no account:

- Welcome, Find a goal, First steps, editing goals and steps, and language, currency and time zone in **More settings**.
- Local parser and all four entry types, including Uncertain/Unparsed confirm cards, Save and Undo.
- Route, Make today smaller, Recall, Focus timer (and its notification), Proof with photo/file/link/line.
- Coach local findings, fixed question chips, step suggestions and disagreements.
- Weekly review with **Written on this phone**, saved and reloaded from Room.
- Life cards, sleep and spending histories, manual night entry and delete.
- Hard day text, private note, Rest today and your trusted contact choice. Sending a message, dialling or opening a helpline uses your phone/messaging app or browser.
- Nudges, evening check-in notification and check-in actions.
- Switch AI on/off, change key settings, export JSON, delete everything.

Needs network: DeepSeek calls and Google Drive backup or restore. GitHub commit sync is optional and also needs network.

## Troubleshooting

### AI

| State | What you see | What to do |
|---|---|---|
| No key | **No API key.** / **Add a DeepSeek key first.** | Save a key in AI settings, or keep using the local card, Coach reply or review. |
| Invalid key | **API key invalid.** / **That key isn't valid.** | Check the key, paste it again, tap **Test**, then **Save**. Includes 401/403/402, empty balance and model unavailable. Local paths still work. |
| Rate limit | **AI is busy. Try again.** / **DeepSeek is busy. Try again shortly.** | Wait and retry; 429 is retried a few times first. The local path completes meanwhile. |
| Network or timeout | **Can't reach AI. Check your connection.** / **Can't reach DeepSeek. Check your connection.** | Check connection and retry. Covers offline, timeout and 5xx. Local path completes. |
| Bad response | **AI reply was not usable.** / **DeepSeek sent an unexpected reply.** | Nothing partial is saved. Retry, or edit and save the local card, reply or review. |
| Key save failed | **Couldn't save the key.** | Try again; check phone storage. |

### Backup

| State | What you see | What to do |
|---|---|---|
| Sign-in unavailable or misconfigured | **Google sign-in is not available or is not set up for this build. Backup stays off; the rest of the app still works.** | The build needs an Android OAuth client for its package and SHA-1: [docs/google-setup.md](docs/google-setup.md). Everything else works. |
| Passphrase too short | **Use at least 12 characters.** | Use 12 or more. |
| No passphrase / not connected | **Set up a backup passphrase first.** / **Connect Google Drive first.** | Finish setup or connect Google Drive. |
| Sign-in cancelled | **Sign-in was cancelled.** | Tap Connect again. |
| Sign-in expired or revoked | **Google Drive sign-in expired. Connect again.** / **Google Drive needs you to sign in again.** | Tap **Sign in again** or **Connect Google Drive**. |
| Drive error | **Google Drive returned an error (code). Nothing was changed.** / **Could not reach Google Drive. Check your connection.** | Retry; check connection and Drive availability. Local data is untouched. |
| Wrong passphrase or damaged | **Wrong passphrase or damaged backup. Nothing was changed.** | Check the passphrase. **More settings → New passphrase** starts a new chain; older backups need their old passphrase. Local data is untouched. |
| Tampered or not a backup | **That file is not a Waypoint backup. Nothing was changed.** or the wrong-passphrase message when encrypted bytes were changed. | Choose another backup. AES-GCM rejects tampering; local data is untouched. |
| Newer backup | **This backup is from a newer version of Waypoint. Update the app first.** | Install the newer app and try again. |
| Local data is newer | **Your local data is newer than this backup.** before replacing, and again in the confirm dialog. | Replacing loses those newer local changes. Cancel to keep them, or make a fresh backup first. |
| Generic error | **Something went wrong. Nothing was changed.** | Retry. Local data is untouched. |

Lost passphrase: cannot be recovered. Backups stay encrypted; local data on the phone is not affected.

### Storage

| State | What you see | What to do |
|---|---|---|
| Save failed | **Couldn't save. Try again.** / **Something went wrong.** | Free space and retry. Do not uninstall or clear data. Export or back up first if it repeats. |
| Proof photo/file failed | **Couldn't save that photo.** / **Couldn't save that file.** | Free space and pick again. Proofs are stored in app-private storage; no gallery or file permission is needed. |
| Load failed | **Couldn't load today.** / **Couldn't load life.** / **Couldn't load the review.** / **Couldn't load history.** | Go back and open the screen again. Restarting the phone keeps Room data. |
| Export failed | **Couldn't export your data.** | Free space and retry. Export writes unencrypted JSON in app cache, then opens the share sheet. |
| Delete failed | **Couldn't delete everything.** | Free space and retry. Delete asks for confirmation and resets to first run. |

### Notifications

- **Permission:** Android 13 and newer asks for notification permission after setup. If you denied it, open Android **Settings → Apps → Waypoint → Notifications** and allow it. Channels: Timer, What did you do?, Nudges, Reminders, Evening check-in.
- **Evening check-in does not appear:** check **Your data → How Waypoint nudges you**: switch on, chosen time (default 21:00), and the step still open. It fires once a day and stays silent when today's step is done. **Not tonight** dismisses it; **Tomorrow** moves the step; **Start** opens Focus. No app-usage or overlay permission is used. Android may delay background work slightly under battery saving.
- **Focus timer notification missing:** allow notifications, then start Focus from Today. Stopping early keeps the minutes. The timer keeps time from Room, so closing the app or restarting the phone does not reset it.
- **Only timed notification:** the evening check-in is the only scheduled nudge. The old idle nudge and automatic reminder notifications were retired so every nudge is listed on **Your data → How Waypoint nudges you**. **End of day** and **Weekly review** stay reachable by hand from **Your data** and **Coach**.

## Building and testing

Use the dev shell: `nix develop` (or `direnv allow`). The flake provides JDK 17 and the Android SDK for platform 35. `nix develop .#emulator` adds the emulator.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

CI runs `./gradlew lintDebug testDebugUnitTest assembleRelease`. Debug builds add `.debug` to the package; `minSdk` is 29 and `targetSdk` is 35.

- **Code layout:** `domain/` (plain Kotlin rules and `LocalEntryParser`), `data/` (Room, settings, encrypted secrets), `llm/`, `ingest/`, `timer/`, `backup/`, `github/`, `ui/` and `work/`.
- **Shared parser cases:** [`testdata/parser-cases.json`](testdata/parser-cases.json) fixes "now", time zone, currency, input, expected result and fields. The Kotlin parser and the JS port in the digital twin are both tested against it. Cover all four types, ambiguous, out-of-range and nonsense input.
- **Tests:** `./gradlew testDebugUnitTest` runs parser cases, the Room 1→2 migration test, backup round-trip, wrong-passphrase and tamper tests, AI MockWebServer tests, and coach/review numeric validation. DeepSeek live checks use `fixtures/` only when run by hand: [fixtures/README.md](fixtures/README.md).
- **Strings:** shared strings live in `tools/strings_table.py`; run `python3 tools/strings.py` from the repo root to regenerate `app/src/main/res/values/strings.xml` and `values-zh-rCN/strings.xml` (it also reports missing/unused keys). Slice strings are edited directly in `app/src/main/res/values/strings_{a,b,c,d,f,j,k,nav,recall,extra}.xml` and their `values-zh-rCN/` copies; `values/crisis_numbers.xml` holds the crisis numbers and their last-checked date.
- **Design and notes:** approved screens are in [`docs/wireframes/`](docs/wireframes/); the upgrade brief and baseline are in [`docs/BRIEF.md`](docs/BRIEF.md) and [`docs/UPGRADE.md`](docs/UPGRADE.md).

### Room schema

Every table in schema v2, with column names, PK/FK marks and relationships:

![Waypoint Room schema v2 ERD: tracks, units, logs, feedback, next_steps, sessions, day_types, day_assignments, sleep_records, balance_events, reviews, usage_records, review_questions, commits, proofs, coach_messages and private_notes](docs/diagrams/waypoint-erd.drawio.svg)

Solid lines are Room foreign keys (`units.trackId` to `tracks.id`, `proofs.stepId` to `units.id`). Dashed lines are ID columns linked by convention without a Room foreign key; JSON id lists (`logs.unitIds`, `coach_messages.refs`) are not drawn. Column types, nullability, defaults and indexes are in the exported [`AppDatabase/2.json`](app/schemas/com.khoryz666.waypoint.data.AppDatabase/2.json).

### Architecture

![Waypoint architecture: Compose UI, ViewModels, repositories, Room, local parser and rules, WorkManager and Keystore inside the phone; optional DeepSeek and Google Drive outside, with message/summary and encrypted file crossing the phone boundary](docs/diagrams/waypoint-architecture.drawio.svg)

### Digital twin

The [digital twin in pages/](pages/) is a static web copy of the finished app, not the Android app itself. GitHub Pages serves it from [`docs/twin/`](docs/twin/) at <https://khoryz666.github.io/waypoint/twin/>; the `Pages` workflow tests the parser and syncs `pages/` into `docs/twin/` because Pages is enabled on `main` `/docs`. It reproduces the screens, saves in browser storage, runs the shared parser cases in Node, and includes the captioned recording of the real app on the emulator in airplane mode. DeepSeek and Drive actions in the twin say they work only in the Android app.

### Release

1. Set `waypoint.version` in [`gradle.properties`](gradle.properties) (currently `4.0.0`).
2. Add a matching `## [x.y.z]` section to [`CHANGELOG.md`](CHANGELOG.md).
3. Commit, then push a `vx.y.z` tag. The Release workflow checks that the tag matches `waypoint.version`, extracts the changelog section, builds a signed APK, names it `Waypoint-x.y.z.apk` and publishes a GitHub Release.

The release signing key and workflow secrets are described in [`docs/signing.md`](docs/signing.md). Locally, `assembleRelease` signs only when `WAYPOINT_KEYSTORE`, `WAYPOINT_KEYSTORE_PASSWORD`, `WAYPOINT_KEY_ALIAS` and `WAYPOINT_KEY_PASSWORD` are set (environment or `~/.gradle/gradle.properties`); without them it builds unsigned.
