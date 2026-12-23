package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.SearchKind
import de.bananiboii.studienplaner.ui.SearchLogic
import de.bananiboii.studienplaner.ui.SearchResult

/**
 * Suchfenster wie in der Web-App (`openSearch`): Feld mit Platzhalter „Module, Mitschriften,
 * To-Dos, Termine …“, darunter Treffergruppen mit hervorgehobenem Begriff.
 */
@Composable
fun SearchDialog(
    data: UserData,
    onDismiss: () -> Unit,
    onOpenModule: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenCard: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    var query by remember { mutableStateOf("") }
    val groups = remember(data, query) { SearchLogic.search(data, query) }

    val openResult: (SearchResult) -> Unit = { result ->
        when (result.kind) {
            SearchKind.MODULE, SearchKind.NOTE, SearchKind.TOPIC -> onOpenModule(result.moduleName ?: result.id)
            SearchKind.TODO -> onOpenTodo(result.id)
            SearchKind.EVENT -> onOpenEvent(result.id)
            SearchKind.CARD -> onOpenCard(result.id)
            SearchKind.SETTINGS -> onOpenSettings()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .fillMaxHeight(0.94f),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.search_title),
                            color = onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.search_close))
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.search_placeholder)) },
                        leadingIcon = { AppIconView(icon = AppIcon.SEARCH, size = 18.dp) },
                        shape = RoundedCornerShape(14.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 8.dp),
                    ) {
                        if (query.isBlank()) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                color = muted,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        } else if (groups.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_empty, query.trim()),
                                color = muted,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                groups.forEach { group ->
                                    Text(
                                        text = "${group.title} · ${group.results.size}",
                                        color = accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                    )
                                    group.results.forEach { result ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { openResult(result) }
                                                .padding(vertical = 9.dp),
                                        ) {
                                            Text(
                                                text = highlight(result.title, query, accent),
                                                color = onSurface,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (result.context.isNotEmpty()) {
                                                Text(
                                                    text = highlight(result.context, query, accent),
                                                    color = muted,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = 1.dp),
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = line.copy(alpha = 0.45f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Hebt alle Vorkommen des Suchbegriffs wie `<mark>` der Web-App hervor. */
private fun highlight(text: String, query: String, color: Color): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    val lowerNeedle = needle.lowercase()
    return buildAnnotatedString {
        var start = 0
        while (start < text.length) {
            val index = lower.indexOf(lowerNeedle, start)
            if (index < 0) {
                append(text.substring(start))
                break
            }
            if (index > start) append(text.substring(start, index))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color, background = color.copy(alpha = 0.14f))) {
                append(text.substring(index, index + lowerNeedle.length))
            }
            start = index + lowerNeedle.length
        }
    }
}
