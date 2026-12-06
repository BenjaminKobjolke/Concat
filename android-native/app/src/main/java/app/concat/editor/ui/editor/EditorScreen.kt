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

/**
 * The editor: a top bar, the preview (at most about 42% of
 * the height: the timeline is the product), the transport, the timeline,
 * and a scrollable toolbar whose tools open their options in a panel
 * above it. [startTool] opens a panel at once ("captions", "speech").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(path: String, session: Int, onClosed: () -> Unit, startTool: String? = null) {
    val setup = rememberEditorScreenSetup(path, session, onClosed, startTool)
    EditorScreenContent(setup.layoutContext(), WindowInsets.isImeVisible)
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
                EditorTimeline(context)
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
        ToolbarSelection(
            selected = selected,
            menu = menu,
            mainTrackId = mainTrackId,
            panel = panel,
            actions = ToolActions(
                openPanel = { context.panel.value = if (context.panel.value == it) null else it },
                setMenu = { context.menu.value = it },
                deselect = { model.select(null); context.panel.value = null },
                addMedia = context.pickers.addMedia,
                addOverlay = context.pickers.addOverlay,
                addAudio = context.pickers.addAudio,
                replace = context.pickers.replace,
                reversing = context.ui.reversing,
                slipping = context.ui.slipping,
                view = context.view,
                selectMain = { model.selectAtPlayhead(mainTrackId) },
                split = {
                    context.haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    model.split()
                },
                catalogue = { shelf, adjust -> context.catalogueAdjust.value = adjust; context.catalogueShelf.value = shelf },
                model = model,
            ),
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
