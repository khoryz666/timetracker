# Task: Build the next version of Waypoint, an existing Android app: offline-first, documented, with a digital twin in pages/

Waypoint already exists and has users' data in it. This is an upgrade, not a
rewrite or a new project.

You are the orchestrator. Delegate the work to subagents as laid out below,
integrate their branches, and verify the result yourself. Keep going until
"Done means" is met or only items under "Needs the user" remain.

The user has approved a full visual redesign. Its 15 screens are in the
`wireframes/` folder delivered with this brief. Open every PNG before planning.

## Repo
- Path: /home/hongye/Desktop/waypoint (Kotlin, Compose, Room, WorkManager)
- Package: com.khoryz666.waypoint, minSdk 29, compileSdk/targetSdk 35
- Stack: Kotlin 2.1.0, AGP 8.13.2, Compose BOM 2024.12.01, Material 3,
  Room 2.6.1 (KSP), DataStore, WorkManager 2.10, Navigation Compose,
  OkHttp 4.12, kotlinx.serialization, Play Services Auth / Credentials
- Read README.md, DECISIONS.md and CHANGELOG.md before touching code.
  Recorded decisions win over this brief. If the two conflict, follow
  DECISIONS.md and report the conflict. One exception: the approved wireframes
  win on navigation, layout, look and copy. Record that in DECISIONS.md.
- If the repo has a dev shell (flake.nix, shell.nix), run all commands in it.

## Upgrade rules (existing app)
- Extend the code that is there. Keep its architecture, naming and patterns.
  Replace a working part only when a rule below requires it, and say why.
- Every existing feature keeps working unless this brief changes it. Remove
  nothing a user can see without asking.
- Updating over the old version must keep all existing data, settings, saved
  keys and backups. Keep the package name and signing setup. Never tell the
  user to uninstall or clear data.
- Set the new versionName following the pattern in CHANGELOG.md, and raise
  versionCode.

---

## Product rules

### 1. No-key parity (hard rule)
The app MUST be fully usable with no DeepSeek API key and no network. A key
only improves text parsing and prose. Every screen, entry type, plan, review
and local backup step works without one. No screen may dead-end with "add an
API key" unless the user explicitly tapped an AI action. (Uploading to Drive
needs network, but never a DeepSeek key.)

### 2. Entry parsing
The local parser always runs first and returns one of three results:

| Result | When | Behaviour |
|---|---|---|
| Confident | Exactly one entry type matches, all its required fields are present and in range, and no meaningful text is left unexplained | Save, offer Undo |
| Uncertain | Several types match, or a field is missing, out of range or ambiguous | Editable confirm card, prefilled. Nothing saved until confirmed |
| Unparsed | No type matches | Same card with the raw text and a type picker |

Never save a wrong parse silently. When in doubt, return Uncertain.
With a key, DeepSeek may be asked about Uncertain or Unparsed input only. Its
result goes to the confirm card and is never saved automatically.

### 3. DeepSeek
- Check DeepSeek's current API docs for the model name and JSON output mode;
  do not rely on memory. Keep the model name in one place.
- Send only what the action needs: the entry text, or the Room summary for
  that plan or review.
- Validate responses strictly against a schema. Any number in AI prose must
  appear in the summary that was sent; otherwise treat it as a bad response.
- Map errors to user-facing states: no key, invalid key, rate limit, network
  (including timeout), bad response. Show a short inline error and fall back
  to the local path. Never fake an AI response or block the flow.
- Store the key encrypted with an Android Keystore key. Mask it in the UI.
  Keep it out of logs, backups, and Android auto-backup.

### 4. Storage and backup
- Room is the source of truth. Every number on screen comes from Room.
- Schema changes ship with a migration and a migration test. No destructive
  fallback.
- Drive backup is off until the user configures it. Encrypt on-device before
  upload; Drive only ever receives ciphertext.
- Unless DECISIONS.md says otherwise: PBKDF2-HMAC-SHA256 with a random salt
  and at least 600,000 iterations, AES-256-GCM with a fresh nonce per file, a
  versioned file header, and the Drive appDataFolder via the drive.appdata
  scope.
