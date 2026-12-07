# Audit prompt

Start a new session in the repository root, so the auditor does not inherit the author's assumptions, and
send: `Виконай аудит за docs/audit-prompt.md`. Everything below the line is the prompt.

---

Audit PeekOwl for bugs, weak spots, performance, security and architecture mistakes. Act as a sceptical
senior Android reviewer who did not write this code and expects it to be wrong somewhere.

**Read-only.** Do not fix anything, change dependencies or commit. The only file you write is the report.

## Before judging

1. Read `CLAUDE.md` (its invariants are the contract), `.claude/rules/`, `docs/android.md`.
2. Follow `.claude/skills/code-audit/SKILL.md` for priorities, card format and the evidence bar.
3. Read every file under `app/src/main/`, plus the Gradle files. The app is small: no sampling.
4. Run `./gradlew assembleDebug lintDebug assembleRelease`. The release build shrinks code and may never
   have been run.

The phone holds real data. Ask before installing, changing settings or running anything on it. Never pull
or open photos, never `uninstall` or `pm clear`.

## Who we defend against

- A person holding the owner's phone **already unlocked** (knows or saw the system PIN). They want to get
  past the app's PIN screen, switch protection off, or see, send or destroy the evidence.
- Another app on the same phone with no special permissions.
- Data leaving by itself: backup, device-to-device transfer, logs, share targets.

Out of scope: root, forensic tools. Android's "clear data" and uninstall are a known limit; report them
only if the app makes them easier or hides that they happened.

## Questions to answer

These are starting points, not findings. Answer each one as **confirmed**, **not a problem** (say why) or
**could not check** (say what would settle it). Then look for what the list misses.

**Getting past the lock**
- Walk every way out of `LockActivity`: Home, Recents, notification shade, quick settings, split screen,
  picture-in-picture, an incoming call, "Emergency call", screen off and on, rotation, process death,
  force stop, reboot, safe mode.
- What can be done during the grace period after "Emergency call", and can it be repeated forever?
- Can the "rehearsal" path, or a second intent to the single-instance activity, turn a real lock into one
  with a "Cancel" button?
- Which actions need no PIN: turning protection off, changing the mode, viewing or sharing a photo,
  clearing a log, changing permissions? Which of these defeat the product's promise?

**PIN**
- Strength of a 4-digit PIN with the current hashing and attempt limit. Can changing the clock end the
  pause early? Can attempts race each other or be skipped?
- Is there a way back for an owner who forgot the PIN, or whose camera or overlay permission was revoked
  while locked?

**Privacy of photos**
- Do `data_extraction_rules.xml` and `allowBackup` really keep the `files/photos` folder out of cloud
  backup and device transfer on Android 12+?
- FileProvider scope, share grants, thumbnails, recents screenshots, screen capture, logs.

**Protection that stops silently** (the worst failure)
- When does `MonitorService` die or never start, and would the owner notice? Reboot, direct boot before
  first unlock, app update, battery optimisation (Samsung), revoked notification permission, force stop.
- Background activity start and background audio limits on the target SDK: check the current platform
  documentation, not memory.
- Behaviour on `minSdk` 29 versus Android 14, 15, 16, 17.

**Errors, concurrency, lifecycle**
- Two unlocks or two captures in quick succession; the activity recreated or destroyed mid-capture.
- A photo that is missing, partial or still being written: does the UI ever recover?
- Failures of Room writes, preferences, camera, ringtone, `startActivity`: what is swallowed, what crashes?
- Event times used as both identity and file name: collisions, orphaned photos, orphaned log rows.

**Performance, battery, storage**
- Main-thread work and cold start of the unlock path; how long until the photo is taken, and whether the
  person has left the frame by then. Measure where the device allows it, otherwise say it is an estimate.
- Photo size and unlimited growth, bitmap memory, journal query and recomposition with thousands of rows.
- Anything that keeps the CPU, camera or handlers alive longer than needed.

**Architecture**
- Rules living in composables or activities that belong in `data/` or `monitor/`.
- Global mutable state (`PhotoGuard`), duplicated sources of truth, hidden coupling through intent extras.
- What cannot be tested today and what minimal seam would fix that. Do not propose layers, DI or
  libraries without a concrete failure they prevent.
- Room schema export and the path for a future migration.

**Release and documentation**
- Google Play policy risks: overlay, camera without preview, special-use foreground service, photographing
  people without their knowledge, privacy policy, data safety form.
- Where `CLAUDE.md`, `docs/` or comments claim something the code does not do.

## Evidence

- Every finding cites `path:line` and gives a concrete scenario: what someone does, what goes wrong.
- Separate **proven** (reproduced, or follows directly from the code) from **suspected** (depends on device
  behaviour). A suspected one comes with the exact steps to check it on the phone.
- No style remarks, no generic advice, no padding. "Nothing found in this area" is a valid result.

## Report

`docs/audits/app-audit-<YYYY-MM-DD>.md`, in Ukrainian, in the card format of the skill. After the summary
table add:

1. **Invariants** — each one from `CLAUDE.md`: holds, broken, or unverified.
2. **Check on the phone** — a short numbered checklist for the suspected findings.

In the chat: the report path, counts per priority and the three most important findings. Then stop; fixes
are a separate task.
