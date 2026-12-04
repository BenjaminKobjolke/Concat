// SPDX-License-Identifier: AGPL-3.0-or-later

package app.concat.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import app.concat.editor.R
import app.concat.editor.api.Clip
import app.concat.editor.api.ClipKind
import app.concat.editor.api.ProjectView
import app.concat.editor.ui.components.AccentButton
import app.concat.editor.ui.components.ConcatIcon
import app.concat.editor.ui.components.IconAction
import app.concat.editor.ui.icons.ConcatIcons
import app.concat.editor.ui.shortTimecode
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Dimens
import app.concat.editor.ui.theme.Motion
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import app.concat.editor.ui.components.IconAppearance
import app.concat.editor.ui.components.IconActionOptions
import app.concat.editor.ui.components.AccentButtonOptions
internal enum class Menu { Root, Audio, Text }

/** A tool's options, open above the toolbar. */
internal enum class Panel { Speed, Volume, Opacity, Fade, Crop, Mask, Animation, TextNew, TextEdit, Effects, Filters, Transitions, Aspect, Background, Captions, Speech, Voiceover, Stickers, Cover }

/** The panels that belong to the selected clip, closed when it is let go. */
internal val CLIP_PANELS = setOf(Panel.Speed, Panel.Volume, Panel.Opacity, Panel.Fade, Panel.Crop, Panel.Mask, Panel.Animation, Panel.TextEdit, Panel.Effects, Panel.Filters)

/** One tool of the bottom toolbar. */
internal class Tool(val icon: ImageVector, val label: String, val enabled: Boolean = true, val active: Boolean = false, val onClick: () -> Unit)

/**
 * The editor: a top bar, the preview (at most about 42% of
 * the height: the timeline is the product), the transport, the timeline,
 * and a scrollable toolbar whose tools open their options in a panel
 * above it. [startTool] opens a panel at once ("captions", "speech").
 */
internal fun resolutionLabel(view: ProjectView): String = when (minOf(view.width, view.height)) {
    in 2000..Int.MAX_VALUE -> "4K"
    in 1300..1999 -> "2K"
    in 1000..1299 -> "1080P"
    in 700..999 -> "720P"
    else -> "${minOf(view.width, view.height)}P"
}

@Composable
internal fun TopBar(context: TopBarContext) {
    Row(
        Modifier.fillMaxWidth().height(Dimens.topBar).padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(ConcatIcons.Close, stringResource(R.string.phoneEditor_saveAndClose), context.actions.onClose)
        Box(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = stringResource(R.string.phoneCommon_rename), onClick = context.actions.onRename), contentAlignment = Alignment.Center) {
            Text(context.content.name, style = ConcatType.heading, color = ConcatColors.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = Spacing.sm))
        }
        if (context.content.resolution.isNotEmpty()) {
            Box(
                Modifier.height(28.dp).clip(RoundedCornerShape(Radii.sm)).border(1.dp, ConcatColors.lineStrong, RoundedCornerShape(Radii.sm))
                    .clickable(onClickLabel = stringResource(R.string.phoneEditor_exportSettings), onClick = context.actions.onExport).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(context.content.resolution, style = ConcatType.badge.copy(fontSize = 11.sp), color = ConcatColors.fg)
                    ConcatIcon(ConcatIcons.ChevronDown, appearance = IconAppearance(tint = ConcatColors.fgMuted, size = 14.dp))
                }
            }
        }
        Spacer(Modifier.width(Spacing.sm))
        AccentButton(stringResource(R.string.common_export), context.actions.onExport, options = AccentButtonOptions(enabled = context.content.canExport, height = 32.dp, modifier = Modifier.padding(end = Spacing.xs)))
    }
}

internal data class TopBarContent(val name: String, val resolution: String, val canExport: Boolean)
internal data class TopBarActions(val onClose: () -> Unit, val onRename: () -> Unit, val onExport: () -> Unit)
internal data class TopBarContext(val content: TopBarContent, val actions: TopBarActions)

