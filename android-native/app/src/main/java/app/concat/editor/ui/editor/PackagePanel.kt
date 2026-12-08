// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.concat.editor.R
import app.concat.editor.api.AppliedEffect
import app.concat.editor.api.Clip
import app.concat.editor.api.ClipKind
import app.concat.editor.api.PackageInfo
import app.concat.editor.api.ProjectView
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

@Composable
internal fun PackagePanel(context: PackagePanelContext) {
    val (shelf, catalogue, editor, onMore, onClose) = context
    val state by catalogue.ui.collectAsStateWithLifecycle()
    val editorUi by editor.ui.collectAsStateWithLifecycle()
    val clip = editorUi.view?.clip(editorUi.selected)
    val kinds = shelf.kinds(clip).toSet()
    LaunchedEffect(Unit) { catalogue.load() }
    val offered = state.packages.filter { it.kind in kinds }
    val display = PackagePanelDisplay(
        shelf = shelf,
        state = state,
        clip = clip,
        offered = offered,
        links = shelfLinks(clip, kinds, catalogue),
        onMore = onMore,
        onClose = onClose,
    )
    PackagePanelBody(display, catalogue, editor)
}

internal data class PackagePanelContext(
    val shelf: Shelf,
    val catalogue: CatalogueViewModel,
    val editor: EditorViewModel,
    val onMore: () -> Unit,
    val onClose: () -> Unit,
)

private data class PackagePanelDisplay(
    val shelf: Shelf,
    val state: CatalogueUi,
    val clip: Clip?,
    val offered: List<PackageInfo>,
    val links: List<Triple<String, Int, AppliedEffect>>,
    val onMore: () -> Unit,
    val onClose: () -> Unit,
)

private fun shelfLinks(clip: Clip?, kinds: Set<String>, catalogue: CatalogueViewModel): List<Triple<String, Int, AppliedEffect>> = clip?.let { c ->
    buildList {
        if ("audio" in kinds) c.filters.forEachIndexed { i, link -> add(Triple("filters", i, link)) }
        c.videoEffects.forEachIndexed { i, link ->
            val kind = catalogue.find(link.id)?.kind
            if (c.kind == ClipKind.Transition || kind in kinds || (kind == null && "effect" in kinds)) add(Triple("videoEffects", i, link))
        }
    }
}.orEmpty()

@Composable
private fun PackagePanelBody(context: PackagePanelDisplay, catalogue: CatalogueViewModel, editor: EditorViewModel) {
    val (shelf, state, clip, offered, links, onMore, onClose) = context
    val applied = links.map { it.third.id }.toSet()
    ToolPanel(
        stringResource(shelf.title),
        onClose = onClose,
        options = ToolPanelOptions(
            onConfirm = onClose,
            actions = { GhostButton(stringResource(R.string.common_all), onMore, GhostButtonOptions(icon = ConcatIcons.Search, height = 32.dp, modifier = Modifier.padding(end = Spacing.sm))) },
            padding = androidx.compose.foundation.layout.PaddingValues(vertical = Spacing.xs),
        ),
    ) {
        PackagePanelStatus(context)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.lg),
        ) {
            if (shelf != Shelf.Transitions) {
                item(key = "none") {
                    PackageTileSmall(PackageTileState(
                        name = stringResource(R.string.phoneCommon_none),
                        tint = null,
                        selected = links.isEmpty(),
                        enabled = clip != null && links.isNotEmpty(),
                        onClick = {
                        clip?.let { c -> editor.removeLinks(c.id, links.map { it.first to it.second }) }
                        },
                    ))
                }
            }
            items(offered, key = { it.id }) { pkg ->
                PackageTileSmall(PackageTileState(
                    name = pkg.name,
                    tint = tileColour(pkg),
                    selected = pkg.id in applied,
                    enabled = clip != null || shelf == Shelf.Transitions,
                    onClick = { editor.applyPackage(pkg.kind, pkg.id, pkg.name) },
                ))
            }
        }
        // The newest link's strength, live as the finger moves.
        PackagePanelStrength(context, catalogue, editor)
    }
}

