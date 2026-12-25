package de.bananiboii.studienplaner.ui.components

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.reminders.NotifyModuleOption
import de.bananiboii.studienplaner.reminders.NotifySettings
import de.bananiboii.studienplaner.reminders.ReminderLogic

/**
 * Modul-Erinnerungen wie `modNotifyUI` der Web-App: Vorwarnzeit für alle und je Modul an/aus
 * mit eigener Vorwarnzeit. Die Werte liegen in `settings.notify` und werden mit der Cloud geteilt.
 */
@Composable
fun ModuleRemindersBody(
    settings: NotifySettings,
    modules: List<NotifyModuleOption>,
    onGlobalLeadChange: (Int) -> Unit,
    onModuleEnabledChange: (String, Boolean) -> Unit,
    onModuleLeadChange: (String, Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.module_reminders_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.module_reminders_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.module_reminders_lead_all),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                LeadDropdown(
                    current = settings.lead,
                    defaultLead = null,
                    onSelect = { value -> if (value != null) onGlobalLeadChange(value) },
                )
            }
            Text(
                text = stringResource(R.string.module_reminders_per_module),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            if (modules.isEmpty()) {
                Text(
                    text = stringResource(R.string.module_reminders_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                modules.forEachIndexed { index, module ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = module.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = module.on,
                                onCheckedChange = { checked -> onModuleEnabledChange(module.name, checked) },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.module_reminders_lead_module),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(12.dp))
                            LeadDropdown(
                                current = module.lead,
                                defaultLead = settings.lead,
                                onSelect = { value -> onModuleLeadChange(module.name, value) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Fristen am Morgen wie `fristenNotifyUI` der Web-App. */
@Composable
fun FristenBody(
    settings: NotifySettings,
    onFristenEnabledChange: (Boolean) -> Unit,
    onFristenTimeChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val fristenTimePickerTitle = stringResource(R.string.fristen_time_picker_title)
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.fristen_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onFristenEnabledChange(!settings.fristenOn) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(
                    checked = settings.fristenOn,
                    onCheckedChange = onFristenEnabledChange,
                )
                Text(
                    text = stringResource(R.string.fristen_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.fristen_time_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                val normalized = settings.fristenTimeMinutes.coerceIn(0, 23 * 60 + 59)
                OutlinedButton(
                    onClick = {
                        val dialog = TimePickerDialog(
                            context,
                            { _, selectedHour, selectedMinute ->
                                onFristenTimeChange(selectedHour * 60 + selectedMinute)
                            },
                            normalized / 60,
                            normalized % 60,
                            true,
                        )
                        dialog.setTitle(fristenTimePickerTitle)
                        dialog.show()
                    },
                    enabled = settings.fristenOn,
                    modifier = Modifier.height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(ReminderLogic.formatClock(settings.fristenTimeMinutes))
                }
            }
        }
    }
}

@Composable
private fun LeadDropdown(current: Int?, defaultLead: Int?, onSelect: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = if (current == null && defaultLead != null) {
        stringResource(R.string.module_reminders_default_lead, defaultLead)
    } else {
        stringResource(R.string.module_reminders_minutes, current ?: 0)
    }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Text(label, maxLines = 1)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (defaultLead != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.module_reminders_default_lead, defaultLead)) },
                    onClick = {
                        open = false
                        onSelect(null)
                    },
                )
            }
            leadOptions(current).forEach { value ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.module_reminders_minutes, value)) },
                    onClick = {
                        open = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

private fun leadOptions(current: Int?): List<Int> {
    val base = listOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180)
    return (base + listOfNotNull(current)).distinct().sorted()
}