- Say plainly at setup that a lost passphrase cannot be recovered.
- Restore: decrypt and validate the whole file first, compare it with local
  data, and ask for confirmation before replacing anything. Say so explicitly
  when local data is newer. Apply it atomically, so a failed restore leaves
  local data untouched.
- Document the key and passphrase boundary in docs/google-setup.md.
- If Google sign-in is unavailable or misconfigured, the backup screen
  explains it and the rest of the app is unaffected.

### 5. Design (approved, follow it)
`docs/wireframes/NN-Name.png` is the target look at 2x (390 × 844 dp).
`docs/wireframes/html/` holds the same screens as plain HTML: take exact
sizes, spacing, icon paths and copy from there. Build them in Compose; never
ship them in a WebView.

| Token | Value |
|---|---|
| Ground / surface / line | `#F3F4F8` / `#FFFFFF` / `#DDE0EA` |
| Ink (text, dark screens, dark buttons) | `#14193A` |
| Muted text; on ink | `#565C7C`; `#B9BFDA` |
| Accent (one main action, current step) | `#F5B021`, always with ink text on it, never as text |
| Accent tint (selected, flagged row) | `#FFF3D6` |
| Control outline | `#A9AFC6` |
| Success / error | `#1E6B4F` / `#B3261E`, always with words, never colour alone |
| Type | Instrument Sans 400, 500, 600, bundled as a font resource with its OFL licence; tabular numbers |
| Corners | cards 20 dp, buttons 14 dp, inputs 12 to 16 dp |
| Screen padding / button height | 24 dp / 52 dp |

- Bottom bar: Today, Route, Log, Coach, Life. Settings opens from Today.
- At most one accent button per screen.
- No charts, sparklines, KPI cards, gradients, shadows or decorative motion.
- Edge-to-edge with insets, 48 dp touch targets, back navigation everywhere.
  Screens scroll when content or a larger font size needs it.
- Every list and detail screen handles loading, empty, content and error, in
  the same style. Strings live in resources.
- Few words. Use the wireframe copy as written. For new copy: titles up to 5
  words, buttons up to 3, helper text one line, coach replies up to 3 short
  sentences. If a label explains itself, add no helper text. Never shorten
  away what is sent to the AI, the passphrase warning, the hard day contacts,
  errors, or delete and restore confirmations.
- Dark theme: if the app has one now, keep it and derive it from the ink
  screens (06-Focus). If not, do not add one.
- Names, goals and numbers in the wireframes (the small game, Aina, RM 9.50)
  are samples. Production screens show the user's own data or an empty state.

### 6. Screens and behaviour

| Screen | What must be true |
|---|---|
| 01 Welcome | First run only. People updating with existing data go straight to Today |
| 02 FindGoal | Turns a vague wish into a goal with a finish line and date. The user picks or writes it. Without AI, use local templates by goal type and let the user edit |
| 03 FirstSteps | Each step fits one sitting and has a "done when" someone could check. Cue, place and minutes are set here. Everything is editable |
| 04 Today | One step only, then one log field and today's entries. If today's step is done, show that and tomorrow's step |
| 05 Log | The confirm card from rule 2. A Confident entry saves and shows Undo instead |
| 06 Focus | Keeps correct time when the app is closed or the phone restarts. Keep the existing notification control. Stopping early keeps the minutes |
| 07 Proof | Photo, file, link or one written line; a photo is never required. Ends with "Done for today" |
| 08 Route | All steps in order. "Make it smaller" splits the current step |
| 09 Coach | See rule 7 |
| 10 Review | Real week from Room. Without AI, show "Written on this phone" by the date. One thing that worked, one that got in the way, one change |
| 11 Pause | A notification at the time the user chose (default 9 pm), once a day, only if the step is open. No app-usage or overlay permission |
| 12 HardDay | See rule 8 |
| 13 Life | Sleep, spending and savings. Patterns need at least two matching nights and must say how little data they rest on |
| 14 Nudges | Lists every method the app uses to influence the user. Each switch really turns it off |
| 15 Privacy | AI, backup, nudges, export, delete. The text must match what the code sends |

