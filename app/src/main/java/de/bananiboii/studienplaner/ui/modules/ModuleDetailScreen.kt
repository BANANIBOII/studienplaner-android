package de.bananiboii.studienplaner.ui.modules

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.coach.CoachActions
import de.bananiboii.studienplaner.ui.coach.CoachCard
import de.bananiboii.studienplaner.ui.coach.CoachLernplanDialog
import de.bananiboii.studienplaner.ui.coach.CoachLernstandDialog
import de.bananiboii.studienplaner.ui.coach.CoachLernstandEntry
import de.bananiboii.studienplaner.ui.coach.CoachConfidence
import de.bananiboii.studienplaner.ui.coach.CoachLogic
import de.bananiboii.studienplaner.ui.coach.CoachThemenDialog
import de.bananiboii.studienplaner.ui.coach.CoachTopicNote
import de.bananiboii.studienplaner.ui.coach.MarkdownExport
import de.bananiboii.studienplaner.ui.coach.copyText
import de.bananiboii.studienplaner.ui.coach.openNotebookFor
import de.bananiboii.studienplaner.ui.coach.safeNotebookUrl
import de.bananiboii.studienplaner.ui.coach.toast
import de.bananiboii.studienplaner.ui.week.WeekLogic
import de.bananiboii.studienplaner.ui.theme.AppColors
import java.util.TimeZone

