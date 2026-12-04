// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import app.concat.editor.R
import app.concat.editor.api.errorMessage
import app.concat.editor.api.wasCancelled
import org.json.JSONObject

internal fun EditorViewModel.onReverse(event: JSONObject) {
    when (event.optString("event")) {
        "reverse.progress" -> updateUi { ui ->
            ui.copy(reversing = ui.reversing?.copy(second = event.optDouble("fraction", 0.0).toFloat()))
        }
        "reverse.done" -> {
            reverses.stop()
            updateUi { it.copy(reversing = null) }
            change(t(R.string.common_reverse)) { api.clipsUseReversed(path, event) }
        }
        "reverse.failed" -> {
            reverses.stop()
            updateUi { it.copy(reversing = null) }
            if (!event.wasCancelled()) say(event.errorMessage(t(R.string.phoneJobs_didNotWork)))
        }
    }
}
