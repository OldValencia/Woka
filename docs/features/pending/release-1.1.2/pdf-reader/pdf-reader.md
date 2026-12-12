# Woka 1.1.2 — the reader's additions

The part of [Woka 1.1.2 — the reader's additions](../release-1.1.2.md): what 1.1.1's reader left
out and the author added on 2026-12-11 — a way back after a jump, Contents folding and keys,
selecting text across pages, and zoom in a presentation — and the Ctrl + wheel zoom fix. Each
addition needs its scene in `woka.html` approved before it is built.

**No architecture of its own**; [1.1.1's umbrella](../../../implemented/release-1.1.1/release-1.1.1.md#architecture)
holds it ("The viewer").

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R111-134](tickets/R111-134-back-after-a-jump.md) | After a link or a Contents jump, a notice and Alt+← go back | Built 2026-12-12; the author's check open |
| [R111-135](tickets/R111-135-contents-folding-and-keys.md) | Contents: folded to the top level, chevrons, the keyboard in the panel | Built 2026-12-12; the author's check open |
| [R111-136](tickets/R111-136-select-across-pages.md) | Select text across pages, scrolling at the stage's edge | Built 2026-12-12; the author's check open |
| [R111-137](tickets/R111-137-select-line-shift-all.md) | A triple-click selects the line, Shift+click selects to there, Ctrl+A everything | Built 2026-12-12; the author's check open |
| [R111-138](tickets/R111-138-presentation-zoom.md) | Zoom in a presentation: the viewer's zoom pill, presets and manual | Built 2026-12-12; the author's check open |
| — | Bug: Ctrl + wheel zoom jerks a PDF's page; a photo's does not (the author, 1.1.1's native MSI, 2026-12-11) | Fixed 2026-12-12, no ticket: a frame trace showed the first frame of each notch drawn at the new scale but the old scroll, 30–40 pt off down and up to 52 px across, put right a frame later. The scroll is now set in the layout that draws the scale (`ZoomHold.kt`), and the anchor leaves the unscaled insets and gaps out; `PdfZoomHoldsUiTest` holds the point to 1.5 px in every frame. The author's check on the native MSI is open |