@Composable
fun ModuleDetailScreen(
    moduleName: String,
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onEditModule: () -> Unit,
    onSaveNote: (String, String, String) -> Unit,
    onAddNote: (String, String) -> Unit,
    onRenameTopic: (String, String, String) -> Unit,
    onAddTopicGap: (String, String, String) -> Unit,
    onAddTopicNote: (String, String, String) -> Unit,
    onDeleteNote: (String, String) -> Unit,
    onAddTopic: (String, String) -> Unit,
    onToggleTopicDone: (String, String) -> Unit,
    onDeleteTopic: (String, String) -> Unit,
    onAddGap: (String, String) -> Unit,
    onToggleGap: (String, String) -> Unit,
    onDeleteGap: (String, String) -> Unit,
    onSaveLink: (String, Link) -> Unit,
    onDeleteLink: (String, String) -> Unit,
    actions: CoachActions,
    onSaveNotebookUrl: (String, String?) -> Unit,
    onAddTopicsFromText: (String, String) -> Unit,
    onApplyLernstand: (String, List<CoachLernstandEntry>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val module = data.modules[moduleName]
    var openTopicId by rememberSaveable(moduleName) { mutableStateOf<String?>(null) }
    var renameTopicOpen by remember { mutableStateOf(false) }
    val openTopic = openTopicId?.let { id -> module?.topics?.firstOrNull { it.id == id } }
    BackHandler {
        if (openTopicId != null) {
            openTopicId = null
            renameTopicOpen = false
        } else {
            onBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        SubScreenHeader(
            title = if (openTopic != null) {
                openTopic.title.trim().ifEmpty { stringResource(R.string.coach_untitled) }
            } else {
                moduleName
            },
            onBack = {
                if (openTopicId != null) {
                    openTopicId = null
                    renameTopicOpen = false
                } else {
                    onBack()
                }
            },
            actions = {
                if (openTopic != null) {
                    val renameLabel = stringResource(R.string.topic_rename)
                    IconButton(
                        onClick = { renameTopicOpen = true },
                        modifier = Modifier.semantics { contentDescription = renameLabel },
                    ) {
                        AppIconView(AppIcon.EDIT)
                    }
                } else if (module != null) {
                    TextButton(
                        onClick = onEditModule,
                        modifier = Modifier.height(AppSpacing.buttonHeight),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(stringResource(R.string.module_edit))
                    }
                }
                RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
            },
        )

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        if (module == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AppSpacing.screenHorizontal),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.module_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val detail = remember(moduleName, module) { ModuleLogic.detail(moduleName, module) }
            val goal = ModuleLogic.gradeGoal(data)
            val goalOverview = remember(data.modules, goal) { ModuleLogic.goalOverview(data.modules, goal) }
            val goalHint = remember(module, goalOverview) { ModuleLogic.goalHint(module, goalOverview) }
            val uriHandler = LocalUriHandler.current
            val context = LocalContext.current
            var newNoteText by rememberSaveable(moduleName) { mutableStateOf("") }
            var newTopicTitle by rememberSaveable(moduleName) { mutableStateOf("") }
            var newGapText by rememberSaveable(moduleName) { mutableStateOf("") }
            var linkDialogOpen by remember { mutableStateOf(false) }
            var linkBeingEdited by remember { mutableStateOf<Link?>(null) }
            var notebookMenuOpen by remember { mutableStateOf(false) }
            var lernstandOpen by remember { mutableStateOf(false) }
            var themenOpen by remember { mutableStateOf(false) }
            var lernplanOpen by remember { mutableStateOf(false) }
            var markdownExportOpen by remember { mutableStateOf(false) }
            var pendingMarkdown by remember { mutableStateOf<String?>(null) }
            val todayIso = remember(data) { WeekLogic.isoDate(System.currentTimeMillis(), TimeZone.getDefault()) }
            val createDocLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/markdown"),
            ) { uri ->
                val content = pendingMarkdown
                if (uri != null && content != null) {
                    val ok = MarkdownExport.writeToUri(context, uri, content)
                    toast(
                        context,
                        if (ok) {
                            context.getString(
                                R.string.notebooklm_export_saved,
                                data.modules[moduleName]?.notes?.size ?: 0,
                            )
                        } else {
                            context.getString(R.string.notebooklm_export_failed)
                        },
                    )
                    pendingMarkdown = null
                    markdownExportOpen = false
                }
            }

            if (openTopic != null) {
                TopicDetailContent(
                    moduleName = moduleName,
                    data = data,
                    topicId = openTopic.id,
                    todayIso = todayIso,
                    actions = actions,
                    onAddGap = { text -> onAddTopicGap(moduleName, openTopic.id, text) },
                    onAddNote = { text -> onAddTopicNote(moduleName, openTopic.id, text) },
                    onSaveNote = { noteId, text -> onSaveNote(moduleName, noteId, text) },
                    onDeleteNote = { noteId -> onDeleteNote(moduleName, noteId) },
                    onDeleteTopic = {
                        onDeleteTopic(moduleName, openTopic.id)
                        openTopicId = null
                    },
                )
                if (renameTopicOpen) {
                    RenameTopicDialog(
                        currentTitle = openTopic.title.trim(),
                        onDismiss = { renameTopicOpen = false },
                        onSave = { title ->
                            if (title.isNotBlank()) {
                                onRenameTopic(moduleName, openTopic.id, title)
                                renameTopicOpen = false
                            }
                        },
                    )
                }
            } else {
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
                SummaryCard(summary = detail.summary)

                AppCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.cardPadding),
                    ) {
                        CoachCard(
                            data = data,
                            todayIso = todayIso,
                            only = moduleName,
                            actions = actions,
                        )
                    }
                }

                ModuleStandCard(moduleName = moduleName, data = data)

                GradeGoalCard(overview = goalOverview, hint = goalHint)

                SectionTitle(
                    text = stringResource(R.string.module_notes_title),
                    count = detail.notes.size,
                )
                if (detail.notes.isEmpty()) {
                    HintCard(text = stringResource(R.string.module_no_notes))
                }
                NoteAddCard(
                    value = newNoteText,
                    onValueChange = { newNoteText = it },
                    onAdd = {
                        if (newNoteText.isNotBlank()) {
                            onAddNote(moduleName, newNoteText)
                            newNoteText = ""
                        }
                    },
                )
                detail.notes.forEach { note ->
                    key(note.id) {
                        NoteEditCard(
                            note = note,
                            onSave = { text -> onSaveNote(moduleName, note.id, text) },
                        )
                    }
                }

                SectionTitle(
                    text = stringResource(R.string.module_topics_title),
                    count = detail.topics.size,
                )
                AddRow(
                    value = newTopicTitle,
                    onValueChange = { newTopicTitle = it },
                    placeholder = stringResource(R.string.module_topic_add_hint),
                    addDescription = stringResource(R.string.module_topic_add),
                    onAdd = {
                        val title = newTopicTitle.trim()
                        if (title.isNotEmpty()) {
                            onAddTopic(moduleName, title)
                            newTopicTitle = ""
                        }
                    },
                )
                if (detail.topics.isEmpty()) {
                    HintCard(text = stringResource(R.string.module_no_topics))
                } else {
                    detail.topics.forEach { topic ->
                        TopicRow(
                            topic = topic,
                            onOpen = { openTopicId = topic.id },
                            onToggle = { onToggleTopicDone(moduleName, topic.id) },
                            onDelete = { onDeleteTopic(moduleName, topic.id) },
                        )
                    }
                }

                SectionTitle(
                    text = stringResource(R.string.module_gaps_title),
                    count = detail.gaps.size,
                )
                AddRow(
                    value = newGapText,
                    onValueChange = { newGapText = it },
                    placeholder = stringResource(R.string.module_gap_add_hint),
                    addDescription = stringResource(R.string.module_gap_add),
                    onAdd = {
                        val text = newGapText.trim()
                        if (text.isNotEmpty()) {
                            onAddGap(moduleName, text)
                            newGapText = ""
                        }
                    },
                )
                if (detail.gaps.isEmpty()) {
                    HintCard(text = stringResource(R.string.module_no_gaps))
                } else {
                    detail.gaps.forEach { gap ->
                        GapRow(
                            gap = gap,
                            onToggle = { onToggleGap(moduleName, gap.id) },
                            onDelete = { onDeleteGap(moduleName, gap.id) },
                        )
                    }
                }

                SectionTitle(
                    text = stringResource(R.string.module_links_title),
                    count = detail.links.size,
                )
                OutlinedButton(
                    onClick = {
                        linkBeingEdited = null
                        linkDialogOpen = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.module_link_add))
                }
                if (detail.links.isEmpty()) {
                    HintCard(text = stringResource(R.string.module_no_links))
                } else {
                    detail.links.forEach { link ->
                        val rawLink = module.links.orEmpty().firstOrNull { it.id == link.id }
                            ?: Link(id = link.id, title = link.title, url = link.url)
                        LinkRow(
                            link = link,
                            onOpen = {
                                val target = ModuleEditLogic.openableUrl(link.url)
                                if (target != null) {
                                    runCatching { uriHandler.openUri(target) }
                                }
                            },
                            onEdit = {
                                linkBeingEdited = rawLink
                                linkDialogOpen = true
                            },
                            onDelete = { onDeleteLink(moduleName, link.id) },
                        )
                    }
                }

                NotebookLmCard(
                    moduleName = moduleName,
                    data = data,
                    todayIso = todayIso,
                    onOpenMenu = { notebookMenuOpen = true },
                    onOpenNotebook = { openNotebookFor(context, data, moduleName, uriHandler) },
                    onCopyPrompt = {
                        copyText(
                            context,
                            CoachLogic.lernPromptText(data, moduleName, todayIso),
                            "Stand kopiert – in NotebookLM einfügen",
                        )
                        openNotebookFor(context, data, moduleName, uriHandler)
                    },
                    onPasteResult = { lernstandOpen = true },
                )
            }

            if (linkDialogOpen) {
                LinkEditDialog(
                    existing = linkBeingEdited,
                    onDismiss = {
                        linkDialogOpen = false
                        linkBeingEdited = null
                    },
                    onSave = { link ->
                        onSaveLink(moduleName, link)
                        linkDialogOpen = false
                        linkBeingEdited = null
                    },
                )
            }
            if (notebookMenuOpen) {
                NotebookMenuDialog(
                    moduleName = moduleName,
                    data = data,
                    todayIso = todayIso,
                    onDismiss = { notebookMenuOpen = false },
                    onSaveUrl = { url ->
                        onSaveNotebookUrl(moduleName, url)
                        notebookMenuOpen = false
                    },
                    onCopyPrompt = {
                        copyText(
                            context,
                            CoachLogic.lernGrundprompt(),
                            "Grundprompt kopiert – in die Quellen des Notebooks legen",
                        )
                    },
                    onExportMarkdown = {
                        val notes = module.notes
                        if (notes.isEmpty() && module.topics.isEmpty()) {
                            toast(context, "Dieses Modul hat noch keine Notizen.")
                        } else {
                            pendingMarkdown = CoachLogic.moduleMarkdown(data, moduleName, todayIso)
                            notebookMenuOpen = false
                            markdownExportOpen = true
                        }
                    },
                    onLernplan = {
                        notebookMenuOpen = false
                        val message = CoachLogic.lernplanMessage(data, moduleName)
                        if (message != null) toast(context, message) else lernplanOpen = true
                    },
                    onThemen = {
                        notebookMenuOpen = false
                        themenOpen = true
                    },
                )
            }
            if (lernplanOpen) {
                CoachLernplanDialog(
                    moduleName = moduleName,
                    data = data,
                    todayIso = todayIso,
                    onDismiss = { lernplanOpen = false },
                    onPlan = { name, time, length -> actions.onPlanLernblocks(name, time, length) },
                )
            }
            if (themenOpen) {
                CoachThemenDialog(
                    moduleName = moduleName,
                    onDismiss = { themenOpen = false },
                    onAdd = { name, text -> onAddTopicsFromText(name, text) },
                )
            }
            if (lernstandOpen) {
                CoachLernstandDialog(
                    moduleName = moduleName,
                    data = data,
                    onDismiss = { lernstandOpen = false },
                    onApply = { name, entries -> onApplyLernstand(name, entries) },
                )
            }
            if (markdownExportOpen) {
                MarkdownExportDialog(
                    moduleName = moduleName,
                    onDismiss = {
                        markdownExportOpen = false
                        pendingMarkdown = null
                    },
                    onSave = {
                        pendingMarkdown?.let {
                            createDocLauncher.launch(CoachLogic.moduleMarkdownFileName(moduleName))
                        }
                    },
                    onShare = {
                        pendingMarkdown?.let { markdown ->
                            if (MarkdownExport.share(context, moduleName, markdown)) {
                                markdownExportOpen = false
                                pendingMarkdown = null
                            } else {
                                toast(context, context.getString(R.string.notebooklm_export_failed))
                            }
                        }
                    },
                )
            }
            }
        }
    }
}

