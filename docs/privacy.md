# PeekOwl privacy policy

Last updated: 2026-12-22.

## What the app does

PeekOwl reacts when the phone it is installed on is unlocked. Depending on the mode the owner chooses it
records the time of the unlock, sounds an alarm, or takes a photo with the front camera of whoever unlocked
the phone, with or without asking for the app's own PIN. If the owner turns on the log of opened apps, it also
records which apps were opened after each unlock.

Both photo modes take the picture without a preview or a sound. The app explains this on the setup screen before
it asks for any permission, and shows a notification while protection is on. PeekOwl is meant for a phone
you own; do not use it to watch another person's phone.

## What it stores

| Data | Where | Kept |
|------|-------|------|
| Time and mode of each unlock | App-private database on the phone | Until the owner clears the log |
| Name and opening time of the apps opened after each unlock (off by default); never what happens inside them | App-private database on the phone | Until the owner clears the log |
| Front-camera photos | App-private storage on the phone | Until the owner deletes them with the app PIN, or until they are among the oldest once all photos exceed 500 MB |
| Settings and a salted PBKDF2 hash of the PIN | App-private preferences on the phone | Until the app is removed |

The PIN itself is never stored.

## What leaves the phone

Nothing, by itself. The app has no internet permission, no analytics, no advertising and no account, and
the developer receives no data. Backups and device-to-device transfer exclude all app data. A photo leaves
the phone only when the owner taps "Share" and picks where to send it; after that, the receiving app's own
policy applies.

## Permissions

| Permission | Why |
|------------|-----|
| Camera | Photo modes: the photo after an unlock |
| Display over other apps | Opening the PIN screen, or starting the camera, right after an unlock |
| Usage access (optional) | The log of opened apps |
| Notifications | The status of protection and warnings when it cannot work |
| Phone state (optional) | Not covering a call that rings without sound |
| Biometrics (optional) | A fingerprint instead of the PIN to open the app |
| Run at startup, foreground service | Hearing unlocks after a restart |
| Keep awake | A delayed alarm sounds on time even if the screen is switched off |

## Deleting data

Deleting a photo or clearing the log takes the app PIN. Above 500 MB of photos the app also removes the
oldest ones, but only those taken before the owner's last visit; a photo the owner has not yet had the chance
to see is never removed this way. Removing the app, or "Clear data" in Android
settings, deletes everything it stored. The app cannot prevent this, and a forgotten PIN cannot be
recovered.

## Children

PeekOwl is not designed for children and is rated for adults.

## Changes

A new version of this policy is published at the same address with a new date at the top.

## Contact

appstead.dev@gmail.com
