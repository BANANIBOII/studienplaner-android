package de.bananiboii.studienplaner.ui.modules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner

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
    onAddTopic: (String, String) -> Unit,
    onToggleTopicDone: (String, String) -> Unit,
    onDeleteTopic: (String, String) -> Unit,
    onAddGap: (String, String) -> Unit,
    onToggleGap: (String, String) -> Unit,
    onDeleteGap: (String, String) -> Unit,
    onSaveLink: (String, Link) -> Unit,
    onDeleteLink: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val module = data.modules[moduleName]
    val backLabel = stringResource(R.string.settings_back)

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.semantics { contentDescription = backLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_LEFT)
            }
            Text(
                text = moduleName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (module != null) {
                TextButton(onClick = onEditModule) {
                    Text(stringResource(R.string.module_edit))
                }
            }
            RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
        }

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        if (module == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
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
            val uriHandler = LocalUriHandler.current
            var newNoteText by rememberSaveable(moduleName) { mutableStateOf("") }
            var newTopicTitle by rememberSaveable(moduleName) { mutableStateOf("") }
            var newGapText by rememberSaveable(moduleName) { mutableStateOf("") }
            var linkDialogOpen by remember { mutableStateOf(false) }
            var linkBeingEdited by remember { mutableStateOf<Link?>(null) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCard(summary = detail.summary)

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
                        .height(48.dp),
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
        }
    }
}

@Composable
private fun SummaryCard(summary: ModuleSummary) {
    val base = Color(summary.colorArgb)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(base),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .background(base, CircleShape),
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                    .height(44.dp),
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                        .height(44.dp),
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
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val deleteLabel = stringResource(R.string.module_topic_delete)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Checkbox(
                checked = topic.done,
                onCheckedChange = { onToggle() },
            )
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
                if (topic.meta.isNotEmpty()) {
                    Text(
                        text = topic.meta.joinToString(" · "),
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Checkbox(
                checked = gap.done,
                onCheckedChange = { onToggle() },
            )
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
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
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
                )
                val url = link.url
                if (url != null && url != link.title) {
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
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
