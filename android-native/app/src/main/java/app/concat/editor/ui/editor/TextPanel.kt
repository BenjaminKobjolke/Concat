// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.concat.editor.R
import app.concat.editor.api.Clip
import app.concat.editor.api.TextSaveRequest
import app.concat.editor.ui.components.ChoiceChip
import app.concat.editor.ui.components.PanelLabel
import app.concat.editor.ui.components.ToolPanel
import app.concat.editor.ui.components.ToolPanelOptions
import app.concat.editor.ui.components.ValueSlider
import app.concat.editor.ui.components.ValueSliderOptions
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import org.json.JSONObject

private val TEXT_COLOURS = listOf("#ffffff", "#000000", "#cbf53f", "#ffd60a", "#ff9f0a", "#ff375f", "#bf5af2", "#0a84ff", "#30d158")

internal fun colourOf(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color.White
}

/** A title's words and look: a new one at the playhead or an existing one restyled. */
@Composable
fun TextPanel(
    existing: Clip?,
    onSave: (TextSaveRequest) -> Unit,
    onClose: () -> Unit,
    caption: Boolean = false,
) {
    val style = existing?.text
    var content by remember(existing?.id) { mutableStateOf(style?.optString("content") ?: "") }
    var size by remember(existing?.id) { mutableFloatStateOf((style?.optDouble("fontSize", 0.07) ?: 0.07).toFloat()) }
    var colour by remember(existing?.id) { mutableStateOf(style?.optString("color", "#ffffff") ?: "#ffffff") }
    var weight by remember(existing?.id) { mutableStateOf(style?.optDouble("fontWeight", 700.0) ?: 700.0) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(existing?.id) { if (existing == null) focus.requestFocus() }
    fun save() {
        if (content.isNotBlank()) onSave(TextSaveRequest(existing?.id, content.trim(), size.toDouble(), colour, weight))
        onClose()
    }

    ToolPanel(stringResource(if (existing == null) R.string.phonePanels_addText else if (caption) R.string.phonePanels_caption else R.string.common_text), onClose = onClose, options = ToolPanelOptions(onConfirm = ::save)) {
        if (caption) PanelLabel(stringResource(R.string.phonePanels_captionNote))
        BasicTextField(
            value = content,
            onValueChange = { content = it },
            textStyle = ConcatType.title.copy(color = ConcatColors.fg),
            cursorBrush = SolidColor(ConcatColors.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorationBox = { field ->
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radii.md)).background(ConcatColors.launchField)
                        .padding(horizontal = Spacing.md, vertical = 10.dp),
                ) {
                    if (content.isEmpty()) Text(stringResource(R.string.phonePanels_enterText), style = ConcatType.title, color = ConcatColors.fgDim)
                    field()
                }
            },
        )
        TextPanelStyleControls(TextPanelStyle(size, colour, weight, { size = it }, { colour = it }, { weight = it }))
    }
}

private data class TextPanelStyle(
    val size: Float,
    val colour: String,
    val weight: Double,
    val onSize: (Float) -> Unit,
    val onColour: (String) -> Unit,
    val onWeight: (Double) -> Unit,
)

@Composable
private fun TextPanelStyleControls(style: TextPanelStyle) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        ChoiceChip(stringResource(R.string.textPanel_regular), selected = style.weight < 600, onClick = { style.onWeight(400.0) })
        ChoiceChip(stringResource(R.string.textPanel_bold), selected = style.weight >= 600 && style.weight < 800, onClick = { style.onWeight(700.0) })
        ChoiceChip(stringResource(R.string.phonePanels_black), selected = style.weight >= 800, onClick = { style.onWeight(900.0) })
    }
    ValueSlider(
        stringResource(R.string.common_size), style.size, 0.03f..0.2f,
        ValueSliderOptions({ "${(it * 100).toInt()}" }, style.onSize),
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (hex in TEXT_COLOURS) {
            val picked = hex.equals(style.colour, ignoreCase = true)
            Box(
                Modifier.size(32.dp).clip(CircleShape)
                    .border(if (picked) 2.dp else 1.dp, if (picked) ConcatColors.accent else ConcatColors.lineStrong, CircleShape)
                    .padding(if (picked) 4.dp else 0.dp)
                    .clip(CircleShape)
                    .background(colourOf(hex))
                    .clickable { style.onColour(hex) },
            )
        }
    }
}
