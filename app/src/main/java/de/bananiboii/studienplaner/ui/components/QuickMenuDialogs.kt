package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.reminders.QuickReminderLogic

/** Schnellmenü wie `quickSheetUI` der Web-App: neuer Termin, neuer Eintrag, Schnell-Erinnerung, Suche. */
@Composable
fun QuickMenuDialog(
    onDismiss: () -> Unit,
    onNewEvent: () -> Unit,
    onNewTodo: () -> Unit,
    onQuickReminder: () -> Unit,
    onSearch: () -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.quick_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                    Button(
                        onClick = onNewEvent,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(stringResource(R.string.quick_new_event), fontSize = 14.sp)
                    }
                    Button(
                        onClick = onNewTodo,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(stringResource(R.string.quick_new_todo), fontSize = 14.sp)
                    }
                    Button(
                        onClick = onQuickReminder,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(stringResource(R.string.quick_reminder), fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = onSearch,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(stringResource(R.string.quick_search), fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

/** Schnell-Erinnerung wie `quickReminderUI` der Web-App: Was, Einmal/Jede Woche, Datum oder Tage, Uhrzeit. */
@Composable
fun QuickReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, triggerAtMillis: Long) -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val accentSoft = accent.copy(alpha = 0.18f)

    var title by remember { mutableStateOf("") }
    var weekly by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(QuickReminderLogic.defaultDateIso(System.currentTimeMillis())) }
    var time by remember { mutableStateOf(QuickReminderLogic.DEFAULT_TIME) }
    var days by remember { mutableStateOf(setOf<Int>()) }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    val dayLabels = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    val save: () -> Unit = save@{
        val now = System.currentTimeMillis()
        if (title.isBlank()) {
            errorRes = R.string.quick_reminder_err_title
            return@save
        }
        val timeMinutes = QuickReminderLogic.parseTime(time)
        if (timeMinutes == null) {
            errorRes = R.string.quick_reminder_err_time
            return@save
        }
        val trigger: Long? = if (!weekly) {
            if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(date.trim())) {
                errorRes = R.string.quick_reminder_err_date
                return@save
            }
            val millis = QuickReminderLogic.onceTrigger(date.trim(), timeMinutes, now)
            if (millis == null) {
                errorRes = R.string.quick_reminder_err_past
                return@save
            }
            millis
        } else {
            if (days.isEmpty()) {
                errorRes = R.string.quick_reminder_err_days
                return@save
            }
            val millis = QuickReminderLogic.weeklyTrigger(days, timeMinutes, now)
            if (millis == null) {
                errorRes = R.string.quick_reminder_err_past
                return@save
            }
            millis
        }
        errorRes = null
        onSave(title.trim(), trigger ?: return@save)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.quick_reminder_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.quick_reminder_what),
                        color = muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.quick_reminder_what_hint)) },
                        shape = RoundedCornerShape(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.quick_reminder_how_often),
                        color = muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!weekly) {
                            Button(
                                onClick = { weekly = false },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text(stringResource(R.string.quick_reminder_once), fontSize = 13.sp) }
                        } else {
                            OutlinedButton(
                                onClick = { weekly = false },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text(stringResource(R.string.quick_reminder_once), fontSize = 13.sp) }
                        }
                        if (weekly) {
                            Button(
                                onClick = { weekly = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text(stringResource(R.string.quick_reminder_weekly), fontSize = 13.sp) }
                        } else {
                            OutlinedButton(
                                onClick = { weekly = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) { Text(stringResource(R.string.quick_reminder_weekly), fontSize = 13.sp) }
                        }
                    }
                    if (!weekly) {
                        Text(
                            text = stringResource(R.string.quick_reminder_date),
                            color = muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                        )
                        OutlinedTextField(
                            value = date,
                            onValueChange = { date = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.quick_reminder_days),
                            color = muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuickPickButton(
                                label = stringResource(R.string.quick_reminder_mf),
                                onClick = { days = setOf(0, 1, 2, 3, 4) },
                            )
                            QuickPickButton(
                                label = stringResource(R.string.quick_reminder_all),
                                onClick = { days = setOf(0, 1, 2, 3, 4, 5, 6) },
                            )
                            QuickPickButton(
                                label = stringResource(R.string.quick_reminder_none),
                                onClick = { days = emptySet() },
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            dayLabels.forEachIndexed { index, label ->
                                val active = index in days
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (active) accentSoft else card)
                                        .border(1.dp, if (active) accent else line, RoundedCornerShape(9.dp))
                                        .clickable {
                                            days = if (index in days) days - index else days + index
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) accent else onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.quick_reminder_time),
                        color = muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                    OutlinedTextField(
                        value = time,
                        onValueChange = { time = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    errorRes?.let { res ->
                        Text(
                            text = stringResource(res),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.event_cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = save, shape = RoundedCornerShape(12.dp)) {
                            Text(stringResource(R.string.quick_reminder_save))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPickButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, fontSize = 12.sp)
    }
}
