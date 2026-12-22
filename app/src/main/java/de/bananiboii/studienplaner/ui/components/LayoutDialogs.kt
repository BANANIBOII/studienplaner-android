package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.ui.today.TodayLogic

/**
 * Leiste „Layout bearbeiten“ wie `.card.laybar` der Web-App: erscheint im Bearbeitungsmodus
 * oben im Inhalt, mit „Reihenfolge“ (Dashboard), „Zurücksetzen“ und „Fertig“.
 */
@Composable
fun LayoutBar(
    showOrderButton: Boolean,
    onOrder: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = card,
        border = BorderStroke(1.dp, line),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)) {
            Text(
                text = stringResource(R.string.layout_edit_title),
                color = onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.layout_edit_hint),
                color = muted,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showOrderButton) {
                    OutlinedButton(
                        onClick = onOrder,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    ) {
                        Text(stringResource(R.string.layout_order_button), fontSize = 13.sp, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.layout_reset), fontSize = 13.sp, maxLines = 1)
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.layout_done), fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    }
}

/** Reihenfolge-Fenster wie `layOrderUI` der Web-App: Abschnitte mit Pfeilen sortieren, „Übernehmen“ speichert. */
@Composable
fun LayoutOrderDialog(
    order: List<String>,
    onDismiss: () -> Unit,
    onApply: (List<String>) -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var draft by remember(order) { mutableStateOf(order) }
    val upLabel = stringResource(R.string.layout_order_up)
    val downLabel = stringResource(R.string.layout_order_down)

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
                Column(modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp)) {
                    Text(
                        text = stringResource(R.string.layout_order_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.layout_order_hint),
                        color = muted,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                    )
                    draft.forEachIndexed { index, id ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = sectionLabel(id),
                                color = onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { draft = draft.moved(index, -1) },
                                enabled = index > 0,
                                modifier = Modifier
                                    .size(40.dp)
                                    .semantics { contentDescription = upLabel },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text("↑", fontSize = 16.sp)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            OutlinedButton(
                                onClick = { draft = draft.moved(index, 1) },
                                enabled = index < draft.lastIndex,
                                modifier = Modifier
                                    .size(40.dp)
                                    .semantics { contentDescription = downLabel },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text("↓", fontSize = 16.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.event_cancel), fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { onApply(draft) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.layout_order_apply), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun sectionLabel(id: String): String = when (id) {
    TodayLogic.SECTION_NOW -> stringResource(R.string.dash_order_now)
    TodayLogic.SECTION_EVENTS -> stringResource(R.string.today_events_title)
    TodayLogic.SECTION_TASKS -> stringResource(R.string.today_tasks_title)
    else -> id
}

private fun List<String>.moved(index: Int, delta: Int): List<String> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    val list = toMutableList()
    val item = list.removeAt(index)
    list.add(target, item)
    return list
}
