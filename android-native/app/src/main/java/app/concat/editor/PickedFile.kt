// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

package app.concat.editor

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException

internal fun copyPickedFile(context: Context, mediaDir: File, uri: Uri): File {
    var name = "picked-${System.currentTimeMillis()}"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) name = it.getString(0) ?: name
    }
    val target = File(mediaDir, "${System.currentTimeMillis()}-${name.replace('/', '_')}")
    val input = context.contentResolver.openInputStream(uri) ?: throw IOException("The provider would not open $uri")
    input.use { stream -> target.outputStream().use { stream.copyTo(it, 1 shl 20) } }
    return target
}
