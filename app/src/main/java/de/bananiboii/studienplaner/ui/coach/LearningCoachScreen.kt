package de.bananiboii.studienplaner.ui.coach

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.TimeZone

@Composable
fun LearningCoachScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onReviewCard: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val todayIso = remember(data) { WeekLogic.isoDate(System.currentTimeMillis(), TimeZone.getDefault()) }
    val overview = remember(data, todayIso) { CoachLogic.overview(data, todayIso) }

    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader(
            title = stringResource(R.string.coach_title),
            onBack = onBack,
            actions = {
                RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
            },
        )

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            if (overview.isEmpty) {
                HintCard(text = stringResource(R.string.coach_empty))
            } else {
                if (overview.dueCardCount > 0) {
                    SectionTitle(
                        text = stringResource(R.string.coach_due_title),
                        count = overview.dueCardCount,
                    )
                    overview.cardGroups.forEach { group ->
                        CoachCardGroupSection(group = group, onReviewCard = onReviewCard)
                    }
                }
                if (overview.gapCount > 0) {
                    SectionTitle(
                        text = stringResource(R.string.coach_gaps_title),
                        count = overview.gapCount,
                    )
                    overview.gapGroups.forEach { group ->
                        CoachGapGroupSection(group = group)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachCardGroupSection(
    group: CoachCardGroup,
    onReviewCard: (String, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CoachGroupHeader(
            label = group.module ?: stringResource(R.string.coach_no_subject),
            colorArgb = group.colorArgb,
            count = group.cards.size,
        )
        group.cards.forEach { card ->
            CoachCardRow(card = card, onReviewCard = onReviewCard)
        }
    }
}

@Composable
private fun CoachGapGroupSection(group: CoachGapGroup) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CoachGroupHeader(
            label = group.module,
            colorArgb = group.colorArgb,
            count = group.gaps.size,
        )
        group.gaps.forEach { gap ->
            AppCard {
                Column(
                    modifier = Modifier.padding(
                        horizontal = AppSpacing.rowHorizontal,
                        vertical = AppSpacing.rowVertical,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = gap.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = gapSourceLabel(gap),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachGroupHeader(label: String, colorArgb: Long, count: Int) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(AppColors.accent(colorArgb, dark), CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CoachCardRow(
    card: CoachCardItem,
    onReviewCard: (String, Boolean) -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    AppCard {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .size(8.dp)
                        .background(AppColors.accent(card.colorArgb, dark), CircleShape),
                )
                val title = if (card.title.isEmpty()) {
                    stringResource(R.string.coach_untitled)
                } else {
                    card.title
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            val note = card.note
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onReviewCard(card.id, false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_again),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = { onReviewCard(card.id, true) },
                    modifier = Modifier
                        .weight(1f)
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_known),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun gapSourceLabel(gap: CoachGapItem): String = when (gap.sourceType) {
    GapSource.TOPIC -> stringResource(R.string.module_gap_from_topic, gap.sourceTitle)
    GapSource.NOTE -> stringResource(R.string.module_gap_from_note, gap.sourceTitle)
    GapSource.MODULE -> stringResource(R.string.module_gap_from_module)
}
