# R111-002 — Draw every PDF surface in the prototype

| | |
|---|---|
| **State** | Specified, after R111-001 |
| **Order** | After [R111-001](R111-001-pdf-engine-spike.md); before every UI ticket of 1.1.1 |
| **Depends on** | R111-001 (what the engine can show — e.g. text selection boxes) |
| **Feature** | [Woka 1.1.1](../release-1.1.1.md) |

**Goal.** Draw each PDF screen and state in `woka.html`, and have the author approve them.

**Why now.** `feature-docs.md` §6: a new surface is drawn before its UI ticket is written. The PDF
viewer, its panels, the editor's page list and four dialogs are new surfaces.

## Scenes

- **Library:** a PDF tile (page 1); the notice for several dropped files.
- **Viewer:** vertical scroll with 1, 2, 3 and 4 pages across; the page strip; the outline panel;
  search with hits; a text selection; the password prompt; the owner-restriction notice.
- **Editor:** the signed-document warning before the editor opens; the page list with multi-select,
  reorder, rotate, delete and insert; Crop, Markup and Adjust on a page.
- **Dialogs:** security on save (keep, change or remove the password; owner restrictions); create a
  PDF from images (page size, placement, order); export pages as images (format, DPI, folder,
  naming); optimize (presets, settings, size before and after).
- **Added 2026-12-10 (R111-109…118):**
  - split; save images and attachments;
  - a copied page; night reading; presentation mode;
  - Ctrl+I with the size breakdown, and the metadata editor;
  - redaction, with the dialog explaining Save against Export;
  - watermark; signature image;
  - clean scan; four corners on a photo;
  - the revisions list and a read-only revision; signature status;
  - two versions compared;
  - folder search results;
  - the print dialog with its preview.

Both themes; empty, hover, selected, disabled and error states where a scene has them.

## Steps

1. Add the scenes to the `library`, `viewer`, `editor` and `dialogs` sections, reusing the existing
   viewer, frame strip, editor panels and dialog components.
2. Check every scene headless with `docs/mockups/tools/shot.mjs`.
3. Settle the feature doc's open points on the page layout and on page size and placement here.
4. The author approves.

## Files

`docs/mockups/design/woka.html` (edit), `docs/mockups/design/woka/*.js` and `*.css` (edit; new files
only where a surface has no home).

## Done when

- Every scene above opens by its `#section/scene` link in both themes.
- `shot.mjs` passes on every scene.
- The author approved them, with the date written here.
