package de.bananiboii.studienplaner.ui.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView

/**
 * Formular zum Anlegen und Ändern eines Termins (nur diese Felder: Fachtag, Von/Bis, Raum,
 * Fach aus der Modulliste, kurze Notiz). Löschen verschiebt den Termin in den Papierkorb.
 */
@Composable
fun EventEditScreen(
    existing: Event?,
    isNew: Boolean,
    modules: Map<String, Module>,
    onSave: (Event) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val backLabel = stringResource(R.string.settings_back)
    val title = stringResource(if (isNew) R.string.event_new_title else R.string.event_edit_title)

    if (!isNew && existing == null) {
        Column(modifier = modifier.fillMaxSize()) {
            EventEditorHeader(title = title, backLabel = backLabel, onBack = onBack)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.event_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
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
        )
        errors = validation.errors
        val draft = validation.draft
        if (draft != null) {
            onSave(EventEditLogic.buildEvent(existing, draft))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        EventEditorHeader(title = title, backLabel = backLabel, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.event_cancel))
                }
                Button(
                    onClick = save,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.event_save))
                }
            }

            if (existing != null) {
                OutlinedButton(
                    onClick = { onDelete(existing.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun EventEditorHeader(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.semantics { contentDescription = backLabel },
        ) {
            AppIconView(AppIcon.CHEVRON_LEFT)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
