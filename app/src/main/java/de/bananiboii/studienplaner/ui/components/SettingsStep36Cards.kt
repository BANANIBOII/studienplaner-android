package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AccountDevice
import de.bananiboii.studienplaner.data.AppFont
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.FontScale
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.DevicesUiState
import de.bananiboii.studienplaner.ui.DiagnosticsLogic
import de.bananiboii.studienplaner.ui.DiagnosticsSnapshot
import de.bananiboii.studienplaner.ui.KeyStatus
import de.bananiboii.studienplaner.ui.KeyUiState
import de.bananiboii.studienplaner.ui.messageRes
import kotlin.math.roundToInt

/** „Schrift & Anzeige“ wie `seiteDarstUI` der Web-App: Schriftgröße, Schriftart, (Scrollbalken nur im Browser). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontDisplayCard(
    fontScale: Int,
    onFontScaleChange: (Int) -> Unit,
    font: AppFont,
    onFontChange: (AppFont) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sliderValue by remember(fontScale) { mutableStateOf(FontScale.normalize(fontScale).toFloat()) }
    val shown = FontScale.normalize(sliderValue.roundToInt())
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_font_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_font_scale_label, shown),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                valueRange = FontScale.MIN.toFloat()..FontScale.MAX.toFloat(),
                steps = ((FontScale.MAX - FontScale.MIN) / FontScale.STEP) - 1,
                onValueChangeFinished = {
                    val next = FontScale.normalize(sliderValue.roundToInt())
                    sliderValue = next.toFloat()
                    onFontScaleChange(next)
                },
            )
            Text(
                text = stringResource(R.string.settings_font_family_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppFont.entries.forEach { entry ->
                    FilterChip(
                        selected = font == entry,
                        onClick = { onFontChange(entry) },
                        label = { Text(entry.label) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryColorsCard(
    doc: UserData,
    onCategoryColorChange: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickKey by remember { mutableStateOf<String?>(null) }
    val keys = listOf(
        PlanSettings.CATEGORY_TODO to R.string.settings_category_todo,
        PlanSettings.CATEGORY_ABGABE to R.string.settings_category_abgabe,
        PlanSettings.CATEGORY_KLAUSUR to R.string.settings_category_klausur,
        PlanSettings.CATEGORY_DONE to R.string.settings_category_done,
    )
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_category_colors_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_category_colors_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            keys.forEach { (key, labelRes) ->
                ColorRow(
                    label = stringResource(labelRes),
                    value = PlanSettings.categoryColorHex(doc, key),
                    onClick = { pickKey = key },
                )
            }
        }
    }
    val editingKey = pickKey
    if (editingKey != null) {
        val label = keys.firstOrNull { it.first == editingKey }?.let { stringResource(it.second) }.orEmpty()
        ColorPickerDialog(
            title = stringResource(R.string.settings_category_color_picker, label),
            current = PlanSettings.categoryColorHex(doc, editingKey),
            onPick = { picked ->
                onCategoryColorChange(editingKey, picked ?: PlanSettings.defaultCategoryHex(editingKey))
                pickKey = null
            },
            onDismiss = { pickKey = null },
        )
    }
}

@Composable
fun PlanDisplayCard(
    planHead: String,
    zoomValue: Float,
    onPlanHeadChange: (String) -> Unit,
    onZoomCommit: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val head = if (planHead == "kompakt") "kompakt" else "normal"
    val percent = (PlanZoom.normalize(zoomValue) * 100f).roundToInt()
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_display_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_plan_head_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = head == "normal",
                    onClick = { onPlanHeadChange("normal") },
                    label = { Text(stringResource(R.string.settings_plan_head_normal)) },
                    shape = MaterialTheme.shapes.small,
                )
                FilterChip(
                    selected = head == "kompakt",
                    onClick = { onPlanHeadChange("kompakt") },
                    label = { Text(stringResource(R.string.settings_plan_head_compact)) },
                    shape = MaterialTheme.shapes.small,
                )
            }
            Text(
                text = stringResource(R.string.settings_plan_height_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = { onZoomCommit(PlanZoom.normalize(PlanZoom.normalize(zoomValue) - 0.1f)) },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(stringResource(R.string.settings_plan_zoom_minus))
                }
                Text(
                    text = stringResource(R.string.settings_plan_zoom_percent, percent),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedButton(
                    onClick = { onZoomCommit(PlanZoom.normalize(PlanZoom.normalize(zoomValue) + 0.1f)) },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(stringResource(R.string.settings_plan_zoom_plus))
                }
                OutlinedButton(
                    onClick = { onZoomCommit(PlanZoom.DEFAULT) },
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(stringResource(R.string.settings_plan_zoom_reset))
                }
            }
            Text(
                text = stringResource(R.string.settings_plan_display_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun IcsExportCard(
    doc: UserData?,
    onExport: () -> Unit,
    onImportReplace: (() -> Unit)? = null,
    onSyncIcs: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (doc == null) return
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_ics_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_ics_current, doc.events.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onImportReplace != null) {
                Text(
                    text = stringResource(R.string.settings_ics_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onImportReplace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_ics_replace))
                }
            }
            if (onSyncIcs != null) {
                OutlinedButton(
                    onClick = onSyncIcs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_ics_sync))
                }
            }
            val sync = doc.settings.icsSync
            if (sync != null) {
                val at = de.bananiboii.studienplaner.data.IcsImport.syncAt(sync)
                Text(
                    text = stringResource(
                        R.string.settings_ics_last_sync,
                        DiagnosticsLogic.formatShortAt(at),
                        de.bananiboii.studienplaner.data.IcsImport.syncName(sync).ifBlank { "Kalender" },
                        de.bananiboii.studienplaner.data.IcsImport.syncCount(sync, "added"),
                        de.bananiboii.studienplaner.data.IcsImport.syncCount(sync, "updated"),
                        de.bananiboii.studienplaner.data.IcsImport.syncCount(sync, "removed"),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_ics_export))
            }
            Text(
                text = stringResource(R.string.settings_ics_export_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun KiKeyCard(
    signedIn: Boolean,
    keyState: KeyUiState,
    onSaveKey: (String) -> Unit,
    onDeleteKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var keyInput by remember { mutableStateOf("") }
    var removeConfirm by remember { mutableStateOf(false) }
    val statusText = when {
        !signedIn -> stringResource(R.string.settings_ki_status_sign_in)
        keyState.status == KeyStatus.Loading -> stringResource(R.string.settings_ki_status_loading)
        keyState.status == KeyStatus.SignInRequired -> stringResource(R.string.settings_ki_status_sign_in)
        keyState.status == KeyStatus.None -> stringResource(R.string.settings_ki_status_none)
        keyState.status is KeyStatus.Saved -> stringResource(
            R.string.settings_ki_status_saved,
            DiagnosticsLogic.formatKeyDate(keyState.status.updatedAt),
        )
        else -> stringResource(R.string.settings_ki_status_error)
    }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_ki_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_ki_explain),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    placeholder = { Text(stringResource(R.string.settings_ki_placeholder)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val key = keyInput.trim()
                        if (key.isNotEmpty()) {
                            keyInput = ""
                            onSaveKey(key)
                        }
                    },
                    enabled = !keyState.busy && keyInput.trim().isNotEmpty(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_ki_save))
                }
            }
            OutlinedButton(
                onClick = { removeConfirm = true },
                enabled = signedIn && !keyState.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_ki_remove))
            }
        }
    }
    if (removeConfirm) {
        AlertDialog(
            onDismissRequest = { removeConfirm = false },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.settings_ki_remove_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    removeConfirm = false
                    onDeleteKey()
                }) {
                    Text(
                        text = stringResource(R.string.settings_ki_remove_confirm_button),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { removeConfirm = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

@Composable
fun DevicesCard(
    signedIn: Boolean,
    devicesState: DevicesUiState,
    onRefresh: () -> Unit,
    onSignOutDevice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDevice by remember { mutableStateOf<AccountDevice?>(null) }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_devices_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!signedIn) {
                Text(
                    text = stringResource(R.string.settings_devices_sign_in),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stringResource(R.string.settings_devices_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val list = devicesState.devices
                if (list != null) {
                    if (list.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_devices_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        list.forEach { device ->
                            DeviceRow(device = device, onSignOut = { confirmDevice = device })
                        }
                    }
                } else {
                    Text(
                        text = devicesState.error ?: stringResource(R.string.settings_devices_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !devicesState.loading,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(stringResource(R.string.settings_devices_refresh))
                }
            }
        }
    }
    val device = confirmDevice
    if (device != null) {
        AlertDialog(
            onDismissRequest = { confirmDevice = null },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.settings_devices_sign_out_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDevice = null
                    onSignOutDevice(device.id)
                }) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDevice = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

@Composable
private fun DeviceRow(device: AccountDevice, onSignOut: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (device.aktuell) {
                        stringResource(R.string.settings_devices_name_current, device.name)
                    } else {
                        device.name
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.settings_devices_times,
                        DiagnosticsLogic.formatDeviceTime(device.aktiv),
                        DiagnosticsLogic.formatDeviceTime(device.angelegt),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        if (device.push) R.string.settings_devices_push_active else R.string.settings_devices_push_none,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (device.push) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!device.aktuell) {
                OutlinedButton(onClick = onSignOut, shape = MaterialTheme.shapes.small) {
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }
    }
}

@Composable
fun DiagnoseCard(
    snapshot: DiagnosticsSnapshot,
    syncError: AuthFailure?,
    onSyncNow: () -> Unit,
    onSaveStand: () -> Unit,
    onReloadApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_diagnose_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.settings_diagnose_counts,
                    snapshot.events,
                    snapshot.todos,
                    snapshot.modules,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.settings_diagnose_notes,
                    snapshot.notes,
                    snapshot.topics,
                    snapshot.trash,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.settings_diagnose_storage,
                    snapshot.appKb,
                    snapshot.localKb,
                    snapshot.stands,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.settings_diagnose_sync,
                    stringResource(
                        if (snapshot.signedIn) R.string.settings_diagnose_signed_in else R.string.settings_diagnose_local_only,
                    ),
                    snapshot.lastSyncAtMillis?.let { DiagnosticsLogic.formatShortAt(it) }
                        ?: stringResource(R.string.settings_diagnose_never),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    R.string.settings_diagnose_connection,
                    stringResource(
                        if (snapshot.online) R.string.settings_diagnose_online else R.string.settings_diagnose_offline,
                    ),
                    if (snapshot.conflicts > 0) {
                        stringResource(R.string.settings_diagnose_conflicts_open, snapshot.conflicts)
                    } else {
                        stringResource(R.string.settings_diagnose_conflicts_none)
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (syncError != null) {
                Text(
                    text = stringResource(R.string.settings_diagnose_last_error),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(syncError.messageRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedButton(
                onClick = onSyncNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_diagnose_sync_now))
            }
            OutlinedButton(
                onClick = onSaveStand,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_diagnose_save_stand))
            }
            OutlinedButton(
                onClick = onReloadApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_diagnose_reload))
            }
        }
    }
}

@Composable
fun CloudCard(
    email: String?,
    isSigningIn: Boolean,
    authMessage: AuthFailure?,
    onSignIn: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var signOutConfirm by remember { mutableStateOf(false) }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_cloud_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (email != null) {
                Text(
                    text = stringResource(R.string.settings_cloud_signed_in, email),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_cloud_sync_now),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = { signOutConfirm = true },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(
                            text = stringResource(R.string.action_sign_out),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text(stringResource(R.string.login_email_label)) },
                    singleLine = true,
                    enabled = !isSigningIn,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text(stringResource(R.string.login_password_label)) },
                    singleLine = true,
                    enabled = !isSigningIn,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (authMessage != null) {
                    Text(
                        text = stringResource(authMessage.messageRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = { onSignIn(emailInput, passwordInput) },
                    enabled = !isSigningIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_cloud_sign_in))
                }
            }
        }
    }
    if (signOutConfirm) {
        AlertDialog(
            onDismissRequest = { signOutConfirm = false },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    signOutConfirm = false
                    onSignOut()
                }) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { signOutConfirm = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

@Composable
fun ResetAllCard(
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmStep by remember { mutableStateOf(0) }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_reset_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_reset_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { confirmStep = 1 },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_reset_button))
            }
        }
    }
    if (confirmStep > 0) {
        AlertDialog(
            onDismissRequest = { confirmStep = 0 },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = {
                Text(
                    stringResource(
                        if (confirmStep == 1) R.string.settings_reset_confirm_1 else R.string.settings_reset_confirm_2,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (confirmStep == 1) {
                        confirmStep = 2
                    } else {
                        confirmStep = 0
                        onResetAll()
                    }
                }) {
                    Text(
                        text = stringResource(R.string.settings_reset_confirm_button),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStep = 0 }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}
