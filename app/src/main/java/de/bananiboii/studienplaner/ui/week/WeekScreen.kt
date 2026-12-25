package de.bananiboii.studienplaner.ui.week

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.DropMode
import de.bananiboii.studienplaner.data.EventDropLogic
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.PlanMark
import de.bananiboii.studienplaner.data.PlanOptions
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.theme.LocalNowColor
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001

/** Breite der Zeitachse wie im Web auf schmalen Handys (`--axis-w: 40px`). */
private val AxisWidth = 40.dp

/** Seitenabstand wie `main { padding: 14px }` der Web-App. */
private val PlanPadding = 14.dp

private val DangerColor = Color(0xFFEF4444)
private val WarnColor = Color(0xFFF59E0B)
private val NowColorDark = Color(0xFFF43F5E)
private val NowColorLight = Color(0xFFE11D48)

/** Ansicht des Stundenplans wie in der Web-App: Woche oder einzelner Tag. */
private enum class WeekViewMode { WEEK, DAY }

/** Ziel des Verschieben-Dialogs wie `eventDropDaten` der Web-App. */
private data class EventDropMeta(
    val eventId: String,
    val eventName: String,
    val dateIso: String,
    val startMin: Int,
    val later: Int,
    /** Aus dem Drei-Punkte-Menü geöffnet: Zieltag und Uhrzeit im Dialog wählen. */
    val fromMenu: Boolean = false,
    /** Im Menü „Kopieren“ gewählt: „Kopieren“ ist der Hauptknopf. */
    val preferCopy: Boolean = false,
)

/** Ziel des Notizfensters im Stundenplan: Modul und Tag (Datum als ISO-Text). */
private data class NoteTarget(val moduleName: String, val dateIso: String)

