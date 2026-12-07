---
paths:
  - "**/*.{kt,kts}"
  - "**/AndroidManifest.xml"
  - "**/res/xml/*.xml"
  - "gradle/**"
---

# Security

This app guards a phone and stores photos of people. When a requirement and a security control conflict,
ask — never weaken the control to make something work.

## Components and intents

- `android:exported="false"` unless another app must call it; explicit intents inside the app.
- Treat intent extras as untrusted input.
- `PendingIntent` is `FLAG_IMMUTABLE`. Receivers registered at runtime state their export flag.
- Files leave only through `FileProvider` with a narrow path and a read-only grant.

## Data

- Photos, the log and settings stay in private storage; `allowBackup` stays false. Nothing is sent off
  the device without an explicit feature the user asked for.
- The PIN is stored only as a salted slow hash (`PBKDF2`), compared with `MessageDigest.isEqual`, with
  attempts limited. Randomness from `SecureRandom`.
- Never log the PIN, hashes, photo content or file contents.

## Permissions

- Request only what a feature needs, at the moment it is turned on, and say why.
- `SYSTEM_ALERT_WINDOW` and the special-use foreground service need a Play justification: do not add
  further uses of them casually.

## Never lock the owner or a caller out

- The PIN screen must not cover a ringing or ongoing call, and keeps an emergency call path.
- Keep a safe way to try the lock screen (the rehearsal) and to recover while developing.

## Secrets and supply chain

- Signing keys, `keystore.properties` and `local.properties` never enter the repository.
- Dependencies only from Google Maven and Maven Central, versions in `gradle/libs.versions.toml`; a new
  one is justified, maintained and license-compatible (fonts and images included).
