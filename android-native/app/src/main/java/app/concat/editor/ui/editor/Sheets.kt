// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import android.Manifest
import android.content.Context
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.concat.editor.api.Clip
import app.concat.editor.api.ProjectView
import app.concat.editor.export.EXPORT_RATES
import app.concat.editor.export.EXPORT_SIDES
import app.concat.editor.export.ExportChoice
import app.concat.editor.export.ExportQuality
import app.concat.editor.models.sizeLabel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import app.concat.editor.export.ExportState
import app.concat.editor.ui.Palette

/** Settings, then progress and Cancel, then Share: the export from start to end. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(model: EditorViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state by model.exports.state.collectAsStateWithLifecycle()
    val editor by model.ui.collectAsStateWithLifecycle()
    var choice by remember { mutableStateOf(model.exports.lastChoice) }
    // The progress notification needs the permission from API 33; the
    // export runs either way.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.export(choice)
    }
    fun start() {
        val needs = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needs) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else model.export(choice)
    }
    val close = {
        model.exports.dismiss()
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = { if (state !is ExportState.Running) close() else onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        ExportSheetContent(ExportSheetContentContext(state, editor.view, choice, model, context, ::start, close) { choice = it })
    }
}

private data class ExportSheetContentContext(
    val state: ExportState,
    val view: ProjectView?,
    val choice: ExportChoice,
    val model: EditorViewModel,
    val context: Context,
    val start: () -> Unit,
    val close: () -> Unit,
    val onChoice: (ExportChoice) -> Unit,
)

@Composable
private fun ExportSheetContent(context: ExportSheetContentContext) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (val state = context.state) {
            ExportState.Idle -> ExportIdleContent(context)
            is ExportState.Running -> ExportRunningContent(state, context.model)
            is ExportState.Done -> ExportDoneContent(state, context)
            is ExportState.Failed -> ExportFailedContent(state, context.model)
        }
        Spacer(Modifier.height(8.dp).navigationBarsPadding())
    }
}

@Composable
private fun ExportIdleContent(context: ExportSheetContentContext) {
    Text(stringResource(R.string.common_export), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    ExportLabel(stringResource(R.string.export_resolution))
    ExportChips(EXPORT_SIDES.map { it.first }, context.choice.shortSide, { side -> EXPORT_SIDES.first { it.first == side }.second }) {
        context.onChoice(context.choice.copy(shortSide = it))
    }
    ExportLabel(stringResource(R.string.common_frameRate))
    val asTimeline = stringResource(R.string.export_asTheTimeline)
    ExportChips(listOf<Int?>(null) + EXPORT_RATES, context.choice.fps, { it?.toString() ?: asTimeline }) {
        context.onChoice(context.choice.copy(fps = it))
    }
    ExportLabel(stringResource(R.string.phoneExport_quality))
    ExportChips(ExportQuality.entries, context.choice.quality, { stringResource(it.label) }) {
        context.onChoice(context.choice.copy(quality = it))
    }
    val view = context.view
    if (view != null && view.duration > 0) {
        val bytes = context.choice.estimate(view.width, view.height, view.fps, view.duration)
        Text(stringResource(R.string.phoneExport_estimate, sizeLabel(bytes)), color = Palette.muted, fontSize = 12.sp)
    }
    Button(onClick = context.start, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_export)) }
}

@Composable
private fun ExportRunningContent(state: ExportState.Running, model: EditorViewModel) {
    Text(stringResource(R.string.phoneSheets_exporting, state.title), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    LinearProgressIndicator(progress = { state.fraction }, modifier = Modifier.fillMaxWidth())
    Text(stringResource(R.string.phoneSheets_progress, (state.fraction * 100).toInt(), state.stage), color = Palette.muted, fontSize = 12.sp)
    Text(stringResource(R.string.phoneSheets_carriesOn), color = Palette.muted, fontSize = 12.sp)
    OutlinedButton(onClick = model.exports::cancel, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_cancel)) }
}

@Composable
private fun ExportDoneContent(state: ExportState.Done, context: ExportSheetContentContext) {
    Text(stringResource(R.string.phoneSheets_exported), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    Text(state.note ?: stringResource(R.string.phoneExport_savedToMovies), color = Palette.muted, fontSize = 12.sp)
    Button(onClick = { context.context.startActivity(context.model.exports.shareIntent(state)) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.phoneSheets_share))
    }
    OutlinedButton(onClick = context.close, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.phoneCommon_done)) }
}

@Composable
private fun ExportFailedContent(state: ExportState.Failed, model: EditorViewModel) {
    Text(stringResource(if (state.cancelled) R.string.phoneSheets_cancelled else R.string.phoneSheets_failed), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    if (!state.cancelled) Text(state.message, color = Palette.muted, fontSize = 12.sp)
    Button(onClick = model.exports::dismiss, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.phoneCommon_back)) }
}

@Composable
private fun ExportLabel(text: String) = Text(text, color = Palette.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

/** One row of choices, scrolling sideways on a narrow phone. */
@Composable
private fun <T> ExportChips(options: List<T>, chosen: T, label: @Composable (T) -> String, onChoose: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in options) {
            FilterChip(selected = option == chosen, onClick = { onChoose(option) }, label = { Text(label(option)) })
        }
    }
}
