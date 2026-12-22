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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.KI_CHAT_MAX_TEXT_LENGTH
import de.bananiboii.studienplaner.data.KiChatMessage
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.ErrorBanner
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.SubScreenHeader

/**
 * KI-Chat: Verlauf aus der Tabelle `ki_chat`, Antworten über die Supabase-Funktion `ki-chat`.
 * Kein Streaming, keine Spracheingabe, keine Bilder. Der Gemini-Schlüssel bleibt auf dem Server.
 */
@Composable
fun AiChatScreen(
    state: AiChatUiState,
    onLoad: () -> Unit,
    onLoadOlder: () -> Unit,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onFailedTextConsumed: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var input by rememberSaveable { mutableStateOf("") }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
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
        !state.isClearing
    val canSend = input.isNotBlank() && !state.isSending && !state.isClearing
    val submit: () -> Unit = {
        val text = input.trim()
        if (text.isNotEmpty() && !state.isSending && !state.isClearing) {
            input = ""
            onSend(text)
        }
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
                                            enabled = !state.isSending && !state.isClearing,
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
                                optionsEnabled = !state.isSending && !state.isClearing,
                                onOption = onSend,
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
                    enabled = !state.isSending && !state.isClearing,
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
    onOption: (String) -> Unit,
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
