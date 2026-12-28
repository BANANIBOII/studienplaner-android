package de.bananiboii.studienplaner.ui.todos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Subtask
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.EditorActionRow
import de.bananiboii.studienplaner.ui.components.EditorDeleteButton
import de.bananiboii.studienplaner.ui.components.NotFoundScreen
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.events.EventEditLogic

/**
 * Formular zum Anlegen und Ändern eines Eintrags wie `todoFormUI` der Web-App: Titel, Modul
 * (optional), Art (To-Do, Klausur, Abgabe), Priorität (hoch, mittel, niedrig), Datum, Bis
 * (optional), Uhrzeit, Dauer in Minuten und Unteraufgaben (bei gespeicherten Einträgen;
 * Änderungen daran werden wie im Web sofort gespeichert). Löschen verschiebt den Eintrag nach
 * Rückfrage in den Papierkorb.
 */
@Composable
fun TodoEditScreen(
    existing: Todo?,
    isNew: Boolean,
    modules: Map<String, Module>,
    onSave: (Todo) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onUpdateSubs: ((Todo) -> Unit)? = null,
    initialDateIso: String? = null,
) {
    BackHandler(onBack = onBack)
    val title = stringResource(if (isNew) R.string.todo_new_title else R.string.todo_edit_title)

    if (!isNew && existing == null) {
        NotFoundScreen(
            title = title,
            message = stringResource(R.string.todo_not_found),
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val options = remember(modules, existing?.module) {
        TodoEditLogic.moduleOptions(modules, existing?.module)
    }
    var titleText by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var categoryName by rememberSaveable {
        mutableStateOf(TodoEditLogic.categoryOf(existing?.type).name)
    }
    val category = TodoCategory.valueOf(categoryName)
    var priorityName by rememberSaveable {
        mutableStateOf(TodoEditLogic.formatPriorityForInput(existing))
    }
    // Neue Einträge aus dem Kalender übernehmen den gewählten Tag (Web: `openTodoModal(null, date)`).
    var dateText by rememberSaveable {
        mutableStateOf(
            if (existing == null && initialDateIso != null) {
                EventEditLogic.formatDateForInput(initialDateIso)
            } else {
                TodoEditLogic.formatDateForInput(existing)
            },
        )
    }
    var endDateText by rememberSaveable { mutableStateOf(TodoEditLogic.formatEndDateForInput(existing)) }
    var timeText by rememberSaveable { mutableStateOf(TodoEditLogic.formatTimeForInput(existing)) }
    var durationText by rememberSaveable { mutableStateOf(TodoEditLogic.formatDurationForInput(existing)) }
    var module by rememberSaveable { mutableStateOf(existing?.module.orEmpty()) }
    var subs by remember(existing?.id) { mutableStateOf(existing?.subs.orEmpty()) }
    var newSubText by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf(TodoFormErrors()) }
    var moduleMenuOpen by remember { mutableStateOf(false) }
    var deleteConfirm by remember { mutableStateOf(false) }

    fun clearErrors() {
        if (errors.hasErrors) errors = TodoFormErrors()
    }

    val updateSubs: (List<Subtask>) -> Unit = { next ->
        subs = next
        if (existing != null) onUpdateSubs?.invoke(existing.copy(subs = next))
    }

    val addSub: () -> Unit = {
        val sub = TodoEditLogic.newSubtask(newSubText)
        if (sub != null) {
            updateSubs(subs + sub)
            newSubText = ""
        }
    }

    val save: () -> Unit = {
        val validation = TodoEditLogic.validate(
            titleText = titleText,
            category = category,
            dateText = dateText,
            module = module,
            moduleOptions = options,
            priority = priorityName,
            endDateText = endDateText,
            timeText = timeText,
            durationText = durationText,
        )
        errors = validation.errors
        val draft = validation.draft
        if (draft != null) {
            val built = TodoEditLogic.buildTodo(existing, draft)
            val finalTodo = if (existing != null && subs != existing.subs.orEmpty()) {
                built.copy(subs = subs)
            } else {
                built
            }
            onSave(finalTodo)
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
                OutlinedTextField(
                    value = titleText,
                    onValueChange = {
                        titleText = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.todo_title_label)) },
                    isError = errors.title,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.title) {
                    Text(
                        text = stringResource(R.string.todo_title_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.todo_module_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box {
                    OutlinedButton(
                        onClick = { moduleMenuOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        Text(
                            text = module.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.todo_module_choose),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppIconView(AppIcon.CHEVRON_DOWN)
                    }
                    DropdownMenu(
                        expanded = moduleMenuOpen,
                        onDismissRequest = { moduleMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.todo_module_choose)) },
                            onClick = {
                                module = ""
                                moduleMenuOpen = false
                                clearErrors()
                            },
                        )
                        options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    module = option
                                    moduleMenuOpen = false
                                    clearErrors()
                                },
                            )
                        }
                    }
                }
                if (errors.module) {
                    Text(
                        text = stringResource(R.string.todo_module_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.todo_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedOptionRow(
                    options = TodoCategory.entries,
                    selected = category,
                    onSelect = { option ->
                        categoryName = option.name
                        clearErrors()
                    },
                    label = { option ->
                        stringResource(
                            when (option) {
                                TodoCategory.TODO -> R.string.task_group_todo
                                TodoCategory.ABGABE -> R.string.task_group_abgabe
                                TodoCategory.KLAUSUR -> R.string.task_group_klausur
                            },
                        )
                    },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.todo_priority_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedOptionRow(
                    options = TodoEditLogic.PRIORITIES,
                    selected = priorityName,
                    onSelect = { option -> priorityName = option },
                    label = { option -> stringResource(priorityLabelRes(option)) },
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            clearErrors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.todo_date_label)) },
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = endDateText,
                        onValueChange = {
                            endDateText = it
                            clearErrors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.todo_end_date_label)) },
                        placeholder = { Text(stringResource(R.string.event_date_hint)) },
                        isError = errors.endDate,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (errors.endDate) {
                        Text(
                            text = stringResource(R.string.event_date_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = {
                            timeText = it
                            clearErrors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.todo_time_label)) },
                        placeholder = { Text(stringResource(R.string.event_time_hint)) },
                        isError = errors.time,
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (errors.time) {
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
                        value = durationText,
                        onValueChange = { durationText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.todo_duration_label)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }

            if (existing != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (subs.isEmpty()) {
                            stringResource(R.string.todo_subs_label)
                        } else {
                            stringResource(R.string.todo_subs_count, subs.count { it.done }, subs.size)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val muted = MaterialTheme.colorScheme.onSurfaceVariant
                    val removeLabel = stringResource(R.string.todo_subs_remove)
                    subs.forEach { sub ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = sub.done,
                                onCheckedChange = { checked ->
                                    updateSubs(
                                        subs.map { item ->
                                            if (item.id == sub.id) item.copy(done = checked) else item
                                        },
                                    )
                                },
                            )
                            Text(
                                text = sub.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (sub.done) TextDecoration.LineThrough else null,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { updateSubs(subs.filterNot { it.id == sub.id }) }
                                    .semantics { contentDescription = removeLabel },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "×",
                                    fontSize = 20.sp,
                                    color = muted,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newSubText,
                            onValueChange = { newSubText = it.take(TodoEditLogic.MAX_SUBTASK_TITLE) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.todo_subs_add_hint), fontSize = 13.sp) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addSub() }),
                        )
                        OutlinedButton(
                            onClick = { addSub() },
                            modifier = Modifier.height(AppSpacing.buttonHeight),
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.todo_subs_add),
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.todo_subs_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            EditorActionRow(
                onCancel = onBack,
                onSave = save,
            )

            if (existing != null) {
                EditorDeleteButton(onDelete = { deleteConfirm = true })
            }
        }
    }

    if (deleteConfirm && existing != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirm = false },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.todo_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteConfirm = false
                        onDelete(existing.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirm = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

private fun priorityLabelRes(priority: String): Int = when (priority) {
    "hoch" -> R.string.todo_priority_high
    "niedrig" -> R.string.todo_priority_low
    else -> R.string.todo_priority_medium
}
