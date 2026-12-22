package de.bananiboii.studienplaner.ui.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.CalendarSettings
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.today.DueGroup
import de.bananiboii.studienplaner.ui.today.TodayLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.TimeZone
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001

/**
 * Monats- und Wochenansicht im Material-You-Stil: Wochentage, Monatstage bzw. eine Woche mit
 * Markierungen je Art und Terminfarben je Modul, Monats-/Wochenwechsel per Pfeil und Wischen,
 * „Heute“-Knopf, Ein-/Ausklappen wie `calfold` der Web-App (`geraetStand.cal.fold`) und die
 * Einträge des gewählten Tages.
 */
@Composable
fun CalendarScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleFold: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onMonthLabelChange: (String) -> Unit = {},
    activeTapCount: Int = 0,
    openDateIso: String? = null,
    openDateEvent: Int = 0,
    onOpenDateConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    val todayMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val todayIso = remember(todayMillis, timeZone) { WeekLogic.isoDate(todayMillis, timeZone) }
    val folded = CalendarSettings.readFold(data)
    val monthPagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val weekPagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    var selectedIso by rememberSaveable { mutableStateOf<String?>(todayIso) }
    var foldedBaseIso by rememberSaveable { mutableStateOf(CalendarLogic.mondayIso(todayIso)) }
    var handledWeekPage by rememberSaveable { mutableIntStateOf(START_PAGE) }
    var weekNavReady by remember { mutableStateOf(!folded) }
    val monthOffset = monthPagerState.currentPage - START_PAGE
    val month = remember(monthPagerState.currentPage, data, todayMillis, timeZone) {
        CalendarLogic.monthForOffset(todayMillis, monthOffset, data, timeZone)
    }
    val weekOffset = weekPagerState.currentPage - START_PAGE
    val weekStartIso = CalendarLogic.addDaysIso(foldedBaseIso, 7 * weekOffset) ?: foldedBaseIso
    val foldedWeek = remember(weekStartIso, data, todayMillis, timeZone) {
        CalendarLogic.weekForDate(weekStartIso, todayMillis, data, timeZone)
    }
    val gridTitle = if (folded) foldedWeek.label else month.label
    val activeSelectedIso = if (folded) {
        selectedIso?.takeIf { iso -> foldedWeek.days.any { it.iso == iso } }
    } else {
        selectedIso?.takeIf { iso -> month.days.any { it.iso == iso } }
    }
    val entriesByDate = remember(data) { CalendarLogic.entriesByDate(data) }
    val entries = activeSelectedIso?.let { iso -> entriesByDate[iso].orEmpty() }.orEmpty()
    val entriesScroll = rememberScrollState()
    var handledTap by rememberSaveable { mutableStateOf(activeTapCount) }

    // Ein-/Ausklappen wie `calfold`: eingeklappt eine Woche um den gewählten Tag, aufgeklappt der
    // Monat des gewählten Tages. Der Zustand kommt aus `geraetStand.cal.fold`.
    LaunchedEffect(folded) {
        if (folded) {
            weekNavReady = false
            foldedBaseIso = CalendarLogic.mondayIso(selectedIso ?: todayIso)
            handledWeekPage = START_PAGE
            weekPagerState.scrollToPage(START_PAGE)
            weekNavReady = true
        } else {
            weekNavReady = false
            val offset = CalendarLogic.monthOffsetForIso(todayMillis, selectedIso ?: todayIso, timeZone)
            val target = (START_PAGE + offset).coerceIn(0, PAGE_COUNT - 1)
            if (monthPagerState.currentPage != target) monthPagerState.scrollToPage(target)
            weekNavReady = true
        }
    }

    // „Im Kalender zeigen“ aus dem KI-Chat: Ziel-Datum auswählen und Monat/Woche passend stellen.
    LaunchedEffect(openDateEvent) {
        val raw = openDateIso ?: return@LaunchedEffect
        val target = raw.takeIf { CalendarLogic.addDaysIso(it, 0) != null }
        if (target != null) {
            selectedIso = target
            if (folded) {
                weekNavReady = false
                foldedBaseIso = CalendarLogic.mondayIso(target)
                handledWeekPage = START_PAGE
                weekPagerState.scrollToPage(START_PAGE)
                weekNavReady = true
            } else {
                weekNavReady = false
                val offset = CalendarLogic.monthOffsetForIso(todayMillis, target, timeZone)
                val targetPage = (START_PAGE + offset).coerceIn(0, PAGE_COUNT - 1)
                if (monthPagerState.currentPage != targetPage) monthPagerState.scrollToPage(targetPage)
                weekNavReady = true
            }
        }
        onOpenDateConsumed()
    }

    // Wischen/Pfeile in der Wochenansicht: gewählter Tag wandert wie `calStep` um ganze Wochen.
    LaunchedEffect(weekPagerState.settledPage) {
        if (folded && weekNavReady) {
            val delta = weekPagerState.settledPage - handledWeekPage
            if (delta != 0) {
                val base = selectedIso ?: foldedBaseIso
                selectedIso = CalendarLogic.addDaysIso(base, 7 * delta) ?: base
                handledWeekPage = weekPagerState.settledPage
            }
        }
    }

    val goToday: () -> Unit = {
        selectedIso = todayIso
        scope.launch {
            if (folded) {
                weekNavReady = false
                foldedBaseIso = CalendarLogic.mondayIso(todayIso)
                handledWeekPage = START_PAGE
                weekPagerState.scrollToPage(START_PAGE)
                weekNavReady = true
            } else {
                monthPagerState.animateScrollToPage(START_PAGE)
            }
        }
    }

    // Tipp auf den aktiven Reiter wie `calActiveTap` der Web-App: anderer Monat/Tag → heute, sonst nach oben.
    LaunchedEffect(activeTapCount) {
        if (activeTapCount > handledTap) {
            val notAtToday = if (folded) {
                weekOffset != 0 || selectedIso != todayIso
            } else {
                monthOffset != 0 || selectedIso != todayIso
            }
            if (notAtToday) {
                goToday()
            } else {
                entriesScroll.animateScrollTo(0)
            }
        }
        handledTap = activeTapCount
    }

    val prevLabel = stringResource(if (folded) R.string.calendar_prev_week else R.string.calendar_prev)
    val nextLabel = stringResource(if (folded) R.string.calendar_next_week else R.string.calendar_next)
    val foldAction = stringResource(if (folded) R.string.calendar_expand else R.string.calendar_collapse)
    val foldTitle = stringResource(if (folded) R.string.calendar_show_month else R.string.calendar_show_week)
    val plan = data.settings.plan
    SideEffect { onMonthLabelChange(gridTitle) }
    val headerActions: @Composable RowScope.() -> Unit = {
        TextButton(
            onClick = { goToday() },
            modifier = Modifier.height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            Text(stringResource(R.string.calendar_today))
        }
        IconButton(
            onClick = onToggleFold,
            modifier = Modifier.semantics {
                contentDescription = foldAction
                stateDescription = foldTitle
            },
        ) {
            AppIconView(
                AppIcon.CHEVRON_DOWN,
                modifier = Modifier.graphicsLayer { rotationZ = if (folded) 0f else 180f },
            )
        }
        RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            SubScreenHeader(
                title = stringResource(R.string.calendar_title),
                onBack = onBack,
                actions = headerActions,
            )
        } else {
            // Wie im Web: Der Titel steht in der Kopfzeile, hier bleiben „Heute“, Ein-/Ausklappen und Aktualisieren.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = headerActions,
            )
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
                    if (folded) {
                        scope.launch {
                            weekPagerState.animateScrollToPage((weekPagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    } else {
                        selectedIso = null
                        scope.launch {
                            monthPagerState.animateScrollToPage((monthPagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    }
                },
                enabled = if (folded) weekPagerState.currentPage > 0 else monthPagerState.currentPage > 0,
                modifier = Modifier.semantics { contentDescription = prevLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_LEFT)
            }
            Text(
                text = gridTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    if (folded) {
                        scope.launch {
                            weekPagerState.animateScrollToPage((weekPagerState.currentPage + 1).coerceAtMost(PAGE_COUNT - 1))
                        }
                    } else {
                        selectedIso = null
                        scope.launch {
                            monthPagerState.animateScrollToPage((monthPagerState.currentPage + 1).coerceAtMost(PAGE_COUNT - 1))
                        }
                    }
                },
                enabled = if (folded) weekPagerState.currentPage < PAGE_COUNT - 1 else monthPagerState.currentPage < PAGE_COUNT - 1,
                modifier = Modifier.semantics { contentDescription = nextLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_RIGHT)
            }
        }

        WeekdayHeaderRow()
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        val gridHeight by animateDpAsState(
            targetValue = if (folded) 96.dp else 284.dp,
            label = "calendarHeight",
        )
        if (folded) {
            HorizontalPager(
                state = weekPagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight),
            ) { page ->
                val startIso = CalendarLogic.addDaysIso(foldedBaseIso, 7 * (page - START_PAGE)) ?: foldedBaseIso
                val pageWeek = remember(page, foldedBaseIso, data, todayMillis, timeZone) {
                    CalendarLogic.weekForDate(startIso, todayMillis, data, timeZone)
                }
                MonthGrid(
                    weeks = listOf(pageWeek.days),
                    selectedIso = activeSelectedIso,
                    plan = plan,
                    onSelectDay = { iso -> selectedIso = iso },
                )
            }
        } else {
            HorizontalPager(
                state = monthPagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(gridHeight),
            ) { page ->
                val pageMonth = remember(page, data, todayMillis, timeZone) {
                    CalendarLogic.monthForOffset(todayMillis, page - START_PAGE, data, timeZone)
                }
                MonthGrid(
                    weeks = pageMonth.weeks,
                    selectedIso = activeSelectedIso,
                    plan = plan,
                    onSelectDay = { iso -> selectedIso = iso },
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        DayEntriesSection(
            selectedIso = activeSelectedIso,
            entries = entries,
            onOpenEvent = onOpenEvent,
            onOpenTodo = onOpenTodo,
            scrollState = entriesScroll,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun WeekdayHeaderRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        WeekLogic.WEEKDAY_SHORT.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    weeks: List<List<CalendarDay?>>,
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
        weeks.forEach { week ->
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
        day.isToday -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val breakColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .alpha(if (day.inMonth) 1f else 0.35f)
            .clip(MaterialTheme.shapes.small)
            .background(container)
            .then(
                if (day.breakName != null) {
                    Modifier.drawBehind {
                        val step = 10.dp.toPx()
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(
                                color = breakColor,
                                start = androidx.compose.ui.geometry.Offset(x, size.height),
                                end = androidx.compose.ui.geometry.Offset(x + size.height, 0f),
                                strokeWidth = 5.dp.toPx(),
                            )
                            x += step
                        }
                    }
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .semantics { if (day.breakName != null) stateDescription = day.breakName },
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
                    style = MaterialTheme.typography.labelLarge,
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
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Termin-Punkte wie `.mdots` im Web: echte Modulfarbe, ohne Modul die Akzentfarbe.
                day.eventDotColors.forEach { dotColor ->
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(
                                dotColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                                CircleShape,
                            ),
                    )
                }
                val categoryMarkers = day.markers.withIndex()
                    .filter { it.value != CalendarEntryKind.EVENT }
                categoryMarkers.forEach { (index, kind) ->
                    val color = day.markerColors.getOrNull(index)?.let { Color(it) }
                        ?: kindColor(kind, plan)
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(color, CircleShape),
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
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
    ) {
        if (selectedIso == null) {
            HintCard(text = stringResource(R.string.calendar_select_day))
            return@Column
        }
        SectionTitle(
            text = CalendarLogic.dayLabel(selectedIso),
            count = entries.size.takeIf { it > 0 },
        )
        if (entries.isEmpty()) {
            HintCard(text = stringResource(R.string.calendar_no_entries))
        } else {
            entries.forEach { entry ->
                CalendarEntryRow(
                    entry = entry,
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
    onClick: () -> Unit,
) {
    // Wie `colorOf`/`catColor` im Web: rohe Modul- oder Kategoriefarbe, ohne Kontrast-Verschiebung.
    val accent = Color(entry.colorArgb)
    val kindLabel = stringResource(
        when (entry.kind) {
            CalendarEntryKind.EVENT -> R.string.calendar_kind_event
            CalendarEntryKind.TODO -> R.string.calendar_kind_todo
            CalendarEntryKind.ABGABE -> R.string.calendar_kind_abgabe
            CalendarEntryKind.KLAUSUR -> R.string.calendar_kind_klausur
        },
    )

    AppCard(onClick = onClick) {
        Row(
            modifier = Modifier.padding(
                horizontal = AppSpacing.rowHorizontal,
                vertical = AppSpacing.rowVertical,
            ),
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
                        color = entry.subtitleColorArgb?.let { Color(it) }
                            ?: MaterialTheme.colorScheme.onSurfaceVariant,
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
