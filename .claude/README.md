# Agent rules and skills

Adapted for PeekOwl from the shared `ai-kit`. **Facts live in `CLAUDE.md`, behaviour in rules, procedures
in skills.** Keep one rule file per concern and list each in `CLAUDE.md` → Rules.

- `rules/` — loaded by Claude Code; those with `paths:` frontmatter only when matching files are in play.
- `skills/<name>/SKILL.md` — run by their shorthand (`CLAUDE.md` → Skills).
- Personal preferences: copy `AI_PERSONAL_RULES.local.example.md` to `AI_PERSONAL_RULES.local.md`
  (gitignored).
