// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.projects

import app.concat.editor.api.ProjectInfo
import java.io.File

/** Combines filesystem discovery with recent history while keeping recent-open times intact. */
internal fun mergeDiscoveredProjects(
    recent: List<ProjectInfo>,
    discovered: List<ProjectInfo>,
    isRecentAvailable: (String) -> Boolean = { File(it).isDirectory },
): List<ProjectInfo> {
    val freshByPath = discovered.associateBy { canonicalPath(it.path) }.toMutableMap()
    return buildList {
        recent.forEach { old ->
            if (isRecentAvailable(old.path)) {
                val fresh = freshByPath.remove(canonicalPath(old.path))
                add(fresh?.copy(openedAt = old.openedAt) ?: old)
            }
        }
        discovered.forEach { fresh ->
            if (freshByPath.remove(canonicalPath(fresh.path)) != null) add(fresh)
        }
    }
}

private fun canonicalPath(path: String): String = try {
    File(path).canonicalPath
} catch (_: Exception) {
    File(path).absolutePath
}
