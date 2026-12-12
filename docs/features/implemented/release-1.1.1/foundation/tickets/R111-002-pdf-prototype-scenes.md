# R111-002 — Draw every PDF surface in the prototype

| | |
|---|---|
| **State** | Done for 1.1.1: the reader drawn and approved 2026-12-10. The editor and the dialogs, not drawn, are carried by 1.1.2, now [1.1.3](../../../../pending/release-1.1.3/release-1.1.3.md) (the author, 2026-12-11, 2026-12-12) |
| **Order** | After [R111-001](R111-001-pdf-engine-spike.md); before every UI ticket of 1.1.1 |
| **Depends on** | R111-001 (what the engine can show — e.g. text selection boxes) |
| **Feature** | [Woka 1.1.1 — foundation](../foundation.md) |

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

## First pass (2026-12-10, cloud session): the reader

Drawn in `woka/pdf.js`, `woka/pdf-viewer.js` and `woka/pdf.css`; `woka.html` gains the pill buttons,
the PDF layers and the two scripts; `sections.js` routes the PDF scenes; `tokens.css` gains the paper
colours. A new `Documents` folder holds three PDFs: a 24-page annual report with an outline, a lease
restricted by its owner, and a tax return with a password (`coast` opens it in the prototype).

| scene | link |
|---|---|
| a folder with PDF tiles, the locked one with a lock | `#library/documents` |
| several files dropped: a notice, nothing opens | `#library/drop-many` |
| the viewer, one page across, the page strip, the page position | `#viewer/report` |
| two and four pages across | `#viewer/pdf-2`, `#viewer/pdf-4` |
| Contents in the page strip's place, the current section marked | `#viewer/pdf-contents` |
| Find with the matches marked and the current one stronger | `#viewer/pdf-search` |
| a text selection with Copy | `#viewer/pdf-select` |
| the password prompt; a wrong password | `#viewer/tax`, `#viewer/pdf-wrong` |
| the owner-restriction notice | `#viewer/lease` |

Proposed here; **the author accepted all of them on 2026-12-10**:
- **"1–4 pages" is pages side by side in a row** (the feature doc's open point). A pill button picks
  1, 2, 3 or 4. The zoom keeps the photo viewer's presets: Fit shows a whole row in the window, Fill
  fills the width with it, Actual is the printed size.
- **The page strip** is the frame strip with taller, page-shaped thumbnails and page numbers; the
  thumbnails of the row in view are marked. Contents replaces it while open.
- **The tile and the carousel crop a page from its top**, where the title is, not from its centre
  as a photo is cropped. A locked PDF shows a lock instead of page 1, since page 1 cannot be drawn
  without the password.
- **Pages are paper in both themes**; night reading (R111-110) is the only thing that darkens them.
- The pill gains three buttons for a PDF: pages across, Contents, Find (Ctrl+F). Edit stays in its
  place, dimmed, until the editor's scenes are drawn.

Checked with Playwright's Chromium at 1440 × 900 in both themes, every scene opened by its link and
the controls clicked through (find and its count, Contents jumps, 1–4 across, the password, the
carousel to the next PDF, back to a photo and a frame set): no console errors, and the existing
viewer scenes unchanged. `shot.mjs` needs Edge on Windows and was not run.

Not drawn yet: the editor, the dialogs and the scenes added for R111-109…118.

**Approved by the author on 2026-12-10:** every scene in the table above and every proposal. The
app reproduces these scenes one to one (`pdf-reader/`: R111-119, R111-120, R111-102, R111-103).

## Done when

- Every scene above opens by its `#section/scene` link in both themes.
- `shot.mjs` passes on every scene.
- The author approved them, with the date written here.
