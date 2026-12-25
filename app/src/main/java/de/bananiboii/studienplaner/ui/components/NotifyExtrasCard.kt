package de.bananiboii.studienplaner.ui.components

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.reminders.BriefingSettings
import de.bananiboii.studienplaner.reminders.CustomReminder
import de.bananiboii.studienplaner.reminders.EventReminderLogic
import de.bananiboii.studienplaner.reminders.NotifySettings
import de.bananiboii.studienplaner.reminders.QuietSettings
import de.bananiboii.studienplaner.reminders.ReminderLogic
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import java.util.UUID

private val JS_DAY_ORDER = listOf(1, 2, 3, 4, 5, 6, 0)
private val JS_DAY_SHORT = mapOf(1 to "Mo", 2 to "Di", 3 to "Mi", 4 to "Do", 5 to "Fr", 6 to "Sa", 0 to "So")
private val WORKDAYS = setOf(1, 2, 3, 4, 5)

/**
 * Ruhezeit, Tagesbriefing und feste Erinnerungen wie `notifyDetailsUI` der Web-App.
 * Die Werte liegen in `settings.notify` (Web-Format) und werden mit der Cloud geteilt.
 */
@Composable
fun QuietBody(
    settings: NotifySettings,
    onQuietEnabledChange: (Boolean) -> Unit,
    onQuietFromChange: (Int) -> Unit,
    onQuietToChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val quiet = settings.quiet.normalized()
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.notify_quiet_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onQuietEnabledChange(!quiet.on) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(checked = quiet.on, onCheckedChange = onQuietEnabledChange)
                Text(
                    text = stringResource(R.string.notify_quiet_switch),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.notify_quiet_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (quiet.on) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.notify_quiet_from),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TimeButton(
                        minutes = quiet.fromMinutes,
                        enabled = true,
                        pickerTitle = stringResource(R.string.notify_quiet_from_picker),
                        onPick = onQuietFromChange,
                    )
                    Text(
                        text = stringResource(R.string.notify_quiet_bis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TimeButton(
                        minutes = quiet.toMinutes,
                        enabled = true,
                        pickerTitle = stringResource(R.string.notify_quiet_to_picker),
                        onPick = onQuietToChange,
                    )
                }
            }
        }
    }
}

