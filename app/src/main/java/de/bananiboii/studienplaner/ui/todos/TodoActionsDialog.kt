package de.bananiboii.studienplaner.ui.todos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Todo

/**
 * Aktionsfenster für To-Dos, Abgaben und Klausuren wie `todoActionsUI` der Web-App: Titel,
 * „Art · Datum · Uhrzeit“, „Im Kalender zeigen“ (wenn ein Datum gesetzt ist), „Löschen“,
 * „Erledigt“/„Wieder öffnen“ und „Bearbeiten“. Klausuren lassen sich erst am Prüfungstag
 * abhaken, Abgaben erst nach Rückfrage; Löschen fragt wie im Web nach.
 */
@Composable
fun TodoActionsDialog(
    todo: Todo,
    todayIso: String,
    onDismiss: () -> Unit,
    onOpenCalendar: (String) -> Unit,
    onEdit: () -> Unit,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSubmission by remember { mutableStateOf(false) }
    var blockedHint by remember { mutableStateOf(false) }
    val category = TodoEditLogic.categoryOf(todo.type)
    val date = todo.date?.trim().orEmpty()
    val errorColor = MaterialTheme.colorScheme.error
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val handleDone: () -> Unit = {
        if (!todo.done && category == TodoCategory.KLAUSUR && !TodoEditLogic.canCheck(todo, todayIso)) {
            blockedHint = true
        } else if (!todo.done && category == TodoCategory.ABGABE) {
            confirmSubmission = true
        } else {
            onToggleDone()
        }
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
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = todo.title,
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = TodoEditLogic.actionSubtitle(todo),
                        color = muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    if (date.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onOpenCalendar(date) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(stringResource(R.string.todo_actions_calendar), fontSize = 14.sp)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = errorColor,
                                fontSize = 14.sp,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            TextButton(
                                onClick = handleDone,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        if (todo.done) R.string.todo_actions_reopen else R.string.todo_actions_done,
                                    ),
                                    fontSize = 14.sp,
                                )
                            }
                            Button(
                                onClick = onEdit,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(stringResource(R.string.todo_actions_edit), fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.todo_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = errorColor,
                        fontWeight = FontWeight.SemiBold,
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

    if (confirmSubmission) {
        AlertDialog(
            onDismissRequest = { confirmSubmission = false },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.todo_submission_confirm, todo.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSubmission = false
                        onToggleDone()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.todo_submission_confirm_ok),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSubmission = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    if (blockedHint) {
        AlertDialog(
            onDismissRequest = { blockedHint = false },
            title = { Text(stringResource(R.string.todo_alert_title)) },
            text = { Text(stringResource(R.string.todo_exam_not_checkable)) },
            confirmButton = {
                TextButton(onClick = { blockedHint = false }) {
                    Text(stringResource(R.string.todo_alert_ok))
                }
            },
        )
    }
}
