// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor.ui.settings

import android.app.Application
import android.content.ClipData
import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import app.concat.editor.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.concat.editor.BuildConfig
import app.concat.editor.api.ModelInfo
import app.concat.editor.api.VersionInfo
import app.concat.editor.concat
import app.concat.editor.models.ModelsState
import app.concat.editor.models.sizeLabel
import app.concat.editor.ui.Palette
import app.concat.editor.ui.editor.ModelFacts
import app.concat.editor.ui.icons.ConcatIcons
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch


@Composable
internal fun SettingsAboutCard(fake: Boolean, version: VersionInfo?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Palette.surface).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        About(stringResource(R.string.phoneSettings_app), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        val context = LocalContext.current
        var copied by remember { mutableStateOf(false) }
        TextButton(onClick = {
            val details = listOf(
                "Concat ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                "Engine ${version?.concat ?: "?"}, API ${version?.apiVersion ?: "?"}" + if (fake) ", in memory" else "",
                "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
                "ABI ${android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "?"}",
            ).joinToString("\n")
            context.getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Concat", details))
            copied = true
        }) {
            Text(stringResource(if (copied) R.string.phoneSettings_copied else R.string.phoneSettings_copyDetails))
        }
    }
}

