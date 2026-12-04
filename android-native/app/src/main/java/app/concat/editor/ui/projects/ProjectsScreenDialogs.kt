// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.concat.editor.R
import app.concat.editor.api.ProjectInfo
import app.concat.editor.ui.components.ChoiceChip
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
internal data class ProjectsScreenDialogContext(
    val creating: String?,
    val templates: Boolean,
    val renaming: ProjectInfo?,
    val deleting: ProjectInfo?,
    val message: String?,
    val model: ProjectsViewModel,
    val actions: ProjectsScreenDialogActions,
)

internal data class ProjectsScreenDialogActions(
    val onCreateDismiss: () -> Unit,
    val onTemplateDismiss: () -> Unit,
    val onRenameDismiss: () -> Unit,
    val onDeleteDismiss: () -> Unit,
    val onOpen: (String, String?) -> Unit,
)

@Composable
internal fun ProjectsScreenDialogs(context: ProjectsScreenDialogContext) {
    val (creating, templates, renaming, deleting, message, model, actions) = context
    creating?.let { tool ->
        NewProjectDialog(
            onDismiss = actions.onCreateDismiss,
            onCreate = { name, aspect ->
                actions.onCreateDismiss()
                model.create(name, aspect) { path -> actions.onOpen(path, tool.ifEmpty { null }) }
            },
        )
    }
    renaming?.let { project ->
        NameDialog(ProjectNameDialogContext(
            title = stringResource(R.string.phoneProjects_renameProject),
            current = project.name,
            action = stringResource(R.string.phoneCommon_rename),
            onDismiss = actions.onRenameDismiss,
            onDone = { model.rename(project, it); actions.onRenameDismiss() },
        ))
    }
    deleting?.let { project ->
        AlertDialog(
            onDismissRequest = actions.onDeleteDismiss,
            containerColor = ConcatColors.launchRaised,
            title = { Text(stringResource(R.string.phoneProjects_deleteTitle, project.name), style = ConcatType.title) },
            text = { Text(stringResource(R.string.phoneProjects_deleteBody), style = ConcatType.body, color = ConcatColors.fgMuted) },
            confirmButton = {
                TextButton(onClick = {
                    model.delete(project)
                    actions.onDeleteDismiss()
                }) { Text(stringResource(R.string.common_delete), color = ConcatColors.danger) }
            },
            dismissButton = { TextButton(onClick = actions.onDeleteDismiss) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    if (templates) {
        TemplatesSheet(onDismiss = actions.onTemplateDismiss, onOpen = { path ->
            actions.onTemplateDismiss()
            model.reload()
            actions.onOpen(path, null)
        })
    }
    message?.let {
        AlertDialog(
            onDismissRequest = model::dismissMessage,
            containerColor = ConcatColors.launchRaised,
            confirmButton = { TextButton(onClick = model::dismissMessage) { Text(stringResource(R.string.phoneCommon_ok)) } },
            text = { Text(it) },
        )
    }
}


@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onCreate: (String, Aspect) -> Unit) {
    // A name of its own by default: a second "Untitled" would be refused as a folder that exists.
    val initial = stringResource(R.string.phoneProjects_defaultName, SimpleDateFormat("MMM d HH.mm", Locale.getDefault()).format(Date()))
    val untitled = stringResource(R.string.phoneProjects_untitled)
    var name by remember { mutableStateOf(initial) }
    var aspect by remember { mutableStateOf(Aspect.Portrait) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ConcatColors.launchRaised,
        title = { Text(stringResource(R.string.start_newProject), style = ConcatType.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text(stringResource(R.string.common_name)) })
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    for (option in Aspect.entries) {
                        ChoiceChip(option.label, selected = aspect == option, onClick = { aspect = option })
                    }
                }
                Text("30 fps", style = ConcatType.caption, color = ConcatColors.fgDim)
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name.ifBlank { untitled }, aspect) }) { Text(stringResource(R.string.start_create)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun NameDialog(context: ProjectNameDialogContext) {
    var name by remember { mutableStateOf(context.current) }
    AlertDialog(
        onDismissRequest = context.onDismiss,
        containerColor = ConcatColors.launchRaised,
        title = { Text(context.title, style = ConcatType.title) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { context.onDone(name) }, enabled = name.isNotBlank()) { Text(context.action) } },
        dismissButton = { TextButton(onClick = context.onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

private data class ProjectNameDialogContext(
    val title: String,
    val current: String,
    val action: String,
    val onDismiss: () -> Unit,
    val onDone: (String) -> Unit,
)
