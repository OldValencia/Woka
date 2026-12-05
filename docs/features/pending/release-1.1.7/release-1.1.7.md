# Woka 1.1.7

## Scope

The video editor's audio, moved out of [1.1.0](../release-1.1.0/release-1.1.0.md) by the author
on 2026-12-05. The release covers:

- choosing which of a film's tracks the editor plays, draws, edits and renders;
- an encoded export that keeps every track;
- external audio tracks;
- optional timeline snapping, whose audio edges come with them;
- hardware decoding for the editor's playback lanes.

1.1.0 keeps one piece of audio: exporting a single track ([ME-245](../release-1.1.0/tickets/ME-245-export-edited-audio.md)).

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R117-001](tickets/R117-001-pick-the-edited-audio-track.md) | Pick the audio track the editor plays, draws, edits and renders | Draft, prototype first |
| [R117-002](tickets/R117-002-encoded-export-keeps-every-track.md) | An encoded export keeps every audio and subtitle track, the picked one with its edits | Draft, prototype and encoder research first |
| [ME-244](tickets/ME-244-external-audio-tracks.md) | Add and mix external audio on tracks below the video | Specified, playback and export parity first |
| [ME-220](tickets/ME-220-optional-timeline-snapping.md) | Optionally snap the playhead and trim edges to timeline boundaries | Specified, after ME-244; shortcut or checkbox decision at implementation |
| [ME-236](tickets/ME-236-hardware-decode-for-lanes.md) | Reduce editor lane pre-roll with hardware HEVC decoding | Specified, editor benchmark before enabling |

Suggested order: R117-001, R117-002, ME-244, ME-220. ME-236 is independent of them. ME-220's
audio edges exist only once ME-244 ships (the author, 2026-12-04).

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-12-05 | Move the editor's audio work from 1.1.0 to 1.1.7 | The multi-track export showed how much audio work remains |
| 2026-12-05 | Sound edits and the export follow the track picked in the editor; a track nothing changes is copied; the encoded track's codec is a choice, best possible by default; subtitles are copied | The author, discussing R117-001 and R117-002 |
