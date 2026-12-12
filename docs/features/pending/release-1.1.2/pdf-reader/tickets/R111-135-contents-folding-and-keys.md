# R111-135 — Contents: folding and keys

| | |
|---|---|
| **State** | Built 2026-12-12; the author's check on Windows open |
| **Order** | Second reader ticket of 1.1.2, after R111-134 |
| **Depends on** | R111-131 (Contents), shipped in 1.1.1 |
| **Scene** | `#viewer/pdf-contents-keys` |
| **Feature** | [Woka 1.1.2 — the reader's additions](../pdf-reader.md) |

**Goal.** A long outline (an ISO standard's 700 pages, hundreds of entries) reads as its top level,
and the keyboard walks it.

## Decided (the author, 2026-12-12)

- **Folded by default.** The panel first opens with the top level only, and the branch holding the
  page in view unfolded down to its entry.
- **A PDF's own open/closed flags (`/Count`'s sign) are not read.** Writers set them at random,
  often all open, which is the list this ticket exists to avoid; the worker does not send them.
- **The list does not unfold as the pages scroll.** An entry for the page in view inside a folded
  branch marks its shown parent; only an opening unfolds the branch in view.
- **Folds stay while the file is open**, across closing and opening the panel; another file starts
  afresh.
- **The entry picked is marked** (the author, 2026-12-12, on 1.1.1's native MSI). Two pages across,
  a click on an entry on the row's right page marked the left page's last entry; so did a click on
  any but the last of a page's entries. Two rules now: after a jump — a Contents entry, or a link to
  exactly an entry's place — that entry is marked while its page is on screen; once the page leaves
  it, the page in view's entry again. The position label still names the row's first page.

## Shape

- An entry with entries under it has a chevron (`.pdf-toc-fold`): down when open, right when
  folded. Its click folds or unfolds and gives its row the keyboard. A row's click goes to the entry,
  as in 1.1.1, and takes the keyboard from the list.
- Each opening gives the keyboard to the marked row, ringed in the accent (`.focused`). While a row
  has it: ↑ ↓ move over the shown rows, Home and End to the ends, → unfolds or steps to the first
  entry under, ← folds or steps out, Enter goes to the entry (and offers the way back, R111-134), Esc
  closes. Keys with Ctrl, Alt, Shift or ⌘ pass on: Alt+← still goes back.
- A press on the pages takes the keyboard back: the arrows change file again.

## Built (2026-12-12)

- `ContentsTree.kt` (new): the outline as a tree — rows shown, the shown current, a key's step.
- `DocumentContents.kt`: `unfolded` and `focus` per file; `opened`, `toggle`, `step`.
- `ContentsKeys.kt` (new): `ContentsOf` wires the panel, its keys through
  `MediaViewerState.contentsKey` (taken in `documentKey` ahead of the viewer's), and
  `releasesContentsKeys` on the pages.
- `ContentsPanel.kt`: shown rows only, the keyboard's row kept in view; `ContentsHeading` moved here
  from `ContentsRows.kt` to keep that file under 150 lines.
- `ContentsRows.kt`: the chevron column and the ring.
- The entry picked: `DocumentContents.jumped`/`shown`/`markedEntry`; `PickedEntryEffect`
  (`ContentsKeys.kt`) follows the remembering jumps and `MediaViewerState.pagesShown`, which
  `DocumentScrollEffects` writes from the rows on screen.
- Tests: `ContentsTreeTest` (new), `PdfContentsKeysUiTest` (new, with the entry picked over the last
  on its page); `PdfContentsUiTest` and
  `PdfBackUiTest` click "Details" (row 2), since "Costs" is folded now.
- By hand, for the author: a long outline opens short, with the branch in view unfolded; the
  chevrons; the keys; folds kept after closing and opening; a click on the pages gives ← → back to
  changing file.