@Composable
private fun SummaryCard(summary: ModuleSummary) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(summary.colorArgb, dark)
    AppCard {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(accent, CircleShape),
                    )
                    Text(
                        text = summary.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (summary.archived) {
                        ArchivedBadge()
                    }
                }
                Text(
                    text = stringResource(
                        R.string.module_meta,
                        summary.gradeLabel ?: "–",
                        summary.ectsLabel ?: "–",
                        summary.topicCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NoteAddCard(
    value: String,
    onValueChange: (String) -> Unit,
    onAdd: () -> Unit,
) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.module_notes_add_label)) },
                minLines = 2,
                maxLines = 6,
                shape = MaterialTheme.shapes.medium,
            )
            Button(
                onClick = onAdd,
                enabled = value.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.module_note_add))
            }
        }
    }
}

@Composable
private fun NoteEditCard(
    note: ModuleNoteItem,
    onSave: (String) -> Unit,
) {
    var text by remember(note.id, note.done) { mutableStateOf(note.done.orEmpty()) }
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = note.dateLabel ?: stringResource(R.string.module_note_no_date),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                val topicTitle = note.topicTitle
                if (topicTitle != null) {
                    Text(
                        text = topicTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.module_note_field_label)) },
                minLines = 2,
                maxLines = 8,
                shape = MaterialTheme.shapes.medium,
            )
            val todo = note.todo
            if (todo != null) {
                NoteLine(label = stringResource(R.string.module_note_todo), value = todo)
            }
            if (text != note.done.orEmpty()) {
                Button(
                    onClick = { onSave(text) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.module_note_save))
                }
            }
        }
    }
}

