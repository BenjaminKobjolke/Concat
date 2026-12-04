// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import androidx.compose.foundation.background
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.concat.editor.api.AppliedEffect
import app.concat.editor.api.Clip
import app.concat.editor.api.ClipKind
import app.concat.editor.api.PackageInfo
import app.concat.editor.api.ProjectView
import app.concat.editor.api.TextSaveRequest
import app.concat.editor.ui.components.ChoiceChip
import app.concat.editor.ui.components.ConcatIcon
import app.concat.editor.ui.components.GhostButton
import app.concat.editor.ui.components.GhostButtonOptions
import app.concat.editor.ui.components.PanelLabel
import app.concat.editor.ui.components.ToolPanel
import app.concat.editor.ui.components.ToolPanelOptions
import app.concat.editor.ui.components.ValueSlider
import app.concat.editor.ui.components.ValueSliderOptions
import app.concat.editor.ui.icons.ConcatIcons
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import org.json.JSONObject

/*
 * The tools' sub-panels: what opens above the toolbar when a tool has
 * options. Sliders apply when the finger lifts (one undo
 * step each), chips at once; the check closes the panel.
 */

private val SPEEDS = listOf(0.25, 0.5, 1.0, 1.5, 2.0, 3.0, 5.0)

/** Speed on a log rail from 0.1x to 10x, with the usual stops as chips. */
@Composable
fun SpeedPanel(clip: Clip, onApply: (Double) -> Unit, onClose: () -> Unit) {
    // The rail is log2 of the speed, so 1x sits in the middle.
    var rail by remember(clip.id) { mutableFloatStateOf(log2(clip.speed).toFloat()) }
    ToolPanel(stringResource(R.string.common_speed), onClose = onClose, options = ToolPanelOptions(onConfirm = onClose)) {
        ValueSlider(
            stringResource(R.string.common_speed),
            rail,
            log2(0.1).toFloat()..log2(10.0).toFloat(),
            ValueSliderOptions(
                { "%.2fx".format(2.0.pow(it.toDouble())) },
                { rail = it },
                onDone = { onApply(roundSpeed(2.0.pow(rail.toDouble()))) },
            ),
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            for (speed in SPEEDS) {
                ChoiceChip(
                    if (speed < 1) "${speed}x" else "${speed.toInt()}${if (speed % 1.0 != 0.0) ".5" else ""}x",
                    selected = abs(clip.speed - speed) < 1e-3,
                    onClick = {
                        rail = log2(speed).toFloat()
                        onApply(speed)
                    },
                )
            }
        }
        PanelLabel(stringResource(R.string.phonePanels_duration, "%.1f".format(clip.duration), "%.2f".format(clip.speed)))
    }
}

private fun log2(value: Double) = ln(value.coerceAtLeast(1e-3)) / ln(2.0)
private fun roundSpeed(value: Double) = (value * 100).toInt() / 100.0

/** The clip's gain, 0 to 200%. */
@Composable
fun VolumePanel(clip: Clip, onApply: (Double) -> Unit, onMute: () -> Unit, onClose: () -> Unit) {
    var value by remember(clip.id) { mutableFloatStateOf(clip.volume.toFloat()) }
    ToolPanel(stringResource(R.string.phoneCommon_volume), onClose = onClose, options = ToolPanelOptions(onConfirm = onClose)) {
        ValueSlider(stringResource(R.string.phoneCommon_volume), value, 0f..2f, ValueSliderOptions({ "${(it * 100).toInt()}%" }, { value = it }, onDone = { onApply(value.toDouble()) }))
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            for (preset in listOf(0.0, 0.5, 1.0, 1.5, 2.0)) {
                ChoiceChip("${(preset * 100).toInt()}%", selected = abs(clip.volume - preset) < 1e-3, onClick = {
                    value = preset.toFloat()
                    onApply(preset)
                })
            }
        }
        if (clip.kind == ClipKind.Video) {
            ChoiceChip(stringResource(if (clip.muted) R.string.phonePanels_mutedTap else R.string.phonePanels_muteClip), selected = clip.muted, onClick = onMute)
        }
    }
}

