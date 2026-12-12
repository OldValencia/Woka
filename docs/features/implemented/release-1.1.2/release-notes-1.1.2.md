# Woka 1.1.2

A follow-up to 1.1.1's PDF reader rather than a release of its own: what reading a PDF lacked
after it — a way back after a jump, a shorter `Contents`, selection across pages, zoom in a
presentation — and two fixes.

## PDF
- After a link or a `Contents` entry takes you elsewhere in the document, `Back to page N`
  appears at the top right. Click it or press Alt+← to return; its × closes it.
- `Contents` opens folded to its top level, with the part you are reading unfolded. A chevron folds
  and unfolds an entry. While the panel is open, ↑ and ↓ move through it, → and ← unfold and fold,
  Enter goes to the entry and Esc closes the panel. A click on the pages gives ← and → back to
  changing file.
- Select text across pages: drag past a page's edge onto the next one. Held at the top or bottom of
  the window, the pages scroll on with the selection. Ctrl+C and `Copy` take all of it.
- A triple-click selects a line. Shift+click selects from your last click, or from the start of the
  selection, to where you click, on any page. Ctrl+A selects the whole document.
- Zoom in `Present (F5)`. The presentation's controls carry the zoom from the viewer: −, the
  size with Fit, Fill, Actual and a percentage, and +. Ctrl + wheel, Ctrl+=, Ctrl+− and Ctrl+0
  (back to Fit) work too. Drag to move about a page larger than the screen; a click still turns the
  page, and the next page keeps the zoom.
- Fixed: Ctrl + wheel zoom made a PDF's page jump for a moment on every notch.
- Fixed: with two or more pages across, `Contents` marked the entry before the one you clicked.

## Platforms
- Windows 10 and 11.