/** Laufendes Ziehen eines Termins im Stundenplan: Zieltag, Zielzeit und Fingerposition im Raster. */
private data class PlanDragState(
    val eventId: String,
    val title: String,
    val durationMin: Int,
    val targetIndex: Int,
    val dateIso: String,
    val startMin: Int,
    val xPx: Float,
    val yPx: Float,
    val inGrid: Boolean,
)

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
    compactHeader: Boolean = false,
    activeTapCount: Int = 0,
    onOpenTodo: (String) -> Unit = {},
    onToggleTodo: (String) -> Unit = {},
    onPlanField: (String, JsonElement) -> Unit = { _, _ -> },
    onPlanLook: (String, String) -> Unit = { _, _ -> },
    onPlanReset: () -> Unit = {},
    onPlanMarks: (List<PlanMark>) -> Unit = {},
    onDropEvent: (String, String, Int, DropMode) -> Unit = { _, _, _, _ -> },
    onSaveWeekNote: (String, String?, String, String, String?, List<NoteGap>, String?) -> Unit =
        { _, _, _, _, _, _, _ -> },
    onDeleteModuleNote: (String, String) -> Unit = { _, _ -> },
    onOpenModule: (String) -> Unit = {},
    openDayIso: String? = null,
    openDayEvent: Int = 0,
    onOpenDayConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var zoom by remember { mutableStateOf(PlanZoom.normalize(zoomValue)) }
    var isZooming by remember { mutableStateOf(false) }
    var viewModeName by rememberSaveable { mutableStateOf(WeekViewMode.WEEK.name) }
    var showPlanMenu by rememberSaveable { mutableStateOf(false) }
    var planEdit by rememberSaveable { mutableStateOf(false) }
    var pendingDrop by remember { mutableStateOf<EventDropMeta?>(null) }
    var noteTarget by remember { mutableStateOf<NoteTarget?>(null) }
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

    val options = remember(data) { PlanSettings.read(data) }
    val dayCount = if (options.weekend) 7 else 5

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
    val isWeek = viewMode == WeekViewMode.WEEK
    val pagerState = if (isWeek) weekPagerState else dayPagerState

    // Aktuelle Seite liefert Zeitraum, Aufgaben-Streifen, Tönung und Leer-Hinweis.
    val currentWeekSchedule = remember(weekPagerState.currentPage, data, nowMillis, timeZone) {
        WeekLogic.scheduleForWeek(data, nowMillis, weekPagerState.currentPage - START_PAGE, timeZone)
    }
    val currentDaySchedule = remember(dayPagerState.currentPage, data, nowMillis, timeZone) {
        WeekLogic.scheduleForDay(data, nowMillis, dayPagerState.currentPage - START_PAGE, timeZone)
    }
    val range = if (isWeek) {
        currentWeekSchedule.range
    } else {
        remember(data, dayInfo, options) { WeekLogic.rangeFor(data, options, listOf(dayInfo.day.iso)) }
    }
    val bounds = remember(data, range, isWeek, dayCount, weekInfo, dayInfo, options.planBounds) {
        if (!options.planBounds) {
            emptyList()
        } else {
            val dates = if (isWeek) weekInfo.days.take(dayCount).map { it.iso } else listOf(dayInfo.day.iso)
            WeekLogic.axisBoundaryMins(data.events, data.modules, range, dates)
        }
    }
    val markBands = remember(options.marks, range) { WeekLogic.planMarkBands(options.marks, range) }

    val emptyText = stringResource(if (isWeek) R.string.week_empty else R.string.week_day_empty)
    val subtitle = if (isWeek) WeekLogic.weekTopbarSub(weekInfo) else WeekLogic.dayTopbarSub(dayInfo)
    SideEffect { onSubtitleChange(subtitle) }

    val showEmpty = if (isWeek) {
        !currentWeekSchedule.hasEvents
    } else {
        currentDaySchedule.events.isEmpty() && currentDaySchedule.chips.isEmpty()
    }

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
    BackHandler(enabled = planEdit) { planEdit = false }

    // „Im Stundenplan“ aus dem Kalender: Tagesansicht dieses Tages öffnen (Web: `daypopopen`).
    LaunchedEffect(openDayEvent) {
        val target = openDayIso ?: return@LaunchedEffect
        val offset = WeekLogic.dayOffsetForIso(nowMillis, target, timeZone)
        dayPagerState.scrollToPage((START_PAGE + offset).coerceIn(0, PAGE_COUNT - 1))
        val targetWeek = WeekLogic.weekOffsetForDayOffset(offset, todayWeekday)
        weekPagerState.scrollToPage((START_PAGE + targetWeek).coerceIn(0, PAGE_COUNT - 1))
        viewModeName = WeekViewMode.DAY.name
        onOpenDayConsumed()
    }

    // Ablegen eines Termins: Dialog wie `openEventDrop` der Web-App öffnen.
    val onEventDropped: (String, String, Int) -> Unit = { eventId, dateIso, startMin ->
        val event = data.events.firstOrNull { it.id == eventId }
        if (event != null) {
            pendingDrop = EventDropMeta(
                eventId = eventId,
                eventName = event.name,
                dateIso = dateIso,
                startMin = startMin,
                later = EventDropLogic.seriesOf(data.events, event).size,
            )
        }
    }

    // Tipp auf einen Termin öffnet wie im Web immer das Notizfenster; „Bearbeiten“ im Menü öffnet den Editor.
    val openNoteForEvent: (String) -> Unit = { eventId ->
        val event = data.events.firstOrNull { it.id == eventId }
        if (event != null) {
            noteTarget = NoteTarget(event.name, event.date)
        } else {
            onOpenEvent(eventId)
        }
    }
    val tapEvent: (String) -> Unit = openNoteForEvent
    // Menüeintrag „Verschieben“/„Kopieren“: startet den bestehenden Dialog mit Zielauswahl.
    val openDropFromMenu: (String, Boolean) -> Unit = { eventId, copy ->
        val event = data.events.firstOrNull { it.id == eventId }
        if (event != null) {
            pendingDrop = EventDropMeta(
                eventId = event.id,
                eventName = event.name,
                dateIso = event.date,
                startMin = event.start,
                later = EventDropLogic.seriesOf(data.events, event).size,
                fromMenu = true,
                preferCopy = copy,
            )
        }
    }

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

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            StaleDataBanner(
                staleMessage = staleMessage,
                isRefreshing = isRefreshing,
                onRetry = onRefresh,
            )

            if (planEdit) {
                PlanEditBar(onDone = { planEdit = false })
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = PlanPadding)
                    .padding(top = 8.dp),
            ) {
                if (isWeek) {
                    val tints = remember(currentWeekSchedule) {
                        currentWeekSchedule.days.associate { it.info.iso to it.tint }
                    }
                    // Aufgaben-Streifen steht wie `.plan-top` im Web über den Wochentag-Köpfen
                    if (currentWeekSchedule.bars.isNotEmpty()) {
                        AllDayStrip(
                            bars = currentWeekSchedule.bars,
                            dayCount = dayCount,
                            onOpenTodo = onOpenTodo,
                        )
                    }
                    WeekdayHeaderRow(
                        info = weekInfo,
                        dayCount = dayCount,
                        tints = tints,
                        compact = compactHeader,
                        onDayClick = openDay,
                    )
                } else {
                    // Aufgaben ohne Uhrzeit stehen in der Tagesansicht über dem Tag-Kopf
                    if (currentDaySchedule.chips.isNotEmpty()) {
                        DayChipsRow(
                            chips = currentDaySchedule.chips,
                            onOpenTodo = onOpenTodo,
                            onToggleTodo = onToggleTodo,
                        )
                    }
                    DayHeaderRow(info = dayInfo.day, tint = currentDaySchedule.tint, onClick = backToWeek)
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
                            TimeAxis(
                                range = range,
                                hourHeightDp = hourHeight,
                                gridHeight = gridHeight,
                                stepMin = options.planStep,
                                bounds = bounds,
                            )
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = !isZooming,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(gridHeight.dp),
                            ) { page ->
                                if (isWeek) {
                                    val schedule = remember(page, data, nowMillis, timeZone, range) {
                                        WeekLogic.scheduleForWeek(
                                            data,
                                            nowMillis,
                                            page - START_PAGE,
                                            timeZone,
                                            rangeOverride = range,
                                        )
                                    }
                                    PlanGridPage(
                                        days = schedule.days.take(dayCount),
                                        range = range,
                                        nowMinutes = nowMinutes,
                                        hourHeightDp = hourHeight,
                                        options = options,
                                        bounds = bounds,
                                        marks = markBands,
                                        onOpenEvent = tapEvent,
                                        onOpenTodo = onOpenTodo,
                                        onEditEvent = onOpenEvent,
                                        onOpenNote = openNoteForEvent,
                                        onMoveEvent = openDropFromMenu,
                                        onToggleTodo = onToggleTodo,
                                        planEdit = planEdit,
                                        onEventDrop = onEventDropped,
                                    )
                                } else {
                                    val schedule = remember(page, data, nowMillis, timeZone, range) {
                                        WeekLogic.scheduleForDay(
                                            data,
                                            nowMillis,
                                            page - START_PAGE,
                                            timeZone,
                                            rangeOverride = range,
                                        )
                                    }
                                    PlanGridPage(
                                        days = listOf(schedule),
                                        range = range,
                                        nowMinutes = nowMinutes,
                                        hourHeightDp = hourHeight,
                                        options = options,
                                        bounds = bounds,
                                        marks = markBands,
                                        onOpenEvent = tapEvent,
                                        onOpenTodo = onOpenTodo,
                                        onEditEvent = onOpenEvent,
                                        onOpenNote = openNoteForEvent,
                                        onMoveEvent = openDropFromMenu,
                                        onToggleTodo = onToggleTodo,
                                        planEdit = planEdit,
                                        onEventDrop = onEventDropped,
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

        val settingsLabel = stringResource(R.string.plan_settings_settings_button)
        SmallFloatingActionButton(
            onClick = { showPlanMenu = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .semantics { contentDescription = settingsLabel },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            MoreDotsIcon(color = MaterialTheme.colorScheme.onPrimary)
        }
    }

    if (showPlanMenu) {
        PlanSettingsDialog(
            options = options,
            zoom = zoom,
            onZoomCommit = onZoomCommit,
            onField = onPlanField,
            onLook = onPlanLook,
            onResetLook = onPlanReset,
            onMarks = onPlanMarks,
            onPlanEdit = { planEdit = true },
            onDismiss = { showPlanMenu = false },
        )
    }

    val dialogDays = if (isWeek) weekInfo.days.take(dayCount) else listOf(dayInfo.day)
    pendingDrop?.let { drop ->
        EventDropDialog(
            drop = drop,
            days = dialogDays,
            range = range,
            onMove = { dateIso, startMin ->
                pendingDrop = null
                onDropEvent(drop.eventId, dateIso, startMin, DropMode.MOVE)
            },
            onSeries = { dateIso, startMin ->
                pendingDrop = null
                onDropEvent(drop.eventId, dateIso, startMin, DropMode.SERIES)
            },
            onCopy = { dateIso, startMin ->
                pendingDrop = null
                onDropEvent(drop.eventId, dateIso, startMin, DropMode.COPY)
            },
            onDismiss = { pendingDrop = null },
        )
    }
    noteTarget?.let { target ->
        val module = data.modules[target.moduleName] ?: Module()
        WeekNoteDialog(
            moduleName = target.moduleName,
            module = module,
            dateIso = target.dateIso,
            onDismiss = { noteTarget = null },
            onSave = { noteId, dateIso, text, topicId, gaps, newTopicTitle ->
                onSaveWeekNote(target.moduleName, noteId, dateIso, text, topicId, gaps, newTopicTitle)
                noteTarget = null
            },
            onDelete = { noteId -> onDeleteModuleNote(target.moduleName, noteId) },
            onOpenProtocol = {
                noteTarget = null
                onOpenModule(target.moduleName)
            },
        )
    }
}

/** Leiste im Bearbeitungsmodus wie `planEditBarHTML` der Web-App. */
@Composable
private fun PlanEditBar(onDone: () -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PlanPadding, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.plan_edit_title),
                    color = onSurface,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.plan_edit_hint),
                    color = muted,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                )
            }
            TextButton(onClick = onDone) {
                Text(stringResource(R.string.plan_settings_done))
            }
        }
    }
}

