# Woka — Release Notes

How a version's release notes are written. Loaded through the `release-notes` skill; the skill stub
under `.claude/skills/` exists only because Claude Code discovers skills there. The examples to
match are [1.0.8](../features/implemented/startup-and-background/release-notes-1.0.8.md),
[1.0.9](../features/implemented/viewer-editor-redesign/release-notes-1.0.9.md) and
[1.1.0](../features/implemented/release-1.1.0/release-notes-1.1.0.md).

## Where

`release-notes-<version>.md` in the release's own folder, beside `release-<version>.md`:
`docs/features/pending/release-<version>/` while it is open, `implemented/` once shipped. A release
that has no folder of its own puts them in the folder of the feature it ships.

## What to read

The release file and every ticket in its status table — the outcome, the decisions, what the author
checked by hand and what changed after the check. Then `git log --oneline master..HEAD` on the
release branch, for anything that landed without a ticket (a rename, a fix found on the way). Look
at the prototype or the code when a ticket leaves a label unclear: the notes name controls exactly
as the app shows them.

## What goes in

What a user of the installed app notices: a new control, a changed one, something faster, lighter
or no longer broken. Nothing else:

- no ticket IDs, file names, classes, tests, probes or measurement harnesses;
- no work moved to a later version and no disabled menu row promised for later;
- no internal fixes a user never met (a test-only crash, a refactor, metadata for the native image);
- a fix the user could have met is a `Fixed:` bullet, saying what went wrong, not why.

A number goes in when the ticket measured it and it matters to the user: time, memory, size. Round
it as the ticket's table allows and say what it was measured on ("30 seconds of a concert"). Never
a number that was not measured.

## Shape

```
# Woka <version>

<One line: the version's two or three headline changes.>

## <Area>
- <Bullet>

## Platforms
- Windows 10 and 11.
```

- **Areas** follow the app, largest change first: `Video editor`, `Editor`, `GIF`, `Viewer`,
  `Settings`, `Folder`, `Fullscreen and picture-in-picture`, `Faster and lighter` (or `Lighter`),
  `Everything else`. Use only those the version touches; a new area gets a plain name of the same
  kind. `Everything else` collects single items and comes last before `Platforms`.
- **Bullets.** One change each, one to three sentences, present tense, the user as "you" when a
  subject is needed. `New:` opens a whole new capability. Controls and menu items in backticks,
  exactly as labelled, with their ellipsis.
- English, plain words, no marketing ("powerful", "seamless", "brand-new"). Wrap at ~100 columns.

## After

Show the author the notes before anything else refers to them. Once they are agreed, link them from
the release file and from `docs/roadmap.md`, as 1.0.9's are.
