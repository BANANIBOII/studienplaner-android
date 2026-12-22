package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.ui.today.TodayLogic
import java.util.Locale

/**
 * Leiste „Layout bearbeiten“ wie `.card.laybar` der Web-App: erscheint im Bearbeitungsmodus
 * oben im Inhalt, mit „Reihenfolge“ und „+ Karte“ (Dashboard), „Zurücksetzen“ und „Fertig“.
 */
@Composable
fun LayoutBar(
    showOrderButton: Boolean,
    onOrder: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    onAddCard: (() -> Unit)? = null,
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
                if (onAddCard != null) {
                    OutlinedButton(
                        onClick = onAddCard,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    ) {
                        Text(stringResource(R.string.layout_add_card), fontSize = 13.sp, maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.layout_reset), fontSize = 13.sp, maxLines = 1)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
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

/** Reihenfolge-Fenster wie `layOrderUI` der Web-App: Karten mit Pfeilen sortieren, „Übernehmen“ speichert. */
@Composable
fun LayoutOrderDialog(
    order: List<String>,
    onDismiss: () -> Unit,
    onApply: (List<String>) -> Unit,
    cardTitles: Map<String, String> = emptyMap(),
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
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                ) {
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
                                text = cardLabel(id, cardTitles),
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

/** „Karte anpassen“ wie `layoutKarteUI` der Web-App: Breite der Karte in Spalten (1–12). */
@Composable
fun LayoutCardDialog(
    cardLabel: String,
    width: Int,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var text by remember(width) { mutableStateOf(width.toString()) }
    var error by remember { mutableStateOf(false) }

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
                        text = stringResource(R.string.layout_card_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (cardLabel.isNotBlank()) {
                        Text(
                            text = cardLabel,
                            color = muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            error = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        label = { Text(stringResource(R.string.layout_card_width)) },
                        isError = error,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (error) {
                        Text(
                            text = stringResource(R.string.layout_card_width_error),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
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
                            onClick = {
                                val value = text.trim().toIntOrNull()
                                if (value == null) {
                                    error = true
                                } else {
                                    onApply(TodayLogic.clampDashWidth(value))
                                }
                            },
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

private val CARD_SWATCHES = listOf(
    "#2dd4bf", "#60a5fa", "#a78bfa", "#f59e0b", "#f43f5e", "#22c55e", "#64748b",
)

private fun parseHexColor(hex: String?): Color? {
    val raw = hex?.trim()?.removePrefix("#").orEmpty()
    val expanded = when (raw.length) {
        3 -> raw.map { "$it$it" }.joinToString("")
        6 -> raw
        else -> return null
    }
    val value = expanded.toLongOrNull(16) ?: return null
    return Color(0xFF000000L or value)
}

private fun colorToHex(color: Color): String =
    String.format(Locale.US, "#%06x", color.toArgb() and 0xFFFFFF)

/**
 * „+ Karte“ / „Karte bearbeiten“ / „Neue Karte“ wie im Web: weitere Dashboard-Abschnitte der
 * Web-App hinzufügen oder eine eigene Karte mit Titel, Link, Notiz und Farbe anlegen/ändern.
 * „Löschen“ gibt es nur bei eigenen Karten, wie `carddel` der Web-App.
 */
@Composable
fun DashCardDialog(
    editingCardId: String?,
    initialTitle: String = "",
    initialUrl: String? = null,
    initialNote: String? = null,
    initialColor: String? = null,
    availableSections: List<String> = emptyList(),
    onAddSection: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, note: String, color: String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val error = MaterialTheme.colorScheme.error
    val primaryHex = colorToHex(MaterialTheme.colorScheme.primary)
    var title by remember(editingCardId) { mutableStateOf(initialTitle) }
    var url by remember(editingCardId) { mutableStateOf(initialUrl.orEmpty()) }
    var note by remember(editingCardId) { mutableStateOf(initialNote.orEmpty()) }
    var color by remember(editingCardId) {
        mutableStateOf(initialColor?.takeIf { it.isNotBlank() } ?: primaryHex)
    }
    var confirmDelete by remember(editingCardId) { mutableStateOf(false) }
    val isNew = editingCardId == null
    val swatches = remember(primaryHex, initialColor) {
        (listOf(primaryHex) + CARD_SWATCHES + listOfNotNull(initialColor?.takeIf { it.isNotBlank() })).distinct()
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
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                ) {
                    if (confirmDelete) {
                        Text(
                            text = stringResource(R.string.confirm_title),
                            color = onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.card_delete_confirm),
                            color = muted,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { confirmDelete = false },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            ) {
                                Text(stringResource(R.string.event_cancel), fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onDelete?.invoke() },
                                colors = ButtonDefaults.buttonColors(containerColor = error),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            ) {
                                Text(stringResource(R.string.action_delete), fontSize = 13.sp)
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(
                                if (isNew) R.string.layout_add_card else R.string.card_edit_title,
                            ),
                            color = onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (isNew && availableSections.isNotEmpty()) {
                            availableSections.chunked(2).forEach { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    row.forEach { sectionId ->
                                        OutlinedButton(
                                            onClick = { onAddSection(sectionId) },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = cardLabel(sectionId, emptyMap()),
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (isNew) {
                            Text(
                                text = stringResource(R.string.card_new_title),
                                color = onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                            )
                        }
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            label = { Text(stringResource(R.string.card_field_title)) },
                            singleLine = true,
                            isError = title.isBlank(),
                            shape = MaterialTheme.shapes.medium,
                        )
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            label = { Text(stringResource(R.string.card_field_url)) },
                            placeholder = { Text(stringResource(R.string.card_field_url_hint)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            label = { Text(stringResource(R.string.card_field_note)) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                        )
                        Text(
                            text = stringResource(R.string.card_field_color),
                            color = muted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            swatches.forEach { swatch ->
                                val selected = swatch.equals(color, ignoreCase = true)
                                val fill = parseHexColor(swatch) ?: MaterialTheme.colorScheme.primary
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(fill)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = CircleShape,
                                        )
                                        .clickable { color = swatch }
                                        .semantics { contentDescription = swatch },
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!isNew && onDelete != null) {
                                OutlinedButton(
                                    onClick = { confirmDelete = true },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        color = error,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            if (isNew) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            ) {
                                Text(stringResource(R.string.event_cancel), fontSize = 13.sp, maxLines = 1)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = { onSave(title, url, note, color) },
                                enabled = title.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            ) {
                                Text(stringResource(R.string.event_save), fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Beschriftung einer Dashboard-Karte wie `layCardName` der Web-App. */
@Composable
fun cardLabel(id: String, cardTitles: Map<String, String>): String = when (id) {
    TodayLogic.SECTION_NOW -> stringResource(R.string.dash_order_now)
    TodayLogic.SECTION_EVENTS -> stringResource(R.string.today_events_title)
    TodayLogic.SECTION_TASKS -> stringResource(R.string.today_tasks_title)
    TodayLogic.SECTION_PLAN -> stringResource(R.string.tab_stundenplan)
    TodayLogic.SECTION_COUNT -> stringResource(R.string.dash_card_countdown)
    TodayLogic.SECTION_NEXT -> stringResource(R.string.dash_card_next_deadline)
    TodayLogic.SECTION_COACH -> stringResource(R.string.tab_lerncoach)
    TodayLogic.SECTION_READY -> stringResource(R.string.dash_card_ready_label)
    TodayLogic.SECTION_MENSA -> stringResource(R.string.mensa_title)
    TodayLogic.SECTION_RUECK -> stringResource(R.string.dash_rueck_title)
    TodayLogic.SECTION_LINKS -> stringResource(R.string.module_links_title)
    TodayLogic.SECTION_MORE -> stringResource(R.string.dash_card_more)
    else -> if (TodayLogic.isCustomCardId(id)) {
        val cardId = id.removePrefix(TodayLogic.CARD_PREFIX)
        cardTitles[cardId]?.takeIf { it.isNotBlank() } ?: stringResource(R.string.dash_card_own)
    } else {
        id
    }
}

private fun List<String>.moved(index: Int, delta: Int): List<String> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    val list = toMutableList()
    val item = list.removeAt(index)
    list.add(target, item)
    return list
}