/** Rückfrage nach dem Ziehen eines Termins wie `eventDropUI` der Web-App. */
@Composable
private fun EventDropDialog(
    drop: EventDropMeta,
    days: List<WeekDayInfo>,
    range: GridRange,
    onMove: (String, Int) -> Unit,
    onSeries: (String, Int) -> Unit,
    onCopy: (String, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var targetDate by remember(drop) { mutableStateOf(drop.dateIso) }
    var targetStart by remember(drop) { mutableStateOf(drop.startMin) }
    val maxStart = maxOf(range.startMin, range.endMin - EventDropLogic.STEP_MIN)
    fun clampStart(value: Int): Int = value.coerceIn(range.startMin, maxStart)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = drop.eventName,
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (drop.fromMenu) {
                        // Aus dem Drei-Punkte-Menü: Zieltag und Uhrzeit im 15-Minuten-Raster wählen.
                        Text(
                            text = stringResource(R.string.event_drop_pick_target),
                            color = muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            days.forEach { day ->
                                FilterChip(
                                    selected = day.iso == targetDate,
                                    onClick = { targetDate = day.iso },
                                    label = {
                                        Text(
                                            text = "${WeekLogic.WEEKDAY_SHORT[day.weekdayIndex.coerceIn(0, WeekLogic.WEEKDAY_SHORT.lastIndex)]} ${WeekLogic.formatShortDate(day)}",
                                            fontSize = 12.sp,
                                        )
                                    },
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.event_drop_time),
                            color = muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { targetStart = clampStart(targetStart - EventDropLogic.STEP_MIN) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(stringResource(R.string.event_drop_minus), fontSize = 12.sp)
                            }
                            Text(
                                text = WeekLogic.formatTime(targetStart),
                                color = onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            OutlinedButton(
                                onClick = { targetStart = clampStart(targetStart + EventDropLogic.STEP_MIN) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text(stringResource(R.string.event_drop_plus), fontSize = 12.sp)
                            }
                        }
                    }
                    Text(
                        text = stringResource(
                            R.string.event_drop_target,
                            EventDropLogic.targetLabel(targetDate, targetStart),
                        ),
                        color = muted,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val moveButton: @Composable () -> Unit = {
                        Button(
                            onClick = { onMove(targetDate, targetStart) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.event_drop_move), fontSize = 13.sp)
                        }
                    }
                    val seriesButton: @Composable () -> Unit = {
                        if (drop.later > 0) {
                            OutlinedButton(
                                onClick = { onSeries(targetDate, targetStart) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.event_drop_series, drop.later), fontSize = 13.sp)
                            }
                        }
                    }
                    val copyButton: @Composable () -> Unit = {
                        if (drop.preferCopy) {
                            Button(
                                onClick = { onCopy(targetDate, targetStart) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.event_drop_copy), fontSize = 13.sp)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onCopy(targetDate, targetStart) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.event_drop_copy), fontSize = 13.sp)
                            }
                        }
                    }
                    if (drop.preferCopy) {
                        copyButton()
                        seriesButton()
                        moveButton()
                    } else {
                        moveButton()
                        seriesButton()
                        copyButton()
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.event_cancel), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/** Drei Punkte senkrecht wie `ICON.more` im Stundenplan-Knopf der Web-App. */
@Composable
private fun MoreDotsIcon(color: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val radius = 1.6.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val gap = 6.dp.toPx()
        drawCircle(color = color, radius = radius, center = Offset(cx, cy - gap))
        drawCircle(color = color, radius = radius, center = Offset(cx, cy))
        drawCircle(color = color, radius = radius, center = Offset(cx, cy + gap))
    }
}