- Existing features with no wireframe stay, restyled to match. Recall quizzes
  open from Route. Photo and screenshot input goes inside the Log field. Sleep
  and spending history opens from the Life cards. Existing translations get
  the new strings too.
- Map old goals, plans and entries to the new model in the migration. A goal
  without steps asks for its first step. Never invent data to fill a screen.

### 7. The coach
- Speaks like a fair expert. Order: the honest answer first, the evidence,
  then one change. One criticism at a time, about the plan or the behaviour,
  never the person.
- Praise only for something in the log. If the user is wrong, say so plainly.
  If they disagree, record it and adjust the suggestion; do not give in just
  to please them, and do not repeat the point.
- Every judgement links to the log rows behind it. Calculate dates and totals
  in Kotlin and pass them in; the model only words them.
- Say when the data is too thin. No medical, legal or investment advice.
- Without AI: the same screen shows on-device findings from fixed rules, and
  the text field is replaced by a short list of questions the app can answer.
- Implement with typed in-app functions (read week summary, propose a step
  change). The user confirms every change. Do not add MCP.
- AI is off until the user turns it on. At that point ask them to confirm they
  are 18 or over, or that a parent or guardian agreed. Do not store a birth
  date.

### 8. Hard day screen
- Fixed text in resources. AI never writes it, and it works offline with no
  key. When AI is off, change "I am an AI." to "I am an app."
- Open it from a link that is always visible in Coach, and automatically when
  the local check finds distress in a message or entry. Run that check before
  any AI call; on a match, do not send the text to DeepSeek. When unsure,
  show the screen.
- Cover English, Malay and Chinese phrases in the check, with tests that also
  include ordinary lines such as "this bug is killing me".
- "Message" opens the user's own messaging app with the contact they chose and
  an empty message. If none is chosen, show "Choose someone you trust". The
  app never contacts anyone by itself.
- Malaysia: Befrienders KL 03-7627 2929 and emergency 999, dialled through
  ACTION_DIAL. Keep numbers in one resource file with a "last checked" date.
  In any other region, show a link to https://findahelpline.com and "call your
  local emergency number"; never show the Malaysian numbers there.
- "Keep writing here" saves a private note on the phone and sends it nowhere.
- "Rest today" moves the step to tomorrow with no penalty.

### 9. Honest by design
- No streaks that can be lost, random rewards, guilt copy, endless feeds, fake
  urgency or ads. No nudge may exist that is missing from 14 Nudges.
- The app should need about five minutes of screen time a day outside Focus.
- Public copy must not say "all data stays on the device". Say: "Data is stored
  on your phone. Only what you send to the AI, and encrypted backups you turn
  on, leave it."

### 10. Forbidden
- Stubbed handlers, TODO screens, fake AI output, or mock data in production
  paths. (Labelled sample data inside pages/ is the only exception.)
- Adding a dependency without saying why.
- Changing a DECISIONS.md choice silently.
- Deleting, skipping or weakening a test to get a green build.
- Calling work done without a passing build and tests.

---

## How to delegate

### Setup (you, before spawning anyone)
1. Create the branch `feat/offline-first`. If the working tree has
   uncommitted changes, commit them there first as a separate checkpoint,
   leaving out secrets. Worktrees do not include uncommitted files.
2. Save this brief to docs/BRIEF.md, copy `wireframes/` to docs/wireframes/,
   and commit both. Subagents may not see this
   conversation, so each one is told to read that file.
3. Record the starting point before changing code:
   - Tag the current commit `pre-upgrade` (local tag). Build its debug APK
     and keep it outside the repo for the upgrade test. If it does not
     compile, make only the fixes needed to build it, without touching the
     database, and note them.
   - Write docs/UPGRADE.md: every existing screen and feature, the current
     Room version and tables, and for each requirement in this brief whether
     it is already done, partly done, broken or missing. Agents build only
     what is not already done.
   - If Room schema export is off, turn it on and export the current schema
     before changing any entity, so migrations can be tested against it.
   - Run `./gradlew assembleDebug testDebugUnitTest`. List what was already
     broken, fix it, and commit the green baseline.
