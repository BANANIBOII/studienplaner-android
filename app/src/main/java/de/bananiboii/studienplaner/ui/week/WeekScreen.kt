package de.bananiboii.studienplaner.ui.week

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.GridDensity
import de.bananiboii.studienplaner.data.GridDensityPreferenceStore
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AddIconButton
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SegmentedOptionRow
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.TopLevelHeader
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.theme.LocalNowColor
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001
private val AxisWidth = 42.dp
private val NowColorDark = Color(0xFFF43F5E)
private val NowColorLight = Color(0xFFE11D48)

/** Ansicht des Stundenplans wie in der Web-App: Woche oder einzelner Tag. */
private enum class WeekViewMode { WEEK, DAY }

@Composable
fun WeekScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onNewEvent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val densityStore = remember { GridDensityPreferenceStore(context) }
    var density by remember { mutableStateOf(densityStore.load()) }
    var viewModeName by rememberSaveable { mutableStateOf(WeekViewMode.WEEK.name) }
    val viewMode = WeekViewMode.valueOf(viewModeName)

    // Wie im Web: jede Minute neu zeichnen, damit die rote Jetzt-Linie mitwandert.
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            val now = System.currentTimeMillis()
            value = now
            delay((60_000L - (now % 60_000L)).coerceAtLeast(1_000L))
        }
    }
    val timeZone = remember { TimeZone.getDefault() }
    val weekPagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val dayPagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()

    val weekOffset = weekPagerState.currentPage - START_PAGE
    val dayOffset = dayPagerState.currentPage - START_PAGE
    val weekInfo = remember(weekPagerState.currentPage, nowMillis, timeZone) {
        WeekLogic.weekInfo(nowMillis, weekOffset, timeZone)
    }
    val dayInfo = remember(dayPagerState.currentPage, nowMillis, timeZone) {
        WeekLogic.dayInfo(nowMillis, dayOffset, timeZone)
    }
    val nowMinutes = remember(nowMillis, timeZone) { WeekLogic.minutesOfDay(nowMillis, timeZone) }
    val range = remember(data.events) { WeekLogic.gridRange(data.events) }
    val hourHeight = density.hourHeightDp
    val isWeek = viewMode == WeekViewMode.WEEK
    val pagerState = if (isWeek) weekPagerState else dayPagerState
    val atCurrent = if (isWeek) weekOffset == 0 else dayOffset == 0
    val prevLabel = stringResource(if (isWeek) R.string.week_prev else R.string.week_day_prev)
    val nextLabel = stringResource(if (isWeek) R.string.week_next else R.string.week_day_next)
    val emptyText = stringResource(if (isWeek) R.string.week_empty else R.string.week_day_empty)

    Column(modifier = modifier.fillMaxSize()) {
        TopLevelHeader(
            kicker = stringResource(R.string.week_title),
            title = if (isWeek) weekInfo.rangeLabel else dayInfo.title,
            subtitle = if (isWeek) weekInfo.weekLabel else dayInfo.weekLabel,
            actions = {
                AddIconButton(onAdd = onNewEvent)
                RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
            },
        )

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        val current = pagerState.currentPage
                        if (current > 0) pagerState.animateScrollToPage(current - 1)
                    }
                },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier.semantics { contentDescription = prevLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_LEFT)
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (atCurrent) {
                    Text(
                        text = stringResource(if (isWeek) R.string.week_current else R.string.week_day_current),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(START_PAGE) } },
                        modifier = Modifier.height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.tab_today))
                    }
                }
            }
            IconButton(
                onClick = {
                    scope.launch {
                        val current = pagerState.currentPage
                        if (current < PAGE_COUNT - 1) pagerState.animateScrollToPage(current + 1)
                    }
                },
                enabled = pagerState.currentPage < PAGE_COUNT - 1,
                modifier = Modifier.semantics { contentDescription = nextLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_RIGHT)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SegmentedOptionRow(
                options = listOf(WeekViewMode.WEEK, WeekViewMode.DAY),
                selected = viewMode,
                onSelect = { target ->
                    if (target != viewMode) {
                        if (target == WeekViewMode.DAY) {
                            scope.launch { dayPagerState.scrollToPage(START_PAGE) }
                        } else {
                            val today = System.currentTimeMillis()
                            val info = WeekLogic.dayInfo(today, dayPagerState.currentPage - START_PAGE, timeZone)
                            val targetPage = (START_PAGE + info.weekOffset).coerceIn(0, PAGE_COUNT - 1)
                            scope.launch { weekPagerState.scrollToPage(targetPage) }
                        }
                        viewModeName = target.name
                    }
                },
                label = { mode ->
                    stringResource(if (mode == WeekViewMode.WEEK) R.string.week_mode_week else R.string.week_mode_day)
                },
            )
            SegmentedOptionRow(
                options = GridDensity.entries,
                selected = density,
                onSelect = { chosen ->
                    density = chosen
                    densityStore.save(chosen)
                },
                label = { option -> densityLabel(option) },
            )
        }
        Spacer(modifier = Modifier.height(2.dp))

        if (isWeek) {
            WeekdayHeaderRow(info = weekInfo)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            HorizontalPager(
                state = weekPagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                val schedule = remember(page, data, nowMillis, timeZone) {
                    WeekLogic.scheduleForWeek(data, nowMillis, page - START_PAGE, timeZone)
                }
                PlanGrid(
                    days = schedule.days,
                    range = range,
                    nowMinutes = nowMinutes,
                    hourHeightDp = hourHeight,
                    wide = false,
                    showEmpty = !schedule.hasEvents,
                    emptyText = emptyText,
                    onOpenEvent = onOpenEvent,
                )
            }
        } else {
            DayHeaderRow(info = dayInfo.day)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            HorizontalPager(
                state = dayPagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                val schedule = remember(page, data, nowMillis, timeZone) {
                    WeekLogic.scheduleForDay(data, nowMillis, page - START_PAGE, timeZone)
                }
                PlanGrid(
                    days = listOf(schedule),
                    range = range,
                    nowMinutes = nowMinutes,
                    hourHeightDp = hourHeight,
                    wide = true,
                    showEmpty = schedule.events.isEmpty(),
                    emptyText = emptyText,
                    onOpenEvent = onOpenEvent,
                )
            }
        }
    }
}

