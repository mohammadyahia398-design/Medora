package com.example.medora.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.medora.data.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

// Automatic backup: every day or every week the app saves a backup .zip (same file as the manual backup)
// in a folder the user picked once. Only the newest KEEP backups stay in the folder.
object AutoBackup {
    private const val PREFS = "auto_backup"
    private const val WORK = "medora_auto_backup"
    private const val WORK_NOW = "medora_auto_backup_now"
    private const val PREFIX = "medora-auto-"
    const val KEEP = 5

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    fun folder(context: Context): String? = prefs(context).getString("folder", null)

    fun days(context: Context): Int = if (prefs(context).getInt("days", 1) >= 7) 7 else 1

    fun lastAt(context: Context): Long = prefs(context).getLong("last_at", 0L)

    fun lastOk(context: Context): Boolean = prefs(context).getBoolean("last_ok", true)

    fun setFolder(context: Context, uri: Uri) {
        prefs(context).edit().putString("folder", uri.toString()).apply()
    }

    fun enable(context: Context) {
        prefs(context).edit().putBoolean("enabled", true).apply()
        schedule(context, days(context))
    }

    fun disable(context: Context) {
        prefs(context).edit().putBoolean("enabled", false).apply()
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK)
    }

    fun setDays(context: Context, days: Int) {
        prefs(context).edit().putInt("days", if (days >= 7) 7 else 1).apply()
        if (isEnabled(context)) schedule(context, days(context))
    }

    private fun schedule(context: Context, days: Int) {
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(days.toLong(), TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun runNow(context: Context) {
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
    }

    private fun record(context: Context, ok: Boolean) {
        prefs(context).edit().putLong("last_at", System.currentTimeMillis()).putBoolean("last_ok", ok).apply()
    }

    // One backup now. Returns true when the file was saved.
    fun backupOnce(context: Context): Boolean {
        val tree = Uri.parse(folder(context) ?: return false)
        return try {
            val resolver = context.contentResolver
            val treeId = DocumentsContract.getTreeDocumentId(tree)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, treeId)
            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
            val doc = DocumentsContract.createDocument(resolver, parent, "application/zip", "$PREFIX$stamp.zip")
            if (doc == null) {
                record(context, false)
                return false
            }
            if (!BackupManager.export(context, doc)) {
                runCatching { DocumentsContract.deleteDocument(resolver, doc) }
                record(context, false)
                return false
            }
            prune(context, tree, treeId)
            record(context, true)
            true
        } catch (e: Exception) {
            record(context, false)
            false
        }
    }

    // Deletes the oldest automatic backups. The names hold the date, so sorting the names sorts by time.
    private fun prune(context: Context, tree: Uri, treeId: String) {
        val resolver = context.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
        val found = mutableListOf<Pair<String, String>>()
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                if (name.startsWith(PREFIX) && name.endsWith(".zip")) found += c.getString(0) to name
            }
        }
        found.sortedByDescending { it.second }.drop(KEEP).forEach { (id, _) ->
            runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
        }
    }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        AutoBackup.backupOnce(applicationContext)
        Result.success()
    }
}
