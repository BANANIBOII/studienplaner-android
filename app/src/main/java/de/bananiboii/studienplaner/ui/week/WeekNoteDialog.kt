package de.bananiboii.studienplaner.ui.week

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.WeekNoteDraft
import de.bananiboii.studienplaner.data.WeekNoteDraftStore
import de.bananiboii.studienplaner.ui.calendar.CalendarLogic
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Eingabefeld eines Unklar-Punkts im Notizfenster (neue Punkte haben noch keine `id`). */
data class NoteGapDraft(
    val id: String = "",
    val text: String = "",
    val done: Boolean = false,
    /** Ursprünglicher Text beim Öffnen; geänderter Text gilt wie im Web wieder als offen. */
    val origText: String = "",
)

/**
 * Reine Logik des Notizfensters im Stundenplan wie `noteFormDaten`/`noteBlock` der Web-App:
 * vorhandene Notiz des Tages, Unklar-Punkte (neu oder alt), Themen-Gruppen und Verlauf.
 */
object WeekNoteLogic {
    /** Neueste Notiz eines Moduls an diesem Tag (wie die Auswahl ohne `noteId` im Web). */
    fun latestNote(module: Module, dateIso: String): Note? =
        module.notes.filter { it.date == dateIso }
            .sortedByDescending { it.created ?: 0L }
            .firstOrNull()

    fun hasNote(module: Module?, dateIso: String): Boolean =
        module?.notes?.any { it.date == dateIso } == true

    /** Unklar-Punkte wie `noteUnklar`: neue Liste, sonst älteres Textfeld (Zeilen). */
    fun noteGaps(note: Note?): List<NoteGap> {
        if (note == null) return emptyList()
        note.unklarList?.let { return it }
        val legacyDone = (note.extras["unklarErledigt"] as? JsonPrimitive)?.booleanOrNull == true
        return (note.unklar ?: "").split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, text -> NoteGap(id = note.id + "-u" + index, text = text, done = legacyDone) }
    }

    /** Hauptthema eines Themas wie `topicGroupOf`: Text vor dem ersten Doppelpunkt, sonst das Thema. */
    fun topicGroup(title: String): String {
        val text = title.trim()
        val index = text.indexOf(':')
        return if (index > 0) text.substring(0, index).trim() else text
    }

    /** Unterthema eines Themas wie `topicSubOf`: Text nach dem ersten Doppelpunkt, sonst das Thema. */
    fun topicSub(title: String): String {
        val text = title.trim()
        val index = text.indexOf(':')
        return if (index > 0) text.substring(index + 1).trim() else text
    }

    /** Hauptthema der Notiz, damit die passenden Themen-Chips gleich sichtbar sind. */
    fun initialGroup(module: Module, note: Note?): String {
        val topicId = note?.topicId ?: return ""
        val title = module.topics.firstOrNull { it.id == topicId }?.title ?: return ""
        return topicGroup(title)
    }

    /** Bestehendes Thema mit diesem Titel (ohne Groß-/Kleinschreibung) wie der Titelabgleich im Web. */
    fun topicByTitle(module: Module, title: String): Topic? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        return module.topics.firstOrNull { it.title.trim().equals(clean, ignoreCase = true) }
    }

    /** Frühere Notizen desselben Tages (neueste zuerst) wie `hist` im Web. */
    fun history(module: Module, dateIso: String, editingId: String?): List<Note> =
        module.notes.filter { it.date == dateIso && it.id != editingId }
            .sortedByDescending { it.created ?: 0L }

    /**
     * Wie im Web: pro Tag und Thema (oder ohne Thema) gibt es keine zweite neue Notiz.
     * Ein neuer Themenname zählt wie das bestehende Thema mit demselben Titel; ein wirklich
     * neues Thema kann an dem Tag noch keine Notiz haben.
     */
    fun isDuplicate(
        module: Module,
        dateIso: String,
        topicId: String?,
        newTopicTitle: String = "",
    ): Boolean {
        val title = newTopicTitle.trim()
        if (title.isNotEmpty()) {
            val hit = topicByTitle(module, title) ?: return false
            return module.notes.any { it.date == dateIso && it.topicId == hit.id }
        }
        return module.notes.any { it.date == dateIso && it.topicId == topicId }
    }

    /** Ohne Text, Thema und Unklar-Punkt wird nichts gespeichert (wie im Web). */
    fun hasContent(
        text: String,
        topicId: String?,
        gaps: List<NoteGapDraft>,
        newTopicTitle: String = "",
    ): Boolean = text.isNotBlank() || topicId != null || newTopicTitle.isNotBlank() ||
        gaps.any { it.text.isNotBlank() }

    /** Geänderter Text eines Unklar-Punkts gilt wieder als offen (wie `data-form="note"` im Web). */
    fun gapDone(draft: NoteGapDraft): Boolean =
        draft.text.trim() == draft.origText.trim() && draft.done
}