@Composable
private fun NoteLine(label: String, value: String?) {
    if (value == null) return
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AddRow(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    addDescription: String,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(placeholder) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
        IconButton(
            onClick = onAdd,
            enabled = value.isNotBlank(),
            modifier = Modifier.semantics { contentDescription = addDescription },
        ) {
            AppIconView(AppIcon.PLUS)
        }
    }
}

@Composable
private fun TopicRow(
    topic: ModuleTopicItem,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val deleteLabel = stringResource(R.string.module_topic_delete)
    val checkRight = de.bananiboii.studienplaner.ui.theme.LocalCheckRight.current
    val metaParts = buildList {
        addAll(topic.meta)
        if (topic.noteCount > 0) {
            add(pluralStringResource(R.plurals.topic_entries_count, topic.noteCount, topic.noteCount))
        }
    }
    AppCard(onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!checkRight) {
                Checkbox(
                    checked = topic.done,
                    onCheckedChange = { onToggle() },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (topic.done) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (topic.done) TextDecoration.LineThrough else null,
                )
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (topic.gapCount > 0) {
                    Text(
                        text = stringResource(R.string.module_topic_gaps, topic.gapCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (checkRight) {
                Checkbox(
                    checked = topic.done,
                    onCheckedChange = { onToggle() },
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteLabel },
            ) {
                AppIconView(AppIcon.DELETE)
            }
        }
    }
}

@Composable
private fun GapRow(
    gap: ModuleGapItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val source = when (gap.sourceType) {
        GapSource.MODULE -> stringResource(R.string.module_gap_from_module)
        GapSource.TOPIC -> stringResource(R.string.module_gap_from_topic, gap.sourceTitle)
        GapSource.NOTE -> stringResource(R.string.module_gap_from_note, gap.sourceTitle)
    }
    val deleteLabel = stringResource(R.string.module_gap_delete)
    val checkRight = de.bananiboii.studienplaner.ui.theme.LocalCheckRight.current
    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!checkRight) {
                Checkbox(
                    checked = gap.done,
                    onCheckedChange = { onToggle() },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = gap.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (gap.done) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (gap.done) TextDecoration.LineThrough else null,
                )
                Text(
                    text = source,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (checkRight) {
                Checkbox(
                    checked = gap.done,
                    onCheckedChange = { onToggle() },
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteLabel },
            ) {
                AppIconView(AppIcon.DELETE)
            }
        }
    }
}

@Composable
private fun LinkRow(
    link: ModuleLinkItem,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val editLabel = stringResource(R.string.module_link_edit)
    val deleteLabel = stringResource(R.string.module_link_delete)
    AppCard(onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = link.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val url = link.url
                if (url != null && url != link.title) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.semantics { contentDescription = editLabel },
            ) {
                AppIconView(AppIcon.EDIT)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics { contentDescription = deleteLabel },
            ) {
                AppIconView(AppIcon.DELETE)
            }
        }
    }
}

