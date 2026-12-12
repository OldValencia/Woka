# R110-004 — Chapters on their own lane in the video editor

| | |
|---|---|
| **State** | Done (2026-12-05), checked in the app by the author |
| **Order** | After R110-003. Comes before [ME-220](../../../pending/release-1.1.9/tickets/ME-220-optional-timeline-snapping.md) |
| **Depends on** | R110-003 (the ⚙ Chapters page and its Edit chapters pencil) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |
| **Prototype** | [Video editor](../../../../mockups/design/woka.html#editor/video): `woka/chapters.js`, the chapter lane in `timeline.js`, the Clips tab in `panels.js` |
| **Related** | [Video timeline](../../../pending/video-editor/timeline/timeline.md), [R110-003 chapter menu](R110-003-viewer-settings-and-video-menus.md#video-toolbar-drop-ups), RD-302 (its Clip tab rule is replaced here) |

**Goal.** Let the author add, name, move, merge and delete a film's chapters on a lane of their own,
above the clips. Import the chapters the file already has. Show the result in Woka's viewer after
`Done`, and write it as standard chapters in `Render video…`.

**Why now.** The ⚙ → Chapters page from R110-003 hides itself on a cut film, and its Edit chapters
pencil is disabled because no chapter editor exists yet.

## The model (decided with the author, 2026-12-04)

Chapters are kept apart from clips. Clips are for cutting the film; chapters are for finding your
way through it. An earlier draft made each clip a chapter. It was dropped because every cut made for
trimming created an unwanted chapter, a join needed a dialog to choose between two titles, and
moving a chapter boundary took three steps.

- **A chapter is a start mark with an optional title.** The mark stores `(clip, source ms, title)`.
  The chapter's end is never stored: a chapter runs until the next chapter starts, or until the film
  ends. So there are never gaps or overlaps between chapters.
- **Positions in the result are derived from the marks.** The viewer and the render both receive
  `(start, end, title)` in result time, computed from the marks and the clip list:
  - Moving a clip moves its chapters with it.
  - A speed change rescales where a mark lands.
  - A mark in a freeze lands at the start of the hold.
  - A copy of a clip carries copies of its marks, and each copy can be renamed on its own.
- **A trim hides marks; it does not delete them.**
  - A mark outside its clip's kept range is not shown, but it stays in the document. Restoring the
    edge brings the chapter back.
  - A mark trimmed off the front of a clip lands on the clip's new start edge. If several marks land
    on the same edge, only the latest is shown, because the content of the earlier chapters is gone.
- **No chapter starts on the last frame.** A chapter can start at 00:00, but not on the film's last
  frame. A mark pushed onto the last frame by a trim is hidden, like a trimmed-off mark.
- **The part before the first mark is not a chapter yet.**
  - On the lane it is drawn as an "Add chapter" placeholder.
  - In the viewer and in the render it becomes a chapter with no title starting at 0, so the chapter
    list always covers the whole film.
- **Zero marks means the film has no chapters.** To make the whole film one chapter, put a single
  mark at 00:00.
- **Untitled is a valid state.** An empty title is kept as empty. Woka shows it as "Untitled".
  Clearing a title never deletes the chapter.
- **Merging keeps the earlier chapter.** Its start and title stay, and the later start goes. Delete
  chapter does the same thing as Merge with previous. Deleting the first chapter turns its stretch
  back into the "Add chapter" placeholder.

## What the author sees

**Chapter lane.** It sits between the ruler and the video lane. It is always visible: there is no
button to show or hide it, and no Add chapter button in the timeline toolbar.

- **The lane.**
  - Chapters fill it continuously from mark to mark, each labelled with its title, or "Untitled" in
    muted italics.
  - The selected chapter has the editor's selection outline.
  - With no chapters, the whole lane is one "+ Add chapter" placeholder.
- **Clicks.**
  - Clicking the placeholder puts a mark at 00:00, selects the new chapter and focuses its title
    field.
  - Clicking a chapter selects it.
- **Dragging a chapter's start handle** moves where it starts:
  - It stops one frame short of the neighbouring marks and short of the last frame.
  - It snaps to the same points a Markup bar does: film start, play head, clip joins and film end.
    Alt turns snapping off.
  - While dragging, the time badge and the snap guide are shown.
  - One drag is one undo step.
- **Right-click on a chapter:** Rename, Move start…, Merge with previous, Merge with next,
  Delete chapter (Del).
  - Merge with previous is disabled on the first chapter. Merge with next is disabled on the last.
  - **Move start…** picks the mark up:
    - The mark follows the pointer and ignores the neighbouring marks, so it can go past them. The
      chapter order changes if it does.
    - It cannot land on another chapter's start or on the last frame. The badge then reads "Another
      chapter starts here".
    - A click on the timeline drops it there; that is one undo step.
    - Esc, or a click outside the timeline, puts it back.
  - This is how a chapter moves past a neighbour. A drag never does.
- **Right-click on empty timeline** gains "Add chapter at playhead". It is disabled when the play
  head is on the last frame or on an existing start.

**Clips tab.** For a video it is always present and always first. It is titled "Clips" and the editor
opens a video on it. This replaces RD-302's rule that the tab "exists only while a clip is selected".
That rule had come from the old prototype without being agreed with the author, and showing the tab
only after a click was a hidden action.

- **Nothing selected:**
  - A **Clips** section lists every clip with its length. A freeze is marked "still", a speed change
    is shown as `N×`. Clicking a row selects that clip. Below the list is "Split at playhead".
  - A **Chapters** section lists every chapter with its start time:
    - Untitled chapters are shown in italics.
    - The stretch before the first mark appears as a "+ Add chapter" row.
    - Clicking a row selects the chapter and focuses its title.
    - Below the list is "Add chapter at playhead". If the playhead is on the last frame or on an
      existing start, pressing it explains why instead of adding a chapter.
    - With no chapters, the section shows: "No chapters yet. Add one where a part of the video
      begins."
- **A clip selected:** today's `ClipPanel`, unchanged.
- **A chapter selected:**
  - The header shows "‹ Whole video", then the **Chapter title** field with the chapter's range
    (`00:12.0 – 00:20.0`). The placeholder is "Untitled". Enter, or leaving the field, applies the
    title.
  - Below: the note "A chapter runs until the next one starts. Drag its start on the timeline, or use
    Move start… to place it past a neighbour." and a "Delete chapter" action.
  - The tool tabs are hidden while a chapter is selected, because no tool applies to a chapter. Esc
    or "Whole video" returns to the Clips tab.
  - Del deletes the selected chapter. The toast reads "Chapter removed. The one before it now runs
    on.", with Undo.

**Clip edits carry their marks**, and each edit stays one undo step:
- A split hands the marks at or after the split point to the right-hand part.
- A join takes the right-hand clip's marks back.
- A duplicate copies the marks.
- Deleting a clip deletes its marks (Undo restores them). A freeze splits first, then follows the
  split rule.
- Undo all cuts lays every mark back on the whole film. Copies of one mark left over from duplicates
  collapse into one.
- Trimming, moving a clip and changing speed change nothing in the marks.

**Import on entry.** A video whose recipe has no chapter list opens with its embedded chapters
already on the lane. Reading them is parsing, not an edit:
- it creates no undo entry;
- `Cancel` writes nothing;
- `Done` writes the chapter list only if it differs from what the file carries.

The film is not split. Every embedded chapter becomes a mark, including a single chapter, chapters
with the same title and chapters with no title.

**Viewer.** After `Done`, Woka reads chapters from the recipe; files without a chapter list keep
reading the embedded table. ⚙ → Chapters and the slider's segments both use the result-time list:
- the page now shows on a cut film too, which removes ME-285's hiding;
- a recipe with one chapter shows one chapter;
- rows seek through the result clock;
- untitled rows read "Untitled".

The Edit chapters pencil opens the editor with the chapter under the play head selected.

**Render.** `Render video…` writes the result-time ranges and titles as standard chapters, in both
the stream-copy path and the encode path. A chapter-only change leaves no picture work, so it takes
the stream-copy path.

**AVI with chapters (the author, 2026-12-04).** AVI cannot carry chapters. It is only ever a target
in the stream-copy path, because the encode path already renders an AVI to MP4 (`renderExtension`).
For an AVI that has chapters, the Export video dialog gains a **Format** group under Size
(prototype: Dialogs → Export AVI with chapters). It is a segmented control with a note below it:
- **MKV**, the default: "Keeps the chapters. Video and sound are copied as they are." MKV takes
  any stream an AVI holds, so it is always offered.
- **MP4**: the same note. It is offered only when `copiesIntoMp4`'s codec check passes.
- **AVI**: "AVI cannot hold chapters, so this copy has none."
- While Size is anything but Original, the export encodes and writes MP4 anyway. The group stays
  in place but is disabled, with the note "A resized video is encoded to MP4, which keeps the
  chapters." Returning to Original restores the choice that was made.

An AVI with no chapters shows no Format group and renders as today.

## Steps

The steps are listed in the order they compile.

1. **Model.** Add `ChapterMark(id: String, clipId: String, sourceMs: Long, title: String = "")` and
   `ChapterRange(startMs, endMs, title, markId: String?)` in `ChapterMark.kt`, where `markId` is null
   for the untitled lead from 0. Add `ChapterMarks.kt` with pure functions over
   `(marks, clips, durationMs, frameMs)`:
   - `onResult(...)`: the visible ranges, following the rules of the model above. An uncut film's
     marks use `WHOLE_SOURCE_ID`.
   - Edits: `addAt`, `moveTo`, `merge(id, withNext)` and `delete`.
   - Carry-overs: `split`, `join`, `duplicate`, `deleteClip` and `ontoWhole`.
   - `isFreeAt(timelineMs, except)`.
2. **Storage.** In `TrimTool`:
   - Add `Chapters = ObjectParam("chapters", ListSerializer(ChapterMark.serializer()).nullable, null)`.
     Null means the recipe says nothing, so the embedded table stands. An empty list means the
     author removed every chapter.
   - Change `opFor(clips)` to `opFor(clips, chapters)` and add `chaptersIn(document)`.
   - An op whose clips cut nothing but whose chapters are set must stay in the recipe. Pass the
     chapters through the `cutsNothing` branches in `StripDrag` and `StripActions`.
   - Rename the title to "Clips" and drop `clipOnly = true`. Then delete `ToolManifest.clipOnly`,
     `EditorTabState`'s `hidden` and their uses in `EditorScreen` and `FilmSelection`. Trim is the
     only user.
3. **Import.** In `MediaChapterProbe.kt`, add `probeChapterMarks(grabber, durationMs)`. It returns
   every chapter start, clamped, with its stored title or empty. It does not apply `probeChapters`'s
   two-chapter floor or its "Chapter N" fill, which stay unchanged for the untouched-file viewer.
   - On editor entry with `chaptersIn == null`, place each start on the first clip in result order
     whose `toMs` is past it. On a fresh film that is the whole-file clip.
   - A start inside a range that was cut away lands on the next clip's edge, by the model's rule. For
     a duplicated range, only the first copy gets the mark.
   - The result is the editor's starting state, not an undo entry.
4. **Edits carry marks.** Wherever the strip commits split, join, duplicate, delete, freeze and Undo
   all cuts, apply the matching carry-over from step 1 in the same `opFor` call, so the clip edit
   and its marks are one undo step.
5. **Chapter lane.** Add `ChapterLane.kt` and `ChapterLaneParts.kt` with the placeholder, the cells,
   the start handle and its drag, reusing `snapPoints`/`snapTo`, the skim badge and `SnapGuide`.
   - Insert it into `TimelineTracks` between the ruler and the video lane, under a new bookmark
     glyph.
   - Keep the ruler and the play-head cap pinned at the top while the lanes scroll vertically, as
     the prototype does.
6. **Menus and keys.** In `TimelineMenuItems`, add the chapter menu, the pick-up mode behind
   Move start…, and "Add chapter at playhead" on empty timeline. In `TimelineKeys`, Del removes a
   selected chapter and Esc ends a pick-up.
7. **Inspector.** Add `ClipsOverview.kt` (nothing selected) and `ChapterPanel.kt` (the title field,
   its range, the note and Delete). The engine-drawn Clips tab picks between these and `ClipPanel`.
   Hide the tab row while a chapter is selected.
8. **Viewer.**
   - `RecipeVideoEdits` exposes each file's `chapters: List<ChapterRange>?` (result time), computed
     with step 1.
   - `PlayerChapterSection`, `PlayerSettingsMenu.hasChapters` and the slider's segments use it when
     it is non-null, and otherwise the embedded table as today. Seek through `seekOnResult`.
   - Enable the `EDIT_CHAPTERS_TAG` pencil.
   - `MediaViewerTimeSlider` is at 146 lines, so moving its segment choice into `ChapterSegments.kt`
     is its own step before this edit.
9. **Render.** Attach the result-time chapters to the output format context before the header is
   written, in both `copyClips` and `encodeClips`. First confirm the hook point: either
   `FFmpegFrameRecorder` exposes the context before `start()` writes the header, or the chapters
   need a remux pass with stream copy. Targets: `mp4`, `mov`, `m4v`, `mkv` and `webm`. For the AVI
   choice, add the Format group to the export dialog, reusing its segmented control. The picked
   extension replaces `renderExtension`'s answer before `renderTargetBeside`. MP4 is offered under
   the codec check `Mp4Conversion` uses (`copiesIntoMp4`, made internal).
10. **Tests.** See Done when.

This ticket exceeds `tickets.md` §4a's size limit, and that is deliberate. The author chose to keep
it as one ticket (2026-12-04), and §4 forbids splitting the save from what shows it. Steps 1–4 can be
built and tested before any UI.

## Files

- **New (commonMain):** `feature/editor/tools/trim/ChapterMark.kt`, `ChapterMarks.kt`.
- **New (jvmMain):** `feature/editor/engine/video/ChapterLane.kt`, `ChapterLaneParts.kt`,
  `ClipsOverview.kt` and `ChapterPanel.kt`. A bookmark drawable.
- **Edit (editor):**
  - `tools/trim/TrimTool.kt`
  - `core/ToolManifest.kt`
  - `shell/EditorTabState.kt`, `EditorScreen.kt`, `FilmSelection.kt`
  - `engine/video/StripDrag.kt`, `StripActions.kt`, `TimelineTracks.kt`, `TimelineMenuItems.kt`,
    `TimelineKeys.kt`, `ClipPanel.kt`, `RecipeVideoEdits.kt`
  - `engine/video/render/VideoRender.kt`, `RenderEncoder.kt`
- **Edit (viewer):** `video/engine/probe/MediaChapterProbe.kt`, `video/PlayerChapterSection.kt`,
  `PlayerSettingsMenu.kt`, `ChapterSegments.kt`, `MediaViewerTimeSlider.kt` and
  `PlayerMenuIconButton.kt`.
- **Tests:** `unit/ChapterMarksTest.kt` (new), `unit/EditorTabsTest.kt`,
  `integration/MediaChapterProbeTest.kt`, `integration/VideoRecipeTest.kt`, `ui/ChapterLaneUiTest.kt`
  (new) and a render integration test.

## Not in this ticket

- `creditsStartMs` (watch thresholds) keeps reading the embedded table.
- "Save as MP4" (`Mp4Conversion`) is unchanged.
- GIF export has no chapters.
- Snapping the play head and trim edges remains ME-220's job.

## Done when

- **`ChapterMarksTest` covers the model:**
  - trimming 6 s off the front makes the first chapter disappear and the next one start on the new
    edge;
  - restoring the edge restores the chapter;
  - two marks trimmed onto one edge show the later one;
  - a split, a join, a duplicate renamed separately, a deleted clip and Undo all cuts with duplicate
    marks carry marks as specified;
  - a 2× clip and a freeze place marks as specified;
  - a mark is never placed on the last frame;
  - merge and delete keep the earlier chapter;
  - the untitled lead from 0 appears only when the first mark is later than 0.
- **Import** (`MediaChapterProbeTest`, plus an editor test):
  - Opening a sample with one embedded chapter, and a sample with repeated and empty titles, puts
    every chapter on the lane as stored, with no undo entry.
  - `Cancel` leaves the file byte-identical.
  - `Done` with no change writes no chapter list.
  - A legacy recipe with a cut keeps its cut, and its chapters land as specified.
- **Recipe** (`VideoRecipeTest`):
  - An uncut film with chapters keeps its op.
  - Null and empty lists round-trip as different values, so removing every chapter stays removed
    after reopening.
  - A chapter-only `Done` keeps the watch record, because the result length is unchanged.
- **UI** (`ChapterLaneUiTest`):
  - The Clips tab is present with nothing selected and lists clips and chapters.
  - The placeholder adds a chapter at 0 and focuses its title.
  - A drag stops a frame short of its neighbour.
  - Move start… places a chapter past its neighbour, and Esc puts it back.
  - Del with Undo works.
  - The tab row is hidden while a chapter is selected.
- **Viewer.** After `Done` on a cut film, ⚙ → Chapters lists the edited chapters in result time,
  seeks to each, shows "Untitled" for an empty title and shows a single chapter. The pencil opens the
  editor with the current chapter selected.
- **Render.** A rendered MP4 and MKV carry the edited titles and ranges, including two chapters with
  the same title and an untitled one. Check them with `ffprobe -show_chapters`, in Woka, and in
  another player. A chapter-only change takes the stream-copy path.
- **AVI.** An AVI with chapters shows the Format group, with MKV selected. MKV keeps the chapters,
  MP4 appears only for codecs it can copy, and AVI renders without chapters. A resize disables the
  group and writes MP4 with chapters. An AVI with no chapters shows no group.
- **Checks.** Anti-FQN grep is clean, every touched `.kt` is at most 150 lines, and
  `./gradlew.bat :shared:build` is green.

## Decided while building (2026-12-05)

- **A cut film with no chapter list** shows its embedded chapters in the viewer laid out by the
  import rule, the same way the editor lane shows them (the author). `resultChapters` in
  `VideoEditorReads.kt` is the one computation both use; an uncut film with no list keeps the
  embedded table as before.
- **Selecting a chapter is a history step**, the same as selecting a clip (the author).
- **An encoded render uses a remux pass.** `FFmpegFrameRecorder` keeps its format context private
  and writes the header inside `start()`, so there is no hook before the header. After the encode,
  `writeChapters` (`render/RenderChapters.kt`, `ChapterRemux.kt`) stream-copies the output once more
  with the chapters attached, and replaces it. Only `mp4`/`m4v`, `mov`, `mkv` and `webm` get the
  pass. A copy needs none since `CopyMuxer` (below): it attaches the chapters before its header.
- **The pencil** opens the editor on the chapter under the play head (result time, through the
  clock). In the untitled stretch before the first mark nothing is selected. In fullscreen and PiP
  the pencil stays disabled: those overlays have no Edit. *Taken without asking — to confirm.*
- **`chapterSegmentsOnResult` is gone.** The slider's segments and the ⚙ page both read
  `rememberShownChapters`, so ME-285's hiding on a cut film is removed.
- **Bugs found on the way:**
  - `VideoPlayerHolder.strip` was a plain field, so a Clips overview composed before the timeline
    stayed empty. It is snapshot state now.
  - Save dropped a Trim op that cut nothing but carried chapters (`onlyLiveClips`). It now keeps any
    op that states a chapter list, an emptied one included.
- **A chapter on the film's last frames vanished from the lane** (the author, 2026-12-05): a cell
  was drawn from start to start less a 2 px gap with no floor, so on an hour-long film at Fit, one a
  frame from the end was 0 px wide — not drawn, not grabbable, and the panel could only rename it.
  Decided with the author:
  - A cell is never narrower than `chapterMinWidth` (9 dp, the handle and a sliver). A cell too
    narrow grows leftwards, laid out from the end back, so the last one stays inside the lane and
    none hides under the next. Near the end the handle is drawn a little left of its true time.
    The drag limit is unchanged: a frame short of the end.
  - **`Starts at`** is a second row in the title card (`ChapterStartField.kt`): `h:mm:ss.f`,
    `m:ss.f` or seconds. Enter or leaving it applies one step, past the neighbours if typed, as
    `Move start…` does; Esc puts it back. On another start, on the last frame, past the end or
    unreadable, a toast says why and the field keeps the old start. In the prototype too
    (`chapterScopeHtml`), since 2026-12-05.
- **`Save chapter` and Enter** (the author, 2026-12-05). The panel had no close under its fields,
  and Enter only dropped the focus, so an edit felt unfinished. `Save chapter` (a well button
  with Phosphor's `check`, above `Delete chapter`) saves nothing the edit has not already taken:
  it leaves the chapter as `‹ Whole video` does. Enter in the title or in `Starts at` applies the
  field and leaves the same way; a refused start keeps the panel and the field focused. Named
  "Save chapter", not "Save", so it does not read as writing the file, which only `Done` does.
  Prototype: `chapters.js` `chapterPanel`, `saveChapterStart`; `app.js` key handling.
- **Export of a 7 GB 4K DV film failed with JavaCPP's `OutOfMemoryError`** (the author,
  2026-12-05). Not a chapter bug, but found exporting one. JavaCV's `grabPacket` only calls
  `av_read_frame`; the caller has to unreference the packet. `keyframesMs`, which walks every
  packet of the source before a copy, never did, so the whole film stayed in memory. A trace
  showed 788M at export start and 9.5 GB two seconds later; a probe over the author's film
  measured 92M → 8520M without the unreference and 91M → 239M with it. Every packet read in
  `PacketSpans.kt` now goes through `eachPacket`, which lets it go; `copySpan` leaked the packets
  it skipped the same way. `ChapterRemux` writes every packet it reads, and the muxer blanks them.
- **Export of a film with nine dubs failed with `-22`** (the author, 2026-12-05) — the same film,
  once the OOM was fixed: 9 audio and 4 SubRip tracks. JavaCV's `recordPacket` has one audio stream
  and writes every audio packet into it, so the muxer saw that stream's time go backwards. Decided
  with the author: a copy keeps everything the target container holds. `CopyMuxer`
  (`render/CopyMuxer.kt`) is FFmpeg's own muxer in place of the recorder, for the render's copy
  path and Save as MP4. Each track gets a stream of its own, with its title, language and
  default flag: the picture, every audio and subtitle track the muxer accepts
  (`avformat_query_codec`), and Matroska's attachments, the subtitles' fonts. Left out are a
  stream the target refuses (SubRip in MP4, any subtitle in AVI), a second picture and an MP4
  cover. The stale per-stream statistics mkvmerge writes are dropped (`BPS`,
  `NUMBER_OF_FRAMES`, `NUMBER_OF_BYTES`, `DURATION`, `_STATISTICS_*`); a cut makes them wrong.
  Two more found on the way:
  - Matroska hands a B-frame keyframe over without a dts after a seek, and the muxer refuses that
    mid-file. A second clip of `BitmapSubs` failed with `-22` on its first frame. The dts is now
    predicted from the stream's previous packet, as ffmpeg's own copy does.
  - A subtitle line still on screen at a cut ran over the next clip and lengthened the file by
    2 s. It now ends with its clip.

  Measured on the author's film: two keyframe-aligned minutes copied in 2.9 s. The result has all
  14 tracks with their Cyrillic titles and the DV profile 8 record, lasts 120.147 s (2880 frames),
  and `ffmpeg -f null` decodes the video and all nine dubs with no error. `RenderTracksTest` covers
  S01E01 (8 dubs, 3 subtitle tracks) and BitmapSubs (PGS and VobSub across two clips).
- **One chapter in the viewer** (the author, 2026-12-05): ⚙ → Chapters lists it, and the seek bar
  stays undivided, which is right for a single chapter.
- **The ⚙ menu closed on the way into a shorter page** (the author, 2026-12-05). It is docked by
  its bottom, so Chapters with one row dropped its top below the pointer and the Exit closed it.
  Every page shorter than the first had the same flaw. Decided with the author: the menu never
  shrinks while open; each opening keeps the tallest page shown so far, a shorter page sits at the
  top (`PlayerSettingsOverlay`). The first attempt reset the height in a `LaunchedEffect`, which
  runs after the first measure and zeroed it, so the menu still shrank; the height and the page
  now live inside the popover's content, which each opening composes afresh.
- **The new lane pushes the lower lanes down,** so `MarkupLaneUiTest` scrolls each row into view
  before pointer input.
- **Native image.** The remux and `CopyMuxer` call JavaCPP entry points the JVM build had not
  used before (`avformat_alloc_output_context2`, `av_mallocz`, `avcodec_parameters_copy`,
  `av_interleaved_write_frame`, `av_write_trailer`, `avformat_query_codec`, `av_dict_iterate`,
  `av_strerror`); none is in `desktopApp/native-image/app/reachability-metadata.json`.
  Run the native-image agent audit before the MSI build.

## Checked by the author (2026-12-05)

- A whole 4K DV episode exported and played in VLC: the chapters, every dub, the same picture
  quality, no delay.
- The pencil from ⚙ → Chapters on a cut film, and the AVI Format group in the real dialog.
- MP4 was not checked: a copy writes the source's own container, and only an AVI with chapters
  offers a choice.
- Left open: an encoded export still writes one audio track and no subtitles — [R117-002](../../../pending/release-1.1.9/tickets/R117-002-encoded-export-keeps-every-track.md) in 1.1.7.