@Composable
internal fun Transport(context: EditorTransportContext, keyframe: Boolean?) {
    val ui = context.ui
    val duration = context.view?.duration ?: 0.0
    val canUndo = context.view?.canUndo == true
    val canRedo = context.view?.canRedo == true
    val fullscreen = context.fullscreen
    val model = context.model
    Row(
        Modifier.fillMaxWidth().height(Dimens.transport).padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = ConcatColors.fg)) { append(shortTimecode(ui.position)) }
                withStyle(SpanStyle(color = ConcatColors.fgDim)) { append(" / " + shortTimecode(duration)) }
            },
            style = ConcatType.timecode,
            modifier = Modifier.weight(1f),
        )
        IconAction(if (ui.playing) ConcatIcons.Pause else ConcatIcons.Play, stringResource(if (ui.playing) R.string.previewPane_pause else R.string.previewPane_play), model::togglePlay, options = IconActionOptions(enabled = duration > 0, size = 24.dp, box = 44.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (keyframe != null) {
                IconAction(if (keyframe) ConcatIcons.KeyframeFilled else ConcatIcons.Keyframe, stringResource(R.string.phoneEditor_keyframe), model::toggleKeyframe, options = IconActionOptions(tint = if (keyframe) ConcatColors.accent else ConcatColors.fg, size = 18.dp, box = 36.dp))
            }
            IconAction(ConcatIcons.Undo, stringResource(R.string.studio_undo), model::undo, options = IconActionOptions(enabled = canUndo, size = 20.dp, box = 36.dp))
            IconAction(ConcatIcons.Redo, stringResource(R.string.studio_redo), model::redo, options = IconActionOptions(enabled = canRedo, size = 20.dp, box = 36.dp))
            IconAction(ConcatIcons.Maximize, stringResource(if (fullscreen) R.string.phoneEditor_leaveFullScreen else R.string.phoneEditor_fullScreen), context.onFullscreen, options = IconActionOptions(size = 18.dp, box = 36.dp, tint = if (fullscreen) ConcatColors.accent else ConcatColors.fg))
        }
    }
}

internal class ToolActions(
    val openPanel: (Panel) -> Unit,
    val setMenu: (Menu) -> Unit,
    val deselect: () -> Unit,
    val addMedia: () -> Unit,
    val addOverlay: () -> Unit,
    val addAudio: () -> Unit,
    /** A file picked to stand in for the selected clip's: a sound file when true. */
    val replace: (Boolean) -> Unit,
    /** The clip a reverse is being written for, and how far it is. */
    val reversing: Pair<String, Float>?,
    val selectMain: () -> Unit,
    val split: () -> Unit,
    val catalogue: (Shelf, Boolean) -> Unit,
    val model: EditorViewModel,
    /** The current project view, used to identify template slot clips. */
    val view: ProjectView? = null,
)

@Composable
internal fun toolsFor(selected: Clip?, menu: Menu, mainTrackId: String?, panel: Panel?, actions: ToolActions): List<Tool> {
    if (selected == null) return menuTools(menu, panel, actions)
    return selectedTools(selected, mainTrackId, panel, actions)
}

@Composable
private fun menuTools(menu: Menu, panel: Panel?, actions: ToolActions): List<Tool> = when (menu) {
    Menu.Root -> rootTools(panel, actions)
    Menu.Audio -> audioTools(panel, actions)
    Menu.Text -> textTools(panel, actions)
}

