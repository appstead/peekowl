# Engineering principles

Design principles for this Kotlin / Compose app. Apply them when designing modules, reviewing abstractions or making
structural decisions. They are guides, not goals: the simplest design that solves today's task wins
(`ai-rules.md` → Karpathy rules).

## SOLID

**S — Single responsibility.** A module, class or function has one reason to change. If its name needs
"and" or "manager", it does too much. Keep I/O, business rules and presentation apart.

**O — Open/closed.** Add behaviour by adding code — a new implementation, a new variant, a new handler —
not by editing a working one with another `if`.

**L — Liskov substitution.** Every implementation of a contract honours the whole contract: same inputs
accepted, same guarantees given, no surprise exceptions. A partial implementation is a hidden bug.

**I — Interface segregation.** Many narrow contracts beat one wide one. A consumer depends only on what it
uses; a one-method interface is normal.

**D — Dependency inversion.** Business code depends on abstractions it owns; concrete adapters (database,
HTTP, filesystem, clock, random) are injected at the edges. This is what makes code testable and lets an
adapter be replaced without touching callers.

```text
bad:  a rule about PIN attempts written inside a composable
good: the rule lives in data/, the composable only shows its result
```

## KISS

- The simplest solution that fully solves the task is the correct one.
- If a colleague cannot follow it in 30 seconds, simplify it.
- No "flexibility" without a concrete, current need.
- Flat beats nested: early returns over deep `if` pyramids.

## DRY

- Every piece of *knowledge* — a rule, a formula, a constant, a contract — lives in one place.
- DRY is about knowledge, not syntax: two similar-looking blocks that mean different things stay separate.
- Do not abstract on the second occurrence by reflex; wait until the shared concept is clear (often the
  third).

## YAGNI

- Write what is needed now. No parameters, flags, hooks or layers "for the future".
- No wrapper around a library component "in case we swap it" unless the swap is planned.
- Delete dead code; version control remembers it.

## Composition and types

- Prefer composition over inheritance; inheritance deeper than two levels is a design smell.
- Expose the narrowest public surface; keep internals private by the language's means.
- Make illegal states unrepresentable: sum types / tagged unions / enums over flag combinations;
  exhaustive matching so a new variant breaks the build, not production.
- Value objects for domain quantities (money, ids, durations, coordinates) instead of bare primitives
  where mix-ups are costly.
- Pure functions for domain logic; side effects at the edges.

## Kotlin and Compose idioms

- Contracts: `interface` where a second implementation or a test fake exists, not by reflex.
- Injection: constructor or function parameters; no DI framework until the object graph needs one.
- Privacy: `private` by default, `internal` for module API.
- Closed variants: `enum class` / `sealed interface` with exhaustive `when` and no `else`, so a new
  `Mode` or screen breaks the build.
- State flows down, events flow up: composables get values and lambdas. State that must survive
  recreation uses `rememberSaveable`.
- `val` over `var`; no `!!` outside proven invariants.
