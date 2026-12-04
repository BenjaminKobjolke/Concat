// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import app.concat.editor.api.ProjectView

internal fun EditorUi.withEditReply(view: ProjectView): EditorUi = copy(
    view = view,
    selected = selected?.takeIf { view.clip(it) != null },
    position = position.coerceAtMost(view.duration),
)
