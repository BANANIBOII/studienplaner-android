package de.bananiboii.studienplaner.ui.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.today.DueGroup
import de.bananiboii.studienplaner.ui.today.TodayLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.TimeZone
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001

/**
 * Monatsansicht im Material-You-Stil: Wochentage, Monatstage mit Markierungen je Art,
 * Monatswechsel per Pfeil und Wischen, „Heute“-Knopf und Einträge des gewählten Tages.
 */
@Composable
fun CalendarScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val todayMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val todayIso = remember(todayMillis, timeZone) { WeekLogic.isoDate(todayMillis, timeZone) }
    val pagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val monthOffset = pagerState.currentPage - START_PAGE
    val month = remember(pagerState.currentPage, data, todayMillis, timeZone) {
        CalendarLogic.monthForOffset(todayMillis, monthOffset, data, timeZone)
    }
    var selectedIso by rememberSaveable { mutableStateOf<String?>(todayIso) }
    val activeSelectedIso = selectedIso?.takeIf { iso -> month.days.any { it.iso == iso } }
    val entriesByDate = remember(data) { CalendarLogic.entriesByDate(data) }
    val entries = activeSelectedIso?.let { iso -> entriesByDate[iso].orEmpty() }.orEmpty()

    val backLabel = stringResource(R.string.settings_back)
    val prevLabel = stringResource(R.string.calendar_prev)
    val nextLabel = stringResource(R.string.calendar_next)
    val plan = data.settings.plan

    Column(modifier = modifier.fillMaxSize()) {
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
                text = stringResource(R.string.calendar_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    selectedIso = todayIso
                    scope.launch {
                        pagerState.animateScrollToPage(START_PAGE)
                    }
                },
            ) {
                Text(stringResource(R.string.calendar_today))
            }
            RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
        }

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    selectedIso = null
                    scope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    }
                },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier.semantics { contentDescription = prevLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_LEFT)
            }
            Text(
                text = month.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    selectedIso = null
                    scope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(PAGE_COUNT - 1))
                    }
                },
                enabled = pagerState.currentPage < PAGE_COUNT - 1,
                modifier = Modifier.semantics { contentDescription = nextLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_RIGHT)
            }
        }

        WeekdayHeaderRow()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(284.dp),
        ) { page ->
            val pageMonth = remember(page, data, todayMillis, timeZone) {
                CalendarLogic.monthForOffset(todayMillis, page - START_PAGE, data, timeZone)
            }
            MonthGrid(
                month = pageMonth,
                selectedIso = activeSelectedIso,
                plan = plan,
                onSelectDay = { iso -> selectedIso = iso },
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        DayEntriesSection(
            selectedIso = activeSelectedIso,
            entries = entries,
            plan = plan,
            onOpenEvent = onOpenEvent,
            onOpenTodo = onOpenTodo,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WeekdayHeaderRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        WeekLogic.WEEKDAY_SHORT.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: CalendarMonth,
    selectedIso: String?,
    plan: PlanColors?,
    onSelectDay: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        month.weeks.forEach { week ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        DayCell(
                            day = day,
                            selected = day.iso == selectedIso,
                            plan = plan,
                            onClick = { onSelectDay(day.iso) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: CalendarDay,
    selected: Boolean,
    plan: PlanColors?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = when {
        selected -> MaterialTheme.colorScheme.secondaryContainer
        day.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .then(
                        if (day.isToday) {
                            Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 13.sp,
                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (day.isToday) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier.height(6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                day.markers.forEach { kind ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(kindColor(kind, plan), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayEntriesSection(
    selectedIso: String?,
    entries: List<CalendarEntry>,
    plan: PlanColors?,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (selectedIso == null) {
            HintCard(text = stringResource(R.string.calendar_select_day))
            return@Column
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = CalendarLogic.dayLabel(selectedIso),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (entries.isNotEmpty()) {
                Text(
                    text = entries.size.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (entries.isEmpty()) {
            HintCard(text = stringResource(R.string.calendar_no_entries))
        } else {
            entries.forEach { entry ->
                CalendarEntryRow(
                    entry = entry,
                    plan = plan,
                    onClick = {
                        if (entry.kind == CalendarEntryKind.EVENT) {
                            onOpenEvent(entry.id)
                        } else {
                            onOpenTodo(entry.id)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CalendarEntryRow(
    entry: CalendarEntry,
    plan: PlanColors?,
    onClick: () -> Unit,
) {
    val accent = kindColor(entry.kind, plan)
    val kindLabel = stringResource(
        when (entry.kind) {
            CalendarEntryKind.EVENT -> R.string.calendar_kind_event
            CalendarEntryKind.TODO -> R.string.calendar_kind_todo
            CalendarEntryKind.ABGABE -> R.string.calendar_kind_abgabe
            CalendarEntryKind.KLAUSUR -> R.string.calendar_kind_klausur
        },
    )

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val timeLabel = entry.timeLabel
                    if (timeLabel != null) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                        )
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                        )
                    }
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (entry.done || entry.cancelled) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = entry.subtitle
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun kindColor(kind: CalendarEntryKind, plan: PlanColors?): Color = when (kind) {
    CalendarEntryKind.EVENT -> MaterialTheme.colorScheme.primary
    CalendarEntryKind.TODO -> Color(TodayLogic.groupColor(plan, DueGroup.TODO))
    CalendarEntryKind.ABGABE -> Color(TodayLogic.groupColor(plan, DueGroup.ABGABE))
    CalendarEntryKind.KLAUSUR -> Color(TodayLogic.groupColor(plan, DueGroup.KLAUSUR))
}
