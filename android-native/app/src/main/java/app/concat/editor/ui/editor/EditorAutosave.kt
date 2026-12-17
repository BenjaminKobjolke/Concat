// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

internal fun interface SaveCancellation {
    fun cancel()
}

internal class EditorAutosave(
    private val schedule: (Long, () -> Unit) -> SaveCancellation,
    private val save: () -> Unit,
) {
    private var hidden = false
    private var closed = false
    private var pending: SaveCancellation? = null

    fun edited() {
        if (closed) return
        pending?.cancel()
        pending = null
        if (hidden) save() else pending = schedule(DEBOUNCE_MS) {
            pending = null
            if (!closed && !hidden) save()
        }
    }

    fun stopped() {
        if (closed) return
        hidden = true
        pending?.cancel()
        pending = null
        save()
    }

    fun started() {
        if (!closed) hidden = false
    }

    fun close() {
        closed = true
        pending?.cancel()
        pending = null
    }

    companion object {
        const val DEBOUNCE_MS = 1500L
    }
}
