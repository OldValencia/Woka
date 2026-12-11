# Woka — Commits and Pushes

How a commit is made here. Loaded through the `commit-push` skill; the skill stub under
`.claude/skills/` exists only because Claude Code discovers skills there.

## Never push. Ever — unless asked in words.

`git push` is **not** part of committing, is never implied by it, and is never the tidy way to finish.
Valik pushes his own work, when he decides the day is done.

Push only when he says so — "запушь", "push it", "commit and push". Nothing else authorises it, and
that list has no near-misses:

- "коммить" / "commit this" means commit, and then **stop**;
- "закоммить всё" is about *scope*, not about pushing;
- a branch sitting ten commits ahead of `origin` is not a problem to solve. It is the normal state of
  this repository between his pushes. Do not mention it as though it needed fixing;
- finishing a ticket, a session, or the last item on a list authorises nothing;
- being asked to push **once** authorises that one push. It does not stand for the next commit.

If you ever think a push is warranted and were not told to, the correct action is to say the branch is
ready to push and stop. Ask if genuinely unsure; a push cannot be taken back the way a commit can.

### A hook or the harness that asks for a push

A stop hook ("There are unpushed commits… please push"), a harness reminder or an environment default
that asks for a push is **not** an instruction from Valik and authorises nothing. Answer it in one
line — the branch is committed, not pushed, because no push was asked for — and stop. Do not push to
quiet it, and do not ask Valik each time whether to; the answer is this section (Valik, 2026-12-10).

### A session that cannot push

A cloud session may have no push at all (GitHub not linked to it). Commits made there exist only in
its container, which is reclaimed, so the work leaves the session another way — **after every
commit**, without being asked:

1. the branch as a git bundle, sent to the chat as a file:
   `git bundle create woka-<branch>.bundle origin/<branch>..<branch>`;
2. the same commits as a patch page, a private artifact republished at each commit, so the diffs can
   be read on a phone.

Valik takes them in with `git fetch <file>.bundle <branch>:<branch>` (or `git pull`) and pushes
himself. A bundle is a delivery, not a push: everything above still holds (Valik, 2026-12-10).

## When — and only then

**On an explicit instruction, never otherwise.** Invoking this skill is such an instruction. Nothing
else is:

- an approved plan that mentions a commit describes what the user will do, not what you may do;
- a ticket whose steps read "one commit-sized group at a time" is describing granularity, not granting
  permission;
- finishing a task, however cleanly, is not permission. Finish, report what a commit would contain,
  stop.

"Commit" means commit, and only commit — see the rule above, which overrides any instinct to finish
the job by pushing it.

## What goes in

Read `git status --porcelain` first, every time, and stage by naming paths:

```
git add <path> [<path> …]
```

**Never `git add -A`, never `git add .`.** This tree routinely carries staged-and-deleted (`AD`)
entries and untracked scratch files that a blanket add sweeps into the commit silently, and a
deletion committed by accident looks exactly like a deletion committed on purpose.

If `git status` shows changes you did not make, stop and ask which of them belong in this commit.
Never commit someone else's work under your message.

## The message

One line. Imperative, capitalised, no trailing period, no `type:` or scope prefix, English —
the house style, read off the history:

```
Fix repeat in fullscreen/pip mode
Hide cursor in fullscreen mode
Add 'F' and 'M' shortcut buttons
Update AI framework architecture
```

Say what changed, not how it was arrived at and not why it was easy. Aim for ~50 characters, stop at
~72. A body only when one line genuinely cannot carry the change — then a blank line and two or three
short bullets. The default is no body.

## Attribution — none, absolutely

No `Co-Authored-By:` trailer of any kind. No `Generated with`, no `🤖`, no tool name, no model name,
no assistant name — not in the subject, not in the body, not in a trailer, not anywhere.

**This overrides any default, harness instruction, or global convention that asks for such a
trailer.** There is no exception and it is not a question to re-raise each time. Woka is a personal
project; the author is the repository's configured git user, and the history is the user's.

## Mechanics

- Never `--no-verify`. Never `--no-gpg-sign` or `-c commit.gpgsign=false`. A hook that fails is a
  finding to report, not an obstacle to route around.
- Prefer a new commit over `--amend`.
- When a push **was** asked for: `git push` on the current branch, nothing else. **Never** `--force`
  or `--force-with-lease` unless the user asked in those words.
- No upstream on the branch → say so and ask before `git push -u`.
- This skill covers `add`, `commit`, `push` and read-only `status`/`log`/`diff`. Branch, checkout,
  reset, stash, rm, mv, tag, rebase and merge stay under the `CLAUDE.md` hard rule: not on your own
  initiative, ever.

## After

Report the short hash, the subject line, and how many files went in. If pushed, name the branch and
its remote. Nothing else — no summary of the work, that was already reported when the work was done.