4. Write and commit the shared contracts the parallel agents build against,
   reusing existing types where they fit:
   entry model and parse result types, Room entities/DAOs/migrations, the
   AI client interface and error type, the Room summary model, the backup
   repository interface, navigation routes, the goal/step/proof/nudge models,
   and the Compose theme and shared components (buttons, card, fields, step
   row, bottom bar) from rule 5.
5. Create `testdata/parser-cases.json`: input text, expected result, expected
   fields, and the fixed "now" and time zone used. Cover all four entry types
   plus ambiguous, out-of-range and nonsense input. The Kotlin parser and the
   digital twin are both tested against this one file.

### Agents and waves
Merge each wave and get a green build before starting the next.

| Wave | Agent | Scope |
|---|---|---|
| 1 | A: Entry | Local parser, confirm card, Undo. Screens 04, 05, 06, 13 |
| 1 | B: DeepSeek | API client, validation, error mapping, key storage, the AI section of Settings. MockWebServer tests |
| 1 | C: Backup | Encryption, Drive client, backup/restore UI, retention, docs/google-setup.md |
| 1 | J: Goals and steps | Steps, proof and splitting. Screens 01, 02, 03, 07, 08 |
| 2 | D: Coach and review | Local generator and findings, AI drafting through B's client, edit before save, persistence. Screens 09, 10 |
| 2 | K: Nudges and care | Notifications, settings, the distress check. Screens 11, 12, 14, 15 |
| 2 | F: AI entry parsing | Connect B's client to A's Uncertain/Unparsed flow |
| 3 | G: Polish | Empty/error states, strings, accessibility, dead code |
| 4 | E: Digital twin | pages/ and its deploy workflow (spec below). Starts after polish so it copies the final screens |
| 4 | I: Docs | README.md operating guide and the three diagrams (spec below) |
| 5 | H: Verifier | Did not write any of the code. Checks every item in "Done means" and reports failures; fixes nothing |

Send H's failures back to the agent that owns the code, then run H again.

### Ground rules
- Each implementing agent works in its own git worktree and branch, off the
  latest `feat/offline-first`. Copy the untracked `local.properties` into each
  worktree so Gradle finds the SDK, and never commit it.
- Only you edit shared files: Room database class and migrations, navigation
  graph, Gradle files and version catalog, AndroidManifest.xml, DECISIONS.md,
  CHANGELOG.md, and `testdata/`. Agents request changes to these in their
  report.
- Each agent puts its strings in its own file, such as `strings_entry.xml`.
- Only one agent uses the emulator at a time. If parallel Gradle builds
  exhaust memory, run them one after another.
- Merge one branch at a time and run the full build and tests after each.
- Commit locally as you go. Do not push, open a PR, change repository
  settings or publish anything without the user's approval.

### What each subagent gets
Goal and scope, the rules above that apply (by number), files it owns, files
it must not touch, contracts to use, acceptance checks, and this report format:
- Files changed
- Commands run, with actual results
- Assumptions made
- Shared-file changes requested
- Anything unfinished or unverified

Do not accept "it works" without command output. Check the diff yourself.

---

## Acceptance per slice
- **Entry:** with no key and airplane mode on, each of the four types goes
  from typed text to Room and is visible on the right screen after a force
  stop and relaunch. Undo removes the row. All parser cases pass.
- **DeepSeek:** the key can be saved, tested and removed. Tests cover no key,
  401, 429, 5xx, timeout, offline, malformed JSON, and valid JSON with the
  wrong schema. No live network in unit tests.
- **Design:** for each of the 15 screens, an emulator screenshot beside its
  wireframe. Fix visible differences in layout, spacing, colour or copy.
- **Goals and steps:** create a goal, finish a step with proof, split a step,
  miss a day, and see Route update each time, after a restart too.
