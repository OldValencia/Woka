# Creating files

**Scope.** A new file made in Woka from nothing, as well as opened from disk: a PDF, a picture, a
video such as an `mkv`. Raised by the author on 2026-12-10, while the PDF writer was being planned
for 1.1.1: once Woka can draw and write PDF, it can also start one. **No version yet**; the order of
the kinds is decided, the rest is open (below).

**Why waiting.** Each kind rests on a writer that ships first: the image editor's save path (shipped),
the PDF writer and the editor's page list (1.1.1, R111-104 and R111-106), the video editor's render
([`video-editor/render/`](video-editor/render/render.md)). A "New" command is built on them, not
beside them.

## What it could reuse

- **A picture:** the image editor opened on an empty canvas of a chosen size and background, saved
  through its own save path in any format it already writes.
- **A PDF:** R111-106's page list opened empty, with blank pages of a chosen size, images and pages
  added to it, markup from R111-105. Editing a page's own text is out of 1.1.1's scope.
- **A video:** the video editor's timeline opened empty, clips, stills and audio added to it, and
  `Render video…` writing an `mkv` or `mp4`.

## Answered by the author (2026-12-10)

- **Order: PDF first, then pictures, then video.**
- **"Other documents" are not created.** Office documents are *shown*, read-only, converted to PDF on
  the fly: a feature of its own, [`office-documents.md`](office-documents.md).

## Open

To settle with the author before a ticket:

- In which version each kind lands.
- What a video made from nothing is: a slideshow of stills, a montage of clips, a recording.
- Where "New" lives: the sidebar, the folder's context menu, a shortcut; and where the file is saved
  first.

## Backlog

### NEW-001 — Create a new PDF

A "New…" command that asks the page size and count, opens R111-106's page list with blank pages, and
saves into the current folder through the PDF writer. First, by the author's order.

### NEW-002 — Create a new picture

The same command for a picture: size and background, the image editor opened on an empty canvas,
saved in any format the editor writes.

### NEW-003 — Create a new video

The same command for a video: frame size and rate, the video editor's empty timeline, `Render
video…` to `mkv` or `mp4`. Waits for the answer to what a video from nothing is.
