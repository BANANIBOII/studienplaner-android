package de.bananiboii.studienplaner.ui.week

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001
private const val MIN_EVENT_MINUTES = 44
private val AxisWidth = 36.dp

@Composable
fun WeekScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val pagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val weekOffset = pagerState.currentPage - START_PAGE
    val currentInfo = remember(pagerState.currentPage, todayMillis, timeZone) {
        WeekLogic.weekInfo(todayMillis, weekOffset, timeZone)
    }
    val range = remember(data.events) { WeekLogic.gridRange(data.events) }
    val refreshLabel = stringResource(R.string.week_refresh)
    val prevLabel = stringResource(R.string.week_prev)
    val nextLabel = stringResource(R.string.week_next)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.week_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = currentInfo.rangeLabel,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = currentInfo.weekLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier.semantics { contentDescription = refreshLabel },
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    AppIconView(AppIcon.REFRESH)
                }
            }
        }

        if (staleMessage != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = staleMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                    )
                    TextButton(onClick = onRefresh, enabled = !isRefreshing) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }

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
                    TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(START_PAGE) } }) {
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
            val schedule = remember(page, data, todayMillis, timeZone) {
                WeekLogic.scheduleForWeek(data, todayMillis, page - START_PAGE, timeZone)
            }
            WeekGrid(schedule = schedule, range = range)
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
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = if (today) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        fontWeight = if (today) FontWeight.Bold else FontWeight.Medium,
                        color = if (today) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekGrid(schedule: WeekSchedule, range: GridRange) {
    val gridHeight = ((range.endMin - range.startMin) * 1f).dp
    val scrollState = rememberScrollState()
    val outline = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 16.dp),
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
                    drawLine(
                        color = outline.copy(
                            alpha = if (minute == range.startMin || minute == range.endMin) 0.75f else 0.45f,
                        ),
                        start = Offset(axisPx, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    minute += 60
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
                    DayColumn(day = day, range = range)
                }
            }

            if (!schedule.hasEvents) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        text = stringResource(R.string.week_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeAxis(range: GridRange) {
    Box(
        modifier = Modifier
            .width(AxisWidth)
            .fillMaxHeight(),
    ) {
        val firstHour = range.startMin / 60
        val lastHour = range.endMin / 60
        for (hour in firstHour..lastHour) {
            val y = ((hour * 60 - range.startMin) * 1f).dp
            val offsetY = if (hour == lastHour) y - 14.dp else y + 2.dp
            Text(
                text = String.format(Locale.US, "%02d:00", hour),
                modifier = Modifier
                    .offset(y = offsetY.coerceAtLeast(0.dp))
                    .width(AxisWidth)
                    .padding(end = 6.dp),
                textAlign = TextAlign.End,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RowScope.DayColumn(day: DaySchedule, range: GridRange) {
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
                EventCard(event = event)
            }
        }
    }
}

@Composable
private fun EventCard(event: PositionedEvent) {
    val base = Color(event.colorArgb)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val container = base.copy(alpha = if (isDark) 0.30f else 0.20f)
    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (event.cancelled) 0.55f else 1f)
            .clip(shape)
            .background(container),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(base),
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
                    fontSize = 9.5.sp,
                    lineHeight = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (event.cancelled) TextDecoration.LineThrough else null,
                )
                Text(
                    text = event.timeLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 8.sp,
                    lineHeight = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
                if (event.room != null) {
                    Text(
                        text = event.room,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
