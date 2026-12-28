package de.bananiboii.studienplaner.ui.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.CancelRangeEdit
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.EventReminder
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.reminders.EventReminderLogic
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.EditorActionRow
import de.bananiboii.studienplaner.ui.components.EditorDeleteButton
import de.bananiboii.studienplaner.ui.components.NotFoundScreen
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.week.WeekLogic

/**
 * Formular zum Anlegen und Ändern eines Termins (nur diese Felder: Fachtag, Von/Bis, Raum,
 * Fach aus der Modulliste, kurze Notiz). Löschen verschiebt den Termin in den Papierkorb.
 */
@Composable
fun EventEditScreen(
    existing: Event?,
    isNew: Boolean,
    modules: Map<String, Module>,
    allEvents: List<Event> = emptyList(),
    onSave: (Event) -> Unit,
    onDelete: (String) -> Unit,
    onApplyCancelRange: (String, CancelRangeEdit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val title = stringResource(if (isNew) R.string.event_new_title else R.string.event_edit_title)

    if (!isNew && existing == null) {
        NotFoundScreen(
            title = title,
            message = stringResource(R.string.event_not_found),
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val options = remember(modules, existing?.name) {
        EventEditLogic.moduleOptions(modules, existing?.name)
    }
    val todayIso = remember { EventEditLogic.todayIso() }
    var subject by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var dateText by rememberSaveable {
        mutableStateOf(
            if (existing != null) {
                EventEditLogic.formatDateForInput(existing.date)
            } else {
                EventEditLogic.formatDateForInput(todayIso)
            },
        )
    }
    var startText by rememberSaveable {
        mutableStateOf(if (existing != null) EventEditLogic.formatTimeForInput(existing.start) else "08:00")
    }
    var endText by rememberSaveable {
        mutableStateOf(if (existing != null) EventEditLogic.formatTimeForInput(existing.end) else "09:00")
    }
    var roomText by rememberSaveable { mutableStateOf(existing?.room.orEmpty()) }
    var noteText by rememberSaveable { mutableStateOf(existing?.desc.orEmpty()) }
    var cancelled by rememberSaveable { mutableStateOf(existing?.cancelled == true) }
    var outageOpen by rememberSaveable { mutableStateOf(false) }
    var reminders by remember(existing?.id) { mutableStateOf(existing?.reminders.orEmpty()) }
    var reminderDialogOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<EventReminder?>(null) }
    var errors by remember { mutableStateOf(EventFormErrors()) }
    var subjectMenuOpen by remember { mutableStateOf(false) }

    fun clearErrors() {
        if (errors.hasErrors) errors = EventFormErrors()
    }

    val save: () -> Unit = {
        val validation = EventEditLogic.validate(
            subject = subject,
            moduleOptions = options,
            dateText = dateText,
            startText = startText,
            endText = endText,
            roomText = roomText,
            noteText = noteText,
            cancelled = cancelled,
        )
        errors = validation.errors
        val draft = validation.draft
        if (draft != null) {
            val built = EventEditLogic.buildEvent(existing, draft)
            val saved = if (existing != null) {
                built.copy(
                    reminders = if (reminders == existing.reminders.orEmpty()) existing.reminders else reminders,
                )
            } else {
                built
            }
            onSave(saved)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        SubScreenHeader(title = title, onBack = onBack)

        Column(
            modifier = Modifier
            .weight(1f)
            .widthIn(max = AppSpacing.wideContent)
            .fillMaxWidth()
            .align(Alignment.CenterHorizontally)
            .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.event_subject_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box {
                    OutlinedButton(
                        onClick = { subjectMenuOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        Text(
                            text = subject.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.event_subject_choose),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppIconView(AppIcon.CHEVRON_DOWN)
                    }
                    DropdownMenu(
                        expanded = subjectMenuOpen,
                        onDismissRequest = { subjectMenuOpen = false },
                    ) {
                        options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    subject = option
                                    subjectMenuOpen = false
                                    clearErrors()
                                },
                            )
                        }
                    }
                }
                if (errors.subject) {
                    Text(
                        text = stringResource(R.string.event_subject_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (options.isEmpty()) {
                    Text(
                        text = stringResource(R.string.event_subject_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = dateText,
                    onValueChange = {
                        dateText = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.event_date_label)) },
                    placeholder = { Text(stringResource(R.string.event_date_hint)) },
                    isError = errors.date,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.date) {
                    Text(
                        text = stringResource(R.string.event_date_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = {
                            startText = it
                            clearErrors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.event_start_label)) },
                        placeholder = { Text(stringResource(R.string.event_time_hint)) },
                        isError = errors.start,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (errors.start) {
                        Text(
                            text = stringResource(R.string.event_time_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = endText,
                        onValueChange = {
                            endText = it
                            clearErrors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.event_end_label)) },
                        placeholder = { Text(stringResource(R.string.event_time_hint)) },
                        isError = errors.end || errors.endBeforeStart,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (errors.end) {
                        Text(
                            text = stringResource(R.string.event_time_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else if (errors.endBeforeStart) {
                        Text(
                            text = stringResource(R.string.event_end_before_start),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { cancelled = !cancelled },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = cancelled,
                    onCheckedChange = { cancelled = it },
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.event_cancelled_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (existing != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { outageOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.event_outage_open))
                    }
                    Text(
                        text = stringResource(R.string.event_outage_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = roomText,
                onValueChange = {
                    roomText = it
                    clearErrors()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.event_room_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = {
                    noteText = it
                    clearErrors()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.event_note_label)) },
                minLines = 2,
                maxLines = 4,
                shape = MaterialTheme.shapes.medium,
            )

            if (existing != null) {
                EventRemindersSection(
                    event = existing,
                    otherEvents = allEvents.filter { it.id != existing.id },
                    reminders = reminders,
                    onToggle = { rule, on ->
                        reminders = EventReminderLogic.setEnabled(reminders, rule.id, on)
                    },
                    onAdd = {
                        editingReminder = null
                        reminderDialogOpen = true
                    },
                    onEdit = { rule ->
                        editingReminder = rule
                        reminderDialogOpen = true
                    },
                )
            }

            EditorActionRow(
                onCancel = onBack,
                onSave = save,
            )

            if (existing != null) {
                EditorDeleteButton(onDelete = { onDelete(existing.id) })
            }
        }
    }

    if (outageOpen && existing != null) {
        OutageDialog(
            event = existing,
            onDismiss = { outageOpen = false },
            onApply = { edit ->
                outageOpen = false
                onApplyCancelRange(existing.id, edit)
            },
        )
    }

    if (reminderDialogOpen) {
        EventReminderDialog(
            existing = editingReminder,
            onDismiss = { reminderDialogOpen = false },
            onDelete = { rule ->
                reminders = EventReminderLogic.remove(reminders, rule.id)
                reminderDialogOpen = false
            },
            onSave = { rule ->
                reminders = EventReminderLogic.upsert(reminders, rule)
                reminderDialogOpen = false
            },
        )
    }
}

/** Dialog „Ausfall eintragen“ wie in der Web-App: Von/Bis, Aktion und optional ein Ersatztermin. */
@Composable
private fun OutageDialog(
    event: Event,
    onDismiss: () -> Unit,
    onApply: (CancelRangeEdit) -> Unit,
) {
    var cancel by remember { mutableStateOf(true) }
    var vonText by remember { mutableStateOf(EventEditLogic.formatDateForInput(event.date)) }
    var bisText by remember { mutableStateOf(EventEditLogic.formatDateForInput(event.date)) }
    var ersatzDatumText by remember { mutableStateOf("") }
    var ersatzUhrzeitText by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf(CancelRangeErrors()) }

    fun clearErrors() {
        if (errors.hasErrors) errors = CancelRangeErrors()
    }

    val apply: () -> Unit = {
        val validation = EventEditLogic.validateCancelRange(
            event = event,
            cancel = cancel,
            vonText = vonText,
            bisText = bisText,
            ersatzDatumText = ersatzDatumText,
            ersatzUhrzeitText = ersatzUhrzeitText,
        )
        errors = validation.errors
        validation.draft?.let(onApply)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.event_outage_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.event_outage_subtitle,
                        event.name,
                        WeekLogic.formatTime(event.start),
                        WeekLogic.formatTime(event.end),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedOptionRow(
                    options = listOf(true, false),
                    selected = cancel,
                    onSelect = { chosen ->
                        cancel = chosen
                        clearErrors()
                    },
                    label = { chosen ->
                        stringResource(
                            if (chosen) R.string.event_outage_mode_cancel else R.string.event_outage_mode_restore,
                        )
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = vonText,
                            onValueChange = {
                                vonText = it
                                clearErrors()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.event_outage_from)) },
                            placeholder = { Text(stringResource(R.string.event_date_hint)) },
                            isError = errors.von,
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                        if (errors.von) {
                            Text(
                                text = stringResource(R.string.event_date_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = bisText,
                            onValueChange = {
                                bisText = it
                                clearErrors()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.event_outage_to)) },
                            placeholder = { Text(stringResource(R.string.event_date_hint)) },
                            isError = errors.bis,
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                        if (errors.bis) {
                            Text(
                                text = stringResource(R.string.event_date_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.event_outage_range_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (cancel) {
                    Text(
                        text = stringResource(R.string.event_outage_replacement_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = ersatzDatumText,
                                onValueChange = {
                                    ersatzDatumText = it
                                    clearErrors()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.event_outage_replacement_date)) },
                                placeholder = { Text(stringResource(R.string.event_date_hint)) },
                                isError = errors.ersatzDatum,
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                            )
                            if (errors.ersatzDatum) {
                                Text(
                                    text = stringResource(R.string.event_date_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = ersatzUhrzeitText,
                                onValueChange = {
                                    ersatzUhrzeitText = it
                                    clearErrors()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.event_outage_replacement_time)) },
                                placeholder = { Text(stringResource(R.string.event_time_hint)) },
                                isError = errors.ersatzUhrzeit,
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                            )
                            if (errors.ersatzUhrzeit) {
                                Text(
                                    text = stringResource(R.string.event_time_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = apply) {
                Text(stringResource(R.string.event_outage_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.event_cancel))
            }
        },
    )
}