@Composable
fun BriefingBody(
    settings: NotifySettings,
    preview: String?,
    onBriefingEnabledChange: (Boolean) -> Unit,
    onBriefingTimeChange: (Int) -> Unit,
    onPrepareBriefing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val briefing = settings.briefing.normalized()
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBriefingEnabledChange(!briefing.on) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(checked = briefing.on, onCheckedChange = onBriefingEnabledChange)
                Text(
                    text = stringResource(R.string.notify_briefing_switch),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            TimeRow(
                label = stringResource(R.string.notify_briefing_time_label),
                minutes = briefing.timeMinutes,
                enabled = briefing.on,
                pickerTitle = stringResource(R.string.notify_briefing_time_picker),
                onPick = onBriefingTimeChange,
            )
            Text(
                text = stringResource(R.string.notify_briefing_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (briefing.on && preview != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.notify_briefing_preview_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else if (!briefing.on) {
                Text(
                    text = stringResource(R.string.notify_briefing_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = onPrepareBriefing,
                modifier = Modifier.height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.notify_briefing_prepare))
            }
        }
    }
}

@Composable
fun CustomRemindersBody(
    settings: NotifySettings,
    onCustomSave: (CustomReminder) -> Unit,
    onCustomEnabledChange: (String, Boolean) -> Unit,
    onCustomDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingCustom by remember { mutableStateOf<CustomReminder?>(null) }
    var customDialogOpen by remember { mutableStateOf(false) }
    val customItems = settings.custom.filter { !it.briefing }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.notify_custom_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.notify_custom_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (customItems.isEmpty()) {
                Text(
                    text = stringResource(R.string.notify_custom_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                customItems.forEach { item ->
                    CustomReminderRow(
                        item = item,
                        onEnabledChange = { on -> onCustomEnabledChange(item.id, on) },
                        onEdit = {
                            editingCustom = item
                            customDialogOpen = true
                        },
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    editingCustom = null
                    customDialogOpen = true
                },
                modifier = Modifier.height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.notify_custom_new))
            }
        }
    }

    if (customDialogOpen) {
        CustomReminderDialog(
            existing = editingCustom,
            onDismiss = { customDialogOpen = false },
            onDelete = { item ->
                onCustomDelete(item.id)
                customDialogOpen = false
            },
            onSave = { item ->
                onCustomSave(item)
                customDialogOpen = false
            },
        )
    }
}

@Composable
private fun TimeButton(
    minutes: Int,
    enabled: Boolean,
    pickerTitle: String,
    onPick: (Int) -> Unit,
) {
    val context = LocalContext.current
    val normalized = minutes.coerceIn(0, 23 * 60 + 59)
    OutlinedButton(
        onClick = {
            val dialog = TimePickerDialog(
                context,
                { _, selectedHour, selectedMinute ->
                    onPick(selectedHour * 60 + selectedMinute)
                },
                normalized / 60,
                normalized % 60,
                true,
            )
            dialog.setTitle(pickerTitle)
            dialog.show()
        },
        enabled = enabled,
        modifier = Modifier.height(AppSpacing.buttonHeight),
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(NotifySettings.formatClock(normalized))
    }
}

@Composable
private fun TimeRow(
    label: String,
    minutes: Int,
    enabled: Boolean,
    pickerTitle: String,
    onPick: (Int) -> Unit,
) {
    val context = LocalContext.current
    val normalized = minutes.coerceIn(0, 23 * 60 + 59)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        OutlinedButton(
            onClick = {
                val dialog = TimePickerDialog(
                    context,
                    { _, selectedHour, selectedMinute ->
                        onPick(selectedHour * 60 + selectedMinute)
                    },
                    normalized / 60,
                    normalized % 60,
                    true,
                )
                dialog.setTitle(pickerTitle)
                dialog.show()
            },
            enabled = enabled,
            modifier = Modifier.height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(NotifySettings.formatClock(normalized))
        }
    }
}

@Composable
private fun CustomReminderRow(
    item: CustomReminder,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title.ifBlank { stringResource(R.string.notify_custom_title) },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val whenText = if (!item.date.isNullOrBlank()) {
                    stringResource(R.string.notify_custom_once_on, germanDate(item.date.orEmpty()))
                } else {
                    daysLabel(item.days)
                }
                val detail = buildString {
                    append(NotifySettings.formatClock(item.timeMinutes))
                    append(" · ")
                    append(whenText)
                    if (item.body.isNotBlank()) {
                        append(" · ")
                        append(item.body.trim())
                    }
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = item.on, onCheckedChange = onEnabledChange)
        }
        TextButton(onClick = onEdit, modifier = Modifier.height(36.dp)) {
            Text(stringResource(R.string.notify_custom_edit))
        }
    }
}

@Composable
private fun daysLabel(days: Set<Int>): String {
    if (days.isEmpty()) return stringResource(R.string.notify_custom_days_none)
    if (days.size == 7) return stringResource(R.string.notify_custom_days_all)
    if (days.containsAll(WORKDAYS) && days.size == WORKDAYS.size) {
        return stringResource(R.string.notify_custom_days_mf)
    }
    return JS_DAY_ORDER.filter { it in days }.joinToString(", ") { JS_DAY_SHORT.getValue(it) }
}

private fun germanDate(iso: String): String {
    val parts = iso.trim().split("-")
    return if (parts.size == 3) "${parts[2]}.${parts[1]}.${parts[0]}" else iso
}