/** Drei Punkte waagerecht für den Block-Knopf. */
@Composable
private fun MenuDotsIcon(color: Color, iconSize: Dp = 16.dp) {
    Canvas(modifier = Modifier.size(iconSize)) {
        val radius = 1.4.dp.toPx()
        val cy = size.height / 2f
        drawCircle(color = color, radius = radius, center = Offset(size.width * 0.22f, cy))
        drawCircle(color = color, radius = radius, center = Offset(size.width * 0.5f, cy))
        drawCircle(color = color, radius = radius, center = Offset(size.width * 0.78f, cy))
    }
}

/**
 * Drei-Punkte-Knopf oben rechts an jedem Block (wie `.todo-menu`/`.ev-menu` im Web):
 * 40 × 40 dp Tippfläche, sichtbarer Chip 24 × 20 dp, öffnet das Block-Menü per Tipp.
 */
@Composable
private fun BlockMenuButton(
    item: PositionedEvent,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onNote: () -> Unit,
    onEdit: () -> Unit,
    onToggleDone: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val menuLabel = stringResource(R.string.plan_block_menu)
    val isEvent = item.kind == WeekLogic.KIND_EVENT
    val chipBackground = if (isEvent) {
        Color.Black.copy(alpha = 0.30f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f)
    }
    val chipBorder = if (isEvent) Color.White.copy(alpha = 0.25f) else Color(item.colorArgb).copy(alpha = 0.35f)
    val dotsColor = if (isEvent) Color.White else Color(item.colorArgb)
    Box(
        modifier = modifier
            .size(40.dp)
            .semantics { contentDescription = menuLabel }
            .clickable { open = true },
        contentAlignment = Alignment.TopEnd,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp, end = 2.dp)
                .size(width = 24.dp, height = 20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(chipBackground)
                .border(1.dp, chipBorder, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            MenuDotsIcon(color = dotsColor, iconSize = 14.dp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (isEvent) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.plan_block_move)) },
                    onClick = {
                        open = false
                        onMove()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.plan_block_copy)) },
                    onClick = {
                        open = false
                        onCopy()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.plan_block_note)) },
                    onClick = {
                        open = false
                        onNote()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.plan_block_edit)) },
                    onClick = {
                        open = false
                        onEdit()
                    },
                )
            } else {
                if (onToggleDone != null) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (item.done) R.string.plan_block_reopen else R.string.plan_block_done,
                                ),
                            )
                        },
                        onClick = {
                            open = false
                            onToggleDone()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.plan_block_edit)) },
                    onClick = {
                        open = false
                        onEdit()
                    },
                )
            }
        }
    }
}

