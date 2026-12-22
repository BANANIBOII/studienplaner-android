package de.bananiboii.studienplaner.ui.todos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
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
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView

/**
 * Formular zum Anlegen und Ändern einer Aufgabe: Titel, Art (To-Do, Abgabe, Klausur),
 * Datum und optionales Fach. Löschen verschiebt die Aufgabe in den Papierkorb.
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
) {
    BackHandler(onBack = onBack)
    val backLabel = stringResource(R.string.settings_back)
    val title = stringResource(if (isNew) R.string.todo_new_title else R.string.todo_edit_title)

    if (!isNew && existing == null) {
        Column(modifier = modifier.fillMaxSize()) {
            TodoEditorHeader(title = title, backLabel = backLabel, onBack = onBack)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.todo_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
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
    var dateText by rememberSaveable { mutableStateOf(TodoEditLogic.formatDateForInput(existing)) }
    var module by rememberSaveable { mutableStateOf(existing?.module.orEmpty()) }
    var errors by remember { mutableStateOf(TodoFormErrors()) }
    var moduleMenuOpen by remember { mutableStateOf(false) }

    fun clearErrors() {
        if (errors.hasErrors) errors = TodoFormErrors()
    }

    val save: () -> Unit = {
        val validation = TodoEditLogic.validate(
            titleText = titleText,
            category = category,
            dateText = dateText,
            module = module,
            moduleOptions = options,
        )
        errors = validation.errors
        val draft = validation.draft
        if (draft != null) {
            onSave(TodoEditLogic.buildTodo(existing, draft))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        TodoEditorHeader(title = title, backLabel = backLabel, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    text = stringResource(R.string.todo_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TodoCategory.entries.forEach { option ->
                        val selected = option == category
                        val label = when (option) {
                            TodoCategory.TODO -> stringResource(R.string.task_group_todo)
                            TodoCategory.ABGABE -> stringResource(R.string.task_group_abgabe)
                            TodoCategory.KLAUSUR -> stringResource(R.string.task_group_klausur)
                        }
                        Surface(
                            onClick = {
                                categoryName = option.name
                                clearErrors()
                            },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.todo_module_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box {
                    OutlinedButton(
                        onClick = { moduleMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
private fun TodoEditorHeader(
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