@Composable
private fun CustomReminderDialog(
    existing: CustomReminder?,
    onDismiss: () -> Unit,
    onDelete: (CustomReminder) -> Unit,
    onSave: (CustomReminder) -> Unit,
) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember(existing?.id) { mutableStateOf(existing?.body.orEmpty()) }
    var once by remember(existing?.id) { mutableStateOf(existing?.date != null) }
    var dateText by remember(existing?.id) { mutableStateOf(existing?.date ?: EventEditLogic.todayIso()) }
    var days by remember(existing?.id) {
        mutableStateOf(
            if (existing != null && existing.date == null) existing.days else WORKDAYS,
        )
    }
    var timeText by remember(existing?.id) {
        mutableStateOf(NotifySettings.formatClock(existing?.timeMinutes ?: CustomReminder.DEFAULT_TIME))
    }
    var errorRes by remember(existing?.id) { mutableStateOf<Int?>(null) }

    fun toggleDay(day: Int) {
        days = if (day in days) days - day else days + day
        errorRes = null
    }

    fun save() {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            errorRes = R.string.notify_custom_err_title
            return
        }
        val timeMinutes = NotifySettings.parseClock(timeText)
        if (timeMinutes == null) {
            errorRes = R.string.notify_custom_err_time
            return
        }
        val dateIso = if (once) EventReminderLogic.normalizeIsoDate(dateText) else null
        if (once && dateIso == null) {
            errorRes = R.string.notify_custom_err_date
            return
        }
        if (!once && days.isEmpty()) {
            errorRes = R.string.notify_custom_err_days
            return
        }
        onSave(
            CustomReminder(
                id = existing?.id ?: "rem-${UUID.randomUUID()}",
                title = cleanTitle,
                body = body.trim(),
                timeMinutes = timeMinutes,
                days = if (once) emptySet() else days,
                date = dateIso,
                on = existing?.on ?: true,
                briefing = false,
                kw = existing?.kw,
            ),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing != null) R.string.notify_custom_edit_title else R.string.notify_custom_new_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorRes = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.notify_custom_title_label)) },
                    placeholder = { Text(stringResource(R.string.notify_custom_title_hint)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.notify_custom_body_label)) },
                    placeholder = { Text(stringResource(R.string.notify_custom_body_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                )
                SegmentedOptionRow(
                    options = listOf(true, false),
                    selected = once,
                    onSelect = {
                        once = it
                        errorRes = null
                    },
                    label = {
                        stringResource(
                            if (it) R.string.notify_custom_kind_once else R.string.notify_custom_kind_weekly,
                        )
                    },
                )
                if (once) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            errorRes = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.notify_custom_date_label)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                days = WORKDAYS
                                errorRes = null
                            },
                            shape = MaterialTheme.shapes.medium,
                        ) { Text(stringResource(R.string.notify_custom_mf)) }
                        OutlinedButton(
                            onClick = {
                                days = (0..6).toSet()
                                errorRes = null
                            },
                            shape = MaterialTheme.shapes.medium,
                        ) { Text(stringResource(R.string.notify_custom_all)) }
                    }
                    Text(
                        text = stringResource(R.string.notify_custom_days_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DayCheckRow(listOf(1, 2, 3, 4), days, ::toggleDay)
                    DayCheckRow(listOf(5, 6, 0), days, ::toggleDay)
                }
                OutlinedTextField(
                    value = timeText,
                    onValueChange = {
                        timeText = it
                        errorRes = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.notify_custom_time_label)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                errorRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::save) {
                Text(stringResource(R.string.notify_custom_save))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) {
                    TextButton(onClick = { onDelete(existing) }) {
                        Text(
                            text = stringResource(R.string.notify_custom_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.notify_custom_cancel))
                }
            }
        },
    )
}

@Composable
private fun DayCheckRow(
    order: List<Int>,
    days: Set<Int>,
    onToggle: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        order.forEach { day ->
            Row(
                modifier = Modifier
                    .clickable { onToggle(day) }
                    .padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = day in days,
                    onCheckedChange = { onToggle(day) },
                )
                Text(
                    text = JS_DAY_SHORT.getValue(day),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