@Composable
private fun rootTools(panel: Panel?, actions: ToolActions): List<Tool> {
    val open: (Panel) -> () -> Unit = { which -> { actions.openPanel(which) } }
    return listOf(
        Tool(ConcatIcons.Razor, stringResource(R.string.titleBar_edit), onClick = actions.selectMain),
        Tool(ConcatIcons.Music, stringResource(R.string.common_audio)) { actions.setMenu(Menu.Audio) },
        Tool(ConcatIcons.TextMark, stringResource(R.string.common_text)) { actions.setMenu(Menu.Text) },
        Tool(ConcatIcons.Sticker, stringResource(R.string.mediaPane_stickers), active = panel == Panel.Stickers, onClick = open(Panel.Stickers)),
        Tool(ConcatIcons.Image, stringResource(R.string.phoneEditor_overlay), onClick = actions.addOverlay),
        Tool(ConcatIcons.Sparkle, stringResource(R.string.common_effects), active = panel == Panel.Effects) {
            actions.selectMain()
            actions.openPanel(Panel.Effects)
        },
        Tool(ConcatIcons.Filter, stringResource(R.string.mediaPane_filters), active = panel == Panel.Filters) {
            actions.selectMain()
            actions.openPanel(Panel.Filters)
        },
        Tool(ConcatIcons.Rows, stringResource(R.string.captions_captions), active = panel == Panel.Captions, onClick = open(Panel.Captions)),
        Tool(ConcatIcons.Transition, stringResource(R.string.mediaPane_transitions), active = panel == Panel.Transitions, onClick = open(Panel.Transitions)),
        Tool(ConcatIcons.Fit, stringResource(R.string.phoneEditor_aspect), active = panel == Panel.Aspect, onClick = open(Panel.Aspect)),
        Tool(ConcatIcons.Slot, stringResource(R.string.clipInspector_background), active = panel == Panel.Background, onClick = open(Panel.Background)),
        Tool(ConcatIcons.Sliders, stringResource(R.string.common_adjust)) { actions.selectMain(); actions.catalogue(Shelf.Effects, true) },
        Tool(ConcatIcons.Import, stringResource(R.string.common_media), onClick = actions.addMedia),
    )
}

@Composable
private fun audioTools(panel: Panel?, actions: ToolActions): List<Tool> {
    val open: (Panel) -> () -> Unit = { which -> { actions.openPanel(which) } }
    return listOf(
        Tool(ConcatIcons.ChevronLeft, "") { actions.setMenu(Menu.Root) },
        Tool(ConcatIcons.Import, stringResource(R.string.sounds_sounds), onClick = actions.addAudio),
        Tool(ConcatIcons.Mic, stringResource(R.string.voiceover_title), active = panel == Panel.Voiceover, onClick = open(Panel.Voiceover)),
        Tool(ConcatIcons.Waveform, stringResource(R.string.speech_textToSpeech), active = panel == Panel.Speech, onClick = open(Panel.Speech)),
        Tool(ConcatIcons.Rows, stringResource(R.string.captions_captions), active = panel == Panel.Captions, onClick = open(Panel.Captions)),
    )
}

@Composable
private fun textTools(panel: Panel?, actions: ToolActions): List<Tool> {
    val open: (Panel) -> () -> Unit = { which -> { actions.openPanel(which) } }
    return listOf(
        Tool(ConcatIcons.ChevronLeft, "") { actions.setMenu(Menu.Root) },
        Tool(ConcatIcons.Plus, stringResource(R.string.phonePanels_addText), active = panel == Panel.TextNew, onClick = open(Panel.TextNew)),
        Tool(ConcatIcons.Rows, stringResource(R.string.mediaPane_autoCaptions), active = panel == Panel.Captions, onClick = open(Panel.Captions)),
        Tool(ConcatIcons.Waveform, stringResource(R.string.speech_textToSpeech), active = panel == Panel.Speech, onClick = open(Panel.Speech)),
    )
}

