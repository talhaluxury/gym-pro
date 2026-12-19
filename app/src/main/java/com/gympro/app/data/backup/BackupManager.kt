package com.gympro.app.data.backup

import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import com.gympro.app.data.local.database.GymProDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

enum class BackupResult { SUCCESS, NOT_A_BACKUP, TOO_NEW, CORRUPT, IO_ERROR }

/**
 * Local backup / restore of the Room database as a ZIP file the user picks (Storage Access Framework). Nothing is uploaded.
 *
 * Restore never touches the open database: the checked file is staged next to it and swapped in by [applyPendingRestore]
 * the next time the process starts, before Room opens the database. Older backups are upgraded by the normal migrations.
 * Progress photo files, downloaded videos and DataStore settings (language, units, ...) are NOT part of a backup.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: GymProDatabase
) {
    suspend fun export(target: Uri): BackupResult = withContext(Dispatchers.IO) {
        try {
            val sqlite = database.openHelper.writableDatabase
            // Fold the write-ahead log into the main file so the copy is complete.
            sqlite.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
            val dbFile = context.getDatabasePath(GymProDatabase.NAME)
            val out = context.contentResolver.openOutputStream(target, "w") ?: return@withContext BackupResult.IO_ERROR
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(DB_ENTRY))
                dbFile.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(META_ENTRY))
                zip.write("format=1\ndbVersion=${sqlite.version}\nexportedAt=${System.currentTimeMillis()}\n".toByteArray())
                zip.closeEntry()
            }
            BackupResult.SUCCESS
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Backup export failed", e)
            BackupResult.IO_ERROR
        }
    }

    /** Checks the chosen file and stages it for the next launch. The running database is not changed. */
    suspend fun stageRestore(source: Uri): BackupResult = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "restore_check.db")
        cleanup(tmp)
        try {
            val input = context.contentResolver.openInputStream(source) ?: return@withContext BackupResult.IO_ERROR
            var found = false
            ZipInputStream(input.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == DB_ENTRY) {
                        copyLimited(zip, tmp)
                        found = true
                        break
                    }
                    entry = zip.nextEntry
                }
            }
            if (!found) return@withContext BackupResult.NOT_A_BACKUP
            val verdict = validate(tmp)
            if (verdict != BackupResult.SUCCESS) return@withContext verdict
            val staged = context.getDatabasePath(STAGED_NAME)
            staged.parentFile?.mkdirs()
            tmp.copyTo(staged, overwrite = true)
            BackupResult.SUCCESS
        } catch (e: CancellationException) {
            throw e
        } catch (e: ZipException) {
            BackupResult.NOT_A_BACKUP
        } catch (e: Exception) {
            Log.e(TAG, "Backup restore check failed", e)
            BackupResult.IO_ERROR
        } finally {
            cleanup(tmp)
        }
    }

    private fun copyLimited(zip: ZipInputStream, target: File) {
        target.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = zip.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_DB_BYTES) throw IOException("Backup database is too large")
                out.write(buffer, 0, n)
            }
        }
    }

    private fun validate(file: File): BackupResult {
        val header = ByteArray(16)
        val read = file.inputStream().use { it.read(header) }
        if (read < 16 || String(header, Charsets.ISO_8859_1) != SQLITE_HEADER) return BackupResult.NOT_A_BACKUP
        val currentVersion = database.openHelper.readableDatabase.version
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE)
            val hasPlans = DatabaseUtils.longForQuery(
                db, "SELECT count(*) FROM sqlite_master WHERE type='table' AND name='workout_plan'", null
            ) == 1L
            when {
                db.version < 1 || !hasPlans -> BackupResult.NOT_A_BACKUP
                db.version > currentVersion -> BackupResult.TOO_NEW
                DatabaseUtils.stringForQuery(db, "PRAGMA quick_check", null) != "ok" -> BackupResult.CORRUPT
                else -> BackupResult.SUCCESS
            }
        } catch (e: android.database.sqlite.SQLiteException) {
            BackupResult.CORRUPT
        } finally {
            db?.close()
        }
    }

    private fun cleanup(db: File) {
        db.delete()
        File(db.path + "-wal").delete()
        File(db.path + "-shm").delete()
        File(db.path + "-journal").delete()
    }

    companion object {
        private const val TAG = "BackupManager"
        private const val DB_ENTRY = "gympro.db"
        private const val META_ENTRY = "backup.txt"
        private const val STAGED_NAME = "gympro.restore"
        private const val SAFETY_COPY_NAME = "gympro.before_restore.db"
        private const val MAX_DB_BYTES = 256L * 1024 * 1024
        private const val SQLITE_HEADER = "SQLite format 3\u0000"

        /**
         * Call BEFORE Room opens the database (see DatabaseModule). If a restore was staged, the current database is kept as a
         * safety copy and replaced. A failure leaves the existing database untouched.
         */
        fun applyPendingRestore(context: Context) {
            val staged = context.getDatabasePath(STAGED_NAME)
            if (!staged.exists()) return
            val target = context.getDatabasePath(GymProDatabase.NAME)
            try {
                if (target.exists()) target.copyTo(File(target.parentFile, SAFETY_COPY_NAME), overwrite = true)
                File(target.path + "-wal").delete()
                File(target.path + "-shm").delete()
                File(target.path + "-journal").delete()
                if (!staged.renameTo(target)) {
                    staged.copyTo(target, overwrite = true)
                    staged.delete()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Applying the staged restore failed; keeping the current database", e)
                staged.delete()
            }
        }
    }
}
