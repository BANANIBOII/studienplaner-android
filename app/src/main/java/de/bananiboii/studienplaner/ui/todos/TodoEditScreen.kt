package de.bananiboii.studienplaner.ui.todos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.EditorActionRow
import de.bananiboii.studienplaner.ui.components.EditorDeleteButton
import de.bananiboii.studienplaner.ui.components.NotFoundScreen
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.SubScreenHeader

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
        SubScreenHeader(title = title, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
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

            EditorActionRow(
                onCancel = onBack,
                onSave = save,
            )

            if (existing != null) {
                EditorDeleteButton(onDelete = { onDelete(existing.id) })
            }
        }
    }
}

