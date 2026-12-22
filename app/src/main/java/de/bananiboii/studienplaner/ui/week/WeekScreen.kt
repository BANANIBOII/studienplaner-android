package de.bananiboii.studienplaner.ui.week

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.theme.LocalNowColor
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001

/** Breite der Zeitachse wie im Web auf schmalen Handys (`--axis-w: 40px`). */
private val AxisWidth = 40.dp

/** Seitenabstand wie `main { padding: 14px }` der Web-App. */
private val PlanPadding = 14.dp

private val DangerColor = Color(0xFFEF4444)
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
    onSubtitleChange: (String) -> Unit,
    zoomValue: Float = PlanZoom.DEFAULT,
    onZoomCommit: (Float) -> Unit = {},
    activeTapCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableStateOf(PlanZoom.normalize(zoomValue)) }
    var isZooming by remember { mutableStateOf(false) }
    var viewModeName by rememberSaveable { mutableStateOf(WeekViewMode.WEEK.name) }
    val viewMode = WeekViewMode.valueOf(viewModeName)

    // Zoom wie im Web im selben Feld (`geraetStand.zoomY`): ändert sich der Wert von außen, zieht die Ansicht nach.
    LaunchedEffect(zoomValue) {
        if (!isZooming) zoom = PlanZoom.normalize(zoomValue)
    }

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
    val gridScroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    val weekOffset = weekPagerState.currentPage - START_PAGE
    val dayOffset = dayPagerState.currentPage - START_PAGE
    val weekInfo = remember(weekPagerState.currentPage, nowMillis, timeZone) {
        WeekLogic.weekInfo(nowMillis, weekOffset, timeZone)
    }
    val dayInfo = remember(dayPagerState.currentPage, nowMillis, timeZone) {
        WeekLogic.dayInfo(nowMillis, dayOffset, timeZone)
    }
    val todayWeekday = remember(nowMillis, timeZone) {
        WeekLogic.dayInfo(nowMillis, 0, timeZone).day.weekdayIndex
    }
    val nowMinutes = remember(nowMillis, timeZone) { WeekLogic.minutesOfDay(nowMillis, timeZone) }
    val range = remember(data.events) { WeekLogic.gridRange(data.events) }
    val isWeek = viewMode == WeekViewMode.WEEK
    val pagerState = if (isWeek) weekPagerState else dayPagerState
    val emptyText = stringResource(if (isWeek) R.string.week_empty else R.string.week_day_empty)
    val subtitle = if (isWeek) WeekLogic.weekTopbarSub(weekInfo) else WeekLogic.dayTopbarSub(dayInfo)
    SideEffect { onSubtitleChange(subtitle) }

    val currentWeekHasEvents = remember(weekPagerState.currentPage, data, nowMillis, timeZone) {
        if (isWeek) {
            WeekLogic.scheduleForWeek(data, nowMillis, weekPagerState.currentPage - START_PAGE, timeZone).hasEvents
        } else {
            true
        }
    }
    val currentDayHasEvents = remember(dayPagerState.currentPage, data, nowMillis, timeZone) {
        if (isWeek) {
            true
        } else {
            WeekLogic.scheduleForDay(data, nowMillis, dayPagerState.currentPage - START_PAGE, timeZone)
                .events.isNotEmpty()
        }
    }
    val showEmpty = if (isWeek) !currentWeekHasEvents else !currentDayHasEvents

    // Tipp auf einen Wochentag im Kopf: Tagesansicht dieses Tages öffnen (wie `dayopen` im Web).
    val openDay: (Int) -> Unit = { weekdayIndex ->
        val targetOffset = WeekLogic.dayOffsetForWeekTap(weekOffset, weekdayIndex, todayWeekday)
        scope.launch {
            dayPagerState.scrollToPage((START_PAGE + targetOffset).coerceIn(0, PAGE_COUNT - 1))
        }
        viewModeName = WeekViewMode.DAY.name
    }
    // Tipp auf den Tageskopf: zurück zur Woche dieses Tages (wie `toweek` im Web).
    val backToWeek: () -> Unit = {
        val currentDayOffset = dayPagerState.currentPage - START_PAGE
        val targetWeek = WeekLogic.weekOffsetForDayOffset(currentDayOffset, todayWeekday)
        scope.launch {
            weekPagerState.scrollToPage((START_PAGE + targetWeek).coerceIn(0, PAGE_COUNT - 1))
        }
        viewModeName = WeekViewMode.WEEK.name
    }
    BackHandler(enabled = !isWeek) { backToWeek() }

    // Tipp auf den aktiven Reiter wie `planActiveTap` der Web-App:
    // anderer Tag → heute, heute → Woche, andere Woche → aktuelle Woche, sonst → Tagesansicht heute.
    var handledTap by rememberSaveable { mutableStateOf(activeTapCount) }
    LaunchedEffect(activeTapCount) {
        if (activeTapCount > handledTap) {
            val currentDayOffset = dayPagerState.currentPage - START_PAGE
            val currentWeekOffset = weekPagerState.currentPage - START_PAGE
            if (!isWeek) {
                if (currentDayOffset != 0) {
                    dayPagerState.scrollToPage(START_PAGE)
                } else {
                    backToWeek()
                }
            } else if (currentWeekOffset != 0) {
                weekPagerState.scrollToPage(START_PAGE)
            } else {
                dayPagerState.scrollToPage(START_PAGE)
                viewModeName = WeekViewMode.DAY.name
            }
        }
        handledTap = activeTapCount
    }

    Column(modifier = modifier.fillMaxSize()) {
        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PlanPadding)
                .padding(top = 8.dp),
        ) {
            if (isWeek) {
                WeekdayHeaderRow(info = weekInfo, onDayClick = openDay)
            } else {
                DayHeaderRow(info = dayInfo.day, onClick = backToWeek)
            }
            Spacer(modifier = Modifier.height(4.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val baseHour = WeekLogic.baseHourHeightDp(maxHeight.value, range)
                val hourHeight = WeekLogic.hourHeightDp(maxHeight.value, range, zoom)
                val gridHeight = WeekLogic.gridHeightDp(range, hourHeight)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        // Zwei-Finger-Zoom wie im Web: live die Stundenhöhe ändern, beim Loslassen speichern.
                        .pointerInput(baseHour, range) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                var pinchActive = false
                                var d0 = 1f
                                var z0 = 1f
                                var changed = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.size >= 2) {
                                        val a = pressed[0].position
                                        val b = pressed[1].position
                                        val d = hypot(a.x - b.x, a.y - b.y)
                                        if (!pinchActive) {
                                            if (d > 1f) {
                                                pinchActive = true
                                                d0 = d
                                                z0 = zoom
                                                isZooming = true
                                            }
                                        } else if (d0 > 0f) {
                                            val z = PlanZoom.normalize(z0 * d / d0)
                                            if (z != zoom) {
                                                zoom = z
                                                changed = true
                                            }
                                        }
                                        event.changes.forEach { if (it.pressed) it.consume() }
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                                isZooming = false
                                if (changed) {
                                    val committed = PlanZoom.normalize(zoom)
                                    zoom = committed
                                    onZoomCommit(committed)
                                }
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(gridScroll),
                    ) {
                        TimeAxis(range = range, hourHeightDp = hourHeight, gridHeight = gridHeight)
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = !isZooming,
                            modifier = Modifier
                                .weight(1f)
                                .height(gridHeight.dp),
                        ) { page ->
                            if (isWeek) {
                                val schedule = remember(page, data, nowMillis, timeZone) {
                                    WeekLogic.scheduleForWeek(data, nowMillis, page - START_PAGE, timeZone)
                                }
                                PlanGridPage(
                                    days = schedule.days,
                                    range = range,
                                    nowMinutes = nowMinutes,
                                    hourHeightDp = hourHeight,
                                    onOpenEvent = onOpenEvent,
                                )
                            } else {
                                val schedule = remember(page, data, nowMillis, timeZone) {
                                    WeekLogic.scheduleForDay(data, nowMillis, page - START_PAGE, timeZone)
                                }
                                PlanGridPage(
                                    days = listOf(schedule),
                                    range = range,
                                    nowMinutes = nowMinutes,
                                    hourHeightDp = hourHeight,
                                    onOpenEvent = onOpenEvent,
                                )
                            }
                        }
                    }

                    if (showEmpty) {
                        HintCard(
                            text = emptyText,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Wochentag-Köpfe über dem Raster wie `.plan-days` der Web-App: 54 dp hoch, 10 dp Radius, 2 dp Abstand. */
@Composable
private fun WeekdayHeaderRow(info: WeekInfo, onDayClick: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        Spacer(modifier = Modifier.width(4.dp))
        Row(modifier = Modifier.weight(1f)) {
            info.days.forEach { day ->
                DayHeadCard(
                    day = day,
                    wide = false,
                    onClick = { onDayClick(day.weekdayIndex) },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp),
                )
            }
        }
    }
}

/** Kopf der Tagesansicht: ein breiter Tag-Kopf, Tipp führt zur Woche zurück (wie `data-act="toweek"`). */
@Composable
private fun DayHeaderRow(info: WeekDayInfo, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        Spacer(modifier = Modifier.width(4.dp))
        DayHeadCard(
            day = info,
            wide = true,
            onClick = onClick,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 2.dp),
        )
    }
}

