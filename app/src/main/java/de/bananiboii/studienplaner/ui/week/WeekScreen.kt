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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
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
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AddIconButton
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.TopLevelHeader
import de.bananiboii.studienplaner.ui.theme.AppColors
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001
private const val MIN_EVENT_MINUTES = 52
private val AxisWidth = 42.dp
private val NowColorDark = Color(0xFFF43F5E)
private val NowColorLight = Color(0xFFE11D48)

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
    // Wie im Web: jede Minute neu zeichnen, damit die rote Jetzt-Linie mitwandert.
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            val now = System.currentTimeMillis()
            value = now
            delay((60_000L - (now % 60_000L)).coerceAtLeast(1_000L))
        }
    }
    val timeZone = remember { TimeZone.getDefault() }
    val pagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val weekOffset = pagerState.currentPage - START_PAGE
    val currentInfo = remember(pagerState.currentPage, nowMillis, timeZone) {
        WeekLogic.weekInfo(nowMillis, weekOffset, timeZone)
    }
    val nowMinutes = remember(nowMillis, timeZone) { WeekLogic.minutesOfDay(nowMillis, timeZone) }
    val range = remember(data.events) { WeekLogic.gridRange(data.events) }
    val prevLabel = stringResource(R.string.week_prev)
    val nextLabel = stringResource(R.string.week_next)

    Column(modifier = modifier.fillMaxSize()) {
        TopLevelHeader(
            kicker = stringResource(R.string.week_title),
            title = currentInfo.rangeLabel,
            subtitle = currentInfo.weekLabel,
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
                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    }
                },
                enabled = pagerState.currentPage > 0,
                modifier = Modifier.semantics { contentDescription = prevLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_LEFT)
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (weekOffset == 0) {
                    Text(
                        text = stringResource(R.string.week_current),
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
                        pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(PAGE_COUNT - 1))
                    }
                },
                enabled = pagerState.currentPage < PAGE_COUNT - 1,
                modifier = Modifier.semantics { contentDescription = nextLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_RIGHT)
            }
        }

        WeekdayHeaderRow(info = currentInfo)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            val schedule = remember(page, data, nowMillis, timeZone) {
                WeekLogic.scheduleForWeek(data, nowMillis, page - START_PAGE, timeZone)
            }
            WeekGrid(
                schedule = schedule,
                range = range,
                nowMinutes = nowMinutes,
                onOpenEvent = onOpenEvent,
            )
        }
    }
}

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

@Composable
private fun WeekGrid(
    schedule: WeekSchedule,
    range: GridRange,
    nowMinutes: Int,
    onOpenEvent: (String) -> Unit,
) {
    val gridHeight = ((range.endMin - range.startMin) * 1f).dp
    val scrollState = rememberScrollState()
    val outline = MaterialTheme.colorScheme.outlineVariant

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
                val dayWidth = (size.width - axisPx) / 7f
                val minutes = (range.endMin - range.startMin).coerceAtLeast(1)
                val minutePx = size.height / minutes
                var minute = range.startMin
                while (minute <= range.endMin) {
                    val y = (minute - range.startMin) * minutePx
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
                for (day in 0..7) {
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
                TimeAxis(range = range)
                schedule.days.forEach { day ->
                    DayColumn(
                        day = day,
                        range = range,
                        nowOffsetMin = if (day.info.isToday) {
                            WeekLogic.nowLineOffset(range, nowMinutes, true)
                        } else {
                            null
                        },
                        onOpenEvent = onOpenEvent,
                    )
                }
            }

            if (!schedule.hasEvents) {
                HintCard(
                    text = stringResource(R.string.week_empty),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(AppSpacing.cardPadding),
                )
            }
        }
    }
}

@Composable
private fun TimeAxis(range: GridRange) {
    val gridHeight = ((range.endMin - range.startMin) * 1f).dp
    val labels = remember(range) { WeekLogic.axisLabels(range) }
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .width(AxisWidth)
            .fillMaxHeight(),
    ) {
        labels.forEach { label ->
            val y = ((label.minute - range.startMin) * 1f).dp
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
            val top = ((event.startMin - range.startMin) * 1f).dp
            val duration = (event.endMin - event.startMin).coerceAtLeast(MIN_EVENT_MINUTES)
            val height = (duration * 1f).dp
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
                EventCard(event = event, onClick = { onOpenEvent(event.id) })
            }
        }
        if (nowOffsetMin != null) {
            val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
            val nowColor = if (dark) NowColorDark else NowColorLight
            Canvas(modifier = Modifier.matchParentSize()) {
                val y = nowOffsetMin
                    .coerceIn(0, range.endMin - range.startMin)
                    .dp.toPx()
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
private fun EventCard(event: PositionedEvent, onClick: () -> Unit) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(event.colorArgb, dark)
    val container = AppColors.container(
        argb = event.colorArgb,
        surface = MaterialTheme.colorScheme.surfaceContainerLow,
        darkTheme = dark,
    )
    val danger = if (dark) NowColorDark else NowColorLight
    val shape = MaterialTheme.shapes.extraSmall

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (event.cancelled) 0.45f else 1f)
            .clip(shape)
            .background(container)
            .then(if (event.cancelled) Modifier.border(2.dp, danger, shape) else Modifier)
            .clickable(onClick = onClick),
    ) {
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
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (event.cancelled) TextDecoration.LineThrough else null,
                )
                Text(
                    text = event.timeLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (event.room != null) {
                    Text(
                        text = event.room,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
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
