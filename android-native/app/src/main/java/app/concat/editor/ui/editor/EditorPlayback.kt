// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import app.concat.editor.concat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun EditorViewModel.togglePlay() {
        val shown = preview ?: return
        viewModelScope.launch(Dispatchers.IO) {
            if (shown.isPlaying()) shown.pause() else shown.play()
            updateUi { it.copy(playing = shown.isPlaying()) }
        }
    }

fun EditorViewModel.pause() {
        val shown = preview ?: return
        viewModelScope.launch(Dispatchers.IO) {
            shown.pause()
            updateUi { it.copy(playing = false) }
        }
    }

/** Moves the playhead to [seconds] immediately and seeks the preview frame. */
fun EditorViewModel.scrubTo(seconds: Double) {
        val duration = ui.value.view?.duration ?: 0.0
        val at = seconds.coerceIn(0.0, duration)
        scrubbedAt = SystemClock.uptimeMillis()
        if (ui.value.playing) pause()
        updateUi { it.copy(position = at) }
        seeks.trySend(at)
    }


