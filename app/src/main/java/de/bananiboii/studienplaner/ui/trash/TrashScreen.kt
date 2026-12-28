package de.bananiboii.studienplaner.ui.trash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import java.util.TimeZone

/**
 * Papierkorb: zeigt gelöschte Termine und Aufgaben mit Löschdatum.
 * Wiederherstellen holt den Eintrag zurück; endgültiges Löschen fragt vorher nach.
 */
@Composable
fun TrashScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onRestore: (String) -> Unit,
    onDeleteForever: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val timeZone = remember { TimeZone.getDefault() }
    val entries = remember(data.trash, timeZone) { TrashLogic.entries(data, timeZone) }
    var pendingDelete by remember { mutableStateOf<TrashEntry?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader(
            title = stringResource(R.string.trash_title),
            onBack = onBack,
            actions = {
                Text(
                    text = entries.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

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
            if (entries.isEmpty()) {
                HintCard(text = stringResource(R.string.trash_empty))
            } else {
                entries.forEach { entry ->
                    TrashEntryCard(
                        entry = entry,
                        onRestore = { onRestore(entry.item.id) },
                        onDeleteForever = { pendingDelete = entry },
                    )
                }
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        val untitled = stringResource(R.string.trash_untitled)
        val displayTitle = toDelete.title.ifBlank { untitled }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.trash_confirm_title)) },
            text = { Text(stringResource(R.string.trash_confirm_text, displayTitle)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteForever(toDelete.item.id)
                        pendingDelete = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.trash_confirm_yes),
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

@Composable
private fun TrashEntryCard(
    entry: TrashEntry,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    val typeLabel = when (entry.kind) {
        TrashKind.EVENT -> stringResource(R.string.trash_type_event)
        TrashKind.TODO -> stringResource(R.string.trash_type_todo)
        TrashKind.MODULE -> stringResource(R.string.trash_type_module)
        TrashKind.CARD -> stringResource(R.string.trash_type_card)
        TrashKind.NOTE -> stringResource(R.string.trash_type_note)
        TrashKind.OTHER -> stringResource(R.string.trash_type_other)
    }
    val displayTitle = entry.title.ifBlank { stringResource(R.string.trash_untitled) }

    AppCard {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.trash_deleted_at, entry.deletedAtLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (entry.canRestore) {
                OutlinedButton(
                    onClick = onRestore,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.trash_restore))
                }
            }
            TextButton(
                onClick = onDeleteForever,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = stringResource(R.string.trash_delete_forever),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
