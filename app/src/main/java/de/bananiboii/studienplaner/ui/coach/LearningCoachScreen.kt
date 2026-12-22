package de.bananiboii.studienplaner.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.TimeZone

private enum class CoachTab(val labelRes: Int) {
    PRACTICE(R.string.coach_tab_practice),
    TOPICS(R.string.coach_tab_topics),
    STATS(R.string.coach_tab_stats),
}

@Composable
fun LearningCoachScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onReviewCard: (String, Boolean) -> Unit,
    onOpenModules: () -> Unit,
    actions: CoachActions,
    activeTapCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val todayIso = remember(data) { WeekLogic.isoDate(System.currentTimeMillis(), TimeZone.getDefault()) }
    val stats = remember(data, todayIso) { CoachLogic.stats(data, todayIso) }
    var tab by rememberSaveable { mutableStateOf(CoachTab.PRACTICE) }
    val scrollState = rememberScrollState()
    var handledTap by rememberSaveable { mutableStateOf(activeTapCount) }

    // Tipp auf den aktiven Reiter wie im Web: nach oben scrollen.
    LaunchedEffect(activeTapCount) {
        if (activeTapCount > handledTap) scrollState.animateScrollTo(0)
        handledTap = activeTapCount
    }

    // Die Warteschlange wird beim Öffnen aus den heute fälligen Karten gebildet. „Nochmal“ hängt
    // die Karte hinten an, „Gewusst“ nimmt sie heraus. So bleibt sie auch beim Tab-Wechsel erhalten.
    val queue = rememberSaveable(
        saver = listSaver<SnapshotStateList<String>, String>(
            save = { it.toList() },
            restore = { it.toMutableStateList() },
        ),
    ) {
        CoachLogic.practiceQueue(data, todayIso).map { it.id }.toMutableStateList()
    }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var knownCount by rememberSaveable { mutableStateOf(0) }
    var requeued by rememberSaveable { mutableStateOf(false) }

    val onReview: (Boolean) -> Unit = { known ->
        val id = queue.firstOrNull()
        if (id != null) {
            onReviewCard(id, known)
            queue.removeAt(0)
            if (known) {
                knownCount += 1
                requeued = false
            } else {
                queue.add(id)
                requeued = true
            }
            revealed = false
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Wie im Web: Der Titel steht in der Kopfzeile; Module liegen im Lerncoach-Reiter.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 2.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onOpenModules,
                modifier = Modifier.height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 10.dp),
            ) {
                Text(stringResource(R.string.coach_open_modules))
            }
            RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
        }

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            SegmentedOptionRow(
                options = CoachTab.entries,
                selected = tab,
                onSelect = { tab = it },
                label = { option -> stringResource(option.labelRes) },
            )
            when (tab) {
                CoachTab.PRACTICE -> PracticeTab(
                    data = data,
                    todayIso = todayIso,
                    actions = actions,
                    queue = queue,
                    revealed = revealed,
                    knownCount = knownCount,
                    totalCount = knownCount + queue.size,
                    requeued = requeued,
                    onReveal = { revealed = true },
                    onReview = onReview,
                    onSkip = {
                        if (queue.isNotEmpty()) {
                            queue.removeAt(0)
                            revealed = false
                        }
                    },
                )
                CoachTab.TOPICS -> TopicsSection(
                    data = data,
                    todayIso = todayIso,
                    onOpenModule = actions.onOpenModule,
                    onOpenModules = onOpenModules,
                )
                CoachTab.STATS -> StatsSection(stats = stats)
            }
        }
    }
}

@Composable
private fun PracticeTab(
    data: UserData,
    todayIso: String,
    actions: CoachActions,
    queue: List<String>,
    revealed: Boolean,
    knownCount: Int,
    totalCount: Int,
    requeued: Boolean,
    onReveal: () -> Unit,
    onReview: (Boolean) -> Unit,
    onSkip: () -> Unit,
) {
    if (data.modules.isNotEmpty()) {
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
            ) {
                CoachCard(
                    data = data,
                    todayIso = todayIso,
                    only = null,
                    actions = actions,
                )
            }
        }
    } else {
        HintCard(text = stringResource(R.string.coach_no_modules))
    }

    SectionTitle(text = stringResource(R.string.coach_cards_title))
    PracticeSection(
        data = data,
        queue = queue,
        revealed = revealed,
        knownCount = knownCount,
        totalCount = totalCount,
        requeued = requeued,
        onReveal = onReveal,
        onReview = onReview,
        onSkip = onSkip,
    )
}

