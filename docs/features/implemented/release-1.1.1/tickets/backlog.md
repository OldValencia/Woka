# Woka 1.1.1 — backlog

**The backlog of the reader**, the one part of [Woka 1.1.1](../release-1.1.1.md) with open blocks.
The editor's and the tools' blocks, folder search and printing moved to
1.1.2's backlog, now [1.1.3's](../../../pending/release-1.1.3/tickets/backlog.md), with their parts (the author, 2026-12-11, 2026-12-12). Each block says what it is for and what shape it takes, and **names no files**: those
are written when a block is promoted into its own ticket, against the tree as it is then
(`docs/conventions/tickets.md`). A promoted ticket leaves this file for its part's `tickets/`, and its
row appears in that part's status table. Nothing here records state.

R111-101 was the block "Open and read a PDF". It was re-cut on 2026-12-10 into the worker that draws
pages (R111-101, a ticket now), Woka's side of it (R111-122, a ticket now), the PDF in the grid and the viewer
(R111-119, a ticket now), the scroll of pages (R111-120, a ticket now) and the notice for several
dropped files (R111-121, a ticket now). R111-123, deep zoom, was cut from R111-120 the same day, and is a ticket now.

---

## The reader: [`pdf-reader/`](../pdf-reader/pdf-reader.md)

### R111-126 — Decide how several files open

Added by the author 2026-12-11. **Moved to `next_steps.md` → Backlog** (the author, 2026-12-11):
for now Woka opens one file at a time, and this waits with no version. A decision to make before any code. R111-121 opens nothing when
several files are dropped and says so; this block decides what opens instead. Two pictures, or a
picture and a film, open together, as a folder does but with no folder's path behind it.

The options weighed on 2026-12-11:
- **The folder, with the files selected.** Only when they share a folder. Nothing new, but the
  viewer walks the whole folder, not the files dropped.
- **The viewer over the list, with no grid.** The strip holds only the files dropped. Closing the
  viewer returns to the first file's folder, and the list is gone.
- **A set: a folder with no path.** A grid of only these files, the path bar reading "2 files", the
  viewer walking the set and returning to its grid. Recommended. The cost is everything the grid
  ties to a folder's path: the remembered sort and scroll, the sweep of temporary files, the offer
  to link, paste and move into the folder, and watching for new files. Each needs an answer with no
  path, and that audit sizes the ticket.

To decide with it:
- the set's order: as dropped, or by name;
- a limit on how many files a set holds;
- whether a set lives until it is closed or has a place in the sidebar;
- whether `Woka.exe a.jpg b.jpg`, which Explorer's "Open with" sends for several files, opens the
  same way (`docs/launch.md` names one path today);
- comparing two pictures side by side is 1.1.5's mode, which R111-116 reuses, and is not this.
