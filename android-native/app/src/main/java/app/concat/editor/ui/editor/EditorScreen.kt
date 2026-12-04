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
import androidx.compose.ui.graphics.asImageBitmap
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

/**
 * The editor: a top bar, the preview (at most about 42% of
 * the height: the timeline is the product), the transport, the timeline,
 * and a scrollable toolbar whose tools open their options in a panel
 * above it. [startTool] opens a panel at once ("captions", "speech").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(path: String, session: Int, onClosed: () -> Unit, startTool: String? = null) {
    val application = LocalContext.current.applicationContext as Application
    val models = rememberEditorModels(application, path, session)
    val (model, captions, speech, voiceover, catalogue) = models
    val ui by model.ui.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val menuState = remember { mutableStateOf(Menu.Root) }
    val panelState = remember {
        mutableStateOf(
            when (startTool) {
                "captions" -> Panel.Captions
                "speech" -> Panel.Speech
                else -> null
            },
        )
    }
    var panel by panelState
    val shownPanelState = remember { mutableStateOf(panel) }
    val catalogueShelfState = remember { mutableStateOf<Shelf?>(null) }
    val catalogueAdjustState = remember { mutableStateOf(false) }
    val exportingState = remember { mutableStateOf(false) }
    val renamingState = remember { mutableStateOf(false) }
    val fullscreenState = remember { mutableStateOf(false) }
    val inlineEditState = remember { mutableStateOf<String?>(null) }

    EditorLifecycleEffects(model)
    EditorBackHandler(EditorBackHandlerState(model, onClosed, inlineEditState, fullscreenState, panelState, ui, menuState))

    val pickers = rememberEditorPickers(model)

    val view = ui.view
    EditorCaptionAutoOpen(startTool, view, model, panelState)
    val coverImage = remember(ui.cover) { ui.cover?.asImageBitmap() }
    val selected = view?.clip(ui.selected)
    val mainTrackId = view?.let { v -> v.tracks.getOrNull(mainTrackIndex(v))?.id }

    // A clip's panels go when the clip does.
    LaunchedEffect(selected?.id) {
        if (selected == null && panel in CLIP_PANELS) panel = null
        if (selected != null && panel == Panel.TextNew) panel = null
    }

    val context = EditorLayoutContext(
        application = application,
        path = path,
        onClosed = onClosed,
        model = model,
        ui = ui,
        view = view,
        selected = selected,
        coverImage = coverImage,
        mainTrackId = mainTrackId,
        menu = menuState,
        panel = panelState,
        shownPanel = shownPanelState,
        fullscreen = fullscreenState,
        inlineEdit = inlineEditState,
        exporting = exportingState,
        renaming = renamingState,
        catalogueShelf = catalogueShelfState,
        catalogueAdjust = catalogueAdjustState,
        catalogue = catalogue,
        captions = captions,
        speech = speech,
        voiceover = voiceover,
        haptics = haptics,
        pickers = pickers,
    )
    EditorScreenContent(context, WindowInsets.isImeVisible)
}

private data class EditorModels(
    val editor: EditorViewModel,
    val captions: CaptionsViewModel,
    val speech: SpeechViewModel,
    val voiceover: VoiceoverViewModel,
    val catalogue: CatalogueViewModel,
)

@Composable
private fun rememberEditorModels(application: Application, path: String, session: Int) = EditorModels(
    editor = viewModel(key = "$path#$session", factory = viewModelFactory { initializer { EditorViewModel(application, path) } }),
    captions = viewModel(key = "$path#$session#captions", factory = viewModelFactory { initializer { CaptionsViewModel(application, path) } }),
    speech = viewModel(key = "$path#$session#speech", factory = viewModelFactory { initializer { SpeechViewModel(application, path) } }),
    voiceover = viewModel(key = "$path#$session#voiceover", factory = viewModelFactory { initializer { VoiceoverViewModel(application) } }),
    catalogue = viewModel(key = "catalogue", factory = viewModelFactory { initializer { CatalogueViewModel(application) } }),
)

@Composable
private fun EditorLifecycleEffects(model: EditorViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> model.pause()
                Lifecycle.Event.ON_STOP -> model.save()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun EditorBackHandler(state: EditorBackHandlerState) {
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

private data class EditorBackHandlerState(
    val model: EditorViewModel,
    val onClosed: () -> Unit,
    val inlineEdit: androidx.compose.runtime.MutableState<String?>,
    val fullscreen: androidx.compose.runtime.MutableState<Boolean>,
    val panel: androidx.compose.runtime.MutableState<Panel?>,
    val ui: EditorUi,
    val menu: androidx.compose.runtime.MutableState<Menu>,
)

@Composable
private fun EditorCaptionAutoOpen(startTool: String?, view: ProjectView?, model: EditorViewModel, panel: androidx.compose.runtime.MutableState<Panel?>) {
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

@Composable
private fun EditorScreenContent(context: EditorLayoutContext, imeVisible: Boolean) {
    var panel by context.panel
    val model = context.model
    val view = context.view
    if (panel != null) context.shownPanel.value = panel

    BoxWithConstraints(Modifier.fillMaxSize().background(ConcatColors.page).safeDrawingPadding()) {
        val previewHeight = if (context.fullscreen.value) maxHeight - Dimens.topBar - Dimens.transport else maxHeight * Dimens.PREVIEW_SHARE
        Column(Modifier.fillMaxSize()) {
            EditorScreenHeader(context, previewHeight)
            EditorScreenWorkspace(context, imeVisible)
        }
        EditorMessage(context.ui.message, previewHeight, model)
    }
    EditorModals(
        EditorModalContext(
            model = model,
            view = view,
            catalogue = context.catalogue,
            shelf = context.catalogueShelf.value,
            catalogueAdjust = context.catalogueAdjust.value,
            exporting = context.exporting.value,
            renaming = context.renaming.value,
            onCloseShelf = { context.catalogueShelf.value = null },
            onCloseExport = { context.exporting.value = false },
            onCloseRename = { context.renaming.value = false },
        ),
    )
}

@Composable
private fun EditorScreenHeader(context: EditorLayoutContext, previewHeight: Dp) {
    val model = context.model
    val view = context.view
    TopBar(
        TopBarContext(
            content = TopBarContent(view?.name ?: "", view?.let { resolutionLabel(it) } ?: "", view != null && view.clips.isNotEmpty()),
            actions = TopBarActions({ model.close(context.onClosed) }, { context.renaming.value = true }, { context.exporting.value = true }),
        ),
    )
    EditorPreviewArea(
        EditorPreviewContext(
            view = view,
            height = previewHeight,
            model = model,
            ui = context.ui,
            mainTrackId = context.mainTrackId,
            inlineEdit = context.inlineEdit.value,
            onInlineEdit = { context.inlineEdit.value = it },
            onSelect = { model.select(it); if (it != null) context.menu.value = Menu.Root },
        ),
    )
    val keyframe = context.selected?.takeIf { it.placeable }?.let { clip ->
        val at = ((context.ui.position - clip.start) / clip.duration.coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
        clip.keyedAt(at, 0.5 / ((view?.fps ?: 30.0) * clip.duration.coerceAtLeast(1e-6)))
    }
    Transport(
        EditorTransportContext(
            ui = context.ui,
            view = view,
            selected = context.selected,
            fullscreen = context.fullscreen.value,
            model = model,
            onFullscreen = { context.fullscreen.value = !context.fullscreen.value },
        ),
        keyframe,
    )
}

@Composable
private fun ColumnScope.EditorScreenWorkspace(context: EditorLayoutContext, imeVisible: Boolean) {
    var menu by context.menu
    var panel by context.panel
    val view = context.view
    val selected = context.selected
    val model = context.model
    if (!context.fullscreen.value) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            val room = maxHeight
            if (view != null) {
                Timeline(
                    TimelineContext(
                        view = view,
                        projectPath = context.path,
                        media = context.application.concat.media,
                        position = context.ui.position,
                        selected = context.ui.selected,
                        onScrub = model::scrubTo,
                        onSelect = { model.select(it); if (it != null) menu = Menu.Root },
                        onMove = model::move,
                        onTrim = model::trim,
                        onAddMedia = context.pickers.addMedia,
                        onTransition = { model.select(it); panel = Panel.Transitions },
                        onMuteTrack = model::setTrackSoundMuted,
                        onCover = { model.select(null); panel = Panel.Cover },
                        cover = context.coverImage,
                    ),
                )
            }
            PanelSlot(visible = panel != null, modifier = Modifier.align(Alignment.BottomCenter)) {
                EditorPanelContent(
                    context.shownPanel.value,
                    room,
                    EditorPanelContext(
                        view = view,
                        selected = selected,
                        ui = context.ui,
                        model = model,
                        catalogue = context.catalogue,
                        captions = context.captions,
                        speech = context.speech,
                        voiceover = context.voiceover,
                        onClose = { panel = null },
                        onCoverPicture = context.pickers.cover,
                        onCatalogue = { shelf, adjust -> context.catalogueAdjust.value = adjust; context.catalogueShelf.value = shelf },
                    ),
                )
            }
        }
        if (!imeVisible) EditorScreenTools(context)
    }
}

@Composable
private fun EditorScreenTools(context: EditorLayoutContext) {
    val selected = context.selected
    val menu = context.menu.value
    val panel = context.panel.value
    val model = context.model
    val mainTrackId = context.mainTrackId
    val tools = toolsFor(
        selected,
        menu,
        mainTrackId,
        panel,
        ToolActions(
            openPanel = { context.panel.value = if (context.panel.value == it) null else it },
            setMenu = { context.menu.value = it },
            deselect = { model.select(null); context.panel.value = null },
            addMedia = context.pickers.addMedia,
            addOverlay = context.pickers.addOverlay,
            addAudio = context.pickers.addAudio,
            replace = context.pickers.replace,
            reversing = context.ui.reversing,
            view = context.view,
            selectMain = { model.selectAtPlayhead(mainTrackId) },
            split = {
                context.haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                model.split()
            },
            catalogue = { shelf, adjust -> context.catalogueAdjust.value = adjust; context.catalogueShelf.value = shelf },
            model = model,
        ),
    )
    Toolbar(tools, "${selected?.kind}-${selected != null}-$menu")
}

@Composable
private fun BoxScope.EditorMessage(message: String?, previewHeight: Dp, model: EditorViewModel) {
    message?.let {
        LaunchedEffect(it) {
            delay(3500)
            model.dismissMessage()
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = Dimens.topBar + previewHeight - 52.dp).padding(horizontal = Spacing.xl)
                .clip(RoundedCornerShape(Radii.lg)).background(ConcatColors.raised).clickable { model.dismissMessage() }
                .padding(horizontal = Spacing.lg, vertical = 10.dp),
        ) { Text(it, style = ConcatType.label, color = ConcatColors.fg, textAlign = TextAlign.Center) }
    }
}

/** Where a tool's panel slides up from the toolbar, and back down. */
@Composable
private fun PanelSlot(visible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(Motion.tweenMedium()) { it } + fadeIn(Motion.tweenShort()),
        exit = slideOutVertically(Motion.tweenShort()) { it } + fadeOut(Motion.tweenShort()),
    ) { content() }
}

