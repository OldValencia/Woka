# R110-004 — Create and edit chapters using clips

| | |
|---|---|
| **State** | Draft for discussion |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |
| **Prototype** | [Video editor](../../../../mockups/design/woka.html#editor/video) |
| **Related** | [Video timeline](../../video-editor/timeline/timeline.md), [R110-003 chapter menu](R110-003-viewer-settings-and-video-menus.md#video-toolbar-drop-ups) |

**Goal.** Give each video chapter a start, an end and an optional title. Use the video editor's clip bounds for the chapter and the clip's name for its title. Any number of chapters can share the same title, and every chapter can have an empty title.

## Workflow

When a video already has embedded chapters, opening the editor automatically turns each chapter into a separate clip, including chapters with identical or missing titles. It saves the clip list in the Woka recipe inside the same file. The clips are ready to edit as soon as the editor opens. Import runs on editor entry, with no confirmation and no need to press `Done`.

To create a chapter, split at its intended start and end with `Split at playhead`, select the clip between those points and fill in `Chapter title` in the inspector. Clicking the clip label on the timeline focuses the field. Press Enter or leave the field to apply the title. Clearing the title keeps the chapter and its boundaries. Removing the chapter is a separate action that keeps the clip and its footage. The workflow for committing chapter edits is open below.

An unsplit video is one full-length clip. Enter its chapter title to make the entire film a single chapter.

To mark `Interview` from 00:10 to 00:30, split at both times and name the middle clip. The three consecutive clips still play the entire video. To move a chapter boundary while keeping all the footage, split at the new boundary and join adjacent pieces where the existing `Join` action permits it. Trimming a clip edge uses the editor's normal cut behavior and can remove footage from the result.

## Automatic import on editor entry

1. Read the embedded chapter starts, ends and titles, including a single chapter. Split a fresh video's full clip at those boundaries. Mark every corresponding clip as a chapter and preserve its title as supplied, including repeated and empty titles. Keep the lead-in, gaps and tail as ordinary clips. Preserve the file's full playback and watch record. For a legacy Woka recipe with an existing cut, map the chapters onto the kept clips in result order and preserve the cuts and other edits when splitting.
2. Save the initial clips and a chapter-initialized marker together through the existing video recipe writer. Preserve the source streams and embedded chapter table. Load the saved result as the editor's starting state, so opening and closing immediately leaves the import saved. Subsequent user edits participate in the existing undo and cancel behavior. Use the existing write validation and cache refresh. Avoid a second import or write if the file already has an initialized chapter list.
3. After initialization, use the recipe's chapter list as Woka's source of truth. If the user clears every title, the chapters remain in the list. If the user removes every chapter, the initialized empty list stays empty after reopening. Before initialization the viewer continues to read the embedded chapters. If the automatic write fails or the container cannot store a recipe, show that the conversion could not be saved and keep the source usable.

## Proposed behavior

1. Store chapter membership separately from the optional name on `TrimClip` so an untitled chapter and an ordinary clip remain distinguishable. Show the title in the existing clip tile or selected clip panel alongside the duration. Commit chapter changes through the clip list's existing edit history so they can be undone and redone.
2. Derive each chapter clip's range from its position and duration on the result timeline (`ClipTimeline.startOf` and `TrimClip.lengthMs`). Ordinary clips can sit before, between or after chapters. Reordering, trimming and changing speed update chapter times. Duplicating a chapter creates a separate chapter at its own result time. A freeze marked as a chapter uses its hold duration.
3. When splitting a chapter clip, the proposed default is to keep the chapter and its optional title on the left part. Joining clips keeps a chapter if either clip was a chapter. If there is one title or both titles are identical, keep that title. If the titles differ and both are nonempty, confirm which title to keep.
4. Keep names when reopening the editor, including a name on the single full-length clip that `cutsNothing` would otherwise omit in a recipe. The Woka viewer uses the saved chapter list for labels and navigation, including when there is only one. The viewer jumps to the result-time chapter start so two copies of the same source section remain individually reachable. Compare actual result durations so a name change or a full-source split on an otherwise unedited film preserves the watch record.

## Finished video

`Create a copy…` must write the edited titles and result-time ranges as standard chapters in the output video so other players can read them. Check the actual MP4 and MKV export paths. Verify the chapter metadata and navigation in Woka and another player, and decide how to present output formats that cannot carry the ranges.

## Open decisions

- **Unusual embedded chapters.** Define how to handle overlapping chapter ranges and boundaries closer than the editor's minimum clip length. Check that conversion preserves all footage.
- **Committing chapter edits.** Evaluate making chapter changes a rendered output, using the SDR/HDR workflow as a UX reference. Compare sending the user straight to a finished video against saving a Woka recipe on `Done` and writing standard chapters in `Create a copy…`. Test whether chapter-only changes can use stream copy into a new container and when picture or audio edits require the normal render path. Decide what `Done` does and whether any explicit save mode replaces the current file. Automatic import on editor entry continues to write its initial clip list to the recipe.
- **Moving an interior boundary.** Start with split and join for chapter edits that preserve all footage. If that takes too many steps, add a gesture that moves the two adjacent clip edges together.

## Done when

- Open a fresh video with embedded chapters, including a file with a single chapter and a file with gaps, duplicate titles and untitled chapters. Verify that every chapter becomes a separate clip with the expected boundaries and title. Close without using `Done` and reopen. The same clips are already in the file recipe, playback and watch progress are preserved, and no further import runs. Also verify that importing into a legacy recipe preserves its existing cut and other edits.
- Give all imported chapters the same title and commit with the chosen save flow. Reopen the result and verify that each chapter remains independently reachable. Clear every title and commit again. Reopen the viewer and editor and verify that every chapter remains at its original boundaries with an empty title. Remove all chapters explicitly and verify that the list stays empty after reopening and the video remains playable. Simulate an import write failure and verify the file still opens and the editor reports the failed save.
- On a video without embedded chapters, name a middle interval, rename it, undo and redo, then commit with the chosen save flow and reopen the result. The entire video still plays. The editor shows the saved name and the viewer shows one chapter at the expected interval and seeks to its start.
- Verify two named clips with an unnamed gap, reordered clips, a duplicate reached independently, a sped-up clip, and a named freeze. The chapter labels and seeks use the same result-time boundaries.
- Reopen a finished video in Woka and another player. Verify standard chapters with the edited titles, start and end times, including distinct chapters with the same title and chapters with empty titles. Verify the agreed handling of unusual embedded chapters.
