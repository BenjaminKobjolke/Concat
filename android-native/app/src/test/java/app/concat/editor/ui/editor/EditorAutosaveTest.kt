// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class EditorAutosaveTest {
    @Test(timeout = 30_000)
    fun burstWritesOnceAfterDebounceAndReplacesEarlierDelay() {
        val scheduler = FakeScheduler()
        var writes = 0
        val autosave = EditorAutosave(scheduler::schedule) { writes++ }

        autosave.edited()
        scheduler.advanceBy(1000)
        autosave.edited()
        scheduler.advanceBy(1499)
        assertEquals(0, writes)
        scheduler.advanceBy(1)
        assertEquals(1, writes)
    }

    @Test(timeout = 30_000)
    fun stopSavesImmediatelyAndHiddenEditsSaveImmediately() {
        val scheduler = FakeScheduler()
        var writes = 0
        val autosave = EditorAutosave(scheduler::schedule) { writes++ }

        autosave.edited()
        autosave.stopped()
        autosave.edited()
        scheduler.advanceBy(EditorAutosave.DEBOUNCE_MS)

        assertEquals(2, writes)
    }

    @Test(timeout = 30_000)
    fun editStartedVisibleAndCompletedAfterStopSavesImmediately() {
        val scheduler = FakeScheduler()
        var writes = 0
        val autosave = EditorAutosave(scheduler::schedule) { writes++ }

        // The edit is in flight (nothing reported yet) when the screen stops.
        autosave.stopped()
        assertEquals(1, writes)
        autosave.edited()
        assertEquals(2, writes)
        scheduler.advanceBy(EditorAutosave.DEBOUNCE_MS)
        assertEquals(2, writes)
    }

    @Test(timeout = 30_000)
    fun restartDebouncesAgainAndCloseCancelsPendingWrite() {
        val scheduler = FakeScheduler()
        var writes = 0
        val autosave = EditorAutosave(scheduler::schedule) { writes++ }

        autosave.stopped()
        autosave.started()
        autosave.edited()
        scheduler.advanceBy(1499)
        assertEquals(1, writes)
        scheduler.advanceBy(1)
        assertEquals(2, writes)
        autosave.edited()
        autosave.close()
        scheduler.advanceBy(EditorAutosave.DEBOUNCE_MS)
        autosave.edited()
        assertEquals(2, writes)
    }

    private class FakeScheduler {
        private data class Task(val at: Long, val action: () -> Unit, var cancelled: Boolean = false)
        private val tasks = mutableListOf<Task>()
        private var now = 0L

        fun schedule(delay: Long, action: () -> Unit): SaveCancellation {
            val task = Task(now + delay, action)
            tasks += task
            return SaveCancellation { task.cancelled = true }
        }

        fun advanceBy(milliseconds: Long) {
            now += milliseconds
            tasks.filter { !it.cancelled && it.at <= now }.sortedBy { it.at }.toList().forEach {
                it.cancelled = true
                it.action()
            }
        }
    }
}
