// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.projects

import app.concat.editor.R
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material3.CircularProgressIndicator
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

/** Two project cards beside each other on a phone held upright, more as the window is wider. */
@Composable
private fun tileColumns() = (LocalConfiguration.current.screenWidthDp / 200).coerceAtLeast(2)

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

    ProjectsGrid(
        ProjectsGridContext(
            ui, shown, query, searching,
            ProjectsGridActions(
                settings = onSettings,
                create = ProjectCreateActions({ creating = "" }, { creating = "captions" }, { creating = "speech" }, { templates = true }),
                search = ProjectSearchActions({ searching = !searching; if (!searching) query = "" }, { query = it }, model::reload),
                cards = ProjectCardActions(onOpen, { renaming = it }, model::duplicate, model::saveTemplate, { deleting = it }),
            ),
        ),
    )

    ProjectsScreenDialogs(
        ProjectsScreenDialogContext(
            creating, templates, renaming, deleting, ui.message, model,
            ProjectsScreenDialogActions(
                onCreateDismiss = { creating = null },
                onTemplateDismiss = { templates = false },
                onRenameDismiss = { renaming = null },
                onDeleteDismiss = { deleting = null },
                onOpen = onOpen,
            ),
        ),
    )
}

private data class ProjectsGridContext(
    val ui: ProjectsUi,
    val shown: List<ProjectCard>,
    val query: String,
    val searching: Boolean,
    val actions: ProjectsGridActions,
)

private data class ProjectsGridActions(
    val settings: () -> Unit,
    val create: ProjectCreateActions,
    val search: ProjectSearchActions,
    val cards: ProjectCardActions,
)

private data class ProjectCreateActions(
    val newProject: () -> Unit,
    val captions: () -> Unit,
    val speech: () -> Unit,
    val templates: () -> Unit,
)

private data class ProjectSearchActions(val toggle: () -> Unit, val query: (String) -> Unit, val refresh: () -> Unit)

private data class ProjectCardActions(
    val open: (String, String?) -> Unit,
    val rename: (ProjectInfo) -> Unit,
    val duplicate: (ProjectInfo) -> Unit,
    val saveTemplate: (ProjectInfo) -> Unit,
    val delete: (ProjectInfo) -> Unit,
)

@Composable
private fun ProjectsGrid(context: ProjectsGridContext) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(tileColumns()),
        modifier = Modifier.fillMaxSize().background(ConcatColors.page).safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { ProjectsHeader(context.ui, context.actions.settings) }
        item(span = { GridItemSpan(maxLineSpan) }) { NewProjectCard(context.actions.create.newProject) }
        item(span = { GridItemSpan(maxLineSpan) }) { ProjectsQuickActions(context) }
        item(span = { GridItemSpan(maxLineSpan) }) { ProjectsSectionHeading(context) }
        if (context.ui.savedFolderUnavailable) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.phoneProjects_folderUnavailable),
                    style = ConcatType.body,
                    color = ConcatColors.fgMuted,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = context.actions.settings).padding(vertical = Spacing.sm),
                )
            }
        }
        if (context.searching) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchField(context.query, context.actions.search.query, stringResource(R.string.start_searchProjects))
            }
        }
        if (!context.ui.loading && context.shown.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (context.ui.message == null) ProjectsEmpty(context.ui, context.query)
                else Text(context.ui.message, style = ConcatType.body, color = ConcatColors.fgMuted, modifier = Modifier.padding(vertical = Spacing.xl))
            }
        }
        items(context.shown, key = { it.info.path }) { card ->
            ProjectsScreenProjectTile(card, ProjectsScreenTileActions(
                onOpen = { context.actions.cards.open(card.info.path, null) },
                onRename = { context.actions.cards.rename(card.info) },
                onDuplicate = { context.actions.cards.duplicate(card.info) },
                onSaveTemplate = { context.actions.cards.saveTemplate(card.info) },
                onDelete = { context.actions.cards.delete(card.info) },
            ))
        }
    }
}

@Composable
private fun ProjectsHeader(ui: ProjectsUi, onSettings: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Concat", style = ConcatType.display, color = ConcatColors.fg, modifier = Modifier.weight(1f))
            IconAction(ConcatIcons.Settings, stringResource(R.string.common_settings), onSettings)
        }
        if (ui.fake) Text(stringResource(R.string.phoneProjects_inMemory), style = ConcatType.caption, color = ConcatColors.fgDim)
    }
}

@Composable
private fun ProjectsQuickActions(context: ProjectsGridContext) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        QuickAction(QuickActionContent(ConcatIcons.Rows, stringResource(R.string.mediaPane_autoCaptions)), Modifier.weight(1f), context.actions.create.captions)
        QuickAction(QuickActionContent(ConcatIcons.Waveform, stringResource(R.string.speech_textToSpeech)), Modifier.weight(1f), context.actions.create.speech)
        QuickAction(QuickActionContent(ConcatIcons.Slot, stringResource(R.string.mediaPane_templates)), Modifier.weight(1f), context.actions.create.templates)
    }
}

@Composable
private fun ProjectsSectionHeading(context: ProjectsGridContext) {
    Row(Modifier.padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.phoneProjects_projects), style = ConcatType.title, color = ConcatColors.fg)
        if (context.ui.projects.isNotEmpty()) {
            Text("  ${context.ui.projects.size}", style = ConcatType.label, color = ConcatColors.fgDim)
        }
        Spacer(Modifier.weight(1f))
        if (context.ui.loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        IconAction(
            ConcatIcons.Rotate,
            stringResource(R.string.phoneProjects_refresh),
            context.actions.search.refresh,
            options = IconActionOptions(size = 20.dp, enabled = !context.ui.loading),
        )
        IconAction(
            if (context.searching) ConcatIcons.Close else ConcatIcons.Search,
            stringResource(if (context.searching) R.string.phoneProjects_stopSearching else R.string.phoneCommon_search),
            context.actions.search.toggle,
            options = IconActionOptions(size = 20.dp),
        )
    }
}

@Composable
private fun ProjectsEmpty(ui: ProjectsUi, query: String) {
    Text(
        if (ui.projects.isEmpty()) stringResource(R.string.phoneProjects_none) else stringResource(R.string.phoneProjects_noMatch, query),
        style = ConcatType.body,
        color = ConcatColors.fgMuted,
        modifier = Modifier.padding(vertical = Spacing.xl),
    )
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
