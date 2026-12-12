# Woka 1.1.2 — the reader's additions

**Shipped 2026-12-12.** Every reader ticket is done and checked by the author, with the Ctrl + wheel
fix. [Release notes](release-notes-1.1.2.md).

## Scope

What 1.1.1's reader left out, and a fix found on its native MSI. Until 2026-12-12 this was part of a
larger 1.1.2 with the PDF editor and tools; the author split it, so this ships first and the editor
and tools are [1.1.3](../../pending/release-1.1.3/release-1.1.3.md). The release covers:

- a way back after a jump: a notice styled as the find bar offers to return, and Alt+← returns to
  where a link or a Contents entry was followed from (R111-130 and R111-131 left it out);
- Contents with folding levels and the keyboard in its panel (R111-131 left them out);
- selecting text across pages (R111-129 keeps a selection on the page it started on);
- zoom in a presentation: the viewer's zoom pill in R111-133's presentation, with its presets
  (Fit, Fill, Actual) and a manual zoom;
- a fix: Ctrl + wheel zoom jerks a PDF's page; a photo's does not (the author, on 1.1.1's native
  MSI, 2026-12-11).

Scenes in `woka.html` first, then tickets. The tickets keep the `R111-` numbering. A PDF still has
no Edit (`PDF_EDITING_ENABLED`): that waits for 1.1.3's R111-104.

## Parts

| Part | What it owns | State |
|---|---|---|
| [`pdf-reader/`](pdf-reader/pdf-reader.md) | Back after a jump, Contents folding and keys, selection across pages, presentation zoom, the Ctrl + wheel fix | Done: R111-134 to R111-138 and the fix |

## Architecture

None of its own; [1.1.1's umbrella](../release-1.1.1/release-1.1.1.md#architecture)
holds it ("The viewer").

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-12-11 | Ctrl + wheel zoom jerking the page is fixed here | The author found it on 1.1.1's native MSI |
| 2026-12-11 | Zoom in a presentation: the viewer's zoom pill, presets and manual | The author |
| 2026-12-11 | A way back after a jump (a notice and Alt+←), Contents folding and keys, and selection across pages join this release | The author, after 1.1.1 shipped without them |
| 2026-12-12 | 1.1.2 is split: these stay 1.1.2; the editor and the tools become 1.1.3; every later release moves one version on | The author: ship the reader's additions first and give the editor a release of its own. A Windows Installer version is three numbers (Compose and jpackage enforce it, and an upgrade compares only three), so a tagged `1.1.1-…` could not upgrade 1.1.1 |
