package de.bananiboii.studienplaner.ui.coach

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.theme.AppColors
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
    activeTapCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val todayIso = remember(data) { WeekLogic.isoDate(System.currentTimeMillis(), TimeZone.getDefault()) }
    val overview = remember(data, todayIso) { CoachLogic.overview(data, todayIso) }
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
                CoachTab.PRACTICE -> PracticeSection(
                    data = data,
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
                    overview = overview,
                    todayIso = todayIso,
                )
                CoachTab.STATS -> StatsSection(stats = stats)
            }
        }
    }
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
    overview: CoachOverview,
    todayIso: String,
) {
    val modules = remember(data, todayIso) { CoachLogic.topicModules(data, todayIso) }
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.section)) {
        if (modules.isEmpty()) {
            HintCard(text = stringResource(R.string.coach_topics_empty))
        } else {
            modules.forEach { module -> TopicModuleCard(module = module) }
        }
        if (overview.gapCount > 0) {
            SectionTitle(
                text = stringResource(R.string.coach_gaps_title),
                count = overview.gapCount,
            )
            overview.gapGroups.forEach { group -> CoachGapGroupSection(group = group) }
        }
    }
}

@Composable
private fun TopicModuleCard(module: CoachTopicModule) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(module.colorArgb, dark)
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(accent, CircleShape),
                )
                Text(
                    text = module.module,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.coach_topics_progress, module.doneCount, module.totalCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearProgressIndicator(
                progress = { module.progress },
                modifier = Modifier.fillMaxWidth(),
                color = accent,
            )
            if (module.secureCount + module.wobblyCount + module.practiceCount > 0) {
                Text(
                    text = stringResource(
                        R.string.coach_topics_confidence,
                        module.secureCount,
                        module.wobblyCount,
                        module.practiceCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            module.topics.forEach { topic -> TopicRow(topic = topic) }
        }
    }
}

@Composable
private fun TopicRow(topic: CoachTopicItem) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = topic.title.ifEmpty { stringResource(R.string.coach_untitled) },
            style = MaterialTheme.typography.bodyLarge,
            color = if (topic.state == CoachTopicState.DONE) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textDecoration = if (topic.state == CoachTopicState.DONE) TextDecoration.LineThrough else null,
        )
        val meta = ArrayList<String>()
        meta.add(
            stringResource(
                when (topic.state) {
                    CoachTopicState.OPEN -> R.string.coach_topic_state_open
                    CoachTopicState.IN_PROGRESS -> R.string.coach_topic_state_progress
                    CoachTopicState.DONE -> R.string.coach_topic_state_done
                },
            ),
        )
        topic.confidence?.let { confidence ->
            meta.add(
                stringResource(
                    when (confidence) {
                        CoachConfidence.SECURE -> R.string.coach_confidence_secure
                        CoachConfidence.WOBBLY -> R.string.coach_confidence_wobbly
                        CoachConfidence.PRACTICE -> R.string.coach_confidence_practice
                    },
                ),
            )
        }
        topic.dueInDays?.let { days ->
            meta.add(
                if (days <= 0) {
                    stringResource(R.string.coach_topic_due_today)
                } else {
                    pluralStringResource(R.plurals.coach_topic_due_in, days, days)
                },
            )
        }
        val quoteRight = topic.quoteRight
        val quoteTotal = topic.quoteTotal
        if (quoteRight != null && quoteTotal != null) {
            meta.add(stringResource(R.string.coach_topic_quote, quoteRight, quoteTotal))
        }
        if (topic.openGapCount > 0) {
            meta.add(pluralStringResource(R.plurals.coach_topic_gaps, topic.openGapCount, topic.openGapCount))
        }
        Text(
            text = meta.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatsSection(stats: CoachStats) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.section)) {
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatValue(
                        value = stats.dueCards.toString(),
                        label = stringResource(R.string.coach_stat_due),
                        modifier = Modifier.weight(1f),
                    )
                    StatValue(
                        value = stats.reviewUnits.toString(),
                        label = stringResource(R.string.coach_stat_reviews),
                        modifier = Modifier.weight(1f),
                    )
                    StatValue(
                        value = stats.quotePercent?.let { "$it %" } ?: "–",
                        label = stringResource(R.string.coach_stat_quote),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (stats.quotePercent != null) {
                    Text(
                        text = stringResource(
                            R.string.coach_stat_quote_detail,
                            stats.quoteRight,
                            stats.quoteTotal,
                            pluralStringResource(R.plurals.coach_topics_count, stats.quoteTopics, stats.quoteTopics),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.coach_stat_quote_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SectionTitle(text = stringResource(R.string.coach_history_title))
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.coach_history_today, stats.todayTotal, stats.goal),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val streakText = pluralStringResource(R.plurals.coach_streak_days, stats.streak, stats.streak)
                Text(
                    text = if (stats.streak > 0) {
                        stringResource(R.string.coach_history_week_streak, stats.weekTotal, streakText)
                    } else {
                        stringResource(R.string.coach_history_week, stats.weekTotal)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { (stats.todayTotal.toFloat() / stats.goal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (stats.streak == 0 && stats.todayTotal == 0) {
                    Text(
                        text = stringResource(R.string.coach_history_restart),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HistoryBars(stats = stats)
            }
        }
    }
}

@Composable
private fun StatValue(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HistoryBars(stats: CoachStats) {
    val weekdays = stringArrayResource(R.array.coach_weekdays_short)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        stats.history.forEach { day ->
            val weekday = weekdays.getOrElse(day.weekdayIndex) { "" }
            val date = CoachLogic.formatShortDate(day.isoDate) ?: day.isoDate
            val units = pluralStringResource(R.plurals.coach_units, day.total, day.total)
            val description = stringResource(R.string.coach_history_bar_description, weekday, date, units)
            val reachedGoal = day.total >= stats.goal
            val barHeight = if (day.total <= 0) {
                0.dp
            } else {
                maxOf(3.dp, (72f * day.total / stats.maxTotal).dp)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier.height(72.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (day.total > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.62f)
                                .height(barHeight)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    if (reachedGoal) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    },
                                ),
                        )
                    }
                }
                Text(
                    text = weekday,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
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
private fun gapSourceLabel(gap: CoachGapItem): String = when (gap.sourceType) {
    GapSource.TOPIC -> stringResource(R.string.module_gap_from_topic, gap.sourceTitle)
    GapSource.NOTE -> stringResource(R.string.module_gap_from_note, gap.sourceTitle)
    GapSource.MODULE -> stringResource(R.string.module_gap_from_module)
}
