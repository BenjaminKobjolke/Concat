// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.projects

import app.concat.editor.api.ProjectInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectDiscoveryTest {
    @Test
    fun discoveredProjectsMergeWithRecentsKeepingRecentOrderAndTimes() {
        val recent = listOf(project("/library/a", "old a", 42), project("/elsewhere/b", "recent b", 84))
        val discovered = listOf(project("/library/a/.", "fresh a", 0), project("/library/c", "new c", 0))

        val result = mergeDiscoveredProjects(recent, discovered) { true }

        assertEquals(listOf("fresh a", "recent b", "new c"), result.map { it.name })
        assertEquals(listOf(42L, 84L, 0L), result.map { it.openedAt })
    }

    @Test
    fun emptyDiscoveryKeepsExistingRecents() {
        val recent = listOf(project("/library/gone", "gone", 1), project("/elsewhere/kept", "kept", 2))

        assertEquals(listOf("kept"), mergeDiscoveredProjects(recent, emptyList()) { it.endsWith("kept") }.map { it.name })
    }

    @Test
    fun discoveredOrderIsKeptAfterRecentProjects() {
        val result = mergeDiscoveredProjects(
            recent = listOf(project("/other/recent", "recent", 7)),
            discovered = listOf(project("/library/newer", "newer", 0), project("/library/older", "older", 0)),
        ) { true }

        assertEquals(listOf("recent", "newer", "older"), result.map { it.name })
    }

    private fun project(path: String, name: String, openedAt: Long) =
        ProjectInfo(path, name, 1080, 1920, 30, 1, openedAt)
}