@Composable
private fun LinkEditDialog(
    existing: Link?,
    onDismiss: () -> Unit,
    onSave: (Link) -> Unit,
) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember(existing?.id) { mutableStateOf(existing?.url.orEmpty()) }
    var errors by remember { mutableStateOf(LinkFormErrors()) }

    fun clearErrors() {
        if (errors.hasErrors) errors = LinkFormErrors()
    }

    val save: () -> Unit = {
        val validation = ModuleEditLogic.validateLink(title, url)
        errors = validation.errors
        val draft = validation.draft
        if (draft != null) {
            onSave(ModuleEditLogic.buildLink(existing, draft))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.module_link_add else R.string.module_link_edit,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.module_link_name_label)) },
                    isError = errors.title,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.title) {
                    Text(
                        text = stringResource(R.string.module_link_name_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.module_link_url_label)) },
                    placeholder = { Text(stringResource(R.string.module_link_url_hint)) },
                    isError = errors.url,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.url) {
                    Text(
                        text = stringResource(R.string.module_link_url_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = save) {
                Text(stringResource(R.string.event_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.event_cancel))
            }
        },
    )
}


/** Lernstand der Themen wie `modStandHTML`: Stand- und Sicherheitsbalken mit Legende. */
@Composable
private fun ModuleStandCard(moduleName: String, data: UserData) {
    val module = data.modules[moduleName] ?: return
    if (module.topics.isEmpty()) return
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val fertig = module.topics.count { it.stand?.trim()?.lowercase() == "fertig" }
    val dran = module.topics.count { it.stand?.trim()?.lowercase() == "dran" }
    val offen = module.topics.size - fertig - dran
    val sicher = module.topics.count { it.sicher?.trim()?.lowercase() == "sicher" }
    val wackelig = module.topics.count { it.sicher?.trim()?.lowercase() == "wackelig" }
    val ueben = module.topics.count {
        val value = it.sicher?.trim()?.lowercase()
        value == "ueben" || value == "üben"
    }
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.module_stand_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            ) {
                if (fertig > 0) {
                    Box(
                        modifier = Modifier
                            .weight(fertig.toFloat())
                            .height(8.dp)
                            .background(AppColors.accent(0xFF22C55E, dark)),
                    )
                }
                if (dran > 0) {
                    Box(
                        modifier = Modifier
                            .weight(dran.toFloat())
                            .height(8.dp)
                            .background(AppColors.accent(0xFFF59E0B, dark)),
                    )
                }
                if (offen > 0) {
                    Box(
                        modifier = Modifier
                            .weight(offen.toFloat())
                            .height(8.dp)
                            .background(AppColors.accent(0xFF64748B, dark)),
                    )
                }
            }
            Text(
                text = stringResource(R.string.module_stand_legend, fertig, dran, offen),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (sicher + wackelig + ueben > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                ) {
                    if (sicher > 0) {
                        Box(
                            modifier = Modifier
                                .weight(sicher.toFloat())
                                .height(8.dp)
                                .background(AppColors.accent(0xFF22C55E, dark)),
                        )
                    }
                    if (wackelig > 0) {
                        Box(
                            modifier = Modifier
                                .weight(wackelig.toFloat())
                                .height(8.dp)
                                .background(AppColors.accent(0xFFF59E0B, dark)),
                        )
                    }
                    if (ueben > 0) {
                        Box(
                            modifier = Modifier
                                .weight(ueben.toFloat())
                                .height(8.dp)
                                .background(AppColors.accent(0xFFF43F5E, dark)),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.coach_topics_confidence, sicher, wackelig, ueben),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** NotebookLM-Karte wie `notebookCardUI`: öffnen, Stand kopieren, Ergebnis einfügen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotebookLmCard(
    moduleName: String,
    data: UserData,
    todayIso: String,
    onOpenMenu: () -> Unit,
    onOpenNotebook: () -> Unit,
    onCopyPrompt: () -> Unit,
    onPasteResult: () -> Unit,
) {
    val url = remember(data, moduleName) { safeNotebookUrl(data.modules[moduleName]?.notebookUrl) }
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.notebooklm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.height(AppSpacing.buttonHeight),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text(stringResource(R.string.notebooklm_more), maxLines = 1)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (url != null) {
                    Button(
                        onClick = onOpenNotebook,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.notebooklm_open))
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenMenu,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.notebooklm_link_add))
                    }
                }
                OutlinedButton(
                    onClick = onCopyPrompt,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.notebooklm_copy_open))
                }
                OutlinedButton(
                    onClick = onPasteResult,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.notebooklm_paste))
                }
            }
        }
    }
}

