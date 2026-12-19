# Edit a project on Windows and Android

Concat stores a project's manifest and its media together in the project folder. Syncthing can
copy that folder between a Windows computer and an Android device, so either device can open the
same project without relinking its videos and audio.

## Set up the shared folder

1. Install Syncthing on the Windows computer and Android device, connect the devices, and share a
   folder between them. Choose a folder the Android device can access, such as `Sync/Concat`.
2. In Syncthing on each device, confirm the folder is connected and fully synchronized before
   opening a project there.
3. Create or move each Concat project into its own folder inside the shared folder. Keep the
   project's `project.concat`, `concat.json` and `media/` folder together.
4. On Windows, open the project from that folder. Media and custom fonts you import are copied
   into the project's `media/` folder. For an older project, choose **Collect media into project**
   once and save it before opening it on Android.
5. On Android, choose **Open**. If Android opens all-files access settings, allow access, return to
   Concat, and choose **Open** again. Pick the shared folder and the project folder inside it.
   Concat imports phone media into the open project's `media/` folder.

## How media paths are stored

A project folder holds two project files:

- `project.concat` is the timeline. Each media item and custom font in it has a `path`.
- `concat.json` is the manifest: the project name, the Concat version and the video size and
  frame rate. It holds no media paths.

When Concat saves, it writes each media and font path as follows:

- A file inside the project folder is stored relative to it, with `/` separators, for example
  `media/clip.mp4`. The same path then works on Windows and on Android.
- A file outside the project folder keeps its absolute path, for example `D:\Videos\clip.mp4` or
  `/storage/emulated/0/Android/data/app.concat.editor/files/Imported/clip.mp4`. That path works
  only on the device that wrote it.

When Concat opens a project, it resolves each path as follows:

1. A relative path is resolved under the project folder, with the separators of the current
   device.
2. An absolute path that exists on this device is used as it is.
3. An absolute path that does not exist is looked up by its file name, first in the project's
   `media/` folder, then in the project folder itself. This recovers a project whose media was
   copied next to it on another device.
4. When none of these finds the file, the clip stays on the timeline offline, and the
   **Missing Media** dialog lists it. The list is also written to `cache/missing_media.log`.

To keep a project portable, choose **Collect media into project** before you switch devices.
This copies every media file and custom font from outside the project into its `media/` folder,
so the next save stores only relative paths. In the **Missing Media** dialog, **Search a
folder…** relinks files by name from a folder you choose and its subfolders.

## Ignore generated files

In Syncthing, add these ignore patterns to the shared folder's `.stignore` file at its root:

```text
**/concat.lock
**/concat.json.saving.*
**/concat.opened.json
**/cache/art
**/cache/audio
**/cache/proxy
**/cache/masks
**/cache/stabilize
**/cache/voice
**/cache/*.peaks
**/cache/poster.jpg
**/cache/missing_media.log
```

Concat writes `concat.opened.json` on each device when a project opens, as that device's copy of the project before the session's first save, so it is not synced.

Do not ignore `cache/reverse-*` or `cache/enhance-*`. Those files are media used by the project,
not disposable cache.

## Edit on one device at a time

Do not edit the same project on both devices at once. Save and close it on the first device, wait
for Syncthing to finish syncing, and only then open it on the other device. The project lock is
local to each device and does not coordinate edits across devices.

If a file named `concat.sync-conflict-*.json` appears, both devices changed the project before
their edits synchronized. Stop editing, keep a copy of both versions, and recover the intended
changes before continuing; Syncthing cannot merge project edits for Concat.
# Android projects folder

On Android, open Settings and choose the folder that contains your synced Concat project folders. The Projects overview scans its immediate child folders when it opens and keeps previously opened projects available. After another device syncs a project, tap the refresh action beside Search to discover it without opening it first. Switching back to the app folder uses the app's private projects directory.

If the selected folder is moved, removed, or loses storage access, the overview shows an access warning. Return to Settings to choose the folder again or select the app folder.
