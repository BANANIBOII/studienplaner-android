package de.bananiboii.studienplaner.ui.modules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.EditorActionRow
import de.bananiboii.studienplaner.ui.components.EditorDeleteButton
import de.bananiboii.studienplaner.ui.components.NotFoundScreen
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.week.WeekLogic

/**
 * Formular zum Anlegen und Ändern eines Moduls: Name, Farbe aus der Palette der Web-App,
 * ECTS, Note oder „noch offen“ und Archiv-Schalter. Löschen verschiebt das Modul in den Papierkorb.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModuleEditScreen(
    existingName: String?,
    existing: Module?,
    isNew: Boolean,
    modules: Map<String, Module>,
    settings: Settings = Settings(),
    events: List<Event> = emptyList(),
    onSave: (String, Module, String?) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val title = stringResource(if (isNew) R.string.module_new_title else R.string.module_edit_title)

    if (!isNew && existing == null) {
        NotFoundScreen(
            title = title,
            message = stringResource(R.string.module_not_found),
            onBack = onBack,
            modifier = modifier,
        )
        return
    }

    val palette = remember(existing?.color) { ModuleEditLogic.paletteFor(existing?.color) }
    var name by rememberSaveable { mutableStateOf(existingName.orEmpty()) }
    var color by rememberSaveable { mutableStateOf(ModuleEditLogic.initialColor(existing)) }
    var ectsText by rememberSaveable { mutableStateOf(ModuleEditLogic.formatNumberForInput(existing?.ects)) }
    var gradeOpen by rememberSaveable { mutableStateOf(ModuleEditLogic.gradeIsOpen(existing?.grade)) }
    var gradeText by rememberSaveable { mutableStateOf(ModuleEditLogic.formatGradeForInput(existing?.grade)) }
    var archived by rememberSaveable { mutableStateOf(existing?.archived == true) }
    val kinds = remember(settings) { ModuleLogic.kindList(settings) }
    var kind by rememberSaveable {
        mutableStateOf(
            if (existingName == null) "vl"
            else ModuleLogic.moduleKindOf(existingName, existing, events),
        )
    }
    var errors by remember { mutableStateOf(ModuleFormErrors()) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun clearErrors() {
        if (errors.hasErrors) errors = ModuleFormErrors()
    }

    val save: () -> Unit = {
        val validation = ModuleEditLogic.validate(
            nameText = name,
            color = color,
            ectsText = ectsText,
            gradeOpen = gradeOpen,
            gradeText = gradeText,
            archived = archived,
            existingName = existingName,
            modules = modules,
        )
        errors = validation.errors
        val draft = validation.draft
        if (draft != null) {
            val built = ModuleEditLogic.buildModule(existing, draft).copy(kind = kind)
            onSave(draft.name, built, existingName)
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
                    value = name,
                    onValueChange = {
                        name = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.module_name_label)) },
                    isError = errors.nameEmpty || errors.nameTaken,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.nameEmpty) {
                    Text(
                        text = stringResource(R.string.module_name_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (errors.nameTaken) {
                    Text(
                        text = stringResource(R.string.module_name_taken),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.module_kind_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    kinds.forEach { k ->
                        FilterChip(
                            selected = kind == k.id,
                            onClick = { kind = k.id },
                            label = { Text(k.label) },
                            shape = MaterialTheme.shapes.small,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.module_color_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    palette.forEach { option ->
                        val selected = option == color
                        Surface(
                            onClick = { color = option },
                            modifier = Modifier.size(42.dp),
                            shape = CircleShape,
                            color = Color(WeekLogic.parseColorArgb(option) ?: WeekLogic.FALLBACK_COLOR),
                            border = BorderStroke(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {}
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = ectsText,
                    onValueChange = {
                        ectsText = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.module_ects_label)) },
                    isError = errors.ects,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.ects) {
                    Text(
                        text = stringResource(R.string.module_ects_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.module_grade_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SegmentedOptionRow(
                    options = listOf(false, true),
                    selected = gradeOpen,
                    onSelect = { open ->
                        gradeOpen = open
                        clearErrors()
                    },
                    label = { open ->
                        stringResource(
                            if (open) R.string.module_grade_open else R.string.module_grade_label,
                        )
                    },
                )
                if (!gradeOpen) {
                    OutlinedTextField(
                        value = gradeText,
                        onValueChange = {
                            gradeText = it
                            clearErrors()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.module_grade_value_label)) },
                        isError = errors.grade,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (errors.grade) {
                        Text(
                            text = stringResource(R.string.module_grade_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.module_archived_label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = archived,
                    onCheckedChange = { archived = it },
                )
            }

            EditorActionRow(
                onCancel = onBack,
                onSave = save,
            )

            if (existing != null) {
                EditorDeleteButton(onDelete = { confirmDelete = true })
            }
        }
    }

    if (confirmDelete && existingName != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.module_delete_confirm_title)) },
            text = { Text(stringResource(R.string.module_delete_confirm_text, existingName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(existingName)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.module_delete_confirm_yes),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}
