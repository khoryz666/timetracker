package com.khoryz666.waypoint.ui.care

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.khoryz666.waypoint.backup.BackupFormat
import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.Settings
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.domain.AppClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Export and delete-everything actions for 15-Privacy / DataManage (rule 9). */
object LocalData {
    /**
     * Writes every Room table to a JSON file in app cache. It lives under the existing camera
     * cache path so the existing FileProvider config can share it.
     */
    suspend fun export(context: Context, db: AppDatabase, clock: AppClock, appVersion: String): File =
        withContext(Dispatchers.IO) {
            val bytes = BackupFormat.export(db, clock.now(), appVersion)
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
                .format(Instant.ofEpochMilli(clock.now()).atOffset(ZoneOffset.UTC))
            val file = File(dir, "waypoint-export-$stamp.json")
            file.writeBytes(bytes)
            file
        }

    /** ACTION_SEND for the exported file, with a read grant for the chosen app. */
    fun shareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, "Waypoint export", uri)
        }
    }

    /** Clears every Room table, all stored keys and settings, and app-private photo/proof files. */
    suspend fun deleteEverything(context: Context, db: AppDatabase, settings: SettingsStore) {
        db.withTransaction { db.restore().clearAll() }
        settings.setApiKey(null)
        settings.setGithubToken(null, null)
        settings.setBackupKey(null)
        settings.update { Settings() }
        withContext(Dispatchers.IO) {
            File(context.filesDir, "inbox").deleteRecursively()
            File(context.filesDir, "proofs").deleteRecursively()
            File(context.cacheDir, "camera").listFiles()
                ?.filter { it.name.startsWith("waypoint-export-") }
                ?.forEach { it.delete() }
        }
    }
}
