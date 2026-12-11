# Launching Woka

On Windows, start Woka from Explorer or run `Woka.exe [path]`. Quote paths with spaces.

| Argument | What opens |
| --- | --- |
| No path, or a path that does not exist | The last folder you visited, if it still exists within a linked folder. Otherwise, Woka opens the first available linked folder or shows Welcome. |
| An existing folder | Its Folder View. You can link the folder from there. |
| A supported media file, a PDF included | The Viewer opens over the file's parent folder. Closing the Viewer takes you to that folder. |
| Another existing file | Its parent folder in Folder View. |

To pass a path when running from source:

```powershell
.\gradlew.bat :desktopApp:run '--args="D:\Photos\Summer 2026\photo.jpg"'
```

See the [sidebar specification](features/implemented/sidebar/sidebar.md#navigation-and-launch) for how folder restoration works.