@Composable
internal fun Toolbar(tools: List<Tool>, key: String) {
    Box(Modifier.fillMaxWidth().height(Dimens.toolbar).background(ConcatColors.launchPanel)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(ConcatColors.line))
        // Keyed by what is selected, not by the tools' states, so a tool lighting up does not swap the row.
        Crossfade(targetState = key, animationSpec = Motion.tweenShort(), label = "toolbar") {
            Row(
                Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.xs, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for ((index, tool) in tools.withIndex()) {
                    if (index == 0 && tool.label.isEmpty()) {
                        Box(
                            Modifier.width(44.dp).fillMaxHeight().clip(RoundedCornerShape(Radii.md))
                                .clickable(onClickLabel = stringResource(R.string.phoneCommon_back), onClick = tool.onClick),
                            contentAlignment = Alignment.Center,
                        ) { ConcatIcon(tool.icon, appearance = IconAppearance(size = 22.dp, label = stringResource(R.string.phoneCommon_back))) }
                        Box(Modifier.width(1.dp).height(32.dp).background(ConcatColors.lineStrong))
                        Spacer(Modifier.width(Spacing.xs))
                    } else {
                        ToolButton(tool.icon, tool.label, tool.onClick, options = ToolButtonOptions(active = tool.active, enabled = tool.enabled))
                    }
                }
            }
        }
    }
}

@Composable
/** The engine's picture: a SurfaceView it draws on, attached and detached with the surface's life. */
@Composable
private fun PreviewSurface(model: EditorViewModel, modifier: Modifier) {
    // Before Android 12 a SurfaceView makes its hole in the window by
    // clearing the whole clip it is drawn under, and Compose does not clip a
    // view to its own bounds: the hole took in the top bar, which then took
    // taps while showing nothing (#924). Clipped, the hole is the preview's.
    AndroidExternalSurface(modifier = modifier.clipToBounds()) {
        onSurface { surface, width, height ->
            model.surfaceChanged(surface, width, height)
            surface.onChanged { w, h -> model.surfaceChanged(this, w, h) }
            surface.onDestroyed { model.surfaceDestroyed() }
        }
    }
}
