# Google Play listing notes

What the Play Console asks for and the answers for PeekOwl. Privacy policy: `docs/privacy.md`.

## Data safety

- Data collected: none. Data is not sent off the device, so Play's "collected" does not apply.
- Data shared: none. Sharing a photo is a user-initiated action to an app the user picks.
- Photos and the unlock log are stored only on the device and can be deleted by the owner.
- Encryption in transit: not applicable, no network access.

## Prominent disclosure

Shown on the photo mode setup screen before any permission is asked (`setup_intro`): the app photographs
whoever unlocks the phone, without a preview or sound, and keeps the photos only on the phone.

## Permission declarations

- **Foreground service, special use.** Android delivers the unlock broadcast (`ACTION_USER_PRESENT`) only
  to a running, registered receiver; no other foreground service type covers listening for unlocks.
  The ongoing notification shows that protection is on.
- **Display over other apps.** Used only to open the PIN screen from the background right after an unlock;
  the app draws no overlay windows.
- **Camera.** Photo mode only, from a visible full-screen activity, with the owner's disclosure above.
- **Phone state.** Optional; only `TelecomManager.isInCall`, so the PIN screen never covers a call.

## Policy risks to answer in review

- Anti-theft "intruder photo" apps are allowed when the device owner installs and configures them and the
  behaviour is disclosed; PeekOwl is set up by the owner and shows a persistent notification.
- The app must not be marketed for monitoring another person's phone.

## Release signing

`app/build.gradle.kts` signs release builds when `keystore.properties` exists at the repository root
(ignored by git):

```properties
storeFile=/absolute/path/to/peekowl.jks
storePassword=…
keyAlias=peekowl
keyPassword=…
```

Without it the release build stays unsigned. Use Play App Signing; keep the upload key out of the
repository.
