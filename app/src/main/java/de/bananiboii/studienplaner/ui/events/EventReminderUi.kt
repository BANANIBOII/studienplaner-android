package de.bananiboii.studienplaner.ui.events

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.EventReminder
import de.bananiboii.studienplaner.reminders.EventReminderLogic
import de.bananiboii.studienplaner.reminders.ReminderRepeat
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow

@Composable
internal fun reminderRepeatLabel(repeat: ReminderRepeat): String = stringResource(
    when (repeat) {
        ReminderRepeat.ONCE -> R.string.event_reminder_repeat_once
        ReminderRepeat.WEEKLY -> R.string.event_reminder_repeat_weekly
        ReminderRepeat.EVEN -> R.string.event_reminder_repeat_even
        ReminderRepeat.ODD -> R.string.event_reminder_repeat_odd
    },
)

/** Erinnerungen im Termin-Fenster wie `evReminderRowsUI` der Web-App: eigene und geerbte Regeln. */
@Composable
internal fun EventRemindersSection(
    event: Event,
    otherEvents: List<Event>,
    reminders: List<EventReminder>,
    onToggle: (EventReminder, Boolean) -> Unit,
    onAdd: () -> Unit,
    onEdit: (EventReminder) -> Unit,
) {
    val inherited = remember(otherEvents, event) {
        otherEvents.flatMap { src ->
            src.reminders.orEmpty()
                .filter { rule -> EventReminderLogic.ruleApplies(src, rule, event) }
                .map { rule -> src to rule }
        }
    }
    val fallbackTitle = event.name.ifBlank { stringResource(R.string.plan_kind_event) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.event_reminders_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (reminders.isEmpty() && inherited.isEmpty()) {
            Text(
                text = stringResource(R.string.event_reminders_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        reminders.forEach { rule ->
            val title = rule.title?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle
            val repeatText = reminderRepeatLabel(ReminderRepeat.of(rule.repeat))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.event_reminder_minutes_before,
                            rule.before ?: EventReminderLogic.DEFAULT_BEFORE_MINUTES,
                            repeatText,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = rule.on != false,
                    onCheckedChange = { on -> onToggle(rule, on) },
                )
                TextButton(onClick = { onEdit(rule) }) {
                    Text(stringResource(R.string.notify_custom_edit))
                }
            }
        }
        inherited.forEach { (src, rule) ->
            val title = rule.title?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle
            val repeatText = reminderRepeatLabel(ReminderRepeat.of(rule.repeat))
            val srcDate = remember(src.date) { EventEditLogic.formatDateForInput(src.date) }
            val detail = stringResource(
                R.string.event_reminder_minutes_before,
                rule.before ?: EventReminderLogic.DEFAULT_BEFORE_MINUTES,
                repeatText,
            ) + " · " + stringResource(
                R.string.event_reminder_inherited,
                srcDate,
                EventEditLogic.formatTimeForInput(src.start),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        OutlinedButton(
            onClick = onAdd,
            modifier = Modifier.height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.event_reminder_add))
        }
    }
}

/** Fenster für eine Erinnerung an einem Termin wie `evReminderUI` der Web-App. */
@Composable
internal fun EventReminderDialog(
    existing: EventReminder?,
    onDismiss: () -> Unit,
    onDelete: (EventReminder) -> Unit,
    onSave: (EventReminder) -> Unit,
) {
    var beforeText by remember(existing?.id) {
        mutableStateOf((existing?.before ?: EventReminderLogic.DEFAULT_BEFORE_MINUTES).toString())
    }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember(existing?.id) { mutableStateOf(existing?.body.orEmpty()) }
    var repeat by remember(existing?.id) { mutableStateOf(ReminderRepeat.of(existing?.repeat)) }
    var beforeError by remember(existing?.id) { mutableStateOf(false) }
    var titleError by remember(existing?.id) { mutableStateOf(false) }

    fun save() {
        val before = beforeText.trim().toIntOrNull()
        beforeError = before == null || before !in 0..EventReminderLogic.MAX_BEFORE_MINUTES
        titleError = title.trim().isEmpty()
        val validBefore = before
        if (beforeError || titleError || validBefore == null) return
        onSave(EventReminderLogic.buildReminder(existing, validBefore, title, body, repeat))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing != null) R.string.event_reminder_edit_title else R.string.event_reminder_new_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = beforeText,
                    onValueChange = {
                        beforeText = it
                        beforeError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.event_reminder_before_label)) },
                    isError = beforeError,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (beforeError) {
                    Text(
                        text = stringResource(R.string.event_reminder_before_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        titleError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.event_reminder_title_label)) },
                    placeholder = { Text(stringResource(R.string.event_reminder_title_hint)) },
                    isError = titleError,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (titleError) {
                    Text(
                        text = stringResource(R.string.event_reminder_title_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.event_reminder_body_label)) },
                    placeholder = { Text(stringResource(R.string.event_reminder_body_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                )
                Text(
                    text = stringResource(R.string.event_reminder_repeat_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedOptionRow(
                    options = ReminderRepeat.entries.toList(),
                    selected = repeat,
                    onSelect = { repeat = it },
                    label = { reminderRepeatLabel(it) },
                )
                Text(
                    text = stringResource(R.string.event_reminder_repeat_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = ::save) {
                Text(stringResource(R.string.event_reminder_save))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (existing != null) {
                    TextButton(onClick = { onDelete(existing) }) {
                        Text(
                            text = stringResource(R.string.event_reminder_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.event_reminder_cancel))
                }
            }
        },
    )
}