/**
 * Notizfenster im Stundenplan mit demselben Aufbau und Verhalten wie `noteFormUI`/`openNoteModal`
 * der Web-App: Modulname, Protokoll, Datum, Hauptthema-Auswahl und Themen-Chips (dazu „+ Neues
 * Thema“ mit Namensfeld), Notizen, einklappbares „Unklar / Klausurrelevant“, „Speichern“/„Ändern“,
 * „+ Neue Notiz an diesem Tag“ und „Früher an diesem Tag“. Der Entwurf einer neuen Notiz bleibt
 * beim Schließen erhalten; Löschen verschiebt die Notiz in den Papierkorb.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeekNoteDialog(
    moduleName: String,
    module: Module,
    dateIso: String,
    initialNoteId: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        noteId: String?,
        dateIso: String,
        text: String,
        topicId: String?,
        gaps: List<NoteGap>,
        newTopicTitle: String?,
    ) -> Unit,
    onDelete: (noteId: String) -> Unit,
    onOpenProtocol: () -> Unit,
) {
    val context = LocalContext.current
    val draftStore = remember(context) { WeekNoteDraftStore(context) }
    val startNote = remember(moduleName, dateIso, initialNoteId) {
        initialNoteId?.let { id -> module.notes.firstOrNull { it.id == id } }
            ?: WeekNoteLogic.latestNote(module, dateIso)
    }
    // dayKey wie im Web: Tag beim Öffnen; bestimmt den Entwurfs-Schlüssel.
    val openDraft = remember(moduleName, dateIso, initialNoteId) {
        if (startNote == null) draftStore.load(moduleName, startNote?.date ?: dateIso) else null
    }
    val draftTopic = openDraft?.topic?.trim().orEmpty()
    val draftTopicHit = remember(moduleName, dateIso, initialNoteId) {
        WeekNoteLogic.topicByTitle(module, draftTopic)
    }

    var baseDayIso by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(startNote?.date ?: dateIso)
    }
    var editingId by remember(moduleName, dateIso, initialNoteId) { mutableStateOf(startNote?.id) }
    var draftEnabled by remember(moduleName, dateIso, initialNoteId) { mutableStateOf(startNote == null) }
    var dayIso by remember(moduleName, dateIso, initialNoteId) { mutableStateOf(startNote?.date ?: dateIso) }
    var text by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(startNote?.done ?: openDraft?.text.orEmpty())
    }
    var topicId by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(
            when {
                startNote != null -> startNote.topicId?.takeIf { id -> module.topics.any { it.id == id } }
                draftTopicHit != null -> draftTopicHit.id
                else -> null
            },
        )
    }
    var group by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(
            when {
                startNote != null -> WeekNoteLogic.initialGroup(module, startNote)
                draftTopicHit != null -> WeekNoteLogic.topicGroup(draftTopicHit.title)
                else -> ""
            },
        )
    }
    var newTopicSelected by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(startNote == null && draftTopic.isNotEmpty() && draftTopicHit == null)
    }
    var newTopicTitle by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(if (startNote == null && draftTopicHit == null) draftTopic else "")
    }
    var gaps by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(
            (if (startNote != null) WeekNoteLogic.noteGaps(startNote) else emptyList())
                .map { NoteGapDraft(id = it.id, text = it.text, done = it.done, origText = it.text) }
                .ifEmpty { listOf(NoteGapDraft()) },
        )
    }
    var unklarOpen by remember(moduleName, dateIso, initialNoteId) {
        mutableStateOf(startNote != null && WeekNoteLogic.noteGaps(startNote).isNotEmpty())
    }
    var error by remember(moduleName, dateIso, initialNoteId) { mutableStateOf<String?>(null) }
    var hint by remember(moduleName, dateIso, initialNoteId) { mutableStateOf<String?>(null) }
    var focusNewTopic by remember { mutableStateOf(false) }
    var groupOpen by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Note?>(null) }
    val newTopicFocus = remember { FocusRequester() }

    val editingNote = editingId?.let { id -> module.notes.firstOrNull { it.id == id } }
    val origTopicTitle = editingNote?.topicId
        ?.let { id -> module.topics.firstOrNull { it.id == id }?.title }
        .orEmpty()
    val origText = editingNote?.done.orEmpty()
    val groups = remember(module.topics) {
        module.topics.map { WeekNoteLogic.topicGroup(it.title) }.filter { it.isNotEmpty() }.distinct()
    }
    val subTopics = module.topics.filter {
        group.isNotEmpty() && WeekNoteLogic.topicGroup(it.title) == group
    }
    val history = WeekNoteLogic.history(module, dayIso, editingNote?.id)

    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val moduleColor = Color(PlanSettings.parseHexArgb(module.color) ?: 0xFF64748B)
    val closeLabel = stringResource(R.string.note_sheet_close)
    val datePickLabel = stringResource(R.string.note_sheet_date_pick)
    val removeLabel = stringResource(R.string.note_sheet_unklar_remove)
    val editLabel = stringResource(R.string.topic_entry_edit)
    val deleteLabel = stringResource(R.string.topic_entry_delete)
    val emptyError = stringResource(R.string.note_sheet_empty_error)
    val duplicateError = stringResource(R.string.note_sheet_duplicate)
    val topicPickLabel = stringResource(R.string.note_sheet_topic_pick)
    val switchHint = stringResource(R.string.note_sheet_topic_switch)

    // Entwurf wie der `input`-Listener im Web: nur für neue Notizen, Felder `{ text, topic }`.
    fun persistDraft() {
        if (!draftEnabled) return
        val topicTitle = when {
            newTopicSelected -> newTopicTitle.trim()
            else -> topicId?.let { id -> module.topics.firstOrNull { it.id == id }?.title }.orEmpty()
        }
        draftStore.save(moduleName, baseDayIso, WeekNoteDraft(text = text, topic = topicTitle))
    }

    // Wie `topicgroup` im Web: Hauptthema wechseln leert die Auswahl und zeigt dessen Chips.
    val selectGroup: (String) -> Unit = { candidate ->
        group = candidate
        topicId = null
        newTopicSelected = false
        newTopicTitle = ""
        error = null
        hint = null
        persistDraft()
    }

    // Wie `pickt` im Web: zweiter Tipp hebt auf; bearbeitete Notiz + anderes Thema → neue Notiz.
    val pickTopic: (Topic) -> Unit = { topic ->
        val reTap = !newTopicSelected && topicId == topic.id
        val nextId = if (reTap) null else topic.id
        topicId = nextId
        newTopicSelected = false
        newTopicTitle = ""
        error = null
        if (editingNote != null && nextId != null && topic.title != origTopicTitle) {
            editingId = null
            if (text == origText) text = ""
            hint = switchHint
        } else {
            hint = null
        }
        persistDraft()
    }

    val pickNewTopic: () -> Unit = {
        if (!newTopicSelected) {
            newTopicSelected = true
            topicId = null
            groupOpen = false
            error = null
            if (editingNote != null) {
                // Wie `pickt` mit „__new“: die bearbeitete Notiz bleibt, es entsteht eine neue.
                editingId = null
                if (text == origText) text = ""
                hint = switchHint
            } else {
                hint = null
            }
            persistDraft()
        }
        focusNewTopic = true
    }

    // Wie `nedit` im Web: Notiz aus dem Verlauf zum Bearbeiten öffnen.
    val editHistoryNote: (Note) -> Unit = { item ->
        val itemTopic = item.topicId?.let { id -> module.topics.firstOrNull { it.id == id } }
        editingId = item.id
        baseDayIso = item.date ?: baseDayIso
        draftEnabled = false
        dayIso = item.date ?: baseDayIso
        text = item.done.orEmpty()
        topicId = itemTopic?.id
        group = itemTopic?.let { WeekNoteLogic.topicGroup(it.title) }.orEmpty()
        newTopicSelected = false
        newTopicTitle = ""
        val loadedGaps = WeekNoteLogic.noteGaps(item)
        gaps = loadedGaps
            .map { NoteGapDraft(id = it.id, text = it.text, done = it.done, origText = it.text) }
            .ifEmpty { listOf(NoteGapDraft()) }
        unklarOpen = loadedGaps.isNotEmpty()
        error = null
        hint = null
    }

    // Wie „+ Neue Notiz an diesem Tag“ (`notenew`) im Web: neues Formular, Entwurf laden.
    val startNewNote: () -> Unit = {
        val draft = draftStore.load(moduleName, baseDayIso)
        val title = draft?.topic?.trim().orEmpty()
        val hit = WeekNoteLogic.topicByTitle(module, title)
        editingId = null
        draftEnabled = true
        dayIso = baseDayIso
        text = draft?.text.orEmpty()
        topicId = hit?.id
        group = hit?.let { WeekNoteLogic.topicGroup(it.title) }.orEmpty()
        newTopicSelected = title.isNotEmpty() && hit == null
        newTopicTitle = if (title.isNotEmpty() && hit == null) title else ""
        gaps = listOf(NoteGapDraft())
        unklarOpen = false
        error = null
        hint = null
    }

    LaunchedEffect(newTopicSelected, focusNewTopic) {
        if (newTopicSelected && focusNewTopic) {
            focusNewTopic = false
            runCatching { newTopicFocus.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                val maxHeight = maxHeight
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight),
                    shape = RoundedCornerShape(22.dp),
                    color = card,
                    border = BorderStroke(1.dp, outline),
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Kopf wie `noteFormUI`: Modulname farbig, „Protokoll“, Schließen.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = moduleName,
                                color = moduleColor,
                                fontSize = 17.sp,
                                lineHeight = 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onOpenProtocol) {
                                Text(stringResource(R.string.note_sheet_protokoll), fontSize = 13.sp)
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(40.dp)
                                    .semantics { contentDescription = closeLabel },
                            ) {
                                Text("✕", color = onSurface, fontSize = 18.sp)
                            }
                        }

                        // Metazeile wie `.note-meta`: Datums-Chip und Hauptthema-Auswahl.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = WeekLogic.formatIsoDate(dayIso),
                                color = muted,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, outline, RoundedCornerShape(999.dp))
                                    .clickable { showDatePicker = true }
                                    .semantics { contentDescription = datePickLabel }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { groupOpen = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = group.ifEmpty { stringResource(R.string.note_sheet_topic_group) },
                                        color = if (group.isEmpty()) muted else onSurface,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    AppIconView(AppIcon.CHEVRON_DOWN, size = 16.dp)
                                }
                                DropdownMenu(expanded = groupOpen, onDismissRequest = { groupOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.note_sheet_topic_group)) },
                                        onClick = {
                                            groupOpen = false
                                            selectGroup("")
                                        },
                                    )
                                    groups.forEach { candidate ->
                                        DropdownMenuItem(
                                            text = { Text(candidate) },
                                            onClick = {
                                                groupOpen = false
                                                selectGroup(candidate)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        // Themen-Chips (`#topicChips`) und „+ Neues Thema“.
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = topicPickLabel },
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            subTopics.forEach { topic ->
                                FilterChip(
                                    selected = !newTopicSelected && topicId == topic.id,
                                    onClick = { pickTopic(topic) },
                                    label = {
                                        Text(
                                            text = WeekNoteLogic.topicSub(topic.title),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                            FilterChip(
                                selected = newTopicSelected,
                                onClick = pickNewTopic,
                                label = {
                                    Text(
                                        text = stringResource(R.string.note_sheet_topic_new),
                                        fontSize = 12.sp,
                                    )
                                },
                            )
                        }

                        if (newTopicSelected) {
                            OutlinedTextField(
                                value = newTopicTitle,
                                onValueChange = {
                                    newTopicTitle = it
                                    error = null
                                    hint = null
                                    persistDraft()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(newTopicFocus),
                                placeholder = {
                                    Text(
                                        stringResource(R.string.note_sheet_topic_new_placeholder),
                                        fontSize = 13.sp,
                                    )
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                            )
                        }

                        if (hint != null) {
                            Text(
                                text = hint.orEmpty(),
                                color = accent,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                            )
                        }

                        // „Notizen“ und Textfeld wie im Web.
                        Text(
                            text = stringResource(R.string.note_sheet_notes_label),
                            color = muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = it
                                error = null
                                hint = null
                                persistDraft()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(stringResource(R.string.note_sheet_text_placeholder), fontSize = 13.sp)
                            },
                            minLines = 4,
                            maxLines = 10,
                            shape = MaterialTheme.shapes.medium,
                        )

                        // `<details class="note-split">` „Unklar / Klausurrelevant“: einklappbar.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .height(1.dp)
                                .background(outline.copy(alpha = 0.6f)),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { unklarOpen = !unklarOpen }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (unklarOpen) "▾" else "▸",
                                color = muted,
                                fontSize = 16.sp,
                            )
                            Text(
                                text = stringResource(R.string.note_sheet_unklar_title),
                                color = muted,
                                fontSize = 13.sp,
                            )
                        }
                        if (unklarOpen) {
                            Text(
                                text = stringResource(R.string.note_sheet_unklar_title),
                                color = muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            gaps.forEachIndexed { index, gap ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Checkbox(
                                        checked = gap.done,
                                        onCheckedChange = { checked ->
                                            gaps = gaps.mapIndexed { i, item ->
                                                if (i == index) item.copy(done = checked) else item
                                            }
                                            error = null
                                        },
                                    )
                                    OutlinedTextField(
                                        value = gap.text,
                                        onValueChange = { value ->
                                            gaps = gaps.mapIndexed { i, item ->
                                                if (i == index) item.copy(text = value) else item
                                            }
                                            error = null
                                        },
                                        modifier = Modifier.weight(1f),
                                        placeholder = {
                                            Text(
                                                stringResource(R.string.note_sheet_unklar_placeholder),
                                                fontSize = 12.sp,
                                            )
                                        },
                                        singleLine = true,
                                        shape = MaterialTheme.shapes.medium,
                                    )
                                    IconButton(
                                        onClick = {
                                            val next = gaps.toMutableList().also { it.removeAt(index) }
                                            gaps = next.ifEmpty { mutableListOf(NoteGapDraft()) }
                                            error = null
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .semantics { contentDescription = removeLabel },
                                    ) {
                                        Text("✕", color = muted, fontSize = 16.sp)
                                    }
                                }
                            }
                            TextButton(
                                onClick = {
                                    gaps = gaps + NoteGapDraft()
                                    error = null
                                },
                            ) {
                                Text(stringResource(R.string.note_sheet_unklar_add), fontSize = 13.sp)
                            }
                        }

                        if (error != null) {
                            Text(
                                text = error.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                            )
                        }

                        // Speichern/Ändern wie im Web: Thema ggf. über den Titel auflösen.
                        Button(
                            onClick = {
                                val cleanNewTopic = if (newTopicSelected) newTopicTitle.trim() else ""
                                val pickedTopicId = if (newTopicSelected) null else topicId
                                if (!WeekNoteLogic.hasContent(text, pickedTopicId, gaps, cleanNewTopic)) {
                                    error = emptyError
                                } else if (
                                    editingNote == null &&
                                    WeekNoteLogic.isDuplicate(module, dayIso, pickedTopicId, cleanNewTopic)
                                ) {
                                    error = duplicateError
                                } else {
                                    if (editingNote == null && draftEnabled) {
                                        draftStore.clear(moduleName, baseDayIso)
                                    }
                                    onSave(
                                        editingNote?.id,
                                        dayIso,
                                        text.trim(),
                                        pickedTopicId,
                                        gaps.mapNotNull { gap ->
                                            val clean = gap.text.trim()
                                            if (clean.isEmpty()) {
                                                null
                                            } else {
                                                // Geänderter Text gilt wieder als offen (wie im Web).
                                                NoteGap(id = gap.id, text = clean, done = WeekNoteLogic.gapDone(gap))
                                            }
                                        },
                                        cleanNewTopic.takeIf { it.isNotEmpty() },
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (editingNote != null) R.string.note_sheet_change else R.string.note_sheet_save,
                                ),
                                fontSize = 14.sp,
                            )
                        }

                        if (editingNote != null) {
                            OutlinedButton(
                                onClick = startNewNote,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.note_sheet_new), fontSize = 13.sp)
                            }
                        }

                        if (history.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.note_sheet_history),
                                color = onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            history.forEach { item ->
                                HistoryNoteBlock(
                                    note = item,
                                    onEdit = { editHistoryNote(item) },
                                    onDelete = { pendingDelete = item },
                                    editLabel = editLabel,
                                    deleteLabel = deleteLabel,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        NoteDatePickerDialog(
            initialIso = dayIso,
            onPick = { picked ->
                dayIso = picked
                error = null
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    // Löschen wie `ndel` im Web: Eintrag kommt in den Papierkorb (wiederherstellbar).
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.topic_entry_delete_title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDelete(target.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.topic_entry_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

/** Datumswahl des Notizfensters wie `<input type="date">` im Web (ISO-Datum, ohne Löschen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteDatePickerDialog(
    initialIso: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = CalendarLogic.isoToUtcMillis(initialIso),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onPick(CalendarLogic.utcMillisToIso(millis))
                    }
                },
                enabled = state.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.calendar_filter_date_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.calendar_filter_date_cancel))
            }
        },
    ) {
        DatePicker(state = state, showModeToggle = false)
    }
}

/** Eintrag unter „Früher an diesem Tag“ wie `noteBlockUI` der Web-App. */
@Composable
private fun HistoryNoteBlock(
    note: Note,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    editLabel: String,
    deleteLabel: String,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = WeekLogic.formatIsoDate(note.date.orEmpty()),
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!note.done.isNullOrBlank()) {
                    Text(
                        text = note.done.orEmpty(),
                        color = onSurface,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    )
                }
                WeekNoteLogic.noteGaps(note)
                    .filter { !it.done && it.text.isNotBlank() }
                    .forEach { gap ->
                        Text(
                            text = stringResource(R.string.topic_unklar_prefix, gap.text),
                            color = muted,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                        )
                    }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = editLabel },
            ) {
                AppIconView(AppIcon.EDIT, size = 17.dp)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = deleteLabel },
            ) {
                AppIconView(AppIcon.DELETE, size = 17.dp)
            }
        }
    }
}
