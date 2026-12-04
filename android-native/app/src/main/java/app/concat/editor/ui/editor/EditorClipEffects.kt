// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import app.concat.editor.R
import android.util.Log
import androidx.lifecycle.viewModelScope
import app.concat.editor.api.AppliedEffect
import app.concat.editor.api.ClipKind
import app.concat.editor.api.Commands
import app.concat.editor.api.TransitionClipRequest
import app.concat.editor.concat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Adds a catalogue effect or filter to the selected clip, or a transition at the cut. */
fun EditorViewModel.applyPackage(kind: String, packageId: String, name: String) {
        if (kind == "transition") {
            val clip = selectedClip()
            if (clip?.kind == ClipKind.Transition) {
                // A transition clip selected: this one in its place, at its
                // defaults, one undo step. A transition's package is the clip.
                edit(t(R.string.clipInspector_transition)) {
                    val view = applyCommand(
                        Commands.batch(
                            listOf(
                                Commands.removeClips(listOf(clip.id), ripple = false),
                                Commands.addTransitionClip(TransitionClipRequest(packageId, name, clip.start, clip.duration, clip.trackId)),
                            ),
                        ),
                    )
                    view.createdId?.let { id -> updateUi { it.copy(selected = id) } }
                    view
                }
                return
            }
            val at = clip?.start ?: ui.value.position
            val start = (at - 0.5).coerceAtLeast(0.0)
            edit(t(R.string.clipInspector_transition)) {
                val view = applyCommand(Commands.addTransitionClip(TransitionClipRequest(packageId, name, start, duration = 1.0)))
                view.createdId?.let { id -> updateUi { it.copy(selected = id) } }
                view
            }
            return
        }
        val clip = selectedClip() ?: return say(t(R.string.phoneEditor_selectClipFirst))
        val field = if (kind == "audio") "filters" else "videoEffects"
        val chain = (if (kind == "audio") clip.filters else clip.videoEffects).map { it.raw }
        edit(name) { applyCommand(Commands.setChain(clip.id, field, chain + AppliedEffect.fresh(packageId))) }
    }

/** Updates one chain link as its controls change; the newest whole chain is sent. */
fun EditorViewModel.setLink(clipId: String, field: String, index: Int, link: JSONObject) {
        val clip = ui.value.view?.clip(clipId) ?: return
        // A transition's package and knobs are the clip itself, not a chain an edit replaces.
        if (clip.kind == ClipKind.Transition) return
        val chain = (if (field == "filters") clip.filters else clip.videoEffects).map { it.raw }.toMutableList()
        if (index !in chain.indices) return
        chain[index] = link
        liveChains.trySend(Triple(clipId, field, chain))
    }

fun EditorViewModel.removeLink(clipId: String, field: String, index: Int) {
        val clip = ui.value.view?.clip(clipId) ?: return
        val chain = (if (field == "filters") clip.filters else clip.videoEffects).map { it.raw }.toMutableList()
        if (index !in chain.indices) return
        chain.removeAt(index)
        edit(t(R.string.common_remove)) { applyCommand(Commands.setChain(clipId, field, chain)) }
    }

/** Removes several effect or filter links from one clip in a single undo step. */
fun EditorViewModel.removeLinks(clipId: String, links: List<Pair<String, Int>>) {
        val clip = ui.value.view?.clip(clipId) ?: return
        if (links.isEmpty()) return
        val commands = listOf("videoEffects", "filters").mapNotNull { field ->
            val gone = links.filter { it.first == field }.map { it.second }.toSet()
            if (gone.isEmpty()) return@mapNotNull null
            val chain = (if (field == "filters") clip.filters else clip.videoEffects).map { it.raw }
            Commands.setChain(clipId, field, chain.filterIndexed { i, _ -> i !in gone })
        }
        edit(t(R.string.common_remove)) { applyCommand(if (commands.size == 1) commands[0] else Commands.batch(commands)) }
    }

/** Reverses the selected clip, then switches it to the reversed copy as one edit. */
fun EditorViewModel.reverse() {
        val clip = selectedClip() ?: return
        if (ui.value.reversing != null) return say(t(R.string.phoneEditor_reverseRunning))
        updateUi { it.copy(reversing = clip.id to 0f) }
        reverses.expect()
        viewModelScope.launch {
            try {
                reverses.start(api.clipsReverse(path, clip.id))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                reverses.stop()
                updateUi { it.copy(reversing = null) }
                say(error.message ?: t(R.string.phoneEditor_reverseNotStarted))
            }
        }
    }

fun EditorViewModel.cancelReverse() {
        val job = reverses.job ?: return
        viewModelScope.launch {
            try {
                api.reverseCancel(job)
            } catch (error: Exception) {
                Log.w(EditorViewModel.TAG, "reverse cancel failed", error)
            }
        }
    }


