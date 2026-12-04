// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import androidx.annotation.StringRes
import app.concat.editor.R
import android.net.Uri
import app.concat.editor.api.ClipKind
import app.concat.editor.api.ClipTransform
import app.concat.editor.api.Commands
import app.concat.editor.api.VideoSettings
import app.concat.editor.concat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Moves a clip to [start] on [target], creating a lane when requested. */
fun EditorViewModel.move(clipId: String, start: Double, target: LaneTarget) {
        val at = start.coerceAtLeast(0.0)
        edit(t(R.string.phoneEditor_move)) {
            when (target) {
                is LaneTarget.Existing -> applyCommand(Commands.moveClips(listOf(Triple(clipId, at, target.trackId))))
                LaneTarget.NewTop, LaneTarget.NewBottom ->
                    applyCommand(Commands.moveClipsToNewTrack(listOf(clipId to at), bottom = target == LaneTarget.NewBottom))
            }
        }
    }

/** Trims one end of a clip by [delta] seconds without moving its lane. */
fun EditorViewModel.trim(clipId: String, edge: String, delta: Double) {
        edit(t(R.string.phoneEditor_trim)) { applyCommand(Commands.trimClip(clipId, edge, delta, ripple = false)) }
    }

fun EditorViewModel.split() {
        val clip = selectedClip() ?: return
        edit(t(R.string.phoneEditor_split)) { applyCommand(Commands.splitClips(listOf(clip.id), ui.value.position)) }
    }

fun EditorViewModel.delete() {
        val clip = selectedClip() ?: return
        updateUi { it.copy(selected = null) }
        edit(t(R.string.common_delete)) { applyCommand(Commands.removeClips(listOf(clip.id), ripple = true)) }
    }

/** Duplicates the selected clip after itself on the same lane. */
fun EditorViewModel.duplicate() {
        val clip = selectedClip() ?: return
        edit(t(R.string.studio_duplicate)) {
            val view = applyCommand(Commands.duplicateClips(listOf(clip.id)))
            view.createdId?.let { id -> updateUi { it.copy(selected = id) } }
            view
        }
    }

/** Holds the picture under the playhead for one second when it is inside the clip. */
fun EditorViewModel.freeze() {
        val clip = selectedClip() ?: return
        val at = ui.value.position
        val edge = 1.0 / (ui.value.view?.fps ?: 30.0)
        if (at <= clip.start + edge || at >= clip.end - edge) return say(t(R.string.phoneEditor_moveInsideToFreeze))
        edit(t(R.string.timelinePane_freeze)) {
            val view = api.clipsFreeze(path, clip.id, at)
            view.clips.firstOrNull { it.trackId == clip.trackId && kotlin.math.abs(it.start - at) < 1e-6 }
                ?.let { hold -> updateUi { it.copy(selected = hold.id) } }
            view
        }
    }

/** Replaces the selected clip's file while keeping its placement and look. */
fun EditorViewModel.replace(uri: Uri?) {
        val clip = selectedClip() ?: return
        if (uri == null) return
        edit(t(R.string.export_replace)) {
            val file = withContext(Dispatchers.IO) { copyIn(uri) }
            api.clipsReplace(path, clip.id, file.absolutePath)
        }
    }

fun EditorViewModel.setSpeed(speed: Double) {
        val clip = selectedClip() ?: return
        edit(t(R.string.common_speed)) { applyCommand(Commands.setClipSpeed(clip.id, speed)) }
    }

fun EditorViewModel.setVolume(volume: Double) {
        val clip = selectedClip() ?: return
        edit(t(R.string.phoneCommon_volume)) { applyCommand(Commands.updateClip(clip.id, JSONObject().put("volume", volume))) }
    }

fun EditorViewModel.setOpacity(opacity: Double) {
        val clip = selectedClip() ?: return
        edit(t(R.string.common_opacity)) { applyCommand(Commands.updateClip(clip.id, JSONObject().put("opacity", opacity.coerceIn(0.0, 1.0)))) }
    }

fun EditorViewModel.setFades(fadeIn: Double, fadeOut: Double) {
        val clip = selectedClip() ?: return
        edit(t(R.string.motion_fade)) { applyCommand(Commands.updateClip(clip.id, JSONObject().put("fadeIn", fadeIn).put("fadeOut", fadeOut))) }
    }

/** Applies a crop, mask, or animation patch to the selected clip in one undo step. */
fun EditorViewModel.setLook(@StringRes label: Int, patch: JSONObject) {
        val clip = selectedClip() ?: return
        edit(t(label)) { applyCommand(Commands.updateClip(clip.id, patch)) }
    }

