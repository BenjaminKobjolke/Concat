// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import app.concat.editor.R
import app.concat.editor.api.Commands

/** Enables slip drags for the selected clip and commits each completed drag. */
internal fun EditorViewModel.toggleSlip() {
    val selected = ui.value.selected ?: return
    updateUi { it.copy(slipping = if (it.slipping == selected) null else selected) }
}

internal fun EditorViewModel.slip(clipId: String, delta: Double) =
    edit(t(R.string.phoneEditor_slip)) { applyCommand(Commands.slipClip(clipId, delta)) }
