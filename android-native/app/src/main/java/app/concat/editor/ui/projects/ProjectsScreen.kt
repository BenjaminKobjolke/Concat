// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.projects

import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.concat.editor.api.ProjectInfo
import app.concat.editor.ui.components.ChoiceChip
import app.concat.editor.ui.components.ConcatIcon
import app.concat.editor.ui.components.IconAction
import app.concat.editor.ui.components.IconActionOptions
import app.concat.editor.ui.components.IconAppearance
import app.concat.editor.ui.icons.ConcatIcons
import app.concat.editor.ui.secondsLabel
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home: a big New project card, quick actions, and the projects as a grid
 * of cards with their frames, lengths and dates. A long press on a card
 * renames, duplicates or deletes it.
 */
@Composable
fun ProjectsScreen(
    onOpen: (path: String, tool: String?) -> Unit,
    onSettings: () -> Unit = {},
    model: ProjectsViewModel = viewModel(),
) {
    val ui by model.ui.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var creating by remember { mutableStateOf<String?>(null) }
    var templates by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<ProjectInfo?>(null) }
    var deleting by remember { mutableStateOf<ProjectInfo?>(null) }
    LaunchedEffect(Unit) { model.reload() }
    val shown = ui.projects.filter { query.isBlank() || it.info.name.contains(query.trim(), ignoreCase = true) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().background(ConcatColors.page).safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Concat", style = ConcatType.display, color = ConcatColors.fg, modifier = Modifier.weight(1f))
                    IconAction(ConcatIcons.Settings, stringResource(R.string.common_settings), onSettings)
                }
                if (ui.fake) {
                    Text(stringResource(R.string.phoneProjects_inMemory), style = ConcatType.caption, color = ConcatColors.fgDim)
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { NewProjectCard { creating = "" } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                QuickAction(ConcatIcons.Rows, stringResource(R.string.mediaPane_autoCaptions), Modifier.weight(1f)) { creating = "captions" }
                QuickAction(ConcatIcons.Waveform, stringResource(R.string.speech_textToSpeech), Modifier.weight(1f)) { creating = "speech" }
                QuickAction(ConcatIcons.Slot, stringResource(R.string.mediaPane_templates), Modifier.weight(1f)) { templates = true }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.phoneProjects_projects), style = ConcatType.title, color = ConcatColors.fg)
                if (ui.projects.isNotEmpty()) {
                    Text("  ${ui.projects.size}", style = ConcatType.label, color = ConcatColors.fgDim)
                }
                Spacer(Modifier.weight(1f))
                IconAction(if (searching) ConcatIcons.Close else ConcatIcons.Search, stringResource(if (searching) R.string.phoneProjects_stopSearching else R.string.phoneCommon_search), {
                    searching = !searching
                    if (!searching) query = ""
                }, options = IconActionOptions(size = 20.dp))
            }
        }
        if (searching) {
            item(span = { GridItemSpan(maxLineSpan) }) { SearchField(query) { query = it } }
        }
        if (!ui.loading && shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    if (ui.projects.isEmpty()) stringResource(R.string.phoneProjects_none) else stringResource(R.string.phoneProjects_noMatch, query),
                    style = ConcatType.body,
                    color = ConcatColors.fgMuted,
                    modifier = Modifier.padding(vertical = Spacing.xl),
                )
            }
        }
        items(shown, key = { it.info.path }) { card ->
            ProjectTile(
                card,
                onOpen = { onOpen(card.info.path, null) },
                onRename = { renaming = card.info },
                onDuplicate = { model.duplicate(card.info) },
                onSaveTemplate = { model.saveTemplate(card.info) },
                onDelete = { deleting = card.info },
            )
        }
    }

    creating?.let { tool ->
        NewProjectDialog(
            onDismiss = { creating = null },
            onCreate = { name, aspect ->
                creating = null
                model.create(name, aspect) { path -> onOpen(path, tool.ifEmpty { null }) }
            },
        )
    }
    renaming?.let { project ->
        NameDialog(stringResource(R.string.phoneProjects_renameProject), project.name, stringResource(R.string.phoneCommon_rename), onDismiss = { renaming = null }) {
            model.rename(project, it)
            renaming = null
        }
    }
    deleting?.let { project ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = ConcatColors.launchRaised,
            title = { Text(stringResource(R.string.phoneProjects_deleteTitle, project.name), style = ConcatType.title) },
            text = { Text(stringResource(R.string.phoneProjects_deleteBody), style = ConcatType.body, color = ConcatColors.fgMuted) },
            confirmButton = {
                TextButton(onClick = {
                    model.delete(project)
                    deleting = null
                }) { Text(stringResource(R.string.common_delete), color = ConcatColors.danger) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    if (templates) {
        TemplatesSheet(onDismiss = { templates = false }, onOpen = { path ->
            templates = false
            model.reload()
            onOpen(path, null)
        })
    }
    ui.message?.let { message ->
        AlertDialog(
            onDismissRequest = model::dismissMessage,
            containerColor = ConcatColors.launchRaised,
            confirmButton = { TextButton(onClick = model::dismissMessage) { Text(stringResource(R.string.phoneCommon_ok)) } },
            text = { Text(message) },
        )
    }
}

@Composable
private fun NewProjectCard(onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(Radii.xl))
            .background(ConcatColors.launchRaised)
            .border(1.dp, ConcatColors.line, RoundedCornerShape(Radii.xl))
            .clickable(onClickLabel = stringResource(R.string.start_newProject), onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.padding(horizontal = Spacing.xl), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(ConcatColors.accent), contentAlignment = Alignment.Center) {
                ConcatIcon(ConcatIcons.Plus, IconAppearance(tint = ConcatColors.onAccent, size = 28.dp))
            }
            Spacer(Modifier.width(Spacing.lg))
            Column {
                Text(stringResource(R.string.start_newProject), style = ConcatType.title.copy(fontSize = ConcatType.title.fontSize * 1.15f), color = ConcatColors.fg)
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.phoneProjects_newTagline), style = ConcatType.label, color = ConcatColors.fgMuted)
            }
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, modifier: Modifier, note: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier.height(88.dp).clip(RoundedCornerShape(Radii.lg)).background(ConcatColors.launchPanel)
            .clickable(enabled = enabled, onClick = onClick).padding(Spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(ConcatColors.raised), contentAlignment = Alignment.Center) {
                ConcatIcon(icon, IconAppearance(tint = if (enabled) ConcatColors.accent else ConcatColors.fgDim, size = 18.dp))
            }
            Spacer(Modifier.weight(1f))
            if (note != null) {
                Text(note, style = ConcatType.badge, color = ConcatColors.fgDim,
                    modifier = Modifier.clip(RoundedCornerShape(Radii.xs)).background(ConcatColors.raised).padding(horizontal = 5.dp, vertical = 2.dp))
            }
        }
        Text(label, style = ConcatType.label, color = if (enabled) ConcatColors.fg else ConcatColors.fgDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        textStyle = ConcatType.body.copy(color = ConcatColors.fg),
        cursorBrush = SolidColor(ConcatColors.accent),
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(Radii.md)).background(ConcatColors.launchField).padding(horizontal = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ConcatIcon(ConcatIcons.Search, IconAppearance(tint = ConcatColors.fgDim, size = 18.dp))
                Spacer(Modifier.width(Spacing.sm))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.start_searchProjects), style = ConcatType.body, color = ConcatColors.fgDim)
                    field()
                }
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectTile(card: ProjectCard, onOpen: () -> Unit, onRename: () -> Unit, onDuplicate: () -> Unit, onSaveTemplate: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val project = card.info
    Column(
        Modifier.clip(RoundedCornerShape(Radii.lg)).combinedClickable(
            onClick = onOpen,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                menu = true
            },
            onLongClickLabel = stringResource(R.string.trackHeader_more),
        ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.92f).clip(RoundedCornerShape(Radii.lg)).background(ConcatColors.launchPanel)) {
            if (card.thumbnail != null) {
                Image(card.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    Modifier.fillMaxSize().background(ConcatColors.launchRaised),
                    contentAlignment = Alignment.Center,
                ) { ConcatIcon(ConcatIcons.Film, IconAppearance(tint = Color.White.copy(alpha = 0.5f), size = 28.dp)) }
            }
            card.duration?.let {
                Text(
                    secondsLabel(it),
                    style = ConcatType.badge.copy(fontFeatureSettings = "tnum"),
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Spacing.sm)
                        .clip(RoundedCornerShape(Radii.xs)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            Text(
                "${project.width}x${project.height}",
                style = ConcatType.badge,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.TopStart).padding(Spacing.sm)
                    .clip(RoundedCornerShape(Radii.xs)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 2.dp),
            )
            Box(Modifier.align(Alignment.TopEnd)) {
                IconAction(ConcatIcons.More, stringResource(R.string.trackHeader_more), { menu = true }, options = IconActionOptions(tint = Color.White, size = 18.dp, box = 36.dp))
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = ConcatColors.launchRaised) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.phoneCommon_rename)) }, leadingIcon = { ConcatIcon(ConcatIcons.TextMark, IconAppearance(size = 18.dp)) }, onClick = {
                        menu = false
                        onRename()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.studio_duplicate)) }, leadingIcon = { ConcatIcon(ConcatIcons.Copy, IconAppearance(size = 18.dp)) }, onClick = {
                        menu = false
                        onDuplicate()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.phoneTemplates_saveAs)) }, leadingIcon = { ConcatIcon(ConcatIcons.Slot, IconAppearance(size = 18.dp)) }, onClick = {
                        menu = false
                        onSaveTemplate()
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.common_delete), color = ConcatColors.danger) }, leadingIcon = { ConcatIcon(ConcatIcons.Trash, IconAppearance(tint = ConcatColors.danger, size = 18.dp)) }, onClick = {
                        menu = false
                        onDelete()
                    })
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(project.name, style = ConcatType.label.copy(fontSize = ConcatType.body.fontSize), color = ConcatColors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp))
        Text(openedLabel(project.openedAt), style = ConcatType.caption, color = ConcatColors.fgDim, modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp))
    }
}

/** When it was last opened: recents give milliseconds (the in-memory engine) or seconds (the engine). */
private fun openedLabel(openedAt: Long): String {
    if (openedAt <= 0) return ""
    val ms = if (openedAt < 100_000_000_000L) openedAt * 1000 else openedAt
    return DateUtils.getRelativeTimeSpanString(ms, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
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
private fun NameDialog(title: String, current: String, action: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ConcatColors.launchRaised,
        title = { Text(title, style = ConcatType.title) },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(name) }, enabled = name.isNotBlank()) { Text(action) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
