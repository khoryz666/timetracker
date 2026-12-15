package com.khoryz666.waypoint.ui.goals

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.UUID

/** Proof files are copied into app-private storage so no other app's permission is needed later. */
object ProofFiles {
    fun copy(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.filesDir, "proofs").apply { mkdirs() }
        val name = displayName(context, uri)?.let(::safeName)?.takeIf { it.isNotBlank() } ?: "file"
        val file = File(dir, "${UUID.randomUUID()}_$name")
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { source -> file.outputStream().use { source.copyTo(it) } }
        file.absolutePath
    }.getOrNull()

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private fun safeName(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
}