@Composable
private fun selectedTools(selected: Clip, mainTrackId: String?, panel: Panel?, actions: ToolActions): List<Tool> {
    val open = actions::openPanel
    if (selected.kind == ClipKind.Transition) return transitionTools(panel, actions)
    val selection = ToolSelection(selected, Menu.Root, mainTrackId, panel)
    return buildList {
        add(Tool(ConcatIcons.ChevronLeft, "", onClick = actions.deselect))
        addAll(baseClipTools(selection, actions, open))
        addAll(visualClipTools(selection, actions, open))
        addAll(mediaClipTools(selected, actions))
        addAll(supplementalClipTools(selection, open))
    }
}

@Composable
private fun transitionTools(panel: Panel?, actions: ToolActions): List<Tool> {
    val open: (Panel) -> () -> Unit = { which -> { actions.openPanel(which) } }
    val model = actions.model
    return listOf(
        Tool(ConcatIcons.ChevronLeft, "", onClick = actions.deselect),
        Tool(ConcatIcons.Transition, stringResource(R.string.phoneEditor_change), active = panel == Panel.Transitions, onClick = open(Panel.Transitions)),
        Tool(ConcatIcons.Sliders, stringResource(R.string.common_adjust)) { actions.catalogue(Shelf.Transitions, true) },
        Tool(ConcatIcons.Copy, stringResource(R.string.studio_duplicate), onClick = model::duplicate),
        Tool(ConcatIcons.Trash, stringResource(R.string.common_delete), onClick = model::delete),
    )
}

@Composable
private fun baseClipTools(selection: ToolSelection, actions: ToolActions, open: (Panel) -> Unit): List<Tool> = buildList {
    val selected = requireNotNull(selection.selected)
    val panel = selection.panel
    val model = actions.model
    if (selected.kind == ClipKind.Text) add(Tool(ConcatIcons.TextMark, stringResource(R.string.titleBar_edit), active = panel == Panel.TextEdit, onClick = { open(Panel.TextEdit) }))
    add(Tool(ConcatIcons.Split, stringResource(R.string.phoneEditor_split), onClick = actions.split))
    if (selected.kind != ClipKind.Text) add(Tool(ConcatIcons.SpeedConstant, stringResource(R.string.common_speed), active = panel == Panel.Speed, onClick = { open(Panel.Speed) }))
    if (selected.kind.hasSound) {
        add(Tool(ConcatIcons.Volume, stringResource(R.string.phoneCommon_volume), active = panel == Panel.Volume, onClick = { open(Panel.Volume) }))
        add(Tool(ConcatIcons.Curves, stringResource(R.string.motion_fade), active = panel == Panel.Fade, onClick = { open(Panel.Fade) }))
    }
    add(Tool(ConcatIcons.Trash, stringResource(R.string.common_delete), onClick = model::delete))
    add(Tool(ConcatIcons.Copy, stringResource(R.string.studio_duplicate), onClick = model::duplicate))
    add(Tool(ConcatIcons.Sparkle, stringResource(R.string.common_effects), active = panel == Panel.Effects, onClick = { open(Panel.Effects) }))
    if (selected.kind != ClipKind.Audio) add(Tool(ConcatIcons.Filter, stringResource(R.string.mediaPane_filters), active = panel == Panel.Filters, onClick = { open(Panel.Filters) }))
    add(Tool(ConcatIcons.Sliders, stringResource(R.string.common_adjust)) { actions.catalogue(Shelf.Effects, true) })
    if (selected.kind != ClipKind.Audio) add(Tool(ConcatIcons.Eye, stringResource(R.string.common_opacity), active = panel == Panel.Opacity, onClick = { open(Panel.Opacity) }))
}

