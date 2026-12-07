---
name: write-tests
description: >-
  Write the tests the current branch is missing: find what the branch changed, decide which changes have
  behaviour worth pinning, agree a plan with the user, then write the tests following the project's
  conventions and run them with the gates. For this Kotlin / Android project. Use when the user
  says `wt`, asks to "write the missing tests", "cover the branch with tests", or acts on a coverage
  warning from a hook or CI.
---

# `wt` — write the missing tests

Invoking this skill **is** the explicit request for tests that the testing policy asks for
(`ai-rules.md` → Testing policy). It covers only what the branch changed — never backfill tests for
untouched code.

## 1. Find what changed

- Base: `--base <ref>` if given, otherwise the merge base with the default branch from
  `CLAUDE.md` → Workflow settings: `git merge-base HEAD <remote>/<default>`.
- Changed files: `git diff --name-status <base>...HEAD`, plus uncommitted changes.
- If `CLAUDE.md` names a coverage checker, run it and use its report as the candidate list.

The candidate list is not a verdict. For each changed source file read `git diff <base>...HEAD -- <file>`
and skip it when there is no behaviour to pin: rename or move, pure wiring, type-only edits, configuration,
generated code, formatting. When a test exists but did not change, check whether it still describes the
new behaviour — often it does, and nothing is needed.

## 2. Learn the conventions

- No test source sets or test dependencies exist yet. The first run proposes them in the plan: JUnit for
  `app/src/test/kotlin/`, AndroidX Test and Compose UI test for `app/src/androidTest/kotlin/`, versions in
  `gradle/libs.versions.toml`.
- Run: `./gradlew testDebugUnitTest` (one class: `--tests 'app.peekowl.SomeTest'`),
  `./gradlew connectedDebugAndroidTest` for device tests. The latter installs on the connected phone and
  can remove the app and its data afterwards: ask first.
- The rules in `.claude/rules/testing.md` are binding.

## 3. Plan, then wait

Show the user, before writing anything:

| Source | Test file (new / extend) | Behaviours the tests will pin |
|--------|--------------------------|-------------------------------|

plus the skipped files with a one-line reason each. Write after the user agrees.

## 4. Write

- Test through the public contract; fake the boundaries the project owns (DAO, clock, preferences).
  Never mock the unit under test.
- Each test's name states the rule it protects; deterministic, isolated, no real network.
- Code that needs the platform goes to `androidTest`; otherwise report it as not unit-testable.

## 5. Run

- The new or changed test files first, alone; then the gates for every project touched.
- A new test that fails because the code under test is wrong is a finding: report it — do not bend the
  test to match the bug, and fix the code only if that is in scope.
- If something could not be run (missing services, credentials), say exactly what — never report it green.

## 6. Hand back

Tests added or changed per file, items skipped and why, what ran and the result, and any bugs found. Do
not commit or push unless asked.
