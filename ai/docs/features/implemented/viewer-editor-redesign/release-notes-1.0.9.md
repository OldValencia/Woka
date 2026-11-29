# Woka 1.0.9

A redesigned photo and video editor, and a viewer brought in line with it.

## Editor
- New layout: one header, the tools in tabs on a panel at the right, and a dimmed room around the
  picture. `Revert to original…` sits at the foot of the panel.
- Adjustments are scrub rows: drag a value left or right. `Auto-enhance` and `Reset adjustments`
  are in the Adjust tab.
- Styles, Transform and Markup are rebuilt. Transform replaces Crop and adds **Straighten**, a dial
  that levels a tilted picture by up to ±45°. In the editor, the viewer, the grid and every saved
  file the picture is the same.
- Markup text is placed with a single click.
- Animations and multi-frame files show their frames as a strip at the top left, in the viewer and
  the editor. A line above the tabs says what an edit applies to: all frames or one frame, the
  whole video or one clip.

## Video editor
- A timeline docked under the picture: stills and a sound wave in every clip, a Markup lane, a
  playhead with scissors, and skimming. Drag its top edge to resize it; the height is
  remembered. `Ctrl` + wheel zooms it.
- Right-click a clip for Duplicate, Join, Hold (freeze frame) and Use frame as cover. Right-click
  an empty spot for Undo all cuts.
- New Clip and Sound tabs. Clip speed goes from 0.25× to 4×.

## Saving
- `Done` asks before it writes. For a photo it also offers a size: Original, 75 %, 50 %, 25 % or
  a custom width and height.
- New: `Create a copy…` saves the result as a new file at the size you choose, photo or video, and
  keeps the editor open. The copy looks as the screen does, in the colour mode (HDR or SDR) you
  picked.
- New: `Save frame as photo…` saves the current video frame as a PNG.
- A help sheet (`?`) explains the editor. Toasts offer Undo, and long saves show progress with
  Cancel.

## Viewer
- Video, music and GIFs share one playback bar. GIFs get Loop and a speed control. `,` and `.`
  step one frame.
- The carousel is redrawn, with badges for a video's length, an animation's format, a file's
  frame count, music, and edited files.
- An edited file shows `Original` in the viewer: click or hold it, or press `\`, to compare with
  the untouched picture.
- Every file opens at its own default size: Fit unless Settings says Fill, set separately for
  pictures and videos. A zoom you change lasts for that file only; the next file no longer
  inherits it.
- Pictures smaller than the window open at actual size instead of being stretched. Turn on
  Settings → Viewer → Enlarge small pictures to stretch them.

## Fullscreen and picture-in-picture
- Fullscreen gets a compact pill with size and PiP.
- PiP shows a compact playback bar and resizes from any corner or edge, keeping the video's
  proportions. Hold Alt to resize freely.
- Windows no longer goes to sleep while a video plays, in the viewer, fullscreen, PiP or the
  editor. While music plays the screen may turn off, but the PC stays awake.

## Everything else
- Settings: Media Viewer, Video Player and PiP are merged into one Viewer category.
- The window can no longer be made smaller than 1024 × 700, where the editor's controls start to
  overlap.
- The main window and the PiP window show the Woka icon.
- The dark theme has more readable secondary text.
- Fixed: a click in an empty part of the editor's panel went through to the viewer underneath and
  started the video.

## Platforms
- Windows 10 and 11.
