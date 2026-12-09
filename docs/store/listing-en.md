# Play listing — English (en-US)

Paste each block into Play Console → Grow → Store presence → Main store listing. Limits are Play's.

## App name (≤ 30)

```
PeekOwl
```

## Short description (≤ 80)

```
Know when your phone was unlocked: a log, an alarm, or a photo and a PIN.
```

## Full description (≤ 4000)

```
PeekOwl watches your own phone for you. Every time it is unlocked, the owl reacts the way you chose.

THREE MODES
• Silent — notes the time of every unlock in a log.
• Signal — sounds an alarm, optionally after a few seconds in which you can cancel it with your PIN.
• Photo — takes a picture with the front camera of whoever unlocked the phone, then asks for the app's own PIN.

YOUR DATA STAYS ON YOUR PHONE
• No internet access, no account, no ads, no analytics.
• Photos and the log are kept in the app's private storage and excluded from backups.
• Deleting photos or clearing the log takes the app PIN, so someone else cannot erase the evidence.
• A photo leaves the phone only when you tap "Share" and choose where to send it.

YOU DECIDE WHEN THE OWL IS AWAKE
• A schedule, a pause after you enter your own PIN, and a quick settings tile.
• With a PIN set, the app opens only with it. Five wrong PINs pause entry, for longer each time.
• The PIN screen never covers a call and always keeps "Emergency call".

A NOTE ON PRIVACY
Photo mode takes a picture without a preview or a sound. That is the point of it, so the app explains it before it asks for any permission, and shows a notification while protection is on. Install PeekOwl only on a phone you own. It is not meant for watching another person's phone.

PERMISSIONS, AND WHY
• Camera — the photo after an unlock (photo mode only).
• Display over other apps — opens the PIN screen right after an unlock. The app draws no overlays.
• Notifications — shows that protection is on and warns when it cannot work.
• Phone state (optional) — so the PIN screen never covers a ringing call.
• Fingerprint (optional) — opens the app instead of the PIN. It never deletes photos or changes the PIN.
```

## Release notes — 0.2.0 (≤ 500)

```
• The PIN screen now appears even without camera permission.
• "Emergency call" keeps the PIN screen away for 15 seconds, once.
• Wrong PINs pause entry for longer each time, up to an hour.
• First unlock after a restart is now logged and photographed.
• Smaller photos, faster log, and fixes found in an audit.
```

## Category and contact

| Field | Value |
|-------|-------|
| App category | Tools |
| Tags | Security, Utilities |
| Email | appstead.dev@gmail.com |
| Privacy policy URL | https://appstead.github.io/peekowl-privacy/ |

## Graphics

| Asset | Requirement | File |
|-------|-------------|------|
| App icon | 512×512 PNG, ≤ 1 MB | `docs/store/assets/icon-512.png` |
| Feature graphic | 1024×500 PNG or JPEG | `docs/store/assets/feature-graphic-1024x500.png` |
| Phone screenshots | 2 to 8, PNG or JPEG, long side at most twice the short one, each side 320–3840 px | `docs/store/screenshots/` (three taken; a shot of the photo-mode disclosure is still missing) |

The banner and icon are built from the app's own owl renders (`app/src/main/res/drawable-nodpi/`).

### Screenshots to take (9:16)

Use a test setup, never the owner's real photos or log.

1. Mode picker (silent, signal, photo).
2. Photo mode setup with the disclosure text and permissions.
3. The PIN screen after an unlock.
4. The log with a few entries and no photo thumbnails of real people (use a photo of a toy or a plain wall).
5. Settings: schedule and owner pause.
6. Quick settings tile.
