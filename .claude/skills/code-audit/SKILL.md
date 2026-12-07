---
name: code-audit
description: >-
  Read-only audit of a repository or a part of it (directory, package, module) for security holes,
  correctness risks, architecture violations, performance bottlenecks and technical debt, written as a
  Markdown report of tracker-ready cards grouped Critical / High / Medium / Low. Use when the user says
  `ca [path]` or a project alias for it listed in CLAUDE.md (e.g. `sba`, `sfa`), or asks for a code audit,
  tech-debt review, architecture review or performance review.
---

# `ca [path]` — code audit

**Read-only.** Do not change code, configuration, dependencies or lockfiles. Read-only tools are fine:
linters, the type checker, the test suite, a dependency audit in report mode. Ask before anything that
writes, installs, or reaches a service other than the package registry.

## 1. Scope and contracts

- Argument: one or more paths. None → the whole repository, each independent project in turn.
- Report: `<reports dir>/<scope>-audit-<YYYY-MM-DD>.md` — reports dir from `CLAUDE.md` → Workflow settings
  (default `docs/audits/`), `<scope>` a short slug of the path (`app`, `monitor`, `ui`), date in UTC.
- Card id prefix: a 2–4 letter upper-case tag of the scope (`APP`, `MON`, `UI`, `DATA`).
- **Read the contracts first** — they are what the audit checks against: `CLAUDE.md` (architecture
  invariants, workflow settings), every rule in `.claude/rules/` that applies to the scope, and the
  scope's own README or docs.
- Map the scope before judging it: entry points, layers, data stores, external calls, hot paths.

## 2. What to check

| Area | Look for |
|------|----------|
| Security and privacy | exported components, mutable `PendingIntent`, FileProvider paths, PIN storage and attempt limits, ways around the lock screen, personal data in logs, unneeded permissions |
| Correctness and data integrity | lifecycle and recreation bugs, lost state after process death or reboot, Room schema changes without migration, photo/log mismatch, clock and midnight bugs, swallowed errors |
| Platform limits | background activity starts, foreground service type and start rules, background audio, camera access, behaviour on `minSdk` 29 and on the target SDK |
| Architecture contracts | every invariant in `CLAUDE.md`, UI holding business rules, preference keys outside `Settings`, duplicated sources of truth |
| Performance and battery | disk or decoding work on the main thread or in composition, needless recomposition, large bitmaps, storage growth, polling and wake locks |
| Reliability | leaks (camera, receivers, handlers, ringtone), missing permission re-checks, a service that can die silently |
| Maintainability | SOLID / KISS / DRY / YAGNI breaches (`principles.md`), oversized composables, dead code, `!!` |
| Release readiness | Play policy for overlay, camera and special-use service, missing privacy policy, shrinker rules |
| Tests | untested PIN, deletion and logging rules |

Skip what the formatter or linter already enforces automatically — it is noise in an audit.

## 3. Evidence bar

- Every finding cites `path:line` that you have actually read. No findings from file names or guesses.
- State the failure concretely: input or situation → wrong outcome or cost.
- Prefer tool evidence where it exists (linter, type checker, dependency audit, query plan, profiler) and
  name the command.
- Unsure → mark **Confidence: low** with what would confirm it, or leave it out.

## 4. Report format

Markdown only, written so each card can be pasted into the tracker by hand. Nothing is created in a
tracker unless the user asks.

The report opens with:

1. **Summary table** — id, title, priority, type, estimate — so it reads as a backlog at a glance.
2. **Scope and method** — what was read, which tools ran (and which could not), what was not covered.

Then priority sections in this order, each omitted when empty:

| Priority | Meaning |
|----------|---------|
| **Critical** | Security hole, data loss or corruption, wrong financial or business outcome, broken audit trail, outage risk — fix before the next release |
| **High** | Breaks an architecture invariant, or a real bottleneck on a hot path |
| **Medium** | Tech debt or a performance issue with bounded impact; design-principle breaches |
| **Low** | Cleanup, consistency, naming, minor typing gaps |

**One card = one tracker task = one root cause.** The same pattern repeated across files, or several
symptoms of one flaw, is one card listing every location, at the priority of its worst instance.
Unrelated findings in the same file stay separate cards.

```markdown
#### [BE-C1] <Imperative summary that fits a tracker title>

- **Type:** Bug | Security | Performance | Tech debt
- **Priority:** Critical | High | Medium | Low
- **Labels:** `audit`, `<scope>`, `<area>`
- **Estimate:** S | M | L
- **Confidence:** high | low (only when low)
- **Depends on:** `BE-H2` (only when it does)

**Problem** — what is wrong and why it matters: impact, who or what breaks.

**Locations**
- `path/to/file.ext:42` — what happens here
- `path/to/other.ext:17` — the same pattern

**Suggested fix** — the concrete change, in steps if more than one.

**Acceptance criteria**
- [ ] verifiable outcome
- [ ] the gate, test or measurement that proves it
```

Card ids: prefix + priority letter (`C` / `H` / `M` / `L`) + sequence number, stable within the report.

## 5. Hand back

In the chat: the report path, the count per priority, the three cards that matter most, and anything that
could not be checked.
