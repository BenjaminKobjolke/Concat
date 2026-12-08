// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.editor

import android.app.Application
import androidx.annotation.StringRes
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import app.concat.editor.ui.icons.ConcatIcons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.concat.editor.api.Clip
import app.concat.editor.api.ClipKind
import app.concat.editor.api.PackageInfo
import app.concat.editor.concat
import app.concat.editor.ui.Palette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogueUi(val packages: List<PackageInfo> = emptyList(), val loaded: Boolean = false, val error: String? = null)

/** Every package the build knows (`catalogue.list`), read once per editor. */
class CatalogueViewModel(application: Application) : AndroidViewModel(application) {
    private val api = application.concat.api
    private val _ui = MutableStateFlow(CatalogueUi())
    val ui: StateFlow<CatalogueUi> = _ui

    fun load() {
        if (_ui.value.loaded && _ui.value.error == null) return
        viewModelScope.launch {
            try {
                val packages = api.catalogue()
                _ui.update { CatalogueUi(packages, loaded = true) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _ui.update { it.copy(loaded = true, error = error.message ?: getApplication<Application>().getString(R.string.phoneCatalogue_didNotLoad)) }
            }
        }
    }

    fun find(id: String): PackageInfo? = _ui.value.packages.firstOrNull { it.id == id }
}

/** Which packages a sheet shows, and what it is called. */
enum class Shelf(@StringRes val title: Int) {
    Effects(R.string.common_effects),
    Filters(R.string.mediaPane_filters),
    Transitions(R.string.mediaPane_transitions),
}

/** The package kinds a shelf offers for [clip]. */
fun Shelf.kinds(clip: Clip?): List<String> = when (this) {
    Shelf.Effects -> when (clip?.kind) {
        ClipKind.Audio -> listOf("audio")
        ClipKind.Video -> listOf("effect", "audio")
        else -> listOf("effect")
    }
    Shelf.Filters -> listOf("filter")
    Shelf.Transitions -> listOf("transition")
}

/**
 * A shelf of the catalogue: Browse, a searchable grid grouped by
 * category, where a tap applies the package to the selected clip; and
 * Adjust, the selected clip's chain links of this shelf's kinds, each
 * with sliders from its parameters that change the picture as they move.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CatalogueSheet(context: CatalogueSheetContext) {
    val (shelf, catalogue, editor, adjustFirst, onDismiss) = context
    val state by catalogue.ui.collectAsStateWithLifecycle()
    val editorUi by editor.ui.collectAsStateWithLifecycle()
    val clip = editorUi.view?.clip(editorUi.selected)
    val kinds = shelf.kinds(clip)
    var tab by remember { mutableStateOf(if (adjustFirst) 1 else 0) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { catalogue.load() }

    val offered = state.packages.filter { it.kind in kinds }
    val shown = offered.filter { pkg ->
        (category == null || pkg.category == category) &&
            (query.isBlank() || listOf(pkg.name, pkg.category, pkg.description).any { it.contains(query.trim(), ignoreCase = true) })
    }
    val categories = offered.map { it.category }.distinct().sorted()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetTitle(stringResource(shelf.title))
            TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.export_browse)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.common_adjust)) }, enabled = clip != null)
            }
            if (tab == 0) {
                CatalogueBrowse(
                    CatalogueBrowseData(
                        shelf, state, clip, shown, categories, category, query,
                        onQuery = { query = it },
                        onCategory = { category = it },
                        onApply = { pkg ->
                            editor.applyPackage(pkg.kind, pkg.id, pkg.name)
                            if (pkg.params.any { it.sliderable }) tab = 1
                        },
                    ),
                )
            } else {
                AdjustChain(clip, kinds, catalogue, editor)
            }
            Spacer(Modifier.navigationBarsPadding().padding(bottom = 8.dp))
        }
    }
}

private data class CatalogueBrowseData(
    val shelf: Shelf,
    val state: CatalogueUi,
    val clip: Clip?,
    val shown: List<PackageInfo>,
    val categories: List<String>,
    val category: String?,
    val query: String,
    val onQuery: (String) -> Unit,
    val onCategory: (String?) -> Unit,
    val onApply: (PackageInfo) -> Unit,
)

@Composable
private fun CatalogueBrowse(data: CatalogueBrowseData) {
    OutlinedTextField(
        value = data.query,
        onValueChange = data.onQuery,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        leadingIcon = { Icon(ConcatIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        placeholder = { Text(stringResource(R.string.phoneCatalogue_search, stringResource(data.shelf.title).lowercase())) },
    )
    ChoiceChips(listOf<String?>(null) + data.categories, data.category, { it ?: stringResource(R.string.common_all) }, data.onCategory)
    when {
        !data.state.loaded -> SectionLabel(stringResource(R.string.phoneCommon_loading))
        data.state.error != null -> SectionLabel(data.state.error ?: "")
        data.shown.isEmpty() -> SectionLabel(stringResource(R.string.phoneCatalogue_nothingMatches))
    }
    if (data.shelf != Shelf.Transitions && data.clip == null) SectionLabel(stringResource(R.string.phoneCatalogue_selectToApply))
    LazyVerticalGrid(
        columns = GridCells.Adaptive(92.dp),
        modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((group, packages) in data.shown.groupBy { it.category }.toSortedMap()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header-$group") {
                Text(group, color = Palette.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
            items(packages, key = { it.id }) { pkg ->
                PackageTile(pkg, enabled = data.clip != null || data.shelf == Shelf.Transitions) {
                    data.onApply(pkg)
                }
            }
        }
    }
}

internal data class CatalogueSheetContext(
    val shelf: Shelf,
    val catalogue: CatalogueViewModel,
    val editor: EditorViewModel,
    val adjustFirst: Boolean,
    val onDismiss: () -> Unit,
)

@Composable
private fun PackageTile(pkg: PackageInfo, enabled: Boolean, onClick: () -> Unit) {
    val hue = (pkg.id.hashCode() and 0xff) * 360f / 256f
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled, onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                .background(Color.hsv(hue, 0.45f, if (enabled) 0.55f else 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(pkg.name.take(2), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
        Text(pkg.name, color = Palette.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