/** ⋮-Menü der NotebookLM-Karte wie `nbMenuUI`. */
@Composable
private fun NotebookMenuDialog(
    moduleName: String,
    data: UserData,
    todayIso: String,
    onDismiss: () -> Unit,
    onSaveUrl: (String?) -> Unit,
    onCopyPrompt: () -> Unit,
    onExportMarkdown: () -> Unit,
    onLernplan: () -> Unit,
    onThemen: () -> Unit,
) {
    val context = LocalContext.current
    var url by rememberSaveable(moduleName) { mutableStateOf(data.modules[moduleName]?.notebookUrl.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notebooklm_menu_title, moduleName)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.notebooklm_url_placeholder)) },
                )
                Button(
                    onClick = {
                        val raw = url.trim()
                        val safe = safeNotebookUrl(raw)
                        if (raw.isNotEmpty() && safe == null) {
                            toast(context, "Bitte einen https-Link eingeben")
                        } else {
                            onSaveUrl(safe)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.notebooklm_save))
                }
                OutlinedButton(
                    onClick = onCopyPrompt,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.notebooklm_ground_prompt))
                }
                OutlinedButton(
                    onClick = onExportMarkdown,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.notebooklm_markdown))
                }
                OutlinedButton(
                    onClick = onLernplan,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.notebooklm_lernplan))
                }
                OutlinedButton(
                    onClick = onThemen,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.notebooklm_themen))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_close)) }
        },
    )
}

