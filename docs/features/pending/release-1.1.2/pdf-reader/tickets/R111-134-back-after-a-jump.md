# R111-134 — Back after a jump

| | |
|---|---|
| **State** | Built 2026-12-12, `:shared:build` green; the author's check on Windows open |
| **Order** | First reader ticket of 1.1.2. After its scene, `#viewer/pdf-back`, is drawn and approved |
| **Depends on** | R111-130 (links), R111-131 (Contents), both shipped in 1.1.1 |
| **Feature** | [Woka 1.1.2 — the reader's additions](../pdf-reader.md) |

**Goal.** After a link or a Contents entry scrolls a PDF to another place, offer the way back: a
notice styled as the find bar, and Alt+←.

**Why now.** A reader who follows a footnote or a Contents entry loses where they were, and finds
the place again by scrolling. R111-130 left it out ("a way back after a jump").

## Decided (the author, 2026-12-12, on `#viewer/pdf-back`)

- **Alt+←** goes back while the notice is up, and changes file as before when it is not. The notice
  shows the key, so the change is visible, not hidden (memory: no hidden actions).
- **The notice stays** until it is used, closed with its ×, or replaced by the next jump. No timeout.
- **Where:** top-right, under the page position (`.pdf-back`, 52 dp from the top), and under find's
  bar while it is open (64 dp). The number is the page the position label showed before the jump.

## Shape

- A jump from a link (`DocumentLinks.follow`) or a Contents entry remembers where the view was
  before it: the first page of the row at the top and how far into it, as a
  `PdfLinkTarget.Place`. The presentation's exit (`PresentationOf`, R111-133) also calls `jumpTo` and
  remembers nothing: it returns to the page shown, it is not a jump.
- The notice reads `Back to page N` with `Alt+←` beside it and a ×. Clicking it, or Alt+←, scrolls
  back and closes it. A second jump replaces the remembered place with the newer one: one step back,
  not a history.
- Opening another file drops it: `DocumentLinks` is per open PDF.

## Steps

1. `DocumentLinks.kt`: `LinkJump(val target: PdfLinkTarget.Place, val remembers: Boolean)`;
   `jumpTo(place, remembers: Boolean = false)`; `follow` passes `remembers = true` for a
   `PdfLinkTarget.Place`. Add `var back by mutableStateOf<PdfLinkTarget.Place?>(null)` and
   `fun goBack()`: when `back` is set, `jump = LinkJump(back, false)` and `back = null`.
2. `DocumentStage.kt`: the Contents panel's `onPick` calls `marks.links.jumpTo(it, remembers = true)`.
3. `LinkHint.kt`, `LinkJumpEffect`: before `scrollToItem`, when `jump.remembers`, set
   `links.back` from `shown.list.firstVisibleItemIndex` (the row; its first page is
   `shown.rows.pagesIn(row).first`) and `firstVisibleItemScrollOffset / shown.scale` (points).
4. `MediaViewerState.kt`: `val goBack = ViewerEvent()` and `var canGoBack by mutableStateOf(false)`,
   as `pageCopy` is raised and read.
5. `DocumentKeys.kt`: `event.isAltPressed && event.key == Key.DirectionLeft && state.canGoBack &&
   !state.typing -> state.goBack.raise()`, on KeyDown; it returns true, so `handleArrowKey` does not
   change file.
6. `BackNotice.kt` (new): `@Composable internal fun BackNotice(links: DocumentLinks, modifier)`,
   `PDF_BACK_NOTICE_TAG`. The find bar's look: `Theme.colors.glass`, a 1 dp `Theme.colors.border`, a
   12 dp radius (`FindBar.kt`'s `BAR_SHAPE` is private: the same value, not a new token). Text,
   the key and the × as the scene draws them.
7. `DocumentStage.kt`: show `BackNotice` while `marks.links.back != null`, where the scene places
   it; mirror `back != null` into `state.canGoBack`; collect `state.goBack` into
   `marks.links.goBack()`. The stage is at 129 lines: if it passes 150, the notice's wiring moves
   into `BackNotice.kt` as a `BackNoticeOf(marks, state)` first.

## Files

`document/DocumentLinks.kt`, `document/LinkHint.kt`, `document/DocumentStage.kt`,
`document/BackNotice.kt` (new), `shell/MediaViewerState.kt`, `shell/DocumentKeys.kt`, all under
`shared/src/jvmMain/kotlin/com/woka/feature/viewer/`; tests below.

## Tests

- `jvmTest/unit/DocumentLinksBackTest.kt` (new): a followed place link sets `back` once
  `LinkJumpEffect` ran (or, as unit, `jumpTo(…, true)` raises a remembering jump); `jumpTo(place)`
  does not; `goBack()` raises a non-remembering jump to `back` and clears it; a second jump
  replaces `back`.
- `jvmTest/ui/PdfLinksUiTest.kt` (edit): click a place link, the notice shows `Back to page N`;
  Alt+← scrolls back and the notice goes; Alt+← with no notice leaves the key to file navigation.
- `jvmTest/ui/PdfContentsUiTest.kt` (edit): a Contents pick shows the notice.

## Done when

- the scene is approved, and the open question answered, before code;
- a link or a Contents jump offers the way back, by click and Alt+←; the presentation's exit does not;
- Alt+← changes file as before when there is nothing to go back to;
- `./gradlew.bat :shared:build` green; the anti-FQN check clean; every file ≤ 150 lines.

## Built (2026-12-12)

- As the steps say, with three differences. The notice names the page the position label showed
  (`LinkBack(place, page)`), not the first page of the row at the top. `LinkJumpEffect` takes that
  page. `BackNotice.kt` holds the wiring as `BackNoticeOf(links, state)` from the start, so
  `DocumentStage.kt` grew by one line.
- Tests: `DocumentLinksTest` (remembering, going back once); `PdfBackUiTest` (new, as
  `PdfLinksUiTest` is at 131 lines): a link's notice and its click, Alt+← and the ×, a Contents
  entry, and Alt+← changing file with no way back.
- By hand, for the author: follow a link and a Contents entry; the notice under "Page N of M", its
  click and Alt+← go back; × closes it and stays put; Alt+← with no notice changes file; with Find
  open the notice sits under the bar.
