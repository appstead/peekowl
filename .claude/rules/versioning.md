---
paths:
  - "app/build.gradle.kts"
  - "**/CHANGELOG.md"
---

# Versioning

Source of truth: `app/build.gradle.kts` → `defaultConfig`. Policy: bumped by hand, when a build is meant
to be kept or released.

- `versionName` is SemVer: **patch** for fixes and internal work, **minor** for a new mode, screen or
  setting, **major** when stored data or behaviour changes in a way the user must act on. `0.y.z` until
  the first Play release.
- `versionCode` increases by one with every released build and never goes back.
- A change of the Room schema or of stored preference formats ships with a migration; installed data
  (log, PIN, photos) must survive an update.
- `applicationId` never changes after a Play release.
