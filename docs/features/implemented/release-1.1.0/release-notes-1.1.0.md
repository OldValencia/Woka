# Woka 1.1.0

Chapters in the video editor, GIF export, and a viewer, Settings and folder that ask less of you.

## Video editor
- Chapters get a lane of their own above the clips. Add one at the playhead, type a title, drag its
  start or type it, and right-click to rename, move, merge or delete. A chapter goes where its clip
  goes: moved, sped up or trimmed.
- A film's own chapters are brought into the editor. After `Done` the viewer shows the edited
  chapters, and `Export video…` writes them into the file.
- The Clips tab is always there and comes first: every clip with its length, every chapter with
  its start, `Split at playhead` and `Add chapter at playhead`.
- `Create a copy…` is now `Export`. In the video editor it opens a menu with `Export video…` and
  `Export GIF…`.
- An export that only cuts the film keeps every audio and subtitle track the format can hold, with
  their titles and languages, and a Matroska file's subtitle fonts.
- Fixed: exporting a long 4K film could run out of memory.
- Fixed: a rare crash while exporting a video with sound.

## GIF
- New: `Export GIF…` makes a GIF from up to 30 seconds of the edited video. Pick the range on a
  strip you can zoom, preview the finished GIF and see its exact file size before you save.
- Size, frame rate, number of colours and loop are yours to set. At the default 480 px and 15 fps,
  30 seconds of a concert encodes in about 6 s and weighs about 30 MB.
- A GIF's speed in the editor is now an edit: `Done` saves it, Undo takes it back, and `Export…`
  writes it into the copy.
- Long GIFs play smoothly in the viewer at their own pace, with memory for about one frame. A
  400 MB GIF used to freeze.
- The export toast offers `Show in Woka`.

## Viewer
- The file's name sits next to Back in the header. The filmstrip button's tooltip says where you
  are in the folder.
- The zoom menu shows Fit, Fill and Actual with their percentages, a track that snaps to the file's
  opening size, a percentage field and Reset.
- The video gear menu starts short: Speed, Repeat, Shuffle and Time left, with Chapters, Sync and
  Tracks one click deeper. Chapters lists every chapter with its start; the pencil opens it in the
  editor.
- The Volume, Subtitles and gear panels are darker, so they stay readable over bright footage.
  Subtitle appearance stays open while you adjust it, and Boost is labelled next to its switch.

## Settings
- A larger window, categories on the left. Playback has a category of its own: player controls,
  viewing progress, audio and subtitles, saved playback data.
- Editor tools are grouped by what they do.

## Folder
- Delete asks first: `Move to Trash?`
- Duplicate, Copy and Move show their progress with Cancel. Several run one after another.
- A failed file operation says why, and the folder keeps working.
- Fixed: two quick Duplicates of one large file failed.
- Fixed: moving a file into a folder that already had one with the same name replaced it. Both
  are kept now.
- Leftovers of a copy interrupted by a crash are cleaned up when the folder opens.

## Lighter
- With the editor open over a video of 1440p or more, or a photo of 24 MP or more, the viewer lets
  go of it: about 0.55 GB less memory over 4K, 0.4–0.6 GB less over a 36 MP photo. Coming back to a
  4K film takes about 0.9 s instead of 0.1 s, with the last frame on screen meanwhile.
- After `Done` on a cut film, playback resumes at the same moment of the edited film.

## Everything else
- Fixed: subtitle files in Cyrillic (Windows-1251) could not be read in the installed app.

## Platforms
- Windows 10 and 11.