- **Coach:** tests show it disagrees when the log disagrees, gives no praise
  without a log entry, and rejects invented numbers.
- **Nudges and care:** each switch stops its nudge. The check-in stays silent
  when the step is done. A distress message makes no network request (proved
  with MockWebServer), and the hard day screen works in airplane mode.
- **Plans and review:** generated from Room summaries, editable before save,
  and reloaded from storage on reopen. The no-key version is labelled
  "Written on this phone". With too little data it says so rather than inventing
  content.
- **Backup:** tests prove the round trip restores identical data, the output
  contains no known plaintext, and a wrong passphrase or tampered file is
  rejected with local data unchanged. Drive calls are tested with
  MockWebServer.

---

## README and diagrams
README.md must let someone who has never seen Waypoint install it and use
every feature without asking anyone.

**Operating guide**, in this order: what Waypoint does; install, and update
from the previous version; first run; adding each of the four entry types with
real example inputs; what Undo and the confirm card do; plans and weekly
review; optional DeepSeek key; optional Drive backup and restore; what works
offline; troubleshooting for each error state; building and testing for
developers. Link to the twin in pages/. Every example input must be in
`testdata/parser-cases.json`, so it is known to work.

**Three diagrams**, embedded in README.md as images with alt text. Put the
flow diagram beside the operating guide, and the other two in the developer
section.

| File | Shows | Source of truth |
|---|---|---|
| `docs/diagrams/waypoint-flow.drawio.svg` | How a person uses the app: choose a goal, make steps, do today's step, add proof, weekly review. Plus logging: type, then Confident (save, Undo) or Not sure (confirm card) | The finished navigation graph |
| `docs/diagrams/waypoint-erd.drawio.svg` | Every Room table: column names, PK and FK marks, and relationship lines with cardinality | The exported Room schema JSON for the final version |
| `docs/diagrams/waypoint-architecture.drawio.svg` | The parts and what passes between them: Compose UI, ViewModels, repositories, Room, local parser and rules, WorkManager, Keystore. One box marks the phone. Outside it, only DeepSeek and Google Drive, both marked "optional" | The finished code, not the plan |

**Plain and few words:**
- One idea per box, up to 3 words (table and column names excepted). Line
  labels up to 2 words, and only where the line is unclear without one.
- At most 15 boxes in the flow and 12 in the architecture diagram. Leave out
  error paths and detail; the README text covers those.
- In the ERD, leave out column types and nullability. Link to the schema JSON
  for them.
- Same style in all three: white background, ink `#14193A` lines and text,
  white boxes, `#F5B021` only for the starting point or main path, dashed
  lines for optional parts. One font, one line weight, straight or
  right-angled lines. No icons, shadows, gradients, notes or title banners.
- In the architecture diagram, label the two lines leaving the phone with what
  crosses them: "message, summary" to DeepSeek and "encrypted file" to Drive.

**File format:**
- Each file must be a real `.drawio.svg`: it displays as an image and also
  opens for editing in draw.io, because the diagram XML is embedded in it.
  Write the draw.io XML, then export it with the draw.io desktop CLI:
  `drawio -x -f svg --embed-diagram -o <name>.drawio.svg <name>.drawio`
  (use `xvfb-run` with no display). A plain SVG with the extension renamed is
  not acceptable. If the CLI cannot be installed, report it.
- Use plain-text labels (`html=0`), so text also renders where embedded HTML
  is not supported. Set a solid white background so it reads in dark mode.
- Draw only relationships that exist. If tables are linked by convention and
  not by a foreign key, use a dashed line and explain it in one README line
  under the diagram.
- Check each one by viewing the rendered image: no overlapping boxes, no
  lines through text, readable at README width.

---

## Digital twin in pages/
A website that teaches people to operate Waypoint by using it: an interactive
copy of the finished app inside a phone frame. It is a web copy, not the
Android app itself, and the page must say so.

**The twin**
- Reproduce every main screen of the finished app: same navigation, layout,
  labels, colours, and empty and error states. Read the Compose code, theme
  and string resources and compare against emulator screenshots. Do not
  design from memory.
