package com.khoryz666.waypoint.backup

import com.khoryz666.waypoint.data.AppDatabase
import com.khoryz666.waypoint.data.SettingsStore
import com.khoryz666.waypoint.domain.AppClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Minimum passphrase length (spec 9.4). */
const val MIN_PASSPHRASE = 12

/** A decrypted and fully validated backup, ready for the user to confirm. Nothing is written yet. */
data class RestorePlan(
    val file: BackupFile,
    val document: BackupDocument,
    val key: BackupKey,
    val comparison: RestoreComparison,
)

/** The backup actions the UI can call; [BackupManager] is the production implementation. */
interface BackupRepository {
    suspend fun setPassphrase(passphrase: String)
    suspend fun backup(token: String)
    suspend fun list(token: String): List<BackupFile>
    suspend fun prepareRestore(token: String, file: BackupFile, passphrase: String): RestorePlan
    suspend fun applyRestore(plan: RestorePlan)
}

/**
 * Encrypted backup to Drive (spec 9): export → gzip → encrypt with the cached key → upload to
 * appDataFolder → apply retention. Restore downloads, decrypts and validates the whole file
 * before asking for confirmation, then imports atomically in one Room transaction.
 */
class BackupManager(
    private val db: AppDatabase,
    private val drive: DriveClient,
    private val settings: SettingsStore,
    private val clock: AppClock,
    private val appVersion: String,
    private val iterations: Int = BackupCrypto.ITERATIONS,
) : BackupRepository {
    /** Derives and caches a new key: the start of a backup chain (setup or forgotten passphrase). */
    override suspend fun setPassphrase(passphrase: String) {
        require(passphrase.length >= MIN_PASSPHRASE)
        val key = withContext(Dispatchers.Default) { BackupCrypto.deriveKey(passphrase.toCharArray(), iterations = iterations) }
        settings.setBackupKey(key.encoded())
    }

    override suspend fun backup(token: String) {
        val key = settings.backupKey()?.let(BackupKey::decode) ?: error("No backup passphrase set")
        val now = clock.now()
        settings.update { it.copy(backup = it.backup.copy(lastAttemptAt = now)) }
        try {
            val sealed = withContext(Dispatchers.Default) { BackupCrypto.seal(BackupFormat.export(db, now, appVersion), key) }
            drive.upload(token, fileName(now), sealed)
            val files = drive.list(token).filter { it.name.startsWith(PREFIX) }
            backupsToDelete(files, clock.zone()).forEach { runCatching { drive.delete(token, it.id) } }
            settings.update { it.copy(backup = it.backup.copy(lastSuccessAt = now, lastError = null, needsAuthorization = false)) }
        } catch (e: Exception) {
            settings.update { it.copy(backup = it.backup.copy(lastError = e.message, needsAuthorization = (e as? DriveException)?.unauthorized == true)) }
            throw e
        }
    }

    override suspend fun list(token: String): List<BackupFile> = drive.list(token).filter { it.name.startsWith(PREFIX) }.sortedByDescending { it.createdAt }

    /**
     * Downloads, decrypts and validates the whole file, then compares it with local data. Makes no
     * database or settings changes, so the UI can ask for confirmation first.
     */
    override suspend fun prepareRestore(token: String, file: BackupFile, passphrase: String): RestorePlan {
        val bytes = drive.download(token, file.id)
        val (doc, key) = withContext(Dispatchers.Default) {
            val key = BackupCrypto.deriveKey(passphrase.toCharArray(), BackupCrypto.salt(bytes), iterations)
            val doc = BackupFormat.decode(BackupCrypto.open(bytes, key))
            doc to key
        }
        return RestorePlan(file, doc, key, BackupFormat.compare(db, doc))
    }

    /** Replaces every table in one transaction and caches the key so the backup chain continues. */
    override suspend fun applyRestore(plan: RestorePlan) {
        BackupFormat.import(db, plan.document)
        settings.setBackupKey(plan.key.encoded())
    }

    /** Direct restore for existing callers; the Backup screen uses [prepareRestore] then [applyRestore]. */
    suspend fun restore(token: String, file: BackupFile, passphrase: String) {
        applyRestore(prepareRestore(token, file, passphrase))
    }

    private fun fileName(now: Long) = PREFIX + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(Instant.ofEpochMilli(now).atOffset(ZoneOffset.UTC)) + ".wpb"

    companion object {
        const val PREFIX = "waypoint-"
    }
}