@Composable
private fun densityLabel(density: GridDensity): String = stringResource(
    when (density) {
        GridDensity.COMPACT -> R.string.week_density_compact
        GridDensity.NORMAL -> R.string.week_density_normal
        GridDensity.LARGE -> R.string.week_density_large
    },
)

@Composable
private fun WeekdayHeaderRow(info: WeekInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 4.dp, bottom = 6.dp),
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        info.days.forEach { day ->
            val today = day.isToday
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = WeekLogic.WEEKDAY_SHORT[day.weekdayIndex],
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (today) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .then(
                            if (today) {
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
                        fontWeight = if (today) FontWeight.Bold else FontWeight.Medium,
                        color = if (today) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Kopf der Tagesansicht: Datum des Tages und „Heute“-Markierung (wie der Tag-Kopf im Web). */
@Composable
private fun DayHeaderRow(info: WeekDayInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .padding(top = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = WeekLogic.formatDayDate(info),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (info.isToday) FontWeight.Bold else FontWeight.SemiBold,
                color = if (info.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (info.isToday) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.today_title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Gemeinsames Raster für Wochen- und Tagesansicht; die Höhe der Stunden kommt aus der Dichte. */
@Composable
private fun PlanGrid(
    days: List<DaySchedule>,
    range: GridRange,
    nowMinutes: Int,
    hourHeightDp: Int,
    wide: Boolean,
    showEmpty: Boolean,
    emptyText: String,
    onOpenEvent: (String) -> Unit,
) {
    val gridHeight = WeekLogic.gridHeightDp(range, hourHeightDp).dp
    val scrollState = rememberScrollState()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val dayCount = days.size.coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = AppSpacing.contentBottom),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .height(gridHeight)
                .clipToBounds(),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val axisPx = AxisWidth.toPx()
                val dayWidth = (size.width - axisPx) / dayCount
                var minute = range.startMin
                while (minute <= range.endMin) {
                    val y = WeekLogic.yDp(minute, range, hourHeightDp).dp.toPx()
                    val isHour = minute % 60 == 0
                    val edge = minute == range.startMin || minute == range.endMin
                    if (isHour || edge) {
                        drawLine(
                            color = outline.copy(alpha = if (edge) 0.75f else 0.45f),
                            start = Offset(axisPx, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    } else {
                        drawLine(
                            color = outline.copy(alpha = 0.22f),
                            start = Offset(axisPx, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    minute += 30
                }
                for (day in 0..dayCount) {
                    val x = axisPx + day * dayWidth
                    drawLine(
                        color = outline.copy(alpha = 0.45f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                TimeAxis(range = range, hourHeightDp = hourHeightDp, gridHeight = gridHeight)
                days.forEach { day ->
                    DayColumn(
                        day = day,
                        range = range,
                        hourHeightDp = hourHeightDp,
                        wide = wide,
                        nowOffsetMin = if (day.info.isToday) {
                            WeekLogic.nowLineOffset(range, nowMinutes, true)
                        } else {
                            null
                        },
                        onOpenEvent = onOpenEvent,
                    )
                }
            }

            if (showEmpty) {
                HintCard(
                    text = emptyText,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(AppSpacing.cardPadding),
                )
            }
        }
    }
}

@Composable
private fun TimeAxis(range: GridRange, hourHeightDp: Int, gridHeight: Dp) {
    val labels = remember(range, hourHeightDp) { WeekLogic.axisLabels(range) }
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .width(AxisWidth)
            .fillMaxHeight(),
    ) {
        labels.forEach { label ->
            val y = WeekLogic.yDp(label.minute, range, hourHeightDp).dp
            val offsetY = (y - if (label.half) 6.dp else 7.dp)
                .coerceIn(0.dp, (gridHeight - 14.dp).coerceAtLeast(0.dp))
            Text(
                text = label.label,
                modifier = Modifier
                    .offset(y = offsetY)
                    .width(AxisWidth)
                    .padding(end = 4.dp),
                fontSize = if (label.half) 9.sp else 11.sp,
                lineHeight = 12.sp,
                fontWeight = if (label.half) FontWeight.Medium else FontWeight.Bold,
                textAlign = TextAlign.End,
                color = if (label.half) textColor.copy(alpha = 0.65f) else textColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RowScope.DayColumn(
    day: DaySchedule,
    range: GridRange,
    hourHeightDp: Int,
    wide: Boolean,
    nowOffsetMin: Int?,
    onOpenEvent: (String) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(
                if (day.info.isToday) {
                    Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
                } else {
                    Modifier
                },
            ),
    ) {
        day.events.forEach { event ->
            val laneWidth = maxWidth / event.lanes.coerceAtLeast(1)
            val top = WeekLogic.yDp(event.startMin, range, hourHeightDp).dp
            val duration = (
                WeekLogic.yDp(event.endMin, range, hourHeightDp) -
                    WeekLogic.yDp(event.startMin, range, hourHeightDp)
                ).coerceAtLeast(WeekLogic.minEventHeightDp(hourHeightDp))
            val height = duration.dp
            Box(
                modifier = Modifier
                    .offset(
                        x = laneWidth * event.lane.toFloat(),
                        y = top,
                    )
                    .width(laneWidth)
                    .height(height)
                    .padding(horizontal = 1.dp, vertical = 0.5f.dp),
            ) {
                EventCard(event = event, wide = wide, onClick = { onOpenEvent(event.id) })
            }
        }
        if (nowOffsetMin != null) {
            val nowColor = LocalNowColor.current
                ?: if (AppColors.isDark(MaterialTheme.colorScheme.surface)) NowColorDark else NowColorLight
            Canvas(modifier = Modifier.matchParentSize()) {
                val y = WeekLogic
                    .yDp(
                        nowOffsetMin.coerceIn(0, range.endMin - range.startMin),
                        range,
                        hourHeightDp,
                    )
                    .dp
                    .toPx()
                if (y in 0f..size.height) {
                    drawLine(
                        color = nowColor.copy(alpha = 0.22f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 6.dp.toPx(),
                    )
                    drawLine(
                        color = nowColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawCircle(
                        color = nowColor.copy(alpha = 0.25f),
                        radius = 7.dp.toPx(),
                        center = Offset(0f, y),
                    )
                    drawCircle(
                        color = nowColor,
                        radius = 5.dp.toPx(),
                        center = Offset(0f, y),
                    )
                }
            }
        }
    }
}

@Composable
private fun EventCard(event: PositionedEvent, wide: Boolean, onClick: () -> Unit) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(event.colorArgb, dark)
    val container = AppColors.container(
        argb = event.colorArgb,
        surface = MaterialTheme.colorScheme.surfaceContainerLow,
        darkTheme = dark,
    )
    val danger = LocalNowColor.current ?: if (dark) NowColorDark else NowColorLight
    val shape = MaterialTheme.shapes.extraSmall
    val titleSize = if (wide) 12.sp else 10.sp
    val titleLine = if (wide) 15.sp else 12.sp
    val metaSize = if (wide) 11.sp else 9.sp
    val metaLine = if (wide) 14.sp else 11.sp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (event.cancelled) 0.45f else 1f)
            .clip(shape)
            .background(container)
            .then(if (event.cancelled) Modifier.border(2.dp, danger, shape) else Modifier)
            .clickable(onClick = onClick),
    ) {
        // Je nach Höhe des Termins (Dichte, Terminlänge) bleiben Titel, Zeit und Raum lesbar.
        val cardHeight = maxHeight
        val titleLines = if (cardHeight >= (if (wide) 48.dp else 34.dp)) 2 else 1
        val showTime = cardHeight >= (if (wide) 32.dp else 26.dp)
        val showRoom = event.room != null && cardHeight >= (if (wide) 66.dp else 58.dp)

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 3.dp, end = 2.dp, top = 1.5f.dp, bottom = 1.dp),
            ) {
                Text(
                    text = event.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = titleSize,
                    lineHeight = titleLine,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (event.cancelled) TextDecoration.LineThrough else null,
                )
                if (showTime) {
                    Text(
                        text = event.timeLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = metaSize,
                        lineHeight = metaLine,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (showRoom) {
                    Text(
                        text = event.room ?: "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = metaSize,
                        lineHeight = metaLine,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (event.cancelled) {
            // Rote Diagonale von links unten nach rechts oben wie im Web.
            Canvas(modifier = Modifier.matchParentSize()) {
                drawLine(
                    color = danger,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, 0f),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}