/** Themen-Detail wie `topicDetailUI` der Web-App: Sicherheit, Lücke notieren, Einträge, Löschen. */
@Composable
private fun TopicDetailContent(
    moduleName: String,
    data: UserData,
    topicId: String,
    todayIso: String,
    actions: CoachActions,
    onAddGap: (String) -> Unit,
    onAddNote: (String) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDeleteTopic: () -> Unit,
) {
    val detail = remember(data, moduleName, topicId, todayIso) {
        CoachLogic.topicDetail(data, moduleName, topicId, todayIso)
    } ?: return
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(detail.colorArgb, dark)
    var gapText by rememberSaveable(moduleName, topicId) { mutableStateOf("") }
    var addOpen by rememberSaveable(moduleName, topicId) { mutableStateOf(false) }
    var noteText by rememberSaveable(moduleName, topicId) { mutableStateOf("") }
    var deleteTopicConfirm by remember { mutableStateOf(false) }
    var deleteNoteId by remember { mutableStateOf<String?>(null) }
    val deleteNote = detail.notes.firstOrNull { it.id == deleteNoteId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = detail.module,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (detail.complete) {
                Text(
                    text = stringResource(R.string.topic_done_badge),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.textOn(detail.colorArgb),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.topic_confidence_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = detail.zuletztLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConfidenceButton(
                        label = stringResource(R.string.topic_confidence_secure),
                        selected = detail.confidence == CoachConfidence.SECURE,
                        onClick = { actions.onSetConfidence(moduleName, topicId, CoachConfidence.SECURE) },
                    )
                    ConfidenceButton(
                        label = stringResource(R.string.topic_confidence_wobbly),
                        selected = detail.confidence == CoachConfidence.WOBBLY,
                        onClick = { actions.onSetConfidence(moduleName, topicId, CoachConfidence.WOBBLY) },
                    )
                    ConfidenceButton(
                        label = stringResource(R.string.topic_confidence_practice),
                        selected = detail.confidence == CoachConfidence.PRACTICE,
                        onClick = { actions.onSetConfidence(moduleName, topicId, CoachConfidence.PRACTICE) },
                    )
                }
                AddRow(
                    value = gapText,
                    onValueChange = { gapText = it },
                    placeholder = stringResource(R.string.topic_gap_add_hint),
                    addDescription = stringResource(R.string.topic_gap_add),
                    onAdd = {
                        val text = gapText.trim()
                        if (text.isNotEmpty()) {
                            onAddGap(text)
                            gapText = ""
                        }
                    },
                )
            }
        }

        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.topic_entries_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = { addOpen = !addOpen },
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(R.string.topic_entry_add))
                    }
                }
                if (addOpen) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.topic_entry_new_label)) },
                        minLines = 2,
                        maxLines = 6,
                        shape = MaterialTheme.shapes.medium,
                    )
                    Button(
                        onClick = {
                            val text = noteText.trim()
                            if (text.isNotEmpty()) {
                                onAddNote(text)
                                noteText = ""
                                addOpen = false
                            }
                        },
                        enabled = noteText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.topic_entry_add_submit))
                    }
                }
                if (detail.notes.isEmpty()) {
                    Text(
                        text = stringResource(R.string.topic_entries_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    detail.notes.forEach { note ->
                        key(note.id) {
                            TopicNoteCard(
                                note = note,
                                onSave = { text -> onSaveNote(note.id, text) },
                                onDelete = { deleteNoteId = note.id },
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { deleteTopicConfirm = true }) {
                Text(
                    text = stringResource(R.string.module_topic_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    if (deleteTopicConfirm) {
        AlertDialog(
            onDismissRequest = { deleteTopicConfirm = false },
            title = { Text(stringResource(R.string.topic_delete_title)) },
            text = { Text(stringResource(R.string.topic_delete_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTopicConfirm = false
                        onDeleteTopic()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.topic_delete_confirm),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTopicConfirm = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
    if (deleteNote != null) {
        AlertDialog(
            onDismissRequest = { deleteNoteId = null },
            title = { Text(stringResource(R.string.topic_entry_delete_title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteNoteId = null
                        onDeleteNote(deleteNote.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.topic_entry_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteNoteId = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

@Composable
private fun ConfidenceButton(label: String, selected: Boolean, onClick: () -> Unit) {
    val padding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    if (selected) {
        Button(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            contentPadding = padding,
        ) {
            Text(label)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            contentPadding = padding,
        ) {
            Text(label)
        }
    }
}

@Composable
private fun TopicNoteCard(
    note: CoachTopicNote,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var editing by remember(note.id) { mutableStateOf(false) }
    var text by remember(note.id, note.text) { mutableStateOf(note.text) }
    val editLabel = stringResource(R.string.topic_entry_edit)
    val deleteLabel = stringResource(R.string.topic_entry_delete)
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = note.dateLabel ?: stringResource(R.string.module_note_no_date),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { editing = !editing },
                    modifier = Modifier.semantics { contentDescription = editLabel },
                ) {
                    AppIconView(AppIcon.EDIT)
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.semantics { contentDescription = deleteLabel },
                ) {
                    AppIconView(AppIcon.DELETE)
                }
            }
            if (editing) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.module_note_field_label)) },
                    minLines = 2,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                )
                if (text != note.text) {
                    Button(
                        onClick = {
                            onSave(text)
                            editing = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.module_note_save))
                    }
                }
            } else {
                if (note.text.isNotBlank()) {
                    Text(
                        text = note.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                note.openGaps.forEach { gap ->
                    Text(
                        text = stringResource(R.string.topic_unklar_prefix, gap),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameTopicDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var title by remember(currentTitle) { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.topic_rename)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.topic_rename_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
        },
        confirmButton = {
            Button(onClick = { onSave(title.trim()) }, enabled = title.isNotBlank()) {
                Text(stringResource(R.string.event_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.event_cancel)) }
        },
    )
}

@Composable
private fun MarkdownExportDialog(
    moduleName: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notebooklm_markdown)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.notebooklm_export_file,
                        CoachLogic.moduleMarkdownFileName(moduleName),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.notebooklm_export_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onShare) {
                    Text(stringResource(R.string.notebooklm_export_share))
                }
                Button(onClick = onSave) {
                    Text(stringResource(R.string.notebooklm_export_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.event_cancel)) }
        },
    )
}
