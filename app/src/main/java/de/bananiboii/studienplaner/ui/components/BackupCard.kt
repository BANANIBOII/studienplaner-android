package de.bananiboii.studienplaner.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.BackupExportChoice
import de.bananiboii.studienplaner.data.BackupJson
import de.bananiboii.studienplaner.data.BackupParts
import de.bananiboii.studienplaner.data.DeviceDesign
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.isoUtcTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ALL_PARTS = setOf(BackupParts.PART_PLAN, BackupParts.PART_DESIGN, BackupParts.PART_SETTINGS)
private val IMPORT_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream")

private fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

private fun togglePart(current: Set<String>, key: String, checked: Boolean): Set<String> =
    if (checked) current + key else current - key

/**
 * „Sicherung“ wie in der Web-App: Backup speichern (JSON) mit Teilauswahl, Vollständige Kopie
 * und Backup wiederherstellen mit Rückfrage. Die Dateien laufen über den Android-Dateidialog.
 */
@Composable
fun BackupCard(
    doc: UserData,
    design: DeviceDesign,
    darkTheme: Boolean,
    onImport: (BackupParts, Set<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    var exportOpen by remember { mutableStateOf(false) }
    var exportSelected by remember { mutableStateOf(ALL_PARTS) }
    var exportError by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<BackupParts?>(null) }
    var importSelected by remember { mutableStateOf(emptySet<String>()) }
    var importError by remember { mutableStateOf(false) }
    var confirmApply by remember { mutableStateOf<Pair<BackupParts, Set<String>>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val createLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = pendingExportText
        pendingExportText = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        val ok = try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        } catch (_: Exception) {
            false
        }
        message = context.getString(if (ok) R.string.backup_saved else R.string.backup_save_failed)
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val parts = try {
            val text = context.contentResolver.openInputStream(uri)
                ?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw IllegalStateException()
            BackupJson.readBackup(text)
        } catch (_: Exception) {
            null
        }
        if (parts == null) {
            errorMessage = context.getString(R.string.backup_read_failed)
        } else if (parts.available.isEmpty()) {
            errorMessage = context.getString(R.string.backup_import_nothing)
        } else {
            pendingImport = parts
            importSelected = parts.available.toSet()
            importError = false
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(text = stringResource(R.string.backup_title))
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.backup_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        exportSelected = ALL_PARTS
                        exportError = false
                        exportOpen = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.backup_save))
                }
                OutlinedButton(
                    onClick = {
                        message = null
                        pendingExportText = BackupJson.exportFullCopy(doc, isoUtcTimestamp(System.currentTimeMillis()))
                        createLauncher.launch("studienplaner-${todayIso()}.json")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.backup_full_copy))
                }
                OutlinedButton(
                    onClick = { openLauncher.launch(IMPORT_TYPES) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.backup_restore))
                }
                message?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (exportOpen) {
        AlertDialog(
            onDismissRequest = { exportOpen = false },
            title = { Text(stringResource(R.string.backup_export_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.backup_export_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PartRow(
                        label = stringResource(R.string.backup_part_plan),
                        checked = BackupParts.PART_PLAN in exportSelected,
                        onChange = { checked ->
                            exportSelected = togglePart(exportSelected, BackupParts.PART_PLAN, checked)
                            exportError = false
                        },
                    )
                    PartRow(
                        label = stringResource(R.string.backup_part_design),
                        checked = BackupParts.PART_DESIGN in exportSelected,
                        onChange = { checked ->
                            exportSelected = togglePart(exportSelected, BackupParts.PART_DESIGN, checked)
                            exportError = false
                        },
                    )
                    PartRow(
                        label = stringResource(R.string.backup_part_settings),
                        checked = BackupParts.PART_SETTINGS in exportSelected,
                        onChange = { checked ->
                            exportSelected = togglePart(exportSelected, BackupParts.PART_SETTINGS, checked)
                            exportError = false
                        },
                    )
                    if (exportError) {
                        Text(
                            text = stringResource(R.string.backup_pick_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (exportSelected.isEmpty()) {
                        exportError = true
                    } else {
                        val choice = BackupExportChoice(
                            plan = BackupParts.PART_PLAN in exportSelected,
                            design = BackupParts.PART_DESIGN in exportSelected,
                            einstellungen = BackupParts.PART_SETTINGS in exportSelected,
                        )
                        pendingExportText = BackupJson.exportBackup(doc, design, darkTheme, choice)
                        exportOpen = false
                        message = null
                        createLauncher.launch("studienplaner-backup-${todayIso()}.json")
                    }
                }) {
                    Text(stringResource(R.string.backup_export_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { exportOpen = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    val importParts = pendingImport
    if (importParts != null) {
        val labels = importParts.available
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.backup_import_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (BackupParts.PART_PLAN in labels) {
                        PartRow(
                            label = stringResource(R.string.backup_part_plan),
                            checked = BackupParts.PART_PLAN in importSelected,
                            onChange = { checked ->
                                importSelected = togglePart(importSelected, BackupParts.PART_PLAN, checked)
                                importError = false
                            },
                        )
                    }
                    if (BackupParts.PART_DESIGN in labels) {
                        PartRow(
                            label = stringResource(R.string.backup_part_design),
                            checked = BackupParts.PART_DESIGN in importSelected,
                            onChange = { checked ->
                                importSelected = togglePart(importSelected, BackupParts.PART_DESIGN, checked)
                                importError = false
                            },
                        )
                    }
                    if (BackupParts.PART_SETTINGS in labels) {
                        PartRow(
                            label = stringResource(R.string.backup_part_settings),
                            checked = BackupParts.PART_SETTINGS in importSelected,
                            onChange = { checked ->
                                importSelected = togglePart(importSelected, BackupParts.PART_SETTINGS, checked)
                                importError = false
                            },
                        )
                    }
                    if (importError) {
                        Text(
                            text = stringResource(R.string.backup_pick_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (importSelected.isEmpty()) {
                        importError = true
                    } else {
                        confirmApply = importParts to importSelected
                        pendingImport = null
                    }
                }) {
                    Text(stringResource(R.string.backup_import_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    val applyRequest = confirmApply
    if (applyRequest != null) {
        AlertDialog(
            onDismissRequest = { confirmApply = null },
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = { Text(stringResource(R.string.backup_confirm_text)) },
            confirmButton = {
                Button(
                    onClick = {
                        onImport(applyRequest.first, applyRequest.second)
                        confirmApply = null
                        message = context.getString(R.string.backup_imported)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.backup_confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmApply = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    val errorText = errorMessage
    if (errorText != null) {
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text(stringResource(R.string.backup_restore)) },
            text = { Text(errorText) },
            confirmButton = {
                TextButton(onClick = { errorMessage = null }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun PartRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