/** Tag-Karte im Kopf: Wochentag (12 sp fett, in der Tagesansicht ausgeschrieben) und Datum `TT.MM.`. */
@Composable
private fun DayHeadCard(
    day: WeekDayInfo,
    wide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = day.isToday
    val accent = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(10.dp)

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(if (today) accent else card)
            .border(1.dp, if (today) Color.Transparent else line, shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = if (wide) {
                WeekLogic.WEEKDAY_LONG[day.weekdayIndex.coerceIn(0, WeekLogic.WEEKDAY_LONG.size - 1)]
            } else {
                WeekLogic.WEEKDAY_SHORT[day.weekdayIndex.coerceIn(0, WeekLogic.WEEKDAY_SHORT.size - 1)]
            },
            color = if (today) background else muted,
            fontSize = if (wide) 18.sp else 12.sp,
            lineHeight = if (wide) 22.sp else 14.sp,
            fontWeight = if (wide) FontWeight.ExtraBold else FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        if (today) {
            Box(
                modifier = Modifier
                    .background(accent, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 1.dp),
            ) {
                Text(
                    text = WeekLogic.formatShortDate(day),
                    color = background,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        } else {
            Text(
                text = WeekLogic.formatShortDate(day),
                color = muted.copy(alpha = 0.8f),
                fontSize = 11.sp,
                lineHeight = 13.sp,
                maxLines = 1,
            )
        }
    }
}

/** Raster einer Seite (Woche oder Tag): nur waagerechte Stundenlinien, keine senkrechten Tageslinien. */
@Composable
private fun PlanGridPage(
    days: List<DaySchedule>,
    range: GridRange,
    nowMinutes: Int,
    hourHeightDp: Float,
    onOpenEvent: (String) -> Unit,
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.matchParentSize()) {
            var minute = range.startMin
            while (minute <= range.endMin) {
                if (minute % 60 == 0) {
                    val y = WeekLogic.yDp(minute, range, hourHeightDp).dp.toPx()
                    drawLine(
                        color = outline,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                minute += 30
            }
        }
        Row(modifier = Modifier.fillMaxSize()) {
            days.forEach { day ->
                val nowMinute = if (day.info.isToday && WeekLogic.nowLineOffset(range, nowMinutes, true) != null) {
                    nowMinutes
                } else {
                    null
                }
                DayColumn(
                    day = day,
                    range = range,
                    hourHeightDp = hourHeightDp,
                    nowMinute = nowMinute,
                    onOpenEvent = onOpenEvent,
                )
            }
        }
    }
}

/**
 * Zeitachse wie `.axis` der Web-App: volle Stunden 10 sp, halbe Stunden 9 sp und blasser.
 * Bei sehr kleiner Stundenhöhe wird nur jede zweite Beschriftung gezeigt, damit sie lesbar bleibt.
 */
@Composable
private fun TimeAxis(range: GridRange, hourHeightDp: Float, gridHeight: Float) {
    val labels = remember(range, hourHeightDp) {
        val stepPx = 30f * hourHeightDp / 60f
        val every = maxOf(1, ceil(14f / stepPx.coerceAtLeast(0.1f)).toInt())
        WeekLogic.axisLabels(range).filterIndexed { index, _ -> index % every == 0 }
    }
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .width(AxisWidth)
            .height(gridHeight.dp),
    ) {
        labels.forEach { label ->
            val y = WeekLogic.yDp(label.minute, range, hourHeightDp).dp
            val offsetY = (y - if (label.half) 4.dp else 8.dp)
                .coerceIn(0.dp, (gridHeight.dp - 14.dp).coerceAtLeast(0.dp))
            Text(
                text = label.label,
                modifier = Modifier
                    .offset(y = offsetY)
                    .width(AxisWidth)
                    .padding(end = 4.dp),
                fontSize = if (label.half) 9.sp else 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (label.half) FontWeight.Medium else FontWeight.SemiBold,
                textAlign = TextAlign.End,
                color = if (label.half) textColor.copy(alpha = 0.6f) else textColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RowScope.DayColumn(
    day: DaySchedule,
    range: GridRange,
    hourHeightDp: Float,
    nowMinute: Int?,
    onOpenEvent: (String) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
    ) {
        val columnWidth = maxWidth.value
        day.events.forEach { event ->
            val lanes = event.lanes.coerceAtLeast(1)
            val laneWidth = columnWidth / lanes
            val top = WeekLogic.yDp(event.startMin, range, hourHeightDp).dp
            val height = WeekLogic.eventHeightDp(event.startMin, event.endMin, range, hourHeightDp).dp
            Box(
                modifier = Modifier
                    .offset(
                        x = (laneWidth * event.lane + 2f).dp,
                        y = top,
                    )
                    .width((laneWidth - 4f).coerceAtLeast(1f).dp)
                    .height(height),
            ) {
                EventCard(event = event, onClick = { onOpenEvent(event.id) })
            }
        }
        if (nowMinute != null) {
            val nowColor = LocalNowColor.current
                ?: if (AppColors.isDark(MaterialTheme.colorScheme.surface)) NowColorDark else NowColorLight
            Canvas(modifier = Modifier.matchParentSize()) {
                val y = WeekLogic.yDp(nowMinute, range, hourHeightDp).dp.toPx()
                if (y in 0f..size.height) {
                    // Linie 2 dp mit weichem Schein, Punkt links 10 dp mit 3 dp Ring (wie `.nowline` im Web).
                    drawLine(
                        color = nowColor.copy(alpha = 0.20f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 8.dp.toPx(),
                    )
                    drawLine(
                        color = nowColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2.dp.toPx(),
                    )
                    drawCircle(
                        color = nowColor.copy(alpha = 0.25f),
                        radius = 8.dp.toPx(),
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

/** Terminkarte wie `.ev` der Web-App: volle Modulfarbe, dunklerer Rand, Titel und zwei Zeilen Text. */
@Composable
private fun EventCard(event: PositionedEvent, onClick: () -> Unit) {
    val background = Color(event.colorArgb)
    val content = AppColors.textOn(event.colorArgb)
    val borderColor = AppColors.eventBorder(event.colorArgb)
    val shape = RoundedCornerShape(9.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (event.cancelled) 0.45f else 1f)
            .clip(shape)
            .background(background)
            .border(
                width = 2.dp,
                color = if (event.cancelled) DangerColor else borderColor,
                shape = shape,
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text(
                text = event.title,
                color = content,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = event.dozent ?: event.timeLabel,
                color = content.copy(alpha = 0.9f),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!event.room.isNullOrEmpty()) {
                Text(
                    text = event.room,
                    color = content.copy(alpha = 0.9f),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (event.cancelled) {
            // Rote Diagonale von links unten nach rechts oben wie im Web.
            Canvas(modifier = Modifier.matchParentSize()) {
                drawLine(
                    color = DangerColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, 0f),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}
