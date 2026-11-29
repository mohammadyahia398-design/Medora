package com.example.medora.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.medora.R
import com.example.medora.backup.AutoBackup
import com.example.medora.data.AnkiPorter
import com.example.medora.ui.components.MedoraButton
import com.example.medora.ui.components.MedoraOutlinedButton
import com.example.medora.ui.components.MedoraSwitch
import com.example.medora.ui.components.MedoraTextTabs
import com.example.medora.ui.icons.MedoraIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

// Settings card: automatic backup to a folder (every day or every week).
@Composable
fun AutoBackupCard() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AutoBackup.isEnabled(context)) }
    var folder by remember { mutableStateOf(AutoBackup.folder(context)) }
    var days by remember { mutableStateOf(AutoBackup.days(context)) }
    var started by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            AutoBackup.setFolder(context, uri)
            folder = uri.toString()
            AutoBackup.enable(context)
            enabled = true
        }
    }

    SettingsGroup(title = stringResource(R.string.b12_auto_title)) {
        Text(stringResource(R.string.b12_auto_hint, AutoBackup.KEEP), style = MaterialTheme.typography.bodySmall)
        SettingsRow(
            icon = MedoraIcons.Share,
            title = stringResource(R.string.b12_auto_enable),
            toneIndex = 2,
            trailing = {
                MedoraSwitch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        if (on) {
                            if (folder == null) {
                                picker.launch(null)
                            } else {
                                AutoBackup.enable(context)
                                enabled = true
                            }
                        } else {
                            AutoBackup.disable(context)
                            enabled = false
                        }
                    },
                )
            },
        )
        MedoraTextTabs(
            titles = listOf(stringResource(R.string.b12_auto_daily), stringResource(R.string.b12_auto_weekly)),
            selected = if (days == 7) 1 else 0,
            onSelect = {
                days = if (it == 1) 7 else 1
                AutoBackup.setDays(context, days)
            },
        )
        val saved = folder
        if (saved != null) {
            val label = Uri.parse(saved).lastPathSegment.orEmpty()
            Text(stringResource(R.string.b12_auto_folder, label), style = MaterialTheme.typography.bodyMedium)
        }
        MedoraOutlinedButton(
            text = stringResource(R.string.b12_auto_choose),
            onClick = { picker.launch(null) },
            modifier = Modifier.fillMaxWidth(),
        )
        val last = AutoBackup.lastAt(context)
        if (last > 0L) {
            val whenText = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last))
            val res = if (AutoBackup.lastOk(context)) R.string.b12_auto_last_ok else R.string.b12_auto_last_fail
            Text(stringResource(res, whenText), style = MaterialTheme.typography.bodyMedium)
        }
        if (saved != null) {
            MedoraButton(
                text = stringResource(R.string.b12_auto_now),
                onClick = {
                    AutoBackup.runNow(context)
                    started = true
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (started) Text(stringResource(R.string.b12_auto_started), style = MaterialTheme.typography.bodyMedium)
    }
}

// Settings card: import from Anki (.apkg or text) and export a text file Anki can import.
@Composable
fun AnkiCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var msgRes by remember { mutableStateOf<Int?>(null) }
    var msgCount by remember { mutableStateOf(0) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) { AnkiPorter.import(context, uri) }
                when (result.fail) {
                    AnkiPorter.Fail.NONE -> {
                        msgCount = result.cards
                        msgRes = R.string.b12_anki_imported
                    }
                    AnkiPorter.Fail.UNSUPPORTED -> msgRes = R.string.b12_anki_unsupported
                    AnkiPorter.Fail.EMPTY -> msgRes = R.string.b12_anki_empty
                    AnkiPorter.Fail.ERROR -> msgRes = R.string.b12_anki_failed
                }
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            scope.launch {
                val n = withContext(Dispatchers.IO) { AnkiPorter.export(context, uri) }
                if (n >= 0) {
                    msgCount = n
                    msgRes = R.string.b12_anki_exported
                } else {
                    msgRes = R.string.b12_anki_export_failed
                }
            }
        }
    }

    SettingsGroup(title = stringResource(R.string.b12_anki_title)) {
        Text(stringResource(R.string.b12_anki_hint), style = MaterialTheme.typography.bodySmall)
        MedoraButton(
            text = stringResource(R.string.b12_anki_import),
            onClick = { importLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
        )
        MedoraOutlinedButton(
            text = stringResource(R.string.b12_anki_export),
            onClick = { exportLauncher.launch("medora-anki.txt") },
            modifier = Modifier.fillMaxWidth(),
        )
        msgRes?.let { Text(stringResource(it, msgCount), style = MaterialTheme.typography.bodyMedium) }
    }
}