/** Wochentag-Köpfe über dem Raster wie `.plan-days` der Web-App: 54 dp hoch, 10 dp Radius, 2 dp Abstand. */
@Composable
private fun WeekdayHeaderRow(
    info: WeekInfo,
    dayCount: Int,
    tints: Map<String, DayTint?>,
    compact: Boolean,
    onDayClick: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        Spacer(modifier = Modifier.width(4.dp))
        Row(modifier = Modifier.weight(1f)) {
            info.days.take(dayCount).forEach { day ->
                DayHeadCard(
                    day = day,
                    wide = false,
                    compact = compact,
                    tint = tints[day.iso],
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
private fun DayHeaderRow(info: WeekDayInfo, tint: DayTint?, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        Spacer(modifier = Modifier.width(4.dp))
        DayHeadCard(
            day = info,
            wide = true,
            tint = tint,
            onClick = onClick,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 2.dp),
        )
    }
}

private fun mixColor(overlay: Color, base: Color, fraction: Float): Color = Color(
    red = overlay.red * fraction + base.red * (1f - fraction),
    green = overlay.green * fraction + base.green * (1f - fraction),
    blue = overlay.blue * fraction + base.blue * (1f - fraction),
    alpha = base.alpha,
)

/** Aufgaben-Streifen über der Woche wie `.plan-top`/`.allday-strip` der Web-App. */
@Composable
private fun AllDayStrip(
    bars: List<AllDayBar>,
    dayCount: Int,
    onOpenTodo: (String) -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val maxRow = bars.maxOfOrNull { it.row } ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Spacer(modifier = Modifier.width(AxisWidth))
        Spacer(modifier = Modifier.width(4.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            for (row in 0..maxRow) {
                val rowBars = bars.filter { it.row == row }.sortedBy { it.startIndex }
                if (rowBars.isEmpty()) continue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    var col = 0
                    rowBars.forEach { bar ->
                        if (bar.startIndex > col) {
                            Spacer(modifier = Modifier.weight((bar.startIndex - col).toFloat()))
                        }
                        Box(
                            modifier = Modifier
                                .weight((bar.endIndex - bar.startIndex + 1).toFloat())
                                .padding(horizontal = 2.dp, vertical = 1.dp),
                        ) {
                            AllDayBarView(bar = bar, card = card, onOpenTodo = onOpenTodo)
                        }
                        col = bar.endIndex + 1
                    }
                    if (col < dayCount) {
                        Spacer(modifier = Modifier.weight((dayCount - col).toFloat()))
                    }
                }
            }
        }
    }
}

@Composable
private fun AllDayBarView(bar: AllDayBar, card: Color, onOpenTodo: (String) -> Unit) {
    val fill = Color(bar.colorArgb)
    val accent = when (bar.type) {
        WeekLogic.KIND_KLAUSUR -> DangerColor
        WeekLogic.KIND_ABGABE -> WarnColor
        else -> fill
    }
    val background = mixColor(fill, card, 0.22f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val decoration = if (bar.done) TextDecoration.LineThrough else null
    Row(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (bar.done) 0.6f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable { onOpenTodo(bar.id) },
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(accent),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(
                text = bar.title,
                color = onSurface,
                fontSize = 12.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = decoration,
            )
            Text(
                text = bar.dateLabel,
                color = onSurface.copy(alpha = 0.75f),
                fontSize = 10.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = decoration,
            )
        }
    }
}

/** Aufgaben ohne Uhrzeit unter dem Tag-Kopf der Tagesansicht wie `.plan-dchips`. */
@Composable
private fun DayChipsRow(
    chips: List<PlanChip>,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = AxisWidth + 4.dp)
            .padding(top = 2.dp, bottom = 4.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { chip ->
            DayChip(chip = chip, onOpenTodo = onOpenTodo, onToggleTodo = onToggleTodo)
        }
    }
}

