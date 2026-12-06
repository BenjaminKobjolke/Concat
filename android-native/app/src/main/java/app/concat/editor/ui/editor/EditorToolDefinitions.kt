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
    val slipping: String?,
    val selectMain: () -> Unit,
    val split: () -> Unit,
    val catalogue: (Shelf, Boolean) -> Unit,
    val model: EditorViewModel,
    /** The current project view, used to identify template slot clips. */
    val view: ProjectView? = null,
)

internal data class ToolbarSelection(
    val selected: Clip?,
    val menu: Menu,
    val mainTrackId: String?,
    val panel: Panel?,
    val actions: ToolActions,
)

@Composable
internal fun toolsFor(selection: ToolbarSelection): List<Tool> {
    if (selection.selected == null) return menuTools(selection.menu, selection.panel, selection.actions)
    return selectedTools(selection.selected, selection.mainTrackId, selection.panel, selection.actions)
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
    if (selected.kind == ClipKind.Video || audio) {
        add(Tool(ConcatIcons.Slip, stringResource(R.string.phoneEditor_slip), active = actions.slipping == selected.id, onClick = actions.model::toggleSlip))
    }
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
