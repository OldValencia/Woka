---
name: release-notes
description: Use when writing the release notes for a Woka version — the user-facing summary published with the GitHub release. Writes release-notes-<version>.md into the release's own folder, in the shape of the earlier notes. Triggers on "напиши релиз ноуты", "release notes", "что нового в версии", "notes for 1.x.y".
---

# Release Notes

The rules live in the repository, not in this file — `docs/` is the single place project knowledge is
written and read. This skill exists because Claude Code only discovers skills under `.claude/skills/`.

**Read `docs/conventions/release-notes.md` now, and follow it.**

Then read the newest earlier notes it links to, the release file and its tickets, and the release
branch's commits — notes are written from what shipped, never from the plan.

The two rules easiest to break:

- only what a user of the installed app notices: no ticket IDs, classes, tests or internal fixes;
- only numbers a ticket measured, said as measured.
