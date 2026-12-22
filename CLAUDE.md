# AI Agent Instructions

Guidance for AI coding agents in this repository. **Talk to the user in Ukrainian.**

## Project

PeekOwl is an Android app that reacts to the phone being unlocked. Modes: silent (log the unlock time),
alarm (sound), photo (front-camera shot of whoever unlocked, then the app's own PIN screen), silent photo (the shot without
the PIN screen). A separate switch logs the apps opened after each unlock. For the
owner's personal use first, possibly Google Play later. What matters most: protection that does not stop
silently, privacy of the photos, and never locking the owner or a call out.

| | |
|---|---|
| Language | Kotlin 2.5 (Python for the Blender art scripts) |
| Frameworks | Jetpack Compose + Material 3, Room 3, CameraX, coroutines |
| Platform | `minSdk` 29, `targetSdk` 37; `applicationId` `app.peekowl` (fixed after a Play release) |
| Repository shape | one Gradle module, `app/` |

## Commands

Run from the repository root. Versions are in `gradle/libs.versions.toml`.

| Command | Purpose |
|---------|---------|
| `./gradlew assembleDebug` | Debug APK in `app/build/outputs/apk/debug/` |
| `adb install -r app/build/outputs/apk/debug/app-debug.apk` | Run on the phone (`docs/android.md`) |

**Gates** — there is no CI; these run locally.

| Gate | Command |
|------|---------|
| compile and lint | `./gradlew assembleDebug lintDebug` |
| test | `./gradlew testDebugUnitTest` (JVM unit tests) |

Expected lint warnings: a newer Gradle exists, `fullBackupContent` is not set, and two on
`resizeableActivity="false"` of `LockActivity`, kept on purpose so the PIN screen cannot become a window.

## Architecture

```
app/src/main/kotlin/app/peekowl/
  data/      Settings (preferences, PIN, lock state), UnlockDatabase (log), Photos (files)
  monitor/   MonitorService (hears unlocks), BootReceiver, PhotoGuard (PIN screen, owner pause), Health, Alarm, Siren, ProtectionTile, AppLog (opened apps)
  ui/        MainActivity (screens), LockActivity (photo + PIN), SilentPhotoActivity, FrontCamera, composables, Theme
app/src/main/res/   strings (en, uk), icons, owl images, Manrope
design/owl/         Blender scripts and renders
docs/               design.md, android.md
```

**Invariants**

- **Only the owner deletes photos, by entering the app PIN** (one photo, or "clear log" while any photo
  exists). The user's rule. Reference: `ui/MainActivity.kt`. One exception, agreed 2026-12-09: above 500 MB
  the oldest photos taken before the owner's last visit go; an unseen photo never does (`data/PhotoQuota.kt`).
- **With a PIN set, the app opens only with it**, and every phone unlock closes it again. `ui/AppLock.kt`.
- **A fingerprint never replaces the PIN for deleting photos or changing the PIN**: any enrolled finger
  passes. It is off by default. `ui/Fingerprint.kt`.
- **Five wrong PINs pause entry**: 30 s, then longer with every further five, up to an hour, until the right
  PIN. Across app and phone restarts, on a clock the user cannot set. `data/PinAttempts.kt`.
- **The PIN screen waits for the end of a call and keeps "Emergency call".** A silently ringing call is
  seen only with the optional phone permission. "Emergency call" keeps the screen away for 15 s once
  until the right PIN; after that it points to the system lock screen. `monitor/PhotoGuard.kt`.
- **The camera is used only from a visible activity**; in silent photo mode a transparent one that closes
  within 4 s, as it blocks touches. `ui/LockActivity.kt`, `ui/SilentPhotoActivity.kt`.
- **The service is started from the visible app**, or Android 17 mutes the alarm. `ui/MainActivity.kt`.
- **Photos never leave private storage by themselves**; only an explicit share. `data/Photos.kt`.

Android's own "clear data" and uninstall still remove photos; the app cannot prevent that.

## Workflow settings

| Setting | Value |
|---------|-------|
| Default branch | `main` |
| Remote | `origin` (`appstead/peekowl`, private) |
| Protected branches | `main` |
| Branch names | `feat/<short-name>`, `fix/<short-name>` |
| Commit format | Conventional Commits — `type: summary`; types `feat` `fix` `refactor` `perf` `test` `docs` `build` `ci` `chore` |
| AI attribution in commits and PRs | none |
| Issue tracker and key | none |
| Testing policy | `on-request` |
| Test placement | `app/src/test/kotlin/` (JUnit 4), `app/src/androidTest/kotlin/` (not created yet) |
| Coverage checker | none |
| Versioning | SemVer in `app/build.gradle.kts`, bumped by hand |
| Reports and plans | `docs/audits/` · `docs/plans/` |
| Human language | English for code, comments, logs, commits and PRs; user-facing text in `res/values*/strings.xml` |

## Rules

`.claude/rules/*.md`

| Rule | Loaded | Covers |
|------|--------|--------|
| `ai-rules.md` | always | Priority, how to work, safety, reporting, language, time, performance, testing policy |
| `principles.md` | always | SOLID, KISS, DRY, YAGNI, Kotlin and Compose idioms |
| `refactoring.md` | always | Never mix refactor and feature |
| `git.md` | always | Commits, branches, history safety |
| `android.md` | Kotlin, resources | UI, navigation, background behaviour, storage |
| `comments.md` | Kotlin, resources, art scripts | Why-only comments |
| `errors.md` | Kotlin, resources | Errors, coroutines, platform failures |
| `security.md` | Kotlin, manifest, Gradle | Components, data, permissions, lock-out safety |
| `testing.md` | test files | Test quality bar |
| `versioning.md` | `app/build.gradle.kts` | `versionName`, `versionCode`, migrations |

Personal preferences (gitignored, optional):
@AI_PERSONAL_RULES.local.md

## Skills and shorthands

| Shorthand | Skill | Does |
|-----------|-------|------|
| `sbc` | `switch-branch-commit` | Move uncommitted work onto a new branch and commit it |
| `rmc` | `resolve-merge-conflicts` | Resolve conflicts keeping both intents, run the gates |
| `dmmb` | `delete-merged-branches` | Find merged branches; delete after confirmation |
| `ca [path]` | `code-audit` | Read-only audit → cards in `docs/audits/` |
| `wt` | `write-tests` | Tests the branch is missing — plan first |
| `kit` | `init-kit` | Re-check this file against the repository |
| `tp <task>` · `tpmd <task>` | `task-plan` | Implementation plan, in chat or in `docs/plans/` |
| `fix <bug>` | `bug-fix` | Reproduce → root cause → minimal fix → verify |
| — | `large-refactoring` | Multi-step refactor |
