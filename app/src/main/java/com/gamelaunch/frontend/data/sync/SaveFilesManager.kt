package com.gamelaunch.frontend.data.sync

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** A Syncthing conflict copy that the user needs to resolve. */
data class ConflictFile(val path: String, val name: String, val folderLabel: String)

/** What [SaveFilesManager.backupNewFolders] did: folders zipped, and folders it couldn't zip. */
data class BackupResult(val backedUp: Int, val failed: Int)

/**
 * Local file-side of Save Sync: a one-time safety backup of each save folder before its first sync, and
 * discovery/resolution of Syncthing's `.sync-conflict-*` copies (so diverged saves are never lost
 * silently).
 */
@Singleton
class SaveFilesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val backupsDir: File get() = File(context.filesDir, "sync_backups").apply { mkdirs() }

    /**
     * Zip each save folder into filesDir/sync_backups the first time eOr is about to sync it, and
     * return the outcome, or null when every folder had already been dealt with.
     *
     * Tracked per folder: an emulator installed later still gets its backup, a failed backup is
     * retried on the next start, and folders that eOr 3.4.2 and earlier skipped (those holding only
     * subfolders, which is how PSP saves are stored) are picked up after an update.
     */
    fun backupNewFolders(folders: List<SyncthingController.SyncFolder>): BackupResult? {
        val pending = folders.filterNot(::isBackupDone)
        if (pending.isEmpty()) return null
        val ts = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        var backedUp = 0
        var failed = 0
        pending.forEach { folder ->
            runCatching {
                val src = File(folder.path)
                if (saveFiles(src).any()) {
                    // Zip under a temporary name, so an interrupted backup never looks finished.
                    val partial = File(backupsDir, "${folder.id}.partial")
                    try {
                        zipDirectory(src, partial)
                        check(partial.renameTo(File(backupsDir, "${folder.id}-$ts.zip"))) { "rename failed" }
                    } finally {
                        partial.delete()
                    }
                    backedUp++
                }
                doneMarker(folder).createNewFile()
            }.onFailure {
                failed++
                Log.w(TAG, "Backup of ${folder.path} failed: ${it.message}")
            }
        }
        return BackupResult(backedUp, failed)
    }

    /** Older versions left only the zip, so a finished zip counts as done too. */
    private fun isBackupDone(folder: SyncthingController.SyncFolder): Boolean {
        val zipName = Regex("${Regex.escape(folder.id)}-\\d{8}-\\d{6}\\.zip")
        return doneMarker(folder).exists() || backupsDir.list().orEmpty().any(zipName::matches)
    }

    private fun doneMarker(folder: SyncthingController.SyncFolder) = File(backupsDir, ".done-${folder.id}")

    /** Find Syncthing conflict copies across the given folder paths. */
    fun findConflicts(folders: List<SyncthingController.SyncFolder>): List<ConflictFile> =
        folders.flatMap { folder ->
            val root = File(folder.path)
            if (!root.isDirectory) emptyList()
            else root.walkTopDown()
                .filter { it.isFile && it.name.contains(CONFLICT_MARKER) }
                .map { ConflictFile(it.absolutePath, it.name, folder.label) }
                .toList()
        }

    /**
     * Resolve a conflict: [keep] = promote this copy over the base file (strip the conflict marker);
     * otherwise just delete the conflict copy.
     */
    fun resolveConflict(path: String, keep: Boolean): Boolean = runCatching {
        val file = File(path)
        if (!file.exists()) return false
        if (keep) {
            val original = File(file.parentFile, CONFLICT_RE.replace(file.name, ""))
            if (original.exists()) original.delete()
            file.renameTo(original)
        } else {
            file.delete()
        }
    }.getOrElse { Log.w(TAG, "resolveConflict failed: ${it.message}"); false }

    private fun zipDirectory(src: File, dest: File) {
        ZipOutputStream(dest.outputStream().buffered()).use { zip ->
            saveFiles(src).forEach { file ->
                val entry = ZipEntry(file.relativeTo(src).path)
                zip.putNextEntry(entry)
                FileInputStream(file).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Every file at any depth, leaving out Syncthing's own folder marker. */
    private fun saveFiles(root: File): Sequence<File> =
        root.walkTopDown().onEnter { it.name != ".stfolder" }.filter { it.isFile }

    companion object {
        private const val TAG = "SaveFilesManager"
        private const val CONFLICT_MARKER = ".sync-conflict-"
        // e.g. name.sync-conflict-20240101-120000-ABCDEFG.ext  ->  removes ".sync-conflict-…-…-…"
        private val CONFLICT_RE = Regex("\\.sync-conflict-\\d{8}-\\d{6}-[A-Z0-9]+")
    }
}
