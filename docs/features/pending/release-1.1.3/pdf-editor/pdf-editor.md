# Woka 1.1.3 — the PDF editor

A part of [Woka 1.1.3 — the PDF editor and tools](../release-1.1.3.md): the page list, the tools on a
page, assembling, redaction, stamps, and revisions with signatures. Every ticket here writes through
PDFBox and keeps an edit as an incremental update
([1.1.1's umbrella](../../../implemented/release-1.1.1/release-1.1.1.md#architecture), "Keeping an edit").

**No architecture of its own** yet; the same umbrella holds it. **Before R111-104 is specified**,
confirm that PDFBox 3 does each operation the editor needs (the author, 2026-12-10; the block in the
[backlog](../tickets/backlog.md#the-editor-pdf-editor) lists them). While this part is unbuilt, a
PDF has no Edit (`PDF_EDITING_ENABLED`, the author, 2026-12-11); R111-104 turns it on.

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R111-104](../tickets/backlog.md#r111-104--the-pdf-editor-pages-and-save) | Edit pages and save, revertibly, with the security on save | Backlog |
| [R111-105](../tickets/backlog.md#r111-105--editor-tools-on-a-page) | Crop, straighten, resize, markup, Adjust and filters on a page | Backlog |
| [R111-106](../tickets/backlog.md#r111-106--assemble-a-pdf) | Build a PDF from images, from several PDFs, or from picked pages | Backlog |
| [R111-112](../tickets/backlog.md#r111-112--redaction) | Remove what is under a redaction box, for real | Backlog |
| [R111-113](../tickets/backlog.md#r111-113--stamps-watermark-and-signature-image) | Watermark copies; place a signature image | Backlog |
| [R111-115](../tickets/backlog.md#r111-115--revisions-and-signatures) | Open earlier revisions; verify signatures | Backlog |