@Composable
private fun PackagePanelStatus(context: PackagePanelDisplay) {
    when {
        !context.state.loaded -> PanelLabel(stringResource(R.string.phoneCommon_loading), Modifier.padding(horizontal = Spacing.lg))
        context.state.error != null -> PanelLabel(context.state.error ?: "", Modifier.padding(horizontal = Spacing.lg))
        context.clip == null && context.shelf != Shelf.Transitions -> PanelLabel(stringResource(R.string.phoneCatalogue_selectToApply), Modifier.padding(horizontal = Spacing.lg))
    }
}

@Composable
private fun PackagePanelStrength(context: PackagePanelDisplay, catalogue: CatalogueViewModel, editor: EditorViewModel) {
    val newest = context.links.maxByOrNull { if (it.first == "videoEffects") 1000 + it.second else it.second }
    val pkg = newest?.let { catalogue.find(it.third.id) }
    val knob = pkg?.params?.firstOrNull { it.key == pkg.intensity } ?: pkg?.params?.firstOrNull { it.type == "float" || it.type == "int" }
    val clip = context.clip
    if (clip != null && clip.kind != ClipKind.Transition && newest != null && pkg != null && knob != null) {
        LinkStrength(LinkStrengthRequest(clip, newest.first, newest.second, newest.third, pkg, knob, editor))
    }
}

@Composable
private fun LinkStrength(request: LinkStrengthRequest) {
    val (clip, field, index, link, pkg, knob, editor) = request
    var value by remember(clip.id, field, index, link.id) { mutableFloatStateOf((link.params[knob.key] ?: knob.default).toFloat()) }
    val low = knob.min.toFloat()
    val high = knob.max.toFloat().coerceAtLeast(low + 1e-3f)
    Column(Modifier.padding(horizontal = Spacing.lg)) {
        ValueSlider(
            // The effect's name says what its strength is; another knob is named after it.
            if (knob.key == pkg.intensity) pkg.name else "${pkg.name} ${knob.label.lowercase()}",
            value,
            low..high,
            ValueSliderOptions(
                { if (knob.type == "int" || knob.step >= 1) "%.0f%s".format(it, knob.unit) else "%.2f%s".format(it, knob.unit) },
                {
                    value = it
                    editor.setLink(clip.id, field, index, link.withParam(knob.key, it.toDouble()))
                },
            ),
        )
    }
}

/** A flat tile until the engine draws each package on the clip's own frame (#914). */
@Suppress("UNUSED_PARAMETER")
private fun tileColour(pkg: PackageInfo): Brush = SolidColor(ConcatColors.launchRaised)

private data class PackageTileState(
    val name: String,
    val tint: Brush?,
    val selected: Boolean,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

private data class LinkStrengthRequest(
    val clip: Clip,
    val field: String,
    val index: Int,
    val link: AppliedEffect,
    val pkg: PackageInfo,
    val knob: app.concat.editor.api.ParamInfo,
    val editor: EditorViewModel,
)

@Composable
private fun PackageTileSmall(tile: PackageTileState) {
    val (name, tint, selected, enabled, onClick) = tile
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(Radii.md)
        Box(
            Modifier.size(64.dp).clip(shape)
                .then(if (tint != null) Modifier.background(tint) else Modifier.background(ConcatColors.raised))
                .border(if (selected) 2.dp else 0.dp, if (selected) ConcatColors.accent else Color.Transparent, shape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (tint == null) {
                ConcatIcon(ConcatIcons.EyeOff, app.concat.editor.ui.components.IconAppearance(tint = ConcatColors.fgMuted, size = 22.dp))
            } else if (selected) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(ConcatColors.accent), contentAlignment = Alignment.Center) {
                    ConcatIcon(ConcatIcons.Check, app.concat.editor.ui.components.IconAppearance(tint = ConcatColors.onAccent, size = 14.dp))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = ConcatType.caption,
            color = if (selected) ConcatColors.accent else if (enabled) ConcatColors.fg else ConcatColors.fgDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

