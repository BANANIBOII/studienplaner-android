package de.bananiboii.studienplaner.ui.mensa

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.MensaDish
import de.bananiboii.studienplaner.data.MensaPrice
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.theme.AppColors

/**
 * Mensa: Speiseplan der Woche (Montag bis Freitag) aus der Supabase-Funktion `mensa`.
 * Nur Anzeige, keine Bestellungen, keine Bewertungen, kein Login.
 */
@Composable
fun MensaScreen(
    state: MensaUiState,
    onLoad: () -> Unit,
    onToday: () -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    LaunchedEffect(Unit) { onLoad() }

    val prevLabel = stringResource(R.string.mensa_prev)
    val nextLabel = stringResource(R.string.mensa_next)

    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader(
            title = stringResource(R.string.mensa_title),
            onBack = onBack,
            actions = {
                TextButton(
                    onClick = onToday,
                    enabled = state.loadedOnce,
                    modifier = Modifier.height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.mensa_today))
                }
            },
        )

        if (state.weekStart.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onPreviousWeek,
                    modifier = Modifier.semantics { contentDescription = prevLabel },
                ) {
                    AppIconView(AppIcon.CHEVRON_LEFT)
                }
                Text(
                    text = state.rangeLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onNextWeek,
                    modifier = Modifier.semantics { contentDescription = nextLabel },
                ) {
                    AppIconView(AppIcon.CHEVRON_RIGHT)
                }
            }
        }

        val error = state.error
        when {
            !state.loadedOnce || (state.isLoading && !state.hasData) -> {
                MensaLoading()
            }

            error != null && !state.fromCache -> {
                MensaErrorState(
                    message = stringResource(error.messageRes()),
                    onRetry = onRetry,
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    if (state.isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (error != null) {
                        StaleDataBanner(
                            staleMessage = stringResource(error.staleMessageRes()),
                            isRefreshing = state.isLoading,
                            onRetry = onRetry,
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = AppSpacing.screenHorizontal,
                            end = AppSpacing.screenHorizontal,
                            top = AppSpacing.contentTop,
                            bottom = AppSpacing.contentBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
                    ) {
                        items(items = state.days, key = { it.info.iso }) { item ->
                            MensaDayCard(item = item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MensaLoading() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.mensa_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun MensaErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "!",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        Text(
            text = stringResource(R.string.mensa_error_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Button(
            onClick = onRetry,
            modifier = Modifier
                .padding(top = 20.dp)
                .height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun MensaDayCard(item: MensaDayItem) {
    val info = item.info
    val day = item.data
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (info.isToday) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = info.weekdayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = info.dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (info.isToday) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Text(
                            text = stringResource(R.string.mensa_today),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            when {
                !day.loaded -> {
                    DayHint(text = stringResource(R.string.mensa_day_not_loaded))
                }

                !day.matchesDate -> {
                    DayHint(text = stringResource(R.string.mensa_no_data))
                }

                day.dishes.isNotEmpty() -> {
                    day.dishes.forEachIndexed { index, dish ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        MensaDishRow(dish = dish)
                    }
                }

                else -> {
                    val hint = day.note?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.mensa_no_plan)
                    DayHint(text = hint)
                }
            }
        }
    }
}

@Composable
private fun DayHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MensaDishRow(dish: MensaDish) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(MensaLogic.dishColorArgb(dish), dark)
    val primaryPrice = MensaLogic.primaryPrice(dish.price)
    val primaryLabel = when {
        dish.price.stud.isNotBlank() -> stringResource(R.string.mensa_student_price)
        dish.price.gast.isNotBlank() -> stringResource(R.string.mensa_price_gast)
        else -> stringResource(R.string.mensa_price_bed)
    }
    val extraPrice = extraPriceText(
        price = dish.price,
        primaryPrice = primaryPrice,
        bedLabel = stringResource(R.string.mensa_price_bed),
        gastLabel = stringResource(R.string.mensa_price_gast),
        studLabel = stringResource(R.string.mensa_student_price),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(accent, MaterialTheme.shapes.extraSmall),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = dish.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 3.dp),
                )
                if (primaryPrice.isNotBlank()) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = primaryPrice,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Text(
                text = dish.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (dish.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    dish.tags.forEach { tag ->
                        val label = MensaLogic.tagLabel(tag)
                        if (label.isNotBlank()) MensaTagChip(tag = tag, label = label)
                    }
                }
            }
            if (dish.allergens.isNotBlank()) {
                Text(
                    text = stringResource(R.string.mensa_allergens, dish.allergens),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (extraPrice.isNotBlank()) {
                Text(
                    text = extraPrice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MensaTagChip(tag: String, label: String) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val argb = MensaLogic.tagColorArgb(tag)
    val accent = AppColors.accent(argb, dark)
    val container = AppColors.container(argb, MaterialTheme.colorScheme.surface, dark)
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = accent,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

private fun extraPriceText(
    price: MensaPrice,
    primaryPrice: String,
    bedLabel: String,
    gastLabel: String,
    studLabel: String,
): String {
    val parts = ArrayList<String>()
    if (price.bed.isNotBlank() && price.bed != primaryPrice) parts.add("$bedLabel ${price.bed}")
    if (price.gast.isNotBlank() && price.gast != primaryPrice) parts.add("$gastLabel ${price.gast}")
    if (price.stud.isNotBlank() && price.stud != primaryPrice) parts.add("$studLabel ${price.stud}")
    return parts.joinToString(" · ")
}
