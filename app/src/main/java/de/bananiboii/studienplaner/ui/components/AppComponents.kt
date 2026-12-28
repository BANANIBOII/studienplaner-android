package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R

/** Gemeinsame Abstände und Größen für alle Bildschirme. */
object AppSpacing {
    val screenHorizontal = 20.dp
    val topHeaderTop = 12.dp
    val subHeaderTop = 8.dp
    val contentTop = 8.dp
    val contentBottom = 24.dp
    val section = 12.dp
    val cardPadding = 16.dp
    val rowHorizontal = 14.dp
    val rowVertical = 12.dp
    val buttonHeight = 48.dp
    /** Breite, in der Inhalte auf breiten Fenstern (Tablet quer) mittig laufen. */
    val wideContent = 920.dp
    /** Schmale Inhaltsbreite für Formulare und Anmeldung. */
    val narrowContent = 560.dp
}

/** Einheitliche Karte: gleiche Form, gleiche Farbe, gleiche Breite. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        content()
    }
}

/** Anklickbare Karte mit derselben Form und Farbe wie [AppCard]. */
@Composable
fun AppCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        content()
    }
}

/** Kopfzeile der Hauptbereiche: Bereichsname, Titel, optional Untertitel und Aktionen. */
@Composable
fun TopLevelHeader(
    kicker: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = AppSpacing.screenHorizontal, end = 8.dp, top = AppSpacing.topHeaderTop),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = kicker,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = 2.dp),
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = 2.dp),
            )
        }
    }
}

/** Kopfzeile für Unterseiten und Formulare mit Zurück-Pfeil und optionalen Aktionen. */
@Composable
fun SubScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String = stringResource(R.string.settings_back),
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 8.dp, top = AppSpacing.subHeaderTop),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.semantics { contentDescription = backLabel },
        ) {
            AppIconView(AppIcon.CHEVRON_LEFT)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** Gleich hohe Auswahlknöpfe für Formulare (z. B. Aufgabenart oder Notenstatus). */
@Composable
fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (T) -> String,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val selectedOption = option == selected
            Surface(
                onClick = { onSelect(option) },
                modifier = Modifier
                    .weight(1f)
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
                color = if (selectedOption) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                contentColor = if (selectedOption) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                border = BorderStroke(
                    1.dp,
                    if (selectedOption) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

/** Einheitlicher "nicht gefunden"-Zustand für Formulare und Unterseiten. */
@Composable
fun NotFoundScreen(
    title: String,
    message: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader(title = title, onBack = onBack)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = AppSpacing.screenHorizontal),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Gleiche Knopfzeile für alle Formulare: Abbrechen und Speichern. */
@Composable
fun EditorActionRow(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(
            onClick = onCancel,
            modifier = Modifier
                .weight(1f)
                .height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.event_cancel))
        }
        Button(
            onClick = onSave,
            modifier = Modifier
                .weight(1f)
                .height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.event_save))
        }
    }
}

/** Gleicher Löschen-Knopf für alle Formulare. */
@Composable
fun EditorDeleteButton(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onDelete,
        modifier = modifier
            .fillMaxWidth()
            .height(AppSpacing.buttonHeight),
        shape = MaterialTheme.shapes.medium,
    ) {
        Text(
            text = stringResource(R.string.action_delete),
            color = MaterialTheme.colorScheme.error,
        )
    }
}