@Composable
private fun DayChip(
    chip: PlanChip,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
) {
    val color = Color(chip.colorArgb)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .alpha(if (chip.done) 0.55f else 1f)
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .then(
                if (chip.done) {
                    Modifier.dashedOutline(color, 1.dp, 8.dp)
                } else {
                    Modifier.border(1.dp, color, shape)
                },
            )
            .clickable { onOpenTodo(chip.id) }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(15.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (chip.done) color else Color.Transparent)
                .border(1.5.dp, color, RoundedCornerShape(3.dp))
                .then(
                    if (chip.checkable) {
                        Modifier.clickable { onToggleTodo(chip.id) }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (chip.done) {
                Text(
                    text = "✓",
                    color = Color.White,
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Text(
            text = chip.title.ifBlank { stringResource(R.string.plan_kind_todo) },
            color = onSurface,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textDecoration = if (chip.done) TextDecoration.LineThrough else null,
            modifier = Modifier.widthIn(max = 180.dp),
        )
    }
}

/** Tag-Karte im Kopf: Wochentag (12 sp fett, in der Tagesansicht ausgeschrieben) und Datum `TT.MM.`. */
@Composable
private fun DayHeadCard(
    day: WeekDayInfo,
    wide: Boolean,
    compact: Boolean = false,
    tint: DayTint? = null,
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

    var bgColor = if (today) accent else card
    var barColor: Color? = null
    if (!today && tint != null) {
        tint.colors.forEach { tintColor -> bgColor = mixColor(Color(tintColor), bgColor, 0.12f) }
        barColor = if (tint.open) {
            tint.firstOpenColor?.let { Color(it) }
        } else {
            Color(tint.doneColor).copy(alpha = 0.5f)
        }
    }

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(bgColor)
            .then(
                if (barColor != null) {
                    Modifier.drawBehind {
                        drawRect(
                            color = barColor,
                            topLeft = Offset(0f, size.height - 4.dp.toPx()),
                            size = Size(size.width, 4.dp.toPx()),
                        )
                    }
                } else {
                    Modifier
                },
            )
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
        if (!compact) {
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
}

/** Raster einer Seite (Woche oder Tag): Linien, Modulgrenzen, Leisten und Blöcke. */
@Composable
private fun PlanGridPage(
    days: List<DaySchedule>,
    range: GridRange,
    nowMinutes: Int,
    hourHeightDp: Float,
    options: PlanOptions,
    bounds: List<AxisBoundary>,
    marks: List<PlanMarkBand>,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onEditEvent: (String) -> Unit = onOpenEvent,
    onOpenNote: (String) -> Unit = {},
    onMoveEvent: (String, Boolean) -> Unit = { _, _ -> },
    onToggleTodo: (String) -> Unit = {},
    planEdit: Boolean = false,
    onEventDrop: (String, String, Int) -> Unit = { _, _, _ -> },
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val gridColor = options.gridColorArgb?.let { Color(it) }
    val gridHeight = WeekLogic.gridHeightDp(range, hourHeightDp)
    val density = LocalDensity.current
    var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dragState by remember { mutableStateOf<PlanDragState?>(null) }
    val dates = remember(days) { days.map { it.info.iso } }
    val hourHeightPx = with(density) { hourHeightDp.dp.toPx() }

    // Zieltag und Zielzeit aus der Fingerposition im Raster wie `moveDrag`/`dropPreview` der Web-App.
    val buildDrag: (String, String, Int, LayoutCoordinates, Offset) -> PlanDragState? =
        { id, title, duration, card, local ->
            val grid = gridCoords
            if (grid == null || !grid.isAttached || !card.isAttached) {
                null
            } else {
                val point = grid.localPositionOf(card, local)
                val width = grid.size.width.toFloat()
                val height = grid.size.height.toFloat()
                val columnWidth = width / days.size.coerceAtLeast(1)
                val index = floor(point.x / columnWidth).toInt().coerceIn(0, days.size - 1)
                val minute = EventDropLogic.dropMinute(point.y, hourHeightPx, range.startMin, range.endMin)
                PlanDragState(
                    eventId = id,
                    title = title,
                    durationMin = duration,
                    targetIndex = index,
                    dateIso = dates.getOrElse(index) { "" },
                    startMin = minute,
                    xPx = point.x,
                    yPx = point.y,
                    inGrid = point.x >= 0f && point.x <= width && point.y >= 0f && point.y <= height,
                )
            }
        }
    val onDragStart: (PositionedEvent, LayoutCoordinates, Offset) -> Unit = { event, card, local ->
        dragState = buildDrag(event.id, event.title, event.endMin - event.startMin, card, local)
    }
    val onDragMove: (LayoutCoordinates, Offset) -> Unit = { card, local ->
        val current = dragState
        if (current != null) {
            dragState = buildDrag(current.eventId, current.title, current.durationMin, card, local)
        }
    }
    val onDragEnd: () -> Unit = {
        val drag = dragState
        dragState = null
        if (drag != null && drag.inGrid && drag.dateIso.isNotEmpty()) {
            onEventDrop(drag.eventId, drag.dateIso, drag.startMin)
        }
    }
    val onDragCancel: () -> Unit = { dragState = null }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { gridCoords = it }
            .then(if (gridColor != null) Modifier.background(gridColor) else Modifier),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            if (options.planLines) {
                val step = if (options.planStep in PlanOptions.PLAN_STEPS) options.planStep else PlanOptions.DEFAULT_STEP
                var minute = range.startMin
                while (minute <= range.endMin) {
                    val y = WeekLogic.yDp(minute, range, hourHeightDp).dp.toPx()
                    drawLine(
                        color = outline,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    minute += step
                }
            } else {
                var minute = ((range.startMin + 29) / 30) * 30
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
            bounds.forEach { bound ->
                val y = WeekLogic.yDp(bound.minute, range, hourHeightDp).dp.toPx()
                val color = (bound.colorArgb?.let { Color(it) } ?: onSurface).copy(alpha = 0.55f)
                drawLine(
                    color = color,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            marks.forEach { mark ->
                if (mark.band) {
                    val y0 = WeekLogic.yDp(mark.fromMin, range, hourHeightDp).dp.toPx()
                    val y1 = WeekLogic.yDp(mark.toMin, range, hourHeightDp).dp.toPx()
                    if (y1 > y0) {
                        drawRect(
                            color = accent.copy(alpha = 0.10f),
                            topLeft = Offset(0f, y0),
                            size = Size(size.width, y1 - y0),
                        )
                    }
                } else {
                    val y = WeekLogic.yDp(mark.fromMin, range, hourHeightDp).dp.toPx()
                    drawLine(
                        color = accent.copy(alpha = 0.70f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())),
                    )
                }
            }
        }

        // Beschriftungen der Leisten liegen hinter den Blöcken wie `.pmark span` im Web.
        marks.forEach { mark ->
            if (mark.label.isNotEmpty()) {
                if (mark.band) {
                    val y0 = WeekLogic.yDp(mark.fromMin, range, hourHeightDp).dp
                    val y1 = WeekLogic.yDp(mark.toMin, range, hourHeightDp).dp
                    val offset = ((y0 + y1) / 2 - 7.dp)
                        .coerceIn(0.dp, (gridHeight.dp - 14.dp).coerceAtLeast(0.dp))
                    Box(
                        modifier = Modifier
                            .offset(y = offset)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = mark.label,
                            color = onSurface.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    val y = WeekLogic.yDp(mark.fromMin, range, hourHeightDp).dp
                    val offset = (y + 2.dp).coerceIn(0.dp, (gridHeight.dp - 14.dp).coerceAtLeast(0.dp))
                    Box(
                        modifier = Modifier
                            .offset(x = 4.dp, y = offset),
                    ) {
                        Text(
                            text = mark.label,
                            color = onSurface.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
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
                    options = options,
                    onOpenEvent = onOpenEvent,
                    onOpenTodo = onOpenTodo,
                    onEditEvent = onEditEvent,
                    onOpenNote = onOpenNote,
                    onMoveEvent = onMoveEvent,
                    onToggleTodo = onToggleTodo,
                    planEdit = planEdit,
                    onDragStart = onDragStart,
                    onDragMove = onDragMove,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
            }
        }

        // Vorschau wie `dropPreview` und `dragGhost` im Web: Zielspalte und -zeit markieren, Titel am Finger.
        dragState?.let { drag ->
            if (drag.inGrid) {
                val gridWidth = gridCoords?.size?.width ?: 0
                val columnWidth = with(density) { (gridWidth / days.size.coerceAtLeast(1)).toDp() }
                val targetX = columnWidth * drag.targetIndex
                val top = WeekLogic.yDp(drag.startMin, range, hourHeightDp).dp
                val height = WeekLogic.eventHeightDp(drag.startMin, drag.startMin + drag.durationMin, range, hourHeightDp).dp
                Box(
                    modifier = Modifier
                        .offset(x = targetX)
                        .width(columnWidth)
                        .fillMaxHeight()
                        .drawBehind {
                            drawRect(color = accent.copy(alpha = 0.08f))
                            drawRect(color = accent, style = Stroke(width = 2.dp.toPx()))
                        },
                )
                Box(
                    modifier = Modifier
                        .offset(x = targetX + 2.dp, y = top)
                        .width((columnWidth - 4.dp).coerceAtLeast(1.dp))
                        .height(height)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .dashedOutline(accent, 2.dp, 10.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${WeekLogic.formatTime(drag.startMin)} – ${WeekLogic.formatTime(drag.startMin + drag.durationMin)}",
                        color = onSurface,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    modifier = Modifier
                        .offset(
                            x = with(density) { drag.xPx.toDp() } + 12.dp,
                            y = (with(density) { drag.yPx.toDp() } - 10.dp).coerceAtLeast(0.dp),
                        ),
                    shape = RoundedCornerShape(8.dp),
                    color = accent,
                    contentColor = Color.White,
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = drag.title,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Zeitachse wie `.axis` der Web-App: Beschriftungen im eingestellten Abstand, Modulgrenzen
 * mit Farbstrich und Zeit an ihrer Stelle.
 */
@Composable
private fun TimeAxis(
    range: GridRange,
    hourHeightDp: Float,
    gridHeight: Float,
    stepMin: Int,
    bounds: List<AxisBoundary>,
) {
    val labels = remember(range, hourHeightDp, stepMin, bounds) {
        WeekLogic.axisTicks(range = range, hourHeightDp = hourHeightDp, stepMin = stepMin, bounds = bounds)
    }
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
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
        bounds.forEach { bound ->
            val y = WeekLogic.yDp(bound.minute, range, hourHeightDp).dp
            val offsetY = (y - 6.dp).coerceIn(0.dp, (gridHeight.dp - 14.dp).coerceAtLeast(0.dp))
            val color = bound.colorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.onSurface
            Row(
                modifier = Modifier
                    .offset(y = offsetY)
                    .width(AxisWidth),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(12.dp)
                        .background(color, RoundedCornerShape(2.dp)),
                )
                Text(
                    text = WeekLogic.formatTime(bound.minute),
                    modifier = Modifier
                        .background(surface, RoundedCornerShape(2.dp))
                        .padding(start = 2.dp, end = 1.dp),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RowScope.DayColumn(
    day: DaySchedule,
    range: GridRange,
    hourHeightDp: Float,
    nowMinute: Int?,
    options: PlanOptions,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onEditEvent: (String) -> Unit,
    onOpenNote: (String) -> Unit,
    onMoveEvent: (String, Boolean) -> Unit,
    onToggleTodo: (String) -> Unit,
    planEdit: Boolean,
    onDragStart: (PositionedEvent, LayoutCoordinates, Offset) -> Unit,
    onDragMove: (LayoutCoordinates, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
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
                PlanBlockCard(
                    item = event,
                    onOpenEvent = onOpenEvent,
                    onOpenTodo = onOpenTodo,
                    planEdit = planEdit,
                    onDragStart = onDragStart,
                    onDragMove = onDragMove,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel,
                )
            }
        }
        if (nowMinute != null) {
            val nowColor = options.nowColorArgb?.let { Color(it) }
                ?: LocalNowColor.current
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

        // Drei-Punkte-Knopf oben rechts pro Block, über den Karten und der Jetzt-Linie.
        day.events.forEach { event ->
            if (event.kind == WeekLogic.KIND_ERINNERUNG) return@forEach
            val lanes = event.lanes.coerceAtLeast(1)
            val laneWidth = columnWidth / lanes
            val top = WeekLogic.yDp(event.startMin, range, hourHeightDp).dp
            val blockRight = (laneWidth * (event.lane + 1) - 2f).dp
            val toggleDone: (() -> Unit)? = if (event.kind == WeekLogic.KIND_EVENT) {
                null
            } else {
                { onToggleTodo(event.id) }
            }
            BlockMenuButton(
                item = event,
                onMove = { onMoveEvent(event.id, false) },
                onCopy = { onMoveEvent(event.id, true) },
                onNote = { onOpenNote(event.id) },
                onEdit = {
                    if (event.kind == WeekLogic.KIND_EVENT) onEditEvent(event.id) else onOpenTodo(event.id)
                },
                onToggleDone = toggleDone,
                modifier = Modifier
                    .offset(x = blockRight - 40.dp, y = top)
                    .zIndex(2f),
            )
        }
    }
}

@Composable
private fun PlanBlockCard(
    item: PositionedEvent,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    planEdit: Boolean,
    onDragStart: (PositionedEvent, LayoutCoordinates, Offset) -> Unit,
    onDragMove: (LayoutCoordinates, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    when (item.kind) {
        WeekLogic.KIND_EVENT -> EventCard(
            event = item,
            onClick = { onOpenEvent(item.id) },
            planEdit = planEdit,
            onDragStart = onDragStart,
            onDragMove = onDragMove,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
        )
        WeekLogic.KIND_ERINNERUNG -> ReminderCard(item = item)
        else -> TodoBlockCard(item = item, onClick = { onOpenTodo(item.id) })
    }
}

/** Erinnerung mit Uhrzeit wie `.block-erin`: gepunktet in der Akzentfarbe. */
@Composable
private fun ReminderCard(item: PositionedEvent) {
    val accent = MaterialTheme.colorScheme.primary
    val content = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .dashedOutline(accent, 1.5.dp, 10.dp, dotted = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            Text(
                text = item.title,
                color = content,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${WeekLogic.formatTime(item.startMin)} · ${stringResource(R.string.plan_kind_erinnerung)}",
                color = content.copy(alpha = 0.9f),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** To-Do, Abgabe oder Klausur mit Uhrzeit wie `.block-todo`/`.block-outline` der Web-App. */
@Composable
private fun TodoBlockCard(item: PositionedEvent, onClick: () -> Unit) {
    val accent = Color(item.colorArgb)
    val content = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(9.dp)
    val typeLabel = when (item.kind) {
        WeekLogic.KIND_ABGABE -> stringResource(R.string.plan_kind_abgabe)
        WeekLogic.KIND_KLAUSUR -> stringResource(R.string.plan_kind_klausur)
        else -> stringResource(R.string.plan_kind_todo)
    }
    val smallText = if (item.done) {
        "${WeekLogic.formatTime(item.startMin)} · ${stringResource(R.string.plan_kind_done)}"
    } else {
        "${WeekLogic.formatTime(item.startMin)} · $typeLabel"
    }
    val titleColor = if (!item.done && item.kind == WeekLogic.KIND_TODO) Color.White else content

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (item.done) 0.7f else 1f)
            .clip(shape)
            .background(accent.copy(alpha = if (item.done) 0.06f else 0.10f))
            .then(
                if (item.done) {
                    Modifier.dashedOutline(accent.copy(alpha = 0.5f), 1.dp, 9.dp)
                } else {
                    Modifier.dashedOutline(accent, 2.dp, 9.dp)
                },
            )
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            Text(
                text = item.title,
                color = titleColor,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = smallText,
                color = (if (!item.done && item.kind == WeekLogic.KIND_TODO) Color.White else content).copy(alpha = 0.9f),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Terminkarte wie `.ev` der Web-App: volle Modulfarbe, dunklerer Rand, Titel und zwei Zeilen Text. */
@Composable
private fun EventCard(
    event: PositionedEvent,
    onClick: () -> Unit,
    planEdit: Boolean = false,
    onDragStart: (PositionedEvent, LayoutCoordinates, Offset) -> Unit = { _, _, _ -> },
    onDragMove: (LayoutCoordinates, Offset) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
) {
    val background = Color(event.colorArgb)
    val content = AppColors.textOn(event.colorArgb)
    val borderColor = AppColors.eventBorder(event.colorArgb)
    val shape = RoundedCornerShape(9.dp)
    var cardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var dragEndedAt by remember { mutableStateOf(0L) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { cardCoords = it }
            .then(
                if (planEdit) {
                    Modifier.pointerInput(event.id, planEdit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                dragging = true
                                cardCoords?.let { coords -> onDragStart(event, coords, offset) }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                cardCoords?.let { coords -> onDragMove(coords, change.position) }
                            },
                            onDragEnd = {
                                dragging = false
                                dragEndedAt = System.currentTimeMillis()
                                onDragEnd()
                            },
                            onDragCancel = {
                                dragging = false
                                dragEndedAt = System.currentTimeMillis()
                                onDragCancel()
                            },
                        )
                    }
                } else {
                    Modifier
                },
            )
            .alpha(if (event.cancelled) 0.45f else 1f)
            .clip(shape)
            .background(background)
            .border(
                width = 2.dp,
                color = if (event.cancelled) DangerColor else borderColor,
                shape = shape,
            )
            .clickable {
                // Nach dem Ziehen nicht versehentlich den Termin-Editor öffnen (wie `suppressClick` im Web).
                if (!dragging && System.currentTimeMillis() - dragEndedAt > 300) onClick()
            },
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

/** Gestrichelter bzw. gepunkteter Rahmen wie `border: 2px dashed` im Web. */
private fun Modifier.dashedOutline(
    color: Color,
    width: Dp,
    radius: Dp,
    dotted: Boolean = false,
): Modifier = drawBehind {
    val stroke = width.toPx()
    val effect = if (dotted) {
        PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f)
    } else {
        PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()), 0f)
    }
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(width = stroke, pathEffect = effect),
    )
}