@Composable
private fun visualClipTools(selection: ToolSelection, actions: ToolActions, open: (Panel) -> Unit): List<Tool> = buildList {
    val selected = requireNotNull(selection.selected)
    val mainTrackId = selection.mainTrackId
    val panel = selection.panel
    val model = actions.model
    val picture = selected.kind == ClipKind.Video || selected.kind == ClipKind.Image
    if (picture) add(Tool(ConcatIcons.FlipH, stringResource(R.string.motion_flip), active = selected.flipH, onClick = model::flip))
    if (selected.placeable) add(Tool(ConcatIcons.Wand, stringResource(R.string.phoneClipLook_animation), active = panel == Panel.Animation, onClick = { open(Panel.Animation) }))
    if (picture) add(Tool(ConcatIcons.Frame, stringResource(R.string.clipInspector_crop), active = panel == Panel.Crop, onClick = { open(Panel.Crop) }))
    if (picture) add(Tool(ConcatIcons.MaskCircle, stringResource(R.string.mask_title), active = panel == Panel.Mask, onClick = { open(Panel.Mask) }))
    if (picture) add(Tool(ConcatIcons.Pause, stringResource(R.string.timelinePane_freeze), onClick = model::freeze))
}

@Composable
private fun mediaClipTools(selected: Clip, actions: ToolActions): List<Tool> = buildList {
    val picture = selected.kind == ClipKind.Video || selected.kind == ClipKind.Image
    val audio = selected.kind == ClipKind.Audio
    reverseTool(selected, actions)?.let(::add)
    if (picture || audio) {
        add(Tool(ConcatIcons.Import, stringResource(R.string.export_replace)) { actions.replace(audio) })
        add(slotTool(selected, actions))
    }
    if (selected.kind == ClipKind.Video) add(muteTool(selected, actions.model))
    if (selected.placeable) add(resetTransformTool(selected, actions.model))
}

@Composable
private fun reverseTool(selected: Clip, actions: ToolActions): Tool? {
    if (selected.kind != ClipKind.Video && selected.kind != ClipKind.Audio) return null
    val running = actions.reversing
    return if (running?.first == selected.id) {
        Tool(ConcatIcons.Reverse, stringResource(R.string.phoneEditor_reversing, (running.second * 100).toInt()), active = true, onClick = actions.model::cancelReverse)
    } else {
        Tool(ConcatIcons.Reverse, stringResource(R.string.common_reverse), enabled = running == null, onClick = actions.model::reverse)
    }
}

@Composable
private fun slotTool(selected: Clip, actions: ToolActions): Tool {
    val slot = actions.view?.media?.firstOrNull { it.id == selected.mediaId }?.placeholder == true
    return Tool(ConcatIcons.Slot, stringResource(R.string.phoneTemplates_slot), active = slot, onClick = actions.model::toggleSlot)
}

@Composable
private fun muteTool(selected: Clip, model: EditorViewModel) = Tool(
    if (selected.muted) ConcatIcons.VolumeOff else ConcatIcons.Volume,
    stringResource(if (selected.muted) R.string.phoneEditor_unmute else R.string.studio_mute),
    onClick = model::toggleMute,
)

@Composable
private fun resetTransformTool(selected: Clip, model: EditorViewModel): Tool {
    val moved = selected.scale != 1.0 || selected.offsetX != 0.0 || selected.offsetY != 0.0 || selected.rotation != 0.0
    return Tool(ConcatIcons.Reset, stringResource(R.string.phoneCommon_reset), enabled = moved, onClick = model::resetTransform)
}

@Composable
private fun supplementalClipTools(selection: ToolSelection, open: (Panel) -> Unit): List<Tool> = buildList {
    val selected = requireNotNull(selection.selected)
    val mainTrackId = selection.mainTrackId
    val panel = selection.panel
    if (selected.kind.hasSound) add(Tool(ConcatIcons.Rows, stringResource(R.string.captions_captions), active = panel == Panel.Captions, onClick = { open(Panel.Captions) }))
    val picture = selected.kind == ClipKind.Video || selected.kind == ClipKind.Image
    if (picture && selected.trackId == mainTrackId) add(Tool(ConcatIcons.Transition, stringResource(R.string.clipInspector_transition), active = panel == Panel.Transitions, onClick = { open(Panel.Transitions) }))
}