fun EditorViewModel.toggleMute() {
        val clip = selectedClip() ?: return
        edit(t(if (clip.muted) R.string.phoneEditor_unmute else R.string.studio_mute)) { applyCommand(Commands.updateClip(clip.id, JSONObject().put("muted", !clip.muted))) }
    }

/** Mutes or unmutes the main track's sound across its video clips in one undo step. */
fun EditorViewModel.setTrackSoundMuted(trackId: String, muted: Boolean) {
        val clips = ui.value.view?.clips?.filter { it.trackId == trackId && it.kind == ClipKind.Video }.orEmpty()
        if (clips.isEmpty()) return
        edit(t(if (muted) R.string.studio_mute else R.string.phoneEditor_unmute)) {
            applyCommand(Commands.batch(clips.map { Commands.updateClip(it.id, JSONObject().put("muted", muted)) }))
        }
    }

/** Makes the selected clip's media a template slot, or restores its original file. */
fun EditorViewModel.toggleSlot() {
        val clip = selectedClip() ?: return
        val media = ui.value.view?.media?.firstOrNull { it.id == clip.mediaId } ?: return
        edit(t(R.string.phoneTemplates_slot)) { applyCommand(Commands.setMediaPlaceholder(media.id, !media.placeholder)) }
    }

fun EditorViewModel.flip() {
        val clip = selectedClip() ?: return
        edit(t(R.string.motion_flip)) { applyCommand(Commands.updateClip(clip.id, JSONObject().put("flipH", !clip.flipH))) }
    }

/** Places a picture on the preview using frame-relative offsets and a clockwise rotation. */
fun EditorViewModel.setTransform(clipId: String, transform: ClipTransform) {
        edit(t(R.string.phoneEditor_move)) { applyCommand(Commands.setClipTransform(clipId, transform)) }
    }

fun EditorViewModel.resetTransform() {
        val clip = selectedClip() ?: return
        setTransform(clip.id, ClipTransform(1.0, 0.0, 0.0, 0.0))
    }

/** Adds or removes placement and opacity keys at the playhead. */
fun EditorViewModel.toggleKeyframe() {
        val clip = selectedClip() ?: return
        if (clip.duration <= 0) return
        val at = ((ui.value.position - clip.start) / clip.duration).coerceIn(0.0, 1.0)
        val tolerance = 0.5 / ((ui.value.view?.fps ?: 30.0) * clip.duration)
        val properties = listOf(
            "scale" to clip.scale, "offsetX" to clip.offsetX, "offsetY" to clip.offsetY,
            "rotation" to clip.rotation, "opacity" to clip.opacity,
        )
        if (clip.keyedAt(at, tolerance)) {
            val commands = clip.keys.flatMap { (property, ats) ->
                ats.filter { kotlin.math.abs(it - at) <= tolerance }.map { Commands.clearClipKey(clip.id, property, it) }
            }
            edit(t(R.string.phoneEditor_keyframe)) { applyCommand(Commands.batch(commands)) }
        } else {
            edit(t(R.string.phoneEditor_keyframe)) { applyCommand(Commands.batch(properties.map { (name, value) -> Commands.setClipKey(clip.id, name, at, value) })) }
        }
    }

/** Changes the frame shape while keeping the project's rate. */
fun EditorViewModel.setAspect(width: Int, height: Int) {
        val view = ui.value.view ?: return
        if (view.width == width && view.height == height) return
        edit(t(R.string.phoneEditor_aspect)) { api.setVideo(path, VideoSettings(width, height, view.rateNum, view.rateDen)) }
    }

fun EditorViewModel.setBackground(background: JSONObject) {
        val view = ui.value.view ?: return
        edit(t(R.string.clipInspector_background)) { applyCommand(Commands.setTimelineBackground(view.timelineId, background)) }
    }

fun EditorViewModel.rename(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        edit(t(R.string.phoneCommon_rename)) {
            api.rename(path, clean)
            api.get(path)
        }
    }

/** Selects the clip at the playhead, optionally limited to [trackId]. */
fun EditorViewModel.selectAtPlayhead(trackId: String?) {
        val view = ui.value.view ?: return
        val at = ui.value.position
        val clip = view.clips.firstOrNull { (trackId == null || it.trackId == trackId) && at >= it.start && at < it.end }
            ?: view.clips.filter { trackId == null || it.trackId == trackId }.minByOrNull { kotlin.math.abs(it.start - at) }
        select(clip?.id)
    }


