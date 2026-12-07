---
paths:
  - "**/src/test/**"
  - "**/src/androidTest/**"
---

# Tests

When to write tests at all is the project's testing policy (`ai-rules.md` → Testing policy). This file is
about what a good test is.

## Quality bar

- A test pins **why behaviour matters**, not that code runs. Its name states the rule it protects:
  "a submitter cannot approve their own draft", not "returns 403".
- Test through the public contract of the unit, not its private helpers or internal call order.
- One reason to fail per test; arrange → act → assert, visibly separated.
- Assert outcomes precisely — values, error type or code, state change — not just "no exception".
- Assert errors by their contract (type, code, status), not by message wording.

## Edge cases worth a test, when relevant

Empty log and missing photo, boundaries (4th, 5th and 6th wrong PIN; the end of the 30 s pause), a clock
moved back or forward, day grouping across midnight and DST, a permission revoked after setup, and what
survives a process restart.

## Determinism

- Fixed clock (UTC), seeded randomness, no real network or external services, no dependence on test
  order or on other tests' data.
- No sleeps — wait for a condition, with a timeout.
- Each test creates what it needs and cleans up after itself.
- A flaky test is a bug: report it, do not retry it until green.

## Doubles

- Fake the boundaries you own — DAO, clock, preferences, camera wrapper.
- Do not mock the unit under test, and do not mock deep into third-party internals.
- Prefer simple fakes and real value objects over elaborate mock setups.
- Code that cannot be tested without real infrastructure goes to the project's integration-test lane, if
  it has one; otherwise say so instead of faking the database.

## Placement and style

- JVM tests in `app/src/test/kotlin/` for pure logic; device tests in `app/src/androidTest/kotlin/` for
  Room, Compose and permissions. Neither source set or its dependencies exist yet.
- Time-based logic takes the clock as a parameter before it can be tested; do not sleep for 30 s.

- Placement and naming follow `CLAUDE.md` → Workflow settings → Test placement, and the neighbouring
  tests: same framework, fixtures, helpers and naming.
- Shared test helpers live where the project keeps them — no copy-pasted setup across files.

## Failing tests

- Never delete, skip or loosen a failing test to get green.
- A red test that exposes a real bug in the code under test is a finding: report it; fix the code only if
  that is in scope.
- Coverage is a signal, not a target — no assertion-free tests to raise a number.
