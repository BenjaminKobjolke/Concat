---
name: cut-to-beat
description: Cut a Concat video project to a music track so every cut lands on a beat, through the concat MCP tools and the beat-detection tool. Use when the user asks to "cut to the beat", "cut to the music", "beat sync" a project, make a video "match the music", or types /cut-to-beat <project> <music file>.
---

# Cut a Concat project to the beat

This skill edits a Concat project through the `concat` MCP server, and it can edit the project the user has open in the Concat window. The beat grid comes from the beat-detection tool, a separate uv project; its README defines the JSON contract v1 this skill reads.

Every edit is undoable in the window. Batch edits that belong together into one `edit_apply` with `{"op": "batch", ...}`; a batch is atomic.

## Units and reading state (read first)

- MCP arguments take **seconds**. `project.concat` stores times in **flicks**: 705,600,000 per second. Convert with `seconds = flicks / 705600000`.
- Read the project state with `project_get`, or call `project_save` and parse `<project>\project.concat` with python (`encoding="utf-8"`).
- Do not rely on `timeline_read` or on the summaries edits return: on some installed builds they show an empty timeline and no `createdId`.
- Clip fields in `project.concat`:
  - `items[<id>]`: `lane`, `start`, `len`, `offset` (the source in-point, absent means 0);
  - `content.media.time.linear.speed` for the speed;
  - `cut_in` for the transition in;
  - `picture` for transform, keys and stabilization;
  - `sound` for mute and fades.

## Steps

1. **Inputs.**
   - Find the project folder with `project_list`, or use the argument.
   - Get the music file path (argument, or ask).
   - Ask in one question:
     - Mute the clips' own sound? Default yes.
     - Target length? Default: the current length, rounded to whole bars.
     - Add energy effects (step 6)? Default yes.
   - The main lane is the lane holding the most video clips.
2. **Open.** Call `project_open`.
   - A refusal saying the project "is open in the window" means Live editing is off. Tell the user to turn on Concat > Settings > Automation > Live editing, then stop.
   - Read the clips on the main lane in time order (see above).
3. **Analyse the music.**
   - Run: `uv run --directory "<BEAT_DETECTION_DIR>" beat-detect "<music>" --out "<scratchpad>\beats.json"`.
   - `BEAT_DETECTION_DIR` is the environment variable naming the beat-detection checkout. When it is unset, ask the user for the folder once.
   - Read `beats`, `downbeats`, `bars`, `bpm` and `engine` from the JSON.
   - Tell the user the BPM and engine in one line. If the BPM looks doubled or halved for the song, ask before cutting.
4. **Place the music.**
   - Pick the music start: the downbeat that begins the run of bars with the highest mean `energy` that covers the target length. The user may name a time instead; snap it to the nearest downbeat.
   - `media_import` the file, then `clip_add` it on an empty lane at 0. Read the new clip id from `project.concat`.
   - In one batch:
     - `trimClip` start by the music start;
     - `moveClips` the clip back to 0;
     - `trimClip` end to the target length;
     - `updateClip` `fadeOut` 1.5.
5. **Recut the main lane on the beat.**
   - The timeline beat grid is `beat.time - music_start`, keeping beats from 0 to the target length.
   - Walk the clips in time order and give each a length of whole beats:
     - prefer 2, 4 or 8 beats, so cuts land on downbeats;
     - never exceed the clip's current length plus the source it has left;
     - leave the remaining beats to the last clip.
   - Shorten with `trimClip` end (negative delta). Then place every clip with one `moveClips`, each start at the exact end of the clip before it (see the gotchas).
6. **Energy (optional).**
   - **Beat-split jump cuts:** split the longest clip, usually the last, on beats with `splitClips` into a 2-2-1-1-1-1-2 beat pattern. Give the pieces alternating zooms with `setClipTransform` `scale` (1.0, 1.15, 1.0, 1.15, 1.3, 1.15, 1.0).
   - **Visible jumps:** spread the pieces across the clip's whole source with one `slipClip` command per piece. Set `clipId` to the piece's id and `delta` to its share of the unused source in seconds. A positive delta shows later source content while keeping the piece's timeline position and length unchanged.
   - **Transitions:** hard cuts on most beats (`transitionIn: null`). Short 0.25 s accents on 2 or 3 downbeats: `concat.zoom-transition`, `concat.whip-pan`, `concat.flash-transition`.
   - **Motion:** a slow punch-in on the first clip (scale key 1.0 at `at: 0` to 1.08 at `at: 1`).
7. **Finish.**
   - Set `updateClip` `muted: true` on the video clips if asked.
   - Set every opacity and scale key in a **separate edit after** all trims, splits and slips.
   - Fade the last clip's picture to black over its final second: `clearClipKeys` opacity, then `setClipKey` opacity 1 at `1 - 1/len_seconds` and 0 at `at: 1`. `fadeOut` fades only the sound.
   - Call `project_save`.
8. **Verify.** Call `project_save`, then parse `project.concat` and check:
   - **Main lane:** every clip is still on the main lane; neighbours meet within a few flicks with no overlap; the music covers 0 to the last clip's end.
   - **Beat grid:** every cut lies within 1 frame of a beat of the grid.
   - **Keys:** each clip's keys lie inside `[offset, offset + len]`.

   Preview and export (`preview_frame`, `export_start`) fail with "not open" on a project live in the window. Ask the user to play it or export from the window.
9. **Report.**
   - The BPM, the engine, and the music start time.
   - A table of each clip's start, length in beats, and source range.
   - Anything skipped.
   - That nothing was previewed by Claude.

## Gotchas

- **Overlaps:** a clip moved or trimmed so it overlaps its neighbour by even 1 flick is bumped to another lane. Compute starts from the exact flick ends in `project.concat` plus 2 flicks. Never compute them from rounded seconds. Afterwards, check every clip is still on the main lane.
- **Keys:** keys are stored in source time (`offset` plus position). A trim or slip leaves them behind, so a fade can drop out of range. Keys set in the same batch as a trim on that clip map onto the pre-trim length.
- **No ripple:** `setClipSpeed` and `trimClip` without `ripple` leave gaps; close them with `moveClips`.
- **Split ids** are minted in sequence (`c36`, `c37`, ...). After a split, read the new ids from `project.concat` before using them.
- **Stabilization** is measured on first preview or export, so the first playback after editing a stabilized clip can be slow.
- **Captions follow their clip:** a caption with `heard: {clip, ...}` is moved, cut or hidden with that clip automatically. Never move it by hand: a caption moved by hand loses its link. To keep a captioned clip in sync, recut around it and leave its source unchanged. Extending its head to reach whole beats is safe.
- **Hidden captions come back:** a trim that shows more source restores captions stored in the clip's `unheard`. After extending a clip, list its lane's captions and remove any that reappeared over muted speech.
- **Older builds lack `slipClip`:** the refusal reads "unknown variant `slipClip`". Slip each piece instead, in one batch:
  1. `moveClips` it to a free spot on an empty lane;
  2. `trimClip` end +delta;
  3. `trimClip` start +delta;
  4. `moveClips` it back to its exact start.
- **Ducking keys stay put:** volume keys on the music clip do not follow the clip they duck. After moving that clip, set them again.
- **Black edges:** check `offset_x` and `offset_y` on a clip with black edges before blaming stabilization. An old position shift is the usual cause.
