# PeekOwl privacy policy (draft)

Draft for the Google Play listing. Publish it at a public URL before the first release.

## What the app does

PeekOwl reacts when the phone it is installed on is unlocked. Depending on the mode the owner chooses it
records the time of the unlock, sounds an alarm, or takes a photo with the front camera of whoever unlocked
the phone and asks for the app's own PIN.

## What it stores

| Data | Where | Kept |
|------|-------|------|
| Time and mode of each unlock | App-private database on the phone | Until the owner clears the log |
| Front-camera photos | App-private storage on the phone | Until the owner deletes them with the app PIN |
| Settings and a salted PBKDF2 hash of the PIN | App-private preferences on the phone | Until the app is removed |

The PIN itself is never stored.

## What leaves the phone

Nothing, by itself. The app has no internet permission, no analytics, no advertising and no account.
Backups and device-to-device transfer exclude all app data. A photo leaves the phone only when the owner
taps "Share" and picks where to send it.

## Permissions

| Permission | Why |
|------------|-----|
| Camera | Photo mode: the photo after an unlock |
| Display over other apps | Opening the PIN screen right after an unlock |
| Notifications | The status of protection and warnings when it cannot work |
| Phone state (optional) | Not covering a call that rings without sound |
| Biometrics (optional) | A fingerprint instead of the PIN to open the app |
| Run at startup, foreground service | Hearing unlocks after a restart |
| Keep awake | A delayed alarm sounds on time even if the screen is switched off |

## Deleting data

Deleting a photo or clearing the log takes the app PIN. Removing the app, or "Clear data" in Android
settings, deletes everything it stored.

## Contact

<owner's contact address, to be filled in before publishing>
