---
paths:
  - "**/*.{kt,kts}"
  - "**/src/**/*.xml"
  - "design/**/*.py"
---

# Code comments

A comment explains **why** — a non-obvious constraint, invariant, ordering or race, security reason,
unit, bound, or external contract. It never restates what the code already says.

## Length and format

- **At most 3 lines of text.** If it does not fit, it carries too much: cut it, or move the explanation
  to `docs/` and leave a one-line pointer.
- 1 line → `//` (`#` in Python). 2–3 lines → `/** … */` KDoc above a declaration, `""" … """` in Python,
  `<!-- … -->` in XML.
- Lines are counted inside the delimiters; keep each under ~120 characters.

## What to write

- The reason, then stop. One fact per comment.
- Units, scale, currency, inclusive/exclusive range ends, time zone.
- Why an order matters, what races, what would break if the line were removed.
- External contracts: a wire format, another service's behaviour, a database or hardware constraint.
- Doc comments on exported API when the contract is not obvious from the signature; keep parameter and
  return tags only when they add something the types do not.

## What not to write

- What the code or the name already says.
- History and narration — "previously", "after the refactor", incident stories, plan steps. That belongs
  in the commit message or PR.
- Usage walkthroughs and ticket stories; a ticket id is fine only when it identifies the reason for a rule.
- Commented-out code — delete it.
- Section banners (`// ------ Foo ------`) and decorative separators.

## Never touch

- `@Suppress(…)`, `@SuppressLint(…)`, `tools:ignore`, `//noinspection`, license headers.
- Generated code under `build/` (Room, `R`).
- `TODO` / `FIXME` keep their text and owner — shorten only if over 3 lines.

## Language

English.
