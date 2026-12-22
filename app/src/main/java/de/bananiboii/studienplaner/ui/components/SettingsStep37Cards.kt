package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import de.bananiboii.studienplaner.data.AppFont
import de.bananiboii.studienplaner.data.BreakEntry
import de.bananiboii.studienplaner.data.DaySlotSetting
import de.bananiboii.studienplaner.data.DayTimeDesign
import de.bananiboii.studienplaner.data.DesignPresets
import de.bananiboii.studienplaner.data.LocalStand
import de.bananiboii.studienplaner.data.Preset
import de.bananiboii.studienplaner.data.SemesterSwitchOptions
import de.bananiboii.studienplaner.data.SettingsEdits
import de.bananiboii.studienplaner.data.SettingsKind
import de.bananiboii.studienplaner.data.UserData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatIsoDate(iso: String): String {
    val input = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val output = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)
    return runCatching { output.format(input.parse(iso)!!) }.getOrDefault(iso)
}

private fun isValidIsoDate(value: String): Boolean {
    if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) return false
    return runCatching {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val date = format.parse(value) ?: return@runCatching false
        format.format(date) == value
    }.getOrDefault(false)
}

private fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FontFamilyCard(
    font: AppFont,
    onFontChange: (AppFont) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_font_family_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_font_family_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayTimeCard(
    dynDay: Boolean,
    daySlots: List<DaySlotSetting?>,
    customPresets: List<Preset>,
    onDynDayChange: (Boolean) -> Unit,
    onSlotsChange: (List<DaySlotSetting?>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolved = DayTimeDesign.resolved(daySlots)
    val options = remember(customPresets) {
        DesignPresets.BUILTIN.mapIndexed { index, p -> "b:$index" to p.name } +
            customPresets.mapNotNull { p ->
                val id = p.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                "u:$id" to (p.name.orEmpty().ifBlank { id })
            }
    }
    var openSlot by remember { mutableStateOf(-1) }
    val activeIndex = remember { DayTimeDesign.slotIndex(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_day_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDynDayChange(!dynDay) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(checked = dynDay, onCheckedChange = { onDynDayChange(it) })
                Text(
                    text = stringResource(R.string.settings_day_toggle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.settings_day_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (dynDay) {
                val active = resolved[activeIndex]
                val activeName = DayTimeDesign.presetName(active.preset, customPresets) ?: active.preset
                Text(
                    text = stringResource(R.string.settings_day_active, "${DayTimeDesign.SLOTS[activeIndex].label} · $activeName"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            DayTimeDesign.SLOTS.forEachIndexed { index, slot ->
                val setting = resolved[index]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = slot.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.settings_day_hours, slot.from % 24, slot.to % 24),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { openSlot = if (openSlot == index) -1 else index },
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    text = DayTimeDesign.presetName(setting.preset, customPresets) ?: setting.preset,
                                    maxLines = 1,
                                )
                            }
                            DropdownMenu(
                                expanded = openSlot == index,
                                onDismissRequest = { openSlot = -1 },
                            ) {
                                options.forEach { (id, name) ->
                                    DropdownMenuItem(
                                        text = { Text(name) },
                                        onClick = {
                                            val next = resolved.toMutableList()
                                            next[index] = setting.copy(preset = id)
                                            onSlotsChange(next)
                                            openSlot = -1
                                        },
                                    )
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = !setting.dark,
                                onClick = {
                                    val next = resolved.toMutableList()
                                    next[index] = setting.copy(dark = false)
                                    onSlotsChange(next)
                                },
                                label = { Text(stringResource(R.string.settings_day_light)) },
                                shape = MaterialTheme.shapes.small,
                            )
                            FilterChip(
                                selected = setting.dark,
                                onClick = {
                                    val next = resolved.toMutableList()
                                    next[index] = setting.copy(dark = true)
                                    onSlotsChange(next)
                                },
                                label = { Text(stringResource(R.string.settings_day_dark)) },
                                shape = MaterialTheme.shapes.small,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SemesterCard(
    semester: String,
    onSemesterChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember(semester) { mutableStateOf(semester) }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_semester_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_semester_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            Button(
                onClick = { onSemesterChange(text) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_semester_save))
            }
        }
    }
}

@Composable
fun BreaksCard(
    breaks: List<BreakEntry>,
    onAddBreak: (String, String, String) -> Unit,
    onRemoveBreak: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf("") }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_breaks_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_breaks_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (breaks.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_breaks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            breaks.forEach { b ->
                val f = b.from.orEmpty()
                val t = b.to?.takeIf { it.isNotEmpty() } ?: f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = b.name.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (t == f) formatIsoDate(f) else "${formatIsoDate(f)} – ${formatIsoDate(t)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { b.id?.let(onRemoveBreak) }) {
                        Text(stringResource(R.string.settings_breaks_remove))
                    }
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(80)
                    error = false
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.settings_breaks_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = from,
                    onValueChange = {
                        from = it
                        error = false
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.settings_breaks_from)) },
                    placeholder = { Text("JJJJ-MM-TT") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = to,
                    onValueChange = {
                        to = it
                        error = false
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text(stringResource(R.string.settings_breaks_to)) },
                    placeholder = { Text("JJJJ-MM-TT") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
            }
            if (error) {
                Text(
                    text = stringResource(R.string.settings_breaks_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = {
                    val f = from.trim()
                    val t = to.trim().ifEmpty { f }
                    if (name.trim().isEmpty() || !isValidIsoDate(f) || !isValidIsoDate(t) || t < f) {
                        error = true
                    } else {
                        onAddBreak(name.trim(), f, t)
                        name = ""
                        from = ""
                        to = ""
                        error = false
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_breaks_add))
            }
        }
    }
}

@Composable
fun KindsCard(
    kinds: List<SettingsKind>,
    onRenameKind: (String, String) -> Unit,
    onDeleteKind: (String) -> Unit,
    onAddKind: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var drafts by remember(kinds) { mutableStateOf(kinds.associate { it.id to it.label }) }
    var newLabel by remember { mutableStateOf("") }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_kinds_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_kinds_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            kinds.forEach { kind ->
                val draft = drafts[kind.id] ?: kind.label
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { value ->
                            drafts = drafts + (kind.id to value.take(40))
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.settings_kinds_name_label)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (draft.trim().isNotEmpty() && draft.trim() != kind.label) {
                        TextButton(onClick = { onRenameKind(kind.id, draft.trim()) }) {
                            Text(stringResource(R.string.settings_kinds_apply))
                        }
                    }
                    TextButton(
                        onClick = { onDeleteKind(kind.id) },
                        enabled = kinds.size > 1,
                    ) {
                        Text(stringResource(R.string.settings_kinds_delete))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = newLabel,
                    onValueChange = { newLabel = it.take(40) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.settings_kinds_new_placeholder)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                Button(
                    onClick = {
                        if (newLabel.trim().isNotEmpty()) {
                            onAddKind(newLabel.trim())
                            newLabel = ""
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_kinds_add))
                }
            }
            Text(
                text = stringResource(R.string.settings_kinds_keep_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CountRow(label: String, value: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(text = value.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun SemesterSwitchCard(
    doc: UserData,
    onApply: (SemesterSwitchOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semester = doc.settings.semester.orEmpty()
    var stichtag by remember { mutableStateOf(todayIso()) }
    var neu by remember(semester) { mutableStateOf(SettingsEdits.nextSemesterLabel(semester).ifEmpty { semester }) }
    var termine by remember { mutableStateOf(true) }
    var erledigt by remember { mutableStateOf(true) }
    var offen by remember { mutableStateOf(false) }
    var archiv by remember { mutableStateOf(true) }
    var papierkorb by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    val dateValid = isValidIsoDate(stichtag.trim())
    val stand = remember(doc, stichtag, dateValid) {
        if (dateValid) SettingsEdits.semesterStand(doc, stichtag.trim()) else null
    }
    val parts = buildList {
        if (stand != null) {
            if (termine && stand.termine > 0) add("${stand.termine} Termine")
            if (erledigt && stand.erledigt > 0) add("${stand.erledigt} erledigte To-Dos")
            if (offen && stand.offen > 0) add("${stand.offen} offene To-Dos")
            if (archiv && stand.module.isNotEmpty()) add("${stand.module.size} Module archivieren")
            if (papierkorb && stand.papierkorb > 0) add("Papierkorb leeren")
        }
    }
    val label = neu.trim()
    val active = dateValid && (parts.isNotEmpty() || label.isNotEmpty())

    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_switch_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_switch_until),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_switch_current, semester.ifBlank { "—" }),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
                value = stichtag,
                onValueChange = { stichtag = it.take(10) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_switch_date)) },
                placeholder = { Text("JJJJ-MM-TT") },
                singleLine = true,
                isError = !dateValid,
                shape = MaterialTheme.shapes.medium,
            )
            if (!dateValid) {
                Text(
                    text = stringResource(R.string.settings_switch_date_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (stand != null) {
                CountRow(stringResource(R.string.settings_switch_events), stand.termine)
                CountRow(stringResource(R.string.settings_switch_done_todos), stand.erledigt)
                CountRow(stringResource(R.string.settings_switch_open_todos), stand.offen)
                CountRow(stringResource(R.string.settings_switch_modules), stand.module.size)
                CountRow(stringResource(R.string.settings_switch_trash), stand.papierkorb)
            }
            Text(
                text = stringResource(R.string.settings_switch_new),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
                value = neu,
                onValueChange = { neu = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_switch_label)) },
                placeholder = { Text("z. B. SoSe 2027") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            CheckRow(stringResource(R.string.settings_switch_remove_events), termine) { termine = it }
            CheckRow(stringResource(R.string.settings_switch_remove_done), erledigt) { erledigt = it }
            CheckRow(stringResource(R.string.settings_switch_remove_open), offen) { offen = it }
            CheckRow(
                stringResource(R.string.settings_switch_archive, stand?.module?.size ?: 0),
                archiv,
            ) { archiv = it }
            CheckRow(
                stringResource(R.string.settings_switch_clear_trash, stand?.papierkorb ?: 0),
                papierkorb,
            ) { papierkorb = it }
            Button(
                onClick = { confirm = true },
                enabled = active,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_switch_apply))
            }
            Text(
                text = stringResource(R.string.settings_switch_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_switch_backup_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (confirm) {
        val teile = parts.joinToString(", ").ifEmpty { stringResource(R.string.settings_switch_confirm_label_only) }
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.settings_switch_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.settings_switch_confirm,
                        formatIsoDate(stichtag.trim()),
                        label.ifEmpty { semester },
                        teile,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        onApply(
                            SemesterSwitchOptions(
                                ab = stichtag.trim(),
                                semester = label,
                                termine = termine,
                                erledigt = erledigt,
                                offen = offen,
                                archiv = archiv,
                                papierkorb = papierkorb,
                            ),
                        )
                    },
                ) {
                    Text(stringResource(R.string.settings_switch_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NavigationCard(
    startTab: String,
    navSide: String,
    checkSide: String,
    onStartTabChange: (String) -> Unit,
    onNavSideChange: (String) -> Unit,
    onCheckSideChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val startOptions = listOf(
        "dashboard" to R.string.settings_navi_start_dashboard,
        "stundenplan" to R.string.settings_navi_start_stundenplan,
        "kalender" to R.string.settings_navi_start_kalender,
        "protokolle" to R.string.settings_navi_start_protokolle,
        "einstellungen" to R.string.settings_navi_start_einstellungen,
    )
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_navi_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_navi_start),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                startOptions.forEach { (value, labelRes) ->
                    FilterChip(
                        selected = startTab == value,
                        onClick = { onStartTabChange(value) },
                        label = { Text(stringResource(labelRes)) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_navi_start_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_navi_bar),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "" to R.string.settings_navi_bar_auto,
                    "left" to R.string.settings_navi_bar_left,
                    "bottom" to R.string.settings_navi_bar_bottom,
                ).forEach { (value, labelRes) ->
                    FilterChip(
                        selected = navSide == value,
                        onClick = { onNavSideChange(value) },
                        label = { Text(stringResource(labelRes)) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            Text(
                text = stringResource(R.string.settings_navi_bar_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_navi_checks),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "left" to R.string.settings_navi_check_left,
                    "right" to R.string.settings_navi_check_right,
                ).forEach { (value, labelRes) ->
                    FilterChip(
                        selected = checkSide == value,
                        onClick = { onCheckSideChange(value) },
                        label = { Text(stringResource(labelRes)) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
        }
    }
}

@Composable
fun LocalStandsCard(
    stands: List<LocalStand>,
    onRestore: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var candidate by remember { mutableStateOf<LocalStand?>(null) }
    val timeFormat = remember { SimpleDateFormat("dd.MM., HH:mm", Locale.GERMANY) }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_stands_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_stands_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (stands.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_stands_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            stands.asReversed().forEach { stand ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${timeFormat.format(Date(stand.t))} · ${stand.reason}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${(stand.data.length / 1024).coerceAtLeast(1)} KB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { candidate = stand }) {
                        Text(stringResource(R.string.settings_stands_restore))
                    }
                }
            }
        }
    }
    val chosen = candidate
    if (chosen != null) {
        AlertDialog(
            onDismissRequest = { candidate = null },
            title = { Text(stringResource(R.string.settings_stands_title)) },
            text = { Text(stringResource(R.string.settings_stands_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        candidate = null
                        onRestore(chosen.t)
                    },
                ) {
                    Text(stringResource(R.string.settings_stands_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { candidate = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}
