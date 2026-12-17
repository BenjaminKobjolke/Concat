// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import android.app.Application
import androidx.compose.ui.res.stringResource
import app.concat.editor.R
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.AndroidExternalSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.concat.editor.api.Clip
import app.concat.editor.api.ProjectView
import app.concat.editor.concat
import app.concat.editor.ui.icons.ConcatIcons
import app.concat.editor.ui.components.ConcatIcon
import app.concat.editor.ui.components.ToolButton
import app.concat.editor.ui.components.ToolButtonOptions
import app.concat.editor.ui.components.IconAppearance
import app.concat.editor.ui.theme.ConcatColors
import app.concat.editor.ui.theme.ConcatType
import app.concat.editor.ui.theme.Dimens
import app.concat.editor.ui.theme.Motion
import app.concat.editor.ui.theme.Radii
import app.concat.editor.ui.theme.Spacing
import kotlinx.coroutines.delay


internal data class EditorModels(
    val editor: EditorViewModel,
    val captions: CaptionsViewModel,
    val speech: SpeechViewModel,
    val voiceover: VoiceoverViewModel,
    val catalogue: CatalogueViewModel,
)

@Composable
internal fun rememberEditorModels(application: Application, path: String, session: Int) = EditorModels(
    editor = viewModel(key = "$path#$session", factory = viewModelFactory { initializer { EditorViewModel(application, path) } }),
    captions = viewModel(key = "$path#$session#captions", factory = viewModelFactory { initializer { CaptionsViewModel(application, path) } }),
    speech = viewModel(key = "$path#$session#speech", factory = viewModelFactory { initializer { SpeechViewModel(application, path) } }),
    voiceover = viewModel(key = "$path#$session#voiceover", factory = viewModelFactory { initializer { VoiceoverViewModel(application) } }),
    catalogue = viewModel(key = "catalogue", factory = viewModelFactory { initializer { CatalogueViewModel(application) } }),
)

@Composable
internal fun EditorLifecycleEffects(model: EditorViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> model.pause()
                Lifecycle.Event.ON_STOP -> model.stopped()
                Lifecycle.Event.ON_START -> model.started()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

@Composable
internal fun EditorBackHandler(state: EditorBackHandlerState) {
    val (model, onClosed, inlineEdit, fullscreen, panel, ui, menu) = state
    BackHandler {
        when {
            inlineEdit.value != null -> inlineEdit.value = null
            fullscreen.value -> fullscreen.value = false
            panel.value != null -> panel.value = null
            ui.selected != null -> model.select(null)
            menu.value != Menu.Root -> menu.value = Menu.Root
            else -> model.close(onClosed)
        }
    }
}

internal data class EditorBackHandlerState(
    val model: EditorViewModel,
    val onClosed: () -> Unit,
    val inlineEdit: androidx.compose.runtime.MutableState<String?>,
    val fullscreen: androidx.compose.runtime.MutableState<Boolean>,
    val panel: androidx.compose.runtime.MutableState<Panel?>,
    val ui: EditorUi,
    val menu: androidx.compose.runtime.MutableState<Menu>,
)

@Composable
internal fun EditorCaptionAutoOpen(startTool: String?, view: ProjectView?, model: EditorViewModel, panel: androidx.compose.runtime.MutableState<Panel?>) {
    var askedForVideo by remember { mutableStateOf(startTool != "captions") }
    val pickForCaptions = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) model.import(listOf(uri), audio = false)
        panel.value = Panel.Captions
    }
    LaunchedEffect(view != null) {
        if (askedForVideo || view == null) return@LaunchedEffect
        askedForVideo = true
        if (view.clips.none { it.kind.hasSound }) {
            panel.value = null
            pickForCaptions.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
        }
    }
}

