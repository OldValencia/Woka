# ME-220 — Optional timeline snapping

| | |
|---|---|
| **State** | Specified, control choice at implementation |
| **Order** | After [R110-004](../../../implemented/release-1.1.0/tickets/R110-004-chapter-lane.md) and ME-244 (author, 2026-12-04). Done when includes snapping editable audio edges, which exist only once ME-244 ships; built earlier, this ticket would be reopened for them. R110-004 does not depend on it: a chapter start snaps through the existing `snapPoints`, as a Markup bar does |
| **Depends on** | Existing clip trim controls and [ME-244](ME-244-external-audio-tracks.md) for editable external-audio edges |
| **Feature** | [Woka 1.1.7](../release-1.1.7.md) |

**Goal.** Align the playhead and dragged video or audio trim edges with nearby timeline boundaries when the user enables snapping. Free positioning remains available for precise edits.

## Control options

Choose one at implementation after checking the current editor shortcuts and timeline controls.

1. **Keyboard shortcut.** Hold a modifier while dragging to snap for that gesture. Release it to return to free positioning. Choose the key after checking existing bindings, including Alt, which currently bypasses Markup snapping.
2. **Checkbox.** Add a `Snap` checkbox in the timeline controls. Checked enables snapping across gestures, and unchecked restores free positioning. Decide the initial state and whether it is remembered across sessions when choosing this option.

Keep the chosen control consistent for timeline gestures, including the existing Markup bars. For the shortcut option, make the binding discoverable in the editor.

## Behavior

- Snap against the beginning and end of the result, video joins, Markup span boundaries and editable audio entry edges. A dragged edge can also snap to the playhead. Exclude the moving edge or playhead from its own target list.
- Reuse `TimelineSnap` for target selection. Calculate distances on the result timeline, including with zoom, speed changes, and duplicated source ranges. Start from the existing 8 dp reach at the current timeline scale. Select the nearest valid target and preserve the existing trim limits. Resolve equal distances consistently.
- While a target is in range, show the existing vertical snap guide at the chosen position. Clear the guide when leaving the range, disabling snapping, ending the gesture or cancelling. Commit the final trim through the current edit history.

## Done when

- Playhead, video trim and editable audio edges snap to the expected targets within reach. Outside reach and with snapping off, the drag lands where the pointer puts it. Verify both cases at different zoom levels.
- Markup movement and resizing use the chosen control and show the guide only while snapped. Verify that a dragged edge obeys the trim limits, cancellation clears the guide, and an edge drag commits as one undo step.
- Verify a sped-up or duplicated clip and a video with a separate audio entry. The guide and the final position agree on the result timeline.
