package de.bananiboii.studienplaner.ui.chat

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.KI_CHAT_MAX_TEXT_LENGTH
import de.bananiboii.studienplaner.data.KiChatMessage
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.ErrorBanner
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import kotlinx.serialization.json.JsonObject

/**
 * KI-Chat: Verlauf aus der Tabelle `ki_chat`, Antworten über die Supabase-Funktion `ki-chat`.
 * Kein Streaming, keine Spracheingabe, keine Bilder. Der Gemini-Schlüssel bleibt auf dem Server.
 */
@Composable
fun AiChatScreen(
    state: AiChatUiState,
    doc: UserData,
    onLoad: () -> Unit,
    onLoadOlder: () -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onFailedTextConsumed: () -> Unit,
    onApplyProposal: (String) -> Unit,
    onUpdateProposal: (String, KiProposalLogic.ProposalEdit) -> Unit,
    onOpenCalendarDate: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var input by rememberSaveable { mutableStateOf("") }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var confirmMessageId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmMessageText by rememberSaveable { mutableStateOf("") }
    var problemText by rememberSaveable { mutableStateOf<String?>(null) }
    var editMessageId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val error = state.error
    val pendingText = state.pendingText

    LaunchedEffect(Unit) { onLoad() }
    LaunchedEffect(state.failedText) {
        val failed = state.failedText
        if (failed != null) {
            if (input.isBlank()) input = failed
            onFailedTextConsumed()
        }
    }

    val canClear = state.messages.isNotEmpty() &&
        !state.isLoading &&
        !state.isLoadingOlder &&
        !state.isSending &&
        !state.isClearing &&
        !state.isApplyingProposal
    val canSend = input.isNotBlank() && !state.isSending && !state.isClearing && !state.isApplyingProposal
    val proposalEnabled = !state.isSending && !state.isClearing && !state.isApplyingProposal
    val submit: () -> Unit = {
        val text = input.trim()
        if (text.isNotEmpty() && !state.isSending && !state.isClearing && !state.isApplyingProposal) {
            input = ""
            onSend(text)
        }
    }
    val onProposalAction: (String) -> Unit = { messageId ->
        val message = state.messages.firstOrNull { it.id == messageId }
        val v = message?.vorschlag as? JsonObject
        if (v != null) {
            val problem = KiProposalLogic.problem(v, doc)
            if (problem.isNotEmpty()) {
                problemText = problem
            } else {
                confirmMessageId = messageId
                confirmMessageText = KiProposalLogic.confirmationText(v, doc, EventEditLogic.todayIso())
            }
        }
    }
    val onProposalEdit: (String) -> Unit = { messageId ->
        val message = state.messages.firstOrNull { it.id == messageId }
        val v = message?.vorschlag as? JsonObject
        if (KiProposalLogic.isEditable(v)) editMessageId = messageId
    }

    val showOlderItem = state.hasMore || state.isLoadingOlder
    val totalItems = (if (showOlderItem) 1 else 0) +
        state.messages.size +
        (if (pendingText != null) 1 else 0) +
        (if (state.isSending) 1 else 0)
    val tailKey = pendingText ?: state.messages.lastOrNull()?.id
    LaunchedEffect(tailKey, state.isSending) {
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        SubScreenHeader(
            title = stringResource(R.string.chat_title),
            onBack = onBack,
            actions = {
                TextButton(
                    onClick = { showClearDialog = true },
                    enabled = canClear,
                    modifier = Modifier.height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.chat_clear))
                }
            },
        )

        if (error != null && !state.isClearing) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = AppSpacing.contentTop),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ErrorBanner(message = stringResource(error.messageRes()))
                if (!state.isSending && !state.isLoading && !state.isLoadingOlder && !state.isClearing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onLoad,
                            modifier = Modifier.height(AppSpacing.buttonHeight),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.chat_reload))
                        }
                    }
                }
            }
        }

        val showEmpty = state.messages.isEmpty() && pendingText == null && !state.isSending
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                state.isLoading && state.messages.isEmpty() && pendingText == null && !state.isSending -> {
                    ChatLoading()
                }

                showEmpty -> {
                    HintCard(
                        text = stringResource(R.string.chat_empty),
                        modifier = Modifier
                            .padding(horizontal = AppSpacing.screenHorizontal)
                            .padding(top = AppSpacing.contentTop),
                    )
                }

                else -> {
                    val suggestions = AiChatLogic.suggestions(state)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = AppSpacing.screenHorizontal,
                            vertical = AppSpacing.contentTop,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (showOlderItem) {
                            item(key = "older") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.isLoadingOlder) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        TextButton(
                                            onClick = onLoadOlder,
                                            enabled = proposalEnabled,
                                            modifier = Modifier.height(AppSpacing.buttonHeight),
                                            shape = MaterialTheme.shapes.medium,
                                        ) {
                                            Text(stringResource(R.string.chat_load_older))
                                        }
                                    }
                                }
                            }
                        }
                        items(items = state.messages, key = { it.id }) { message ->
                            ChatMessageItem(
                                message = message,
                                options = if (!message.isUser && message.id == suggestions.messageId) {
                                    suggestions.options
                                } else {
                                    emptyList()
                                },
                                optionsEnabled = proposalEnabled,
                                proposalEnabled = proposalEnabled,
                                onOption = onSend,
                                onProposalAction = onProposalAction,
                                onProposalEdit = onProposalEdit,
                                onShowInCalendar = onOpenCalendarDate,
                            )
                        }
                        if (pendingText != null) {
                            item(key = "pending-user") {
                                ChatBubble(text = pendingText, isUser = true)
                            }
                        }
                        if (state.isSending) {
                            item(key = "pending-answer") {
                                AnswerPendingBubble()
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { value ->
                        if (value.length <= KI_CHAT_MAX_TEXT_LENGTH) input = value
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !state.isSending && !state.isClearing && !state.isApplyingProposal,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.chat_input_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    shape = MaterialTheme.shapes.medium,
                    minLines = 1,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                )
                Button(
                    onClick = submit,
                    enabled = canSend,
                    modifier = Modifier.height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Text(stringResource(R.string.chat_send), maxLines = 1)
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.chat_clear_confirm_title)) },
            text = { Text(stringResource(R.string.chat_clear_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClear()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.chat_clear_confirm_yes),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    val confirmId = confirmMessageId
    if (confirmId != null) {
        AlertDialog(
            onDismissRequest = { confirmMessageId = null },
            title = { Text(stringResource(R.string.chat_proposal_confirm_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text = confirmMessageText)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmMessageId = null
                        onApplyProposal(confirmId)
                    },
                    enabled = proposalEnabled,
                ) {
                    Text(stringResource(R.string.chat_proposal_confirm_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmMessageId = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    val problem = problemText
    if (problem != null) {
        AlertDialog(
            onDismissRequest = { problemText = null },
            title = { Text(stringResource(R.string.chat_proposal_problem_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text = problem)
                }
            },
            confirmButton = {
                TextButton(onClick = { problemText = null }) {
                    Text(stringResource(R.string.chat_proposal_ok))
                }
            },
        )
    }

    val editId = editMessageId
    val editProposal = editId?.let { id ->
        state.messages.firstOrNull { it.id == id }?.vorschlag as? JsonObject
    }?.takeIf { KiProposalLogic.isEditable(it) }
    if (editId != null && editProposal != null) {
        EditProposalDialog(
            messageId = editId,
            initial = KiProposalLogic.editValues(editProposal),
            enabled = proposalEnabled,
            onDismiss = { editMessageId = null },
            onSave = { edit ->
                editMessageId = null
                onUpdateProposal(editId, edit)
            },
        )
    }
}

@Composable
private fun ChatLoading() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.chat_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageItem(
    message: KiChatMessage,
    options: List<String>,
    optionsEnabled: Boolean,
    proposalEnabled: Boolean,
    onOption: (String) -> Unit,
    onProposalAction: (String) -> Unit,
    onProposalEdit: (String) -> Unit,
    onShowInCalendar: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ChatBubble(text = message.text, isUser = message.isUser)
        if (!message.isUser && options.isNotEmpty()) {
            // Wie die Web-App: kleine umrandete Knöpfe, umbrechend statt seitlich scrollend.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.forEach { option ->
                    OutlinedButton(
                        onClick = { onOption(option) },
                        enabled = optionsEnabled,
                        modifier = Modifier.heightIn(min = 40.dp),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = option,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        val proposalCard = KiProposalLogic.card(message)
        if (proposalCard != null) {
            ProposalCardView(
                card = proposalCard,
                enabled = proposalEnabled,
                onEdit = { onProposalEdit(message.id) },
                onAction = { onProposalAction(message.id) },
            )
        }
        val calendarIso = KiProposalLogic.calendarIso(message)
        if (calendarIso != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    onClick = { onShowInCalendar(calendarIso) },
                    modifier = Modifier.heightIn(min = 38.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.chat_proposal_calendar))
                }
            }
        }
    }
}

@Composable
private fun ProposalCardView(
    card: KiProposalLogic.ProposalCard,
    enabled: Boolean,
    onEdit: () -> Unit,
    onAction: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = card.kopf,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = card.titel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (card.zeile.isNotEmpty() || card.rep.isNotEmpty()) {
                Text(
                    text = card.zeile + card.rep,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (card.editable) {
                    OutlinedButton(
                        onClick = onEdit,
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 38.dp),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.chat_proposal_edit))
                    }
                }
                Button(
                    onClick = onAction,
                    enabled = enabled,
                    modifier = Modifier.heightIn(min = 38.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(card.actionLabel)
                }
            }
        }
    }
}

@Composable
private fun EditProposalDialog(
    messageId: String,
    initial: KiProposalLogic.ProposalEdit,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (KiProposalLogic.ProposalEdit) -> Unit,
) {
    var art by rememberSaveable(messageId) { mutableStateOf(initial.art) }
    var title by rememberSaveable(messageId) { mutableStateOf(initial.titel) }
    var datum by rememberSaveable(messageId) { mutableStateOf(initial.datum) }
    var uhrzeit by rememberSaveable(messageId) { mutableStateOf(initial.uhrzeit) }
    var prioritaet by rememberSaveable(messageId) { mutableStateOf(initial.prioritaet) }
    var dauer by rememberSaveable(messageId) { mutableStateOf(initial.dauer) }
    var wiederholung by rememberSaveable(messageId) { mutableStateOf(initial.wiederholung) }
    var errorText by rememberSaveable(messageId) { mutableStateOf<String?>(null) }
    val errorTitle = stringResource(R.string.chat_proposal_error_title)
    val errorDate = stringResource(R.string.chat_proposal_error_date)
    val errorTime = stringResource(R.string.chat_proposal_error_time)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.chat_proposal_edit_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProposalDropdown(
                    label = stringResource(R.string.chat_proposal_label_art),
                    selected = art,
                    options = KiProposalLogic.ART_LABELS,
                    enabled = enabled,
                    onSelect = {
                        art = it
                        errorText = null
                    },
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_proposal_label_title)) },
                    singleLine = true,
                    enabled = enabled,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = datum,
                    onValueChange = {
                        datum = it
                        errorText = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_proposal_label_date)) },
                    placeholder = { Text(stringResource(R.string.chat_proposal_date_hint)) },
                    singleLine = true,
                    enabled = enabled,
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = uhrzeit,
                    onValueChange = {
                        uhrzeit = it
                        errorText = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_proposal_label_time)) },
                    placeholder = { Text(stringResource(R.string.chat_proposal_time_hint)) },
                    singleLine = true,
                    enabled = enabled,
                    shape = MaterialTheme.shapes.medium,
                )
                ProposalDropdown(
                    label = stringResource(R.string.chat_proposal_label_priority),
                    selected = prioritaet,
                    options = KiProposalLogic.PRIORITY_VALUES.map { it to it },
                    enabled = enabled,
                    onSelect = {
                        prioritaet = it
                        errorText = null
                    },
                )
                OutlinedTextField(
                    value = dauer,
                    onValueChange = {
                        dauer = it
                        errorText = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.chat_proposal_label_duration)) },
                    placeholder = { Text(stringResource(R.string.chat_proposal_duration_placeholder)) },
                    singleLine = true,
                    enabled = enabled,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                )
                ProposalDropdown(
                    label = stringResource(R.string.chat_proposal_label_repeat),
                    selected = wiederholung,
                    options = KiProposalLogic.REPEAT_LABELS,
                    enabled = enabled,
                    onSelect = {
                        wiederholung = it
                        errorText = null
                    },
                )
                errorText?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorText = errorTitle
                        return@TextButton
                    }
                    val dateIso = if (datum.isBlank()) "" else EventEditLogic.parseDate(datum)
                    if (dateIso == null) {
                        errorText = errorDate
                        return@TextButton
                    }
                    val time = if (uhrzeit.isBlank()) {
                        ""
                    } else {
                        val minutes = EventEditLogic.parseTime(uhrzeit)
                        if (minutes == null) {
                            errorText = errorTime
                            return@TextButton
                        }
                        EventEditLogic.formatTimeForInput(minutes)
                    }
                    onSave(
                        KiProposalLogic.ProposalEdit(
                            art = art.ifEmpty { "todo" },
                            titel = cleanTitle,
                            datum = dateIso,
                            uhrzeit = time,
                            prioritaet = prioritaet.ifEmpty { "mittel" },
                            dauer = dauer,
                            wiederholung = wiederholung.ifEmpty { "einmal" },
                        ),
                    )
                },
                enabled = enabled,
            ) {
                Text(stringResource(R.string.chat_proposal_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.event_cancel))
            }
        },
    )
}

@Composable
private fun ProposalDropdown(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second ?: selected
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            OutlinedButton(
                onClick = { open = true },
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = selectedLabel,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
            ) {
                options.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(optionLabel) },
                        onClick = {
                            open = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(text: String, isUser: Boolean) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val maxBubbleWidth = maxWidth * 0.85f
        Surface(
            modifier = Modifier
                .align(if (isUser) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = maxBubbleWidth),
            shape = MaterialTheme.shapes.large,
            color = if (isUser) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isUser) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun AnswerPendingBubble() {
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.align(Alignment.CenterStart),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.chat_answer_pending),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
