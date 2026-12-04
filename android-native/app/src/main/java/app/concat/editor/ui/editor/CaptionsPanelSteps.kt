// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.concat.editor.api.Clip
import app.concat.editor.api.ProjectView
import app.concat.editor.R
import app.concat.editor.models.ModelStore
import app.concat.editor.models.ModelsState
import app.concat.editor.ui.Palette
import app.concat.editor.ui.theme.Spacing
import app.concat.editor.ui.timecode

internal data class CaptionsSheetData(
    val ui: CaptionsUi,
    val sound: List<Clip>,
    val models: ModelsState,
    val store: ModelStore,
    val captions: CaptionsViewModel,
    val view: ProjectView?,
    val editor: EditorViewModel,
    val onDismiss: () -> Unit,
    val onImport: () -> Unit,
)

@Composable
internal fun CaptionsSetup(data: CaptionsSheetData) {
    Column(
        Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (data.sound.isEmpty()) {
            SectionLabel(stringResource(R.string.phoneCaptions_noSound))
        } else {
            SectionLabel(stringResource(R.string.phoneCaptions_clip))
            ChoiceChips(data.sound.map { it.id }, data.ui.clipId ?: "", { id ->
                val clip = data.sound.first { it.id == id }
                stringResource(R.string.phoneCaptions_clipAt, clip.name.ifBlank { clip.kind.name }.take(18), timecode(clip.start, data.view?.fps ?: 30.0))
            }, data.captions::chooseClip)
        }
        SectionLabel(stringResource(R.string.phoneCaptions_speechModel))
        ModelPicker(
            data.models.info.transcribers,
            data.ui.model,
            data.models.downloads,
            ModelPickerActions({ data.captions.chooseModel(it.id) }, data.store::download),
        )
        val englishOnly = data.models.info.transcribers.firstOrNull { it.id == data.ui.model }?.englishOnly == true
        if (!englishOnly) {
            SectionLabel(stringResource(R.string.common_language))
            ChoiceChips(CAPTION_LANGUAGES, CAPTION_LANGUAGES.first { it.first == data.ui.language }, { stringResource(it.second) }) {
                data.captions.chooseLanguage(it.first)
            }
        }
        SectionLabel(stringResource(R.string.textPanel_style))
        CaptionStyleCards(data.ui.styles, data.ui.style, data.captions::chooseStyle)
        SectionLabel(stringResource(R.string.captions_wordsOnScreen))
        ChoiceChips(
            CAPTION_LAYOUTS,
            CAPTION_LAYOUTS.first { it.first == data.ui.layout },
            { stringResource(it.second) },
        ) { data.captions.chooseLayout(it.first) }
        Button(
            onClick = data.captions::transcribe,
            enabled = data.ui.clipId != null && data.models.info.transcribers.any { it.id == data.ui.model && it.downloaded },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.phoneCaptions_transcribe)) }
        OutlinedButton(onClick = data.onImport, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.captions_importSrt))
        }
    }
}

@Composable
internal fun ColumnScope.CaptionsReview(data: CaptionsSheetData) {
    SectionLabel(
        if (data.ui.segments.size == 1) stringResource(R.string.phoneCaptions_oneLineHeard)
        else stringResource(R.string.phoneCaptions_linesHeard, data.ui.segments.size),
    )
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(data.ui.segments) { index, segment ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    timecode(segment.start, data.view?.fps ?: 30.0),
                    color = Palette.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(end = 8.dp),
                )
                OutlinedTextField(
                    value = segment.text,
                    onValueChange = { data.captions.editSegment(index, it) },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 3,
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = data.captions::discard, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.phoneCaptions_discard))
        }
        Button(
            onClick = { data.captions.place(data.editor, data.onDismiss) },
            enabled = data.ui.segments.any { it.text.isNotBlank() },
            modifier = Modifier.weight(1f),
        ) { Text(stringResource(R.string.phoneCaptions_place)) }
    }
}