@Composable
private fun PracticeSection(
    data: UserData,
    queue: List<String>,
    revealed: Boolean,
    knownCount: Int,
    totalCount: Int,
    requeued: Boolean,
    onReveal: () -> Unit,
    onReview: (Boolean) -> Unit,
    onSkip: () -> Unit,
) {
    if (totalCount == 0) {
        HintCard(text = stringResource(R.string.coach_empty))
        return
    }
    val currentId = queue.firstOrNull()
    if (currentId == null) {
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.coach_practice_done_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = pluralStringResource(R.plurals.coach_practice_done_text, knownCount, knownCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val card = remember(data, currentId) { CoachLogic.practiceCard(data, currentId) }
    val doneFraction = if (totalCount > 0) knownCount.toFloat() / totalCount else 0f

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.section)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.coach_queue_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.coach_queue_remaining, queue.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { doneFraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.coach_queue_done, knownCount, totalCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (card == null) {
            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_card_missing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.coach_next))
                    }
                }
            }
        } else {
            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(AppColors.accent(card.colorArgb, dark), CircleShape),
                        )
                        Text(
                            text = card.module ?: stringResource(R.string.coach_no_subject),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = stringResource(R.string.coach_question_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = card.question.ifEmpty { stringResource(R.string.coach_untitled) },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!revealed) {
                        Button(
                            onClick = onReveal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSpacing.buttonHeight),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.coach_show_answer))
                        }
                    } else {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.coach_answer_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val answer = card.answer
                        when {
                            answer != null -> Text(
                                text = answer,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            card.url != null -> Text(
                                text = card.url,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            else -> Text(
                                text = stringResource(R.string.coach_no_answer),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onReview(false) },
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
                                onClick = { onReview(true) },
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

            if (requeued) {
                Text(
                    text = stringResource(R.string.coach_requeued),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TopicsSection(
    data: UserData,
    todayIso: String,
    onOpenModule: (String) -> Unit,
    onOpenModules: () -> Unit,
) {
    val groups = remember(data, todayIso) { CoachLogic.moduleGroups(data, todayIso) }
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.section)) {
        if (groups.isEmpty()) {
            HintCard(text = stringResource(R.string.coach_no_modules))
        } else {
            groups.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    group.modules.forEach { card ->
                        CoachModuleCardView(card = card, onOpenModule = onOpenModule)
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onOpenModules,
            modifier = Modifier
                .fillMaxWidth()
                .height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.coach_all_modules_search))
        }
    }
}

@Composable
private fun CoachModuleCardView(
    card: CoachModuleCard,
    onOpenModule: (String) -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(card.colorArgb, dark)
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenModule(card.name) },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(accent, CircleShape),
                    )
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = stringResource(R.string.coach_topics_progress, card.doneCount, card.totalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { card.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = accent,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (card.readyToPractice) {
                            stringResource(R.string.coach_mod_ready, card.dueCount)
                        } else {
                            stringResource(R.string.coach_mod_nothing_due)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = card.examDays?.let { days ->
                            pluralStringResource(R.plurals.coach_mod_exam_in, days, days)
                        } ?: stringResource(R.string.coach_mod_no_exam),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (card.submodules.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                card.submodules.forEach { sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenModule(sub.name) }
                            .padding(vertical = 6.dp)
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(AppColors.accent(sub.colorArgb, dark)),
                        )
                        Text(
                            text = buildString {
                                append(sub.name)
                                append(" ")
                                append(stringResource(R.string.coach_submodule_meta, sub.kindLabel, sub.noteCount))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsSection(stats: CoachStats) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
        ) {
            CoachBarsCard(stats = stats)
        }
    }
}
