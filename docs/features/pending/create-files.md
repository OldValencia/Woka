# Creating files

**Scope.** A new file made in Woka from nothing, as well as opened from disk: a picture, a PDF, a
video such as an `mkv`, and other documents. Raised by the author on 2026-12-10, while the PDF
writer was being planned for 1.1.1: once Woka can draw and write PDF, it can also start one. **No
version yet**; the idea is recorded here so it is not lost, and nothing below is decided.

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

## Open

To settle with the author before any of it becomes a ticket:

- Which kinds first, and in which version.
- What "other documents" means: formats Woka does not open today (text, Office files) or only the
  kinds it already shows.
- What a video made from nothing is: a slideshow of stills, a montage of clips, a recording.
- Where "New" lives: the sidebar, the folder's context menu, a shortcut; and where the file is saved
  first.

## Backlog

### NEW-001 — Create a new file

A "New…" command that asks the kind and its basics (a picture's size and background, a PDF's page
size, a video's frame size and rate), opens the matching editor on an empty document, and saves into
the current folder. One block until the open questions above are answered, then cut per kind.