/** How see-through a picture or title is. */
@Composable
fun OpacityPanel(clip: Clip, onApply: (Double) -> Unit, onClose: () -> Unit) {
    var value by remember(clip.id) { mutableFloatStateOf(clip.opacity.toFloat()) }
    ToolPanel(stringResource(R.string.common_opacity), onClose = onClose, options = ToolPanelOptions(onConfirm = onClose)) {
        ValueSlider(stringResource(R.string.common_opacity), value, 0f..1f, ValueSliderOptions({ "${(it * 100).toInt()}%" }, { value = it }, onDone = { onApply(value.toDouble()) }))
    }
}

/** Sound ramps in and out. */
@Composable
fun FadePanel(clip: Clip, onApply: (Double, Double) -> Unit, onClose: () -> Unit) {
    val most = (clip.duration / 2).coerceIn(0.1, 5.0).toFloat()
    var fadeIn by remember(clip.id) { mutableFloatStateOf(clip.fadeIn.toFloat().coerceAtMost(most)) }
    var fadeOut by remember(clip.id) { mutableFloatStateOf(clip.fadeOut.toFloat().coerceAtMost(most)) }
    ToolPanel(stringResource(R.string.motion_fade), onClose = onClose, options = ToolPanelOptions(onConfirm = onClose)) {
        ValueSlider(stringResource(R.string.clipInspector_fadeIn), fadeIn, 0f..most, ValueSliderOptions({ "%.1fs".format(it) }, { fadeIn = it }, onDone = { onApply(fadeIn.toDouble(), fadeOut.toDouble()) }))
        ValueSlider(stringResource(R.string.clipInspector_fadeOut), fadeOut, 0f..most, ValueSliderOptions({ "%.1fs".format(it) }, { fadeOut = it }, onDone = { onApply(fadeIn.toDouble(), fadeOut.toDouble()) }))
    }
}

/**
 * Effects, filters or transitions as a row of tiles over the clip:
 * "None" first, a tap applies, and the newest of this shelf's links
 * gets its strength slider beneath. "All" opens the full catalogue sheet
 * with search, categories and every knob.
 */
/** The frame's shapes. */
enum class AspectChoice(val label: String, val width: Int, val height: Int) {
    Portrait("9:16", 1080, 1920),
    Landscape("16:9", 1920, 1080),
    Square("1:1", 1080, 1080),
    Feed("4:5", 1080, 1350),
    Classic("3:4", 1080, 1440),
    Cinema("21:9", 2520, 1080),
}

@Composable
fun AspectPanel(view: ProjectView, onPick: (AspectChoice) -> Unit, onClose: () -> Unit) {
    ToolPanel(stringResource(R.string.phonePanels_aspectRatio), onClose = onClose, options = ToolPanelOptions(onConfirm = onClose)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            for (choice in AspectChoice.entries) {
                val picked = view.width * choice.height == view.height * choice.width
                Column(
                    Modifier.clip(RoundedCornerShape(Radii.md)).clickable { onPick(choice) }.padding(Spacing.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val tall = 44.dp
                    val ratio = choice.width.toFloat() / choice.height
                    val w = if (ratio >= 1) tall else tall * ratio
                    val h = if (ratio >= 1) tall / ratio else tall
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(w, h).clip(RoundedCornerShape(4.dp))
                                .border(2.dp, if (picked) ConcatColors.accent else ConcatColors.fgMuted, RoundedCornerShape(4.dp)),
                        )
                    }
                    Text(choice.label, style = ConcatType.caption, color = if (picked) ConcatColors.accent else ConcatColors.fg)
                }
            }
        }
    }
}

private val BACKGROUNDS = listOf("#000000", "#ffffff", "#1e1e22", "#cbf53f", "#ff375f", "#0a84ff", "#ffd60a", "#bf5af2")

@Composable
fun BackgroundPanel(onPick: (JSONObject) -> Unit, onClose: () -> Unit) {
    ToolPanel(stringResource(R.string.clipInspector_background), onClose = onClose, options = ToolPanelOptions(onConfirm = onClose)) {
        PanelLabel(stringResource(R.string.phonePanels_backgroundNote))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(Radii.sm)).background(ConcatColors.raised)
                    .clickable { onPick(JSONObject().put("kind", "blur").put("amount", 0.6)) },
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.clipInspector_backgroundBlur), style = ConcatType.caption, color = ConcatColors.fg) }
            for (hex in BACKGROUNDS) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(Radii.sm)).background(colourOf(hex))
                        .border(1.dp, ConcatColors.lineStrong, RoundedCornerShape(Radii.sm))
                        .clickable { onPick(JSONObject().put("kind", "color").put("color", hex)) },
                )
            }
        }
    }
}