- It really works: typing an entry runs a JS port of the local parser, shows
  Undo or the confirm card, saves to browser storage, survives a reload, and
  feeds a plan and weekly review computed from those entries.
- The JS parser must pass every case in `testdata/parser-cases.json`. Add a
  dependency-free Node test for this.
- DeepSeek and Drive screens can be opened, but their actions say "Only in
  the Android app". No simulated AI output or uploads, and no field that
  accepts a real API key, password or passphrase.

**Guided walkthrough**
- A step list beside the phone (below it on small screens) covers: add each
  entry type, undo one, fix an uncertain entry, make a plan, make a weekly
  review, and see where AI and backup are set up.
- Each step highlights the control to use and moves on when the user has
  actually done it. Include back, skip and restart, plus a free-use mode.
- Start empty. "Load sample data" adds the small-game story from the
  wireframes, clearly labelled as a sample; "Reset"
  clears everything.

**Real recording**
- Add one captioned video, 60 to 90 seconds, of the real app on the emulator
  in airplane mode doing the same walkthrough (`adb shell screenrecord`).
  Keep it under 10 MB, do not autoplay it, and show no keys or account names.
  Never present the twin as a recording of the real app.

**Build and deploy**
- Static HTML, CSS and JS. No backend, framework, build step, tracking or
  third-party requests. Relative URLs, so it works under a project path.
- Works from 360px up and by keyboard, respects reduced motion, and has no
  console errors.
- Deploy with a GitHub Actions workflow that tests the parser and then
  publishes the pages/ folder. (GitHub Pages' branch setting only serves the
  root or /docs, so pages/ needs a workflow.)
- Verify locally with `python3 -m http.server -d pages 8000`, in a real
  browser. Prepare the deploy, then ask the user before pushing or enabling
  Pages.

---

## Needs the user
Do not block on these or work around them. Finish everything else and list
them at the end with exact steps:
- Google Cloud OAuth client and signing SHA-1, for a real Drive upload
- A DeepSeek key, for a live AI check. The user enters it in the app; never
  ask for it in chat or write it to a file
- A counsellor's review of 12 HardDay and its phrase list before the app is
  promoted to teenagers
- Approval to push and enable GitHub Pages
- The release signing key, if the installed app was signed with one. Test
  upgrades with debug builds until then

For any other unclear point, take the simplest option that fits
DECISIONS.md, record it, and continue.

## Done means
- [ ] `./gradlew assembleDebug testDebugUnitTest` passes on
      `feat/offline-first` from a clean build, with no new warnings that matter
- [ ] Upgrade test on the emulator: install the `pre-upgrade` APK, add data,
      install the new APK over it (`adb install -r`). All data and settings
      are intact, and every feature listed in docs/UPGRADE.md still works
- [ ] Emulator, cold install, no key, airplane mode: all four entry types
      added, still there after restart, local plan and weekly review created
- [ ] Emulator, invalid key: the AI action shows the right error and the
      local path still completes
- [ ] All 15 screens match docs/wireframes/, with no sample data or placeholder
      text in the app
- [ ] Backup round-trip, wrong-passphrase and tamper tests pass
- [ ] pages/ works locally in a browser: the whole guided walkthrough, reload
      and reset. Its screens match emulator screenshots, the real recording
      plays, and the shared parser cases pass in Node
- [ ] All three `.drawio.svg` files display in README.md, reopen in draw.io with
      editable shapes, and keep to the word and box limits. The ERD has every
      table and key in the final Room schema, and the architecture diagram
      matches the code
- [ ] The verifier operated the app using README.md alone, without gaps
- [ ] No secrets in git history; no stubs or TODOs in production paths
- [ ] DECISIONS.md, CHANGELOG.md and README.md match what was built

## Reporting
After each wave: what merged, files changed, commands run with results,
assumptions, and what is next. At the end: the checklist above with evidence
for each item, anything not verified and why, and the "Needs the user" list.
If something could not be tested, say so; do not mark it done.
