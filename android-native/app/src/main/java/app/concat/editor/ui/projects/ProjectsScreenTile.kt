// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.projects

import android.text.format.DateUtils
import android.text.format.Formatter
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.concat.editor.R
import app.concat.editor.api.ProjectInfo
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
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ProjectsScreenProjectTile(card: ProjectCard, actions: ProjectsScreenTileActions) {
    var menu by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val project = card.info
    Column(
        Modifier.clip(RoundedCornerShape(Radii.lg)).combinedClickable(
            onClick = actions.onOpen,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                menu = true
            },
            onLongClickLabel = stringResource(R.string.trackHeader_more),
        ),
    ) {
        ProjectTileThumbnail(
            ProjectTileThumbnailContext(
                card, menu,
                onOpenMenu = { menu = true },
                onCloseMenu = { menu = false },
                actions = actions,
            ),
        )
        Spacer(Modifier.height(6.dp))
        Text(project.name, style = ConcatType.label.copy(fontSize = ConcatType.body.fontSize), color = ConcatColors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp))
        Text(openedLabel(project.openedAt), style = ConcatType.caption, color = ConcatColors.fgDim, modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp))
    }
}

internal data class ProjectsScreenTileActions(
    val onOpen: () -> Unit,
    val onRename: () -> Unit,
    val onDuplicate: () -> Unit,
    val onSaveTemplate: () -> Unit,
    val onDelete: () -> Unit,
)

private data class ProjectTileThumbnailContext(
    val card: ProjectCard,
    val menu: Boolean,
    val onOpenMenu: () -> Unit,
    val onCloseMenu: () -> Unit,
    val actions: ProjectsScreenTileActions,
)

@Composable
private fun ProjectTileThumbnail(context: ProjectTileThumbnailContext) {
    val (card, menu, onOpenMenu, onCloseMenu, actions) = context
    val size = Formatter.formatShortFileSize(LocalContext.current, card.bytes)
    Box(Modifier.fillMaxWidth().aspectRatio(0.92f).clip(RoundedCornerShape(Radii.lg)).background(ConcatColors.launchPanel)) {
        if (card.thumbnail != null) {
            Image(card.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(ConcatColors.launchRaised), contentAlignment = Alignment.Center) {
                ConcatIcon(ConcatIcons.Film, IconAppearance(tint = Color.White.copy(alpha = 0.5f), size = 28.dp))
            }
        }
        card.duration?.let {
            Text(
                secondsLabel(it), style = ConcatType.badge.copy(fontFeatureSettings = "tnum"), color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).badgePill(alpha = 0.6f),
            )
        }
        Text(
            size, style = ConcatType.badge, color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.align(Alignment.TopStart).badgePill(alpha = 0.45f),
        )
        ProjectTileMenu(menu, onOpenMenu, onCloseMenu, actions)
    }
}

// No spacing token is 5.dp; kept so the thumbnail badges do not shift.
private val BadgeHorizontalPadding = 5.dp

/** Dark pill behind a thumbnail badge, inset from the thumbnail edge. */
private fun Modifier.badgePill(alpha: Float): Modifier =
    padding(Spacing.sm).clip(RoundedCornerShape(Radii.xs)).background(Color.Black.copy(alpha = alpha))
        .padding(horizontal = BadgeHorizontalPadding, vertical = Spacing.xxs)

@Composable
private fun BoxScope.ProjectTileMenu(menu: Boolean, onOpen: () -> Unit, onClose: () -> Unit, actions: ProjectsScreenTileActions) {
    Box(Modifier.align(Alignment.TopEnd)) {
        IconAction(ConcatIcons.More, stringResource(R.string.trackHeader_more), onOpen, options = IconActionOptions(tint = Color.White, size = 18.dp, box = 36.dp))
        DropdownMenu(expanded = menu, onDismissRequest = onClose, containerColor = ConcatColors.launchRaised) {
            ProjectMenuItem(R.string.phoneCommon_rename, ConcatIcons.TextMark, onClose, actions.onRename)
            ProjectMenuItem(R.string.studio_duplicate, ConcatIcons.Copy, onClose, actions.onDuplicate)
            ProjectMenuItem(R.string.phoneTemplates_saveAs, ConcatIcons.Slot, onClose, actions.onSaveTemplate)
            DropdownMenuItem(
                text = { Text(stringResource(R.string.common_delete), color = ConcatColors.danger) },
                leadingIcon = { ConcatIcon(ConcatIcons.Trash, IconAppearance(tint = ConcatColors.danger, size = 18.dp)) },
                onClick = { onClose(); actions.onDelete() },
            )
        }
    }
}

@Composable
private fun ProjectMenuItem(label: Int, icon: ImageVector, onClose: () -> Unit, onAction: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { ConcatIcon(icon, IconAppearance(size = 18.dp)) },
        onClick = { onClose(); onAction() },
    )
}

/** When it was last opened: recents give milliseconds (the in-memory engine) or seconds (the engine). */
private fun openedLabel(openedAt: Long): String {
    if (openedAt <= 0) return ""
    val ms = if (openedAt < 100_000_000_000L) openedAt * 1000 else openedAt
    return DateUtils.getRelativeTimeSpanString(ms, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
}

