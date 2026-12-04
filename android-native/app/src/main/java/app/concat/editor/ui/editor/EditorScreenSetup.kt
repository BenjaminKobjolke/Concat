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


internal data class EditorScreenSetup(
    val application: Application,
    val path: String,
    val onClosed: () -> Unit,
    val model: EditorViewModel,
    val ui: EditorUi,
    val view: ProjectView?,
    val selected: Clip?,
    val coverImage: ImageBitmap?,
    val mainTrackId: String?,
    val state: EditorTransientState,
    val catalogue: CatalogueViewModel,
    val captions: CaptionsViewModel,
    val speech: SpeechViewModel,
    val voiceover: VoiceoverViewModel,
    val haptics: HapticFeedback,
    val pickers: EditorPickers,
)

internal data class EditorTransientState(
    val startTool: String?,
    val menu: androidx.compose.runtime.MutableState<Menu>,
    val panel: androidx.compose.runtime.MutableState<Panel?>,
    val shownPanel: androidx.compose.runtime.MutableState<Panel?>,
    val fullscreen: androidx.compose.runtime.MutableState<Boolean>,
    val inlineEdit: androidx.compose.runtime.MutableState<String?>,
    val exporting: androidx.compose.runtime.MutableState<Boolean>,
    val renaming: androidx.compose.runtime.MutableState<Boolean>,
    val catalogueShelf: androidx.compose.runtime.MutableState<Shelf?>,
    val catalogueAdjust: androidx.compose.runtime.MutableState<Boolean>,
)

@Composable
private fun rememberEditorTransientState(startTool: String?): EditorTransientState {
    val menu = remember { mutableStateOf(Menu.Root) }
    val panel = remember {
        mutableStateOf(
            when (startTool) {
                "captions" -> Panel.Captions
                "speech" -> Panel.Speech
                else -> null
            },
        )
    }
    return EditorTransientState(
        startTool = startTool,
        menu = menu,
        panel = panel,
        shownPanel = remember { mutableStateOf(panel.value) },
        fullscreen = remember { mutableStateOf(false) },
        inlineEdit = remember { mutableStateOf<String?>(null) },
        exporting = remember { mutableStateOf(false) },
        renaming = remember { mutableStateOf(false) },
        catalogueShelf = remember { mutableStateOf<Shelf?>(null) },
        catalogueAdjust = remember { mutableStateOf(false) },
    )
}

@Composable
internal fun rememberEditorScreenSetup(path: String, session: Int, onClosed: () -> Unit, startTool: String?): EditorScreenSetup {
    val application = LocalContext.current.applicationContext as Application
    val models = rememberEditorModels(application, path, session)
    val (model, captions, speech, voiceover, catalogue) = models
    val ui by model.ui.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val state = rememberEditorTransientState(startTool)
    val view = ui.view
    val selected = view?.clip(ui.selected)
    val pickers = rememberEditorPickers(model)
    val coverImage = remember(ui.cover) { ui.cover?.asImageBitmap() }
    val mainTrackId = view?.let { v -> v.tracks.getOrNull(mainTrackIndex(v))?.id }

    val setup = EditorScreenSetup(
        application = application,
        path = path,
        onClosed = onClosed,
        model = model,
        ui = ui,
        view = view,
        selected = selected,
        coverImage = coverImage,
        mainTrackId = mainTrackId,
        state = state,
        catalogue = catalogue,
        captions = captions,
        speech = speech,
        voiceover = voiceover,
        haptics = haptics,
        pickers = pickers,
    )
    EditorScreenEffects(setup)
    return setup
}

@Composable
private fun EditorScreenEffects(setup: EditorScreenSetup) {
    val state = setup.state
    EditorLifecycleEffects(setup.model)
    EditorBackHandler(EditorBackHandlerState(setup.model, setup.onClosed, state.inlineEdit, state.fullscreen, state.panel, setup.ui, state.menu))
    EditorCaptionAutoOpen(state.startTool, setup.view, setup.model, state.panel)
    var panel by state.panel
    LaunchedEffect(setup.selected?.id) {
        if (setup.selected == null && panel in CLIP_PANELS) panel = null
        if (setup.selected != null && panel == Panel.TextNew) panel = null
    }
}

internal fun EditorScreenSetup.layoutContext() = EditorLayoutContext(
    application = application,
    path = path,
    onClosed = onClosed,
    model = model,
    ui = ui,
    view = view,
    selected = selected,
    coverImage = coverImage,
    mainTrackId = mainTrackId,
    menu = state.menu,
    panel = state.panel,
    shownPanel = state.shownPanel,
    fullscreen = state.fullscreen,
    inlineEdit = state.inlineEdit,
    exporting = state.exporting,
    renaming = state.renaming,
    catalogueShelf = state.catalogueShelf,
    catalogueAdjust = state.catalogueAdjust,
    catalogue = catalogue,
    captions = captions,
    speech = speech,
    voiceover = voiceover,
    haptics = haptics,
    pickers = pickers,
)

