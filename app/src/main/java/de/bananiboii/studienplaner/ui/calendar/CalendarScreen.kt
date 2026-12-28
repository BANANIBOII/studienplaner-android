package de.bananiboii.studienplaner.ui.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.CalendarPrefs
import de.bananiboii.studienplaner.data.CalendarSettings
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val START_PAGE = 2000
private const val PAGE_COUNT = 4001

/** Zustand des gezogenen To-Dos: Position im Fenster (px) und Zieltag unter dem Finger. */
private data class TodoDragUi(
    val todoId: String,
    val title: String,
    val x: Float,
    val y: Float,
    val targetIso: String?,
)

private typealias TodoDragStart = (String, String, Offset) -> Unit
private typealias TodoDragMove = (Offset) -> Unit

/**
 * Monats- und Wochenansicht im Material-You-Stil: Wochentage, Monatstage bzw. eine Woche mit
 * Markierungen je Art und Terminfarben je Modul, Monats-/Wochenwechsel per Pfeil und Wischen,
 * „Heute“-Knopf, Ein-/Ausklappen wie `calfold` der Web-App (`geraetStand.cal.fold`) und die
 * Einträge des gewählten Tages. Dazu Kalender-Darstellung (Namen/Symbole/Ring, Breite, Höhe),
 * Suche/Filter, „Alle Einträge“ und das Ziehen von To-Dos auf Kalendertage wie im Web.
 */
@Composable
fun CalendarScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit = {},
    onOpenModule: (String) -> Unit = {},
    onNewTodoForDate: (String) -> Unit = {},
    onOpenWeekDay: (String) -> Unit = {},
    onToggleFold: () -> Unit = {},
    onDropTodoOnDate: (String, String) -> Unit = { _, _ -> },
    onSetCalendarStyle: (String) -> Unit = {},
    onSetCalendarWidth: (Int) -> Unit = {},
    onSetCalendarHeight: (Int) -> Unit = {},
    onResetCalendarSettings: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    onMonthLabelChange: (String) -> Unit = {},
    activeTapCount: Int = 0,
    openDateIso: String? = null,
    openDateEvent: Int = 0,
    onOpenDateConsumed: () -> Unit = {},
    collapsedTodoIds: List<String> = emptyList(),
    onToggleTodoCollapsed: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }
    val todayMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val todayIso = remember(todayMillis, timeZone) { WeekLogic.isoDate(todayMillis, timeZone) }
    val prefs = CalendarSettings.read(data)
    val folded = prefs.fold
    val calStyle = prefs.style
    val widthFraction = (
        prefs.width.coerceIn(CalendarSettings.WIDTH_MIN, CalendarSettings.WIDTH_MAX) / 100f
        ).coerceAtMost(1f)
    val heightScale = prefs.height.coerceIn(CalendarSettings.HEIGHT_MIN, CalendarSettings.HEIGHT_MAX) / 100f
    val monthPagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val weekPagerState = rememberPagerState(initialPage = START_PAGE, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    var selectedIso by rememberSaveable { mutableStateOf<String?>(todayIso) }
    var dayDialogIso by rememberSaveable { mutableStateOf<String?>(null) }
    var foldedBaseIso by rememberSaveable { mutableStateOf(CalendarLogic.mondayIso(todayIso)) }
    var handledWeekPage by rememberSaveable { mutableIntStateOf(START_PAGE) }
    var weekNavReady by remember { mutableStateOf(!folded) }
    var showCalMenu by rememberSaveable { mutableStateOf(false) }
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
    // Wie im Web: Auch die Tage der Nachbarmonate im 42-Zellen-Raster sind wählbar.
    val monthGridIsos = remember(month) { month.weeks.flatten().filterNotNull().map { it.iso }.toSet() }
    val activeSelectedIso = if (folded) {
        selectedIso?.takeIf { iso -> foldedWeek.days.any { it.iso == iso } }
    } else {
        selectedIso?.takeIf { iso -> iso in monthGridIsos }
    }
    val entriesScroll = rememberScrollState()
    var handledTap by rememberSaveable { mutableStateOf(activeTapCount) }

    // Suche und Filter (nur Oberflächenzustand wie `ui.calSearch`, `ui.calFrom` … im Web).
    var calSearch by rememberSaveable { mutableStateOf("") }
    var calFrom by rememberSaveable { mutableStateOf("") }
    var calTo by rememberSaveable { mutableStateOf("") }
    var calType by rememberSaveable { mutableStateOf("") }
    var calMod by rememberSaveable { mutableStateOf("") }
    var calFilterOpen by rememberSaveable { mutableStateOf(false) }
    // „Alle Einträge“ (Filterchips, Erledigte zeigen, eingeklappte Gruppen).
    var calFilter by rememberSaveable { mutableStateOf("alle") }
    var calShowDone by rememberSaveable { mutableStateOf(false) }
    var collapsedGroups by rememberSaveable { mutableStateOf(listOf<String>()) }
    val filtering = calSearch.trim().isNotEmpty() ||
        calFrom.isNotEmpty() || calTo.isNotEmpty() || calType.isNotEmpty() || calMod.isNotEmpty()
    val filterCount = listOf(calFrom, calTo, calType, calMod).count { it.isNotEmpty() }
    val searchResult = remember(data, calSearch, calFrom, calTo, calType, calMod) {
        CalendarLogic.search(data, calSearch, calFrom, calTo, calType, calMod)
    }
    val overviewItems = remember(data, calFilter, calShowDone, todayIso) {
        CalendarLogic.overviewItems(data, calFilter, calShowDone, todayIso)
    }
    val openTodoCount = remember(data) { CalendarLogic.openTodoCount(data) }
    val moduleNames = remember(data.modules) { CalendarLogic.sortedModuleNames(data.modules.keys) }
    val clearSearchFilters: () -> Unit = {
        calSearch = ""
        calFrom = ""
        calTo = ""
        calType = ""
        calMod = ""
    }

    // Ziel-Datum auswählen und Monat/Woche passend stellen (wie `ui.selDate` + `ui.month` im Web).
    val showDate: (String) -> Unit = { raw ->
        val target = raw.takeIf { CalendarLogic.addDaysIso(it, 0) != null }
        if (target != null) {
            selectedIso = target
            scope.launch {
                if (folded) {
                    weekNavReady = false
                    foldedBaseIso = CalendarLogic.mondayIso(target)
                    handledWeekPage = START_PAGE
                    weekPagerState.scrollToPage(START_PAGE)
                    weekNavReady = true
                } else {
                    val offset = CalendarLogic.monthOffsetForIso(todayMillis, target, timeZone)
                    val targetPage = (START_PAGE + offset).coerceIn(0, PAGE_COUNT - 1)
                    if (monthPagerState.currentPage != targetPage) monthPagerState.scrollToPage(targetPage)
                }
            }
        }
    }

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
        showDate(raw)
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

    // Beim Wechsel zwischen Suche/Filter und Kalenderansicht wieder oben beginnen.
    LaunchedEffect(filtering) {
        entriesScroll.scrollTo(0)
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

    // Tipp auf den aktiven Reiter wie `calActiveTap` der Web-App: anderer Monat/Tag → heute,
    // sonst offene Suche/Filter schließen, sonst nach oben.
    LaunchedEffect(activeTapCount) {
        if (activeTapCount > handledTap) {
            val notAtToday = if (folded) {
                weekOffset != 0 || selectedIso != todayIso
            } else {
                monthOffset != 0 || selectedIso != todayIso
            }
            if (notAtToday) {
                goToday()
            } else if (filtering || calFilterOpen) {
                clearSearchFilters()
                calFilterOpen = false
            } else {
                entriesScroll.animateScrollTo(0)
            }
        }
        handledTap = activeTapCount
    }

    // Ziehen von To-Dos auf Kalendertage: Zielzelle unter dem Finger, Ghost mit Titel, Ablegen wie Web.
    var dragState by remember { mutableStateOf<TodoDragUi?>(null) }
    val dayBounds = remember { mutableMapOf<String, Rect>() }
    val haptic = LocalHapticFeedback.current
    val targetIsos = if (folded) foldedWeek.days.map { it.iso }.toSet() else monthGridIsos
    val findDropTarget: (Offset) -> String? = { point ->
        targetIsos.firstOrNull { iso ->
            val rect = dayBounds[iso]
            rect != null && rect.contains(point)
        }
    }
    val startTodoDrag: TodoDragStart = { id, title, point ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        dragState = TodoDragUi(id, title, point.x, point.y, findDropTarget(point))
    }
    val moveTodoDrag: TodoDragMove = { point ->
        dragState = dragState?.let {
            it.copy(x = point.x, y = point.y, targetIso = findDropTarget(point))
        }
    }
    val cancelTodoDrag: () -> Unit = { dragState = null }
    val endTodoDrag: () -> Unit = {
        val drag = dragState
        dragState = null
        val target = drag?.targetIso
        if (drag != null && target != null) {
            val todo = data.todos.firstOrNull { it.id == drag.todoId }
            if (todo != null && (todo.date ?: "") != target) {
                onDropTodoOnDate(drag.todoId, target)
                showDate(target)
            }
        }
    }

    val prevLabel = stringResource(if (folded) R.string.calendar_prev_week else R.string.calendar_prev)
    val nextLabel = stringResource(if (folded) R.string.calendar_next_week else R.string.calendar_next)
    val foldAction = stringResource(if (folded) R.string.calendar_expand else R.string.calendar_collapse)
    val foldTitle = stringResource(if (folded) R.string.calendar_show_month else R.string.calendar_show_week)
    val displayLabel = stringResource(R.string.calendar_display_action)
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
            onClick = { showCalMenu = true },
            modifier = Modifier.semantics { contentDescription = displayLabel },
        ) {
            AppIconView(AppIcon.MORE)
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (onBack != null) {
                SubScreenHeader(
                    title = stringResource(R.string.calendar_title),
                    onBack = onBack,
                    actions = headerActions,
                )
            } else {
                // Wie im Web: Der Titel steht in der Kopfzeile, hier bleiben „Heute“, Darstellung, Ein-/Ausklappen und Aktualisieren.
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

            val wideLandscape = LocalConfiguration.current.screenWidthDp >= 840
            val calendarScroll = rememberScrollState()
            val calendarPane: @Composable () -> Unit = {
                if (!filtering) {
                // Breite des Kalenders wie `.cal-left` (`--calw`, auf schmalen Fenstern höchstens 100 %).
                Column(
                    modifier = Modifier
                        .fillMaxWidth(widthFraction)
                        .align(Alignment.CenterHorizontally),
                ) {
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
                        targetValue = (if (folded) 96.dp else 284.dp) * heightScale,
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
                                calStyle = calStyle,
                                dropTargetIso = dragState?.targetIso,
                                onDayPlaced = { iso, rect -> dayBounds[iso] = rect },
                                onSelectDay = { iso ->
                                    selectedIso = iso
                                    dayDialogIso = iso
                                },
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
                                calStyle = calStyle,
                                dropTargetIso = dragState?.targetIso,
                                onDayPlaced = { iso, rect -> dayBounds[iso] = rect },
                                onSelectDay = { iso ->
                                    selectedIso = iso
                                    dayDialogIso = iso
                                },
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Text(
                        text = stringResource(R.string.calendar_drag_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                }
            }
            val entriesContent: @Composable ColumnScope.() -> Unit = {
                if (filtering) {
                    SearchHitsCard(
                        result = searchResult,
                        onOpenTodo = onOpenTodo,
                        onOpenEventHit = { dateIso ->
                            calSearch = ""
                            showDate(dateIso)
                        },
                    )
                } else {
                    AllEntriesCard(
                        items = overviewItems,
                        openCount = openTodoCount,
                        filterType = calFilter,
                        showDone = calShowDone,
                        collapsedGroups = collapsedGroups,
                        collapsedTodoIds = collapsedTodoIds,
                        onToggleTodoCollapsed = onToggleTodoCollapsed,
                        onFilterType = { calFilter = it },
                        onShowDone = { calShowDone = it },
                        onToggleGroup = { type ->
                            collapsedGroups = if (collapsedGroups.contains(type)) {
                                collapsedGroups - type
                            } else {
                                collapsedGroups + type
                            }
                        },
                        onOpenTodo = onOpenTodo,
                        onToggleTodo = onToggleTodo,
                        onTodoDragStart = startTodoDrag,
                        onTodoDragMove = moveTodoDrag,
                        onTodoDragEnd = endTodoDrag,
                        onTodoDragCancel = cancelTodoDrag,
                    )
                }
                CalendarSearchBar(
                    query = calSearch,
                    onQueryChange = { calSearch = it },
                    filterOpen = calFilterOpen,
                    onFilterOpen = { calFilterOpen = true },
                    onToggleFilter = { calFilterOpen = !calFilterOpen },
                    filterCount = filterCount,
                    filtering = filtering,
                    fromIso = calFrom,
                    onFromChange = { calFrom = it },
                    toIso = calTo,
                    onToChange = { calTo = it },
                    type = calType,
                    onTypeChange = { calType = it },
                    module = calMod,
                    onModuleChange = { calMod = it },
                    moduleNames = moduleNames,
                    onReset = clearSearchFilters,
                )
            }
            if (wideLandscape && !filtering) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .verticalScroll(calendarScroll)
                            .padding(start = AppSpacing.screenHorizontal, end = 8.dp, bottom = AppSpacing.contentBottom),
                    ) {
                        calendarPane()
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .verticalScroll(entriesScroll)
                            .padding(start = 8.dp, end = AppSpacing.screenHorizontal, top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
                    ) {
                        entriesContent()
                    }
                }
            } else {
                calendarPane()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = AppSpacing.wideContent)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .verticalScroll(entriesScroll)
                        .padding(horizontal = AppSpacing.screenHorizontal)
                        .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
                ) {
                    entriesContent()
                }
            }
        }

        // Ghost wie `.drag-ghost` im Web: Titel am Finger, darüber liegt nichts anderes.
        dragState?.let { drag ->
            Surface(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            drag.x.roundToInt() + 14.dp.roundToPx(),
                            drag.y.roundToInt() - 12.dp.roundToPx(),
                        )
                    }
                    .widthIn(max = 220.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = drag.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // „+“ unten rechts wie `#calFab` im Web: legt einen neuen Eintrag am gewählten Tag an.
        val newEntryLabel = stringResource(R.string.calendar_new_entry)
        SmallFloatingActionButton(
            onClick = { onNewTodoForDate(selectedIso ?: todayIso) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .semantics { contentDescription = newEntryLabel },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            AppIconView(AppIcon.PLUS, size = 22.dp)
        }
    }

    if (showCalMenu) {
        CalendarDisplayDialog(
            prefs = prefs,
            onStyle = onSetCalendarStyle,
            onWidth = onSetCalendarWidth,
            onHeight = onSetCalendarHeight,
            onReset = onResetCalendarSettings,
            onDismiss = { showCalMenu = false },
        )
    }

    // Tagesfenster wie `dayModalUI` der Web-App: Öffnet sich beim Antippen eines Tages.
    dayDialogIso?.let { iso ->
        val panel = remember(data, todayIso, iso) { CalendarLogic.dayPanel(data, todayIso, iso) }
        DayPanelDialog(
            iso = iso,
            panel = panel,
            collapsedTodoIds = collapsedTodoIds,
            onToggleTodoCollapsed = onToggleTodoCollapsed,
            onDismiss = { dayDialogIso = null },
            onOpenEvent = onOpenModule,
            onOpenTodo = { id ->
                dayDialogIso = null
                onOpenTodo(id)
            },
            onToggleTodo = onToggleTodo,
            onNewTodoForDate = { dateIso ->
                dayDialogIso = null
                onNewTodoForDate(dateIso)
            },
            onOpenWeekDay = { dateIso ->
                dayDialogIso = null
                onOpenWeekDay(dateIso)
            },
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
    calStyle: String,
    dropTargetIso: String?,
    onDayPlaced: (String, Rect) -> Unit,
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
                            calStyle = calStyle,
                            dropTarget = day.iso == dropTargetIso,
                            onPlaced = onDayPlaced,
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
    calStyle: String,
    dropTarget: Boolean,
    onPlaced: (String, Rect) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.small
    // `.sp`: Hintergrund-Tint nur ohne Auswahl/Heute, sequentiell je Span von 14 % ab `var(--bg)`.
    val spanTint = day.spans.fold(MaterialTheme.colorScheme.background) { base, span ->
        lerp(base, Color(span.colorArgb), 0.14f)
    }
    val container = when {
        dropTarget -> if (day.spans.isNotEmpty()) spanTint else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        selected -> MaterialTheme.colorScheme.secondaryContainer
        day.isToday -> MaterialTheme.colorScheme.primaryContainer
        day.spans.isNotEmpty() -> spanTint
        else -> Color.Transparent
    }
    val breakColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    // Rahmenfarbe bei Symbolen/Namen wie im Web: höchste offene Art, aber nicht bei Zeiträumen.
    val borderArgb = if (calStyle != CalendarSettings.STYLE_RING && !day.hasSpan) day.topOpenColorArgb else null
    val dropStroke = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxHeight()
            .alpha(if (day.inMonth) 1f else 0.35f)
            .clip(shape)
            .background(container)
            .then(
                if (borderArgb != null) {
                    Modifier.border(1.dp, Color(borderArgb), shape)
                } else {
                    Modifier
                },
            )
            .then(
                if (day.breakName != null) {
                    Modifier.drawBehind {
                        val step = 10.dp.toPx()
                        var x = -size.height
                        while (x < size.width) {
                            drawLine(
                                color = breakColor,
                                start = Offset(x, size.height),
                                end = Offset(x + size.height, 0f),
                                strokeWidth = 5.dp.toPx(),
                            )
                            x += step
                        }
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (dropTarget) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = dropStroke,
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                            ),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .onGloballyPositioned { coords -> onPlaced(day.iso, coords.boundsInRoot()) }
            .clickable(onClick = onClick)
            .semantics { if (day.breakName != null) stateDescription = day.breakName },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            when (calStyle) {
                CalendarSettings.STYLE_BAR -> BarDayContent(day)
                CalendarSettings.STYLE_RING -> RingDayContent(day)
                // Wie `calCellDaten` im Web: alles außer `bar` und `ring` zeigt Pillen (Standard dort).
                else -> PillDayContent(day)
            }
            if (day.eventDotColors.isNotEmpty()) {
                Row(
                    modifier = Modifier.height(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Termin-Punkte wie `.mdots` im Web: echte Modulfarbe, ohne Modul die Akzentfarbe.
                    day.eventDotColors.forEach { dotColor ->
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .background(
                                    dotColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }
        }
        if (day.spans.isNotEmpty()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawSpanFrames(day.spans)
            }
        }
    }
}

/** `.sp`-Überlagerungsrahmen: gestrichelt, 1 dp, 60 % (erledigt 40 %), nur aktive Kanten. */
private fun DrawScope.drawSpanFrames(spans: List<CalendarSpan>) {
    val strokeWidth = 1.dp.toPx()
    val dash = 4.dp.toPx()
    spans.forEach { span ->
        val inset = span.index * 4.dp.toPx()
        val width = size.width - inset * 2
        val height = size.height - inset * 2
        if (width <= 0f || height <= 0f) return@forEach
        val x0 = inset
        val y0 = inset
        val x1 = x0 + width
        val y1 = y0 + height
        val radius = minOf(
            maxOf(4, 14 - span.index * 4).dp.toPx(),
            width / 2f,
            height / 2f,
        )
        val rTL = if (span.top && span.left) radius else 0f
        val rTR = if (span.top && span.right) radius else 0f
        val rBR = if (span.bottom && span.right) radius else 0f
        val rBL = if (span.bottom && span.left) radius else 0f
        val path = Path()
        if (span.top) {
            path.moveTo(x0 + rTL, y0)
            path.lineTo(x1 - rTR, y0)
        }
        if (rTR > 0f) {
            path.addArc(
                Rect(x1 - 2 * rTR, y0, x1, y0 + 2 * rTR),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
            )
        }
        if (span.right) {
            path.moveTo(x1, y0 + rTR)
            path.lineTo(x1, y1 - rBR)
        }
        if (rBR > 0f) {
            path.addArc(
                Rect(x1 - 2 * rBR, y1 - 2 * rBR, x1, y1),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
            )
        }
        if (span.bottom) {
            path.moveTo(x0 + rBL, y1)
            path.lineTo(x1 - rBR, y1)
        }
        if (rBL > 0f) {
            path.addArc(
                Rect(x0, y1 - 2 * rBL, x0 + 2 * rBL, y1),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
            )
        }
        if (span.left) {
            path.moveTo(x0, y0 + rTL)
            path.lineTo(x0, y1 - rBL)
        }
        if (rTL > 0f) {
            path.addArc(
                Rect(x0, y0, x0 + 2 * rTL, y0 + 2 * rTL),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
            )
        }
        drawPath(
            path = path,
            color = Color(span.colorArgb).copy(alpha = if (span.done) 0.4f else 0.6f),
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Butt,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash), 0f),
            ),
        )
    }
}

@Composable
private fun DayNumber(day: CalendarDay, size: Dp) {
    val background = if (day.isToday) MaterialTheme.colorScheme.primary else Color.Transparent
    val foreground = if (day.isToday) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .size(size)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            fontSize = 12.sp,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
            color = foreground,
            maxLines = 1,
        )
    }
}

@Composable
private fun BarDayContent(day: CalendarDay) {
    DayNumber(day, 24.dp)
    val icons = day.todoMarks.filter { it.showInBar }.take(3)
    if (icons.isNotEmpty()) {
        Row(
            modifier = Modifier.height(14.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icons.forEach { mark ->
                CalendarTypeIcon(mark.kind, Color(mark.colorArgb), 12.dp)
            }
        }
    }
}

@Composable
private fun RingDayContent(day: CalendarDay) {
    val ringColor = if (day.isToday) {
        MaterialTheme.colorScheme.onSurface
    } else {
        day.topOpenColorArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .border(2.5.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
    if (day.todoMarks.isNotEmpty()) {
        Text(
            text = day.todoMarks.size.toString(),
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun PillDayContent(day: CalendarDay) {
    DayNumber(day, 20.dp)
    val pills = day.todoMarks.take(2)
    if (pills.isNotEmpty() || day.todoMarks.size > 2) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            pills.forEach { mark -> TodoPill(mark) }
            if (day.todoMarks.size > 2) {
                Text(
                    text = "+${day.todoMarks.size - 2}",
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TodoPill(mark: CalendarTodoMark) {
    val tint = Color(mark.colorArgb)
    val shape = if (mark.isContinuation) RoundedCornerShape(0.dp) else RoundedCornerShape(6.dp)
    val background = tint.copy(alpha = if (mark.done) 0.06f else 0.20f)
    val borderModifier = if (mark.hasSpan) Modifier.border(1.dp, tint, shape) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 1.dp)
            .clip(shape)
            .background(background)
            .then(borderModifier)
            .alpha(if (mark.done) 0.7f else 1f)
            .padding(horizontal = 3.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!mark.isContinuation) {
            CalendarTypeIcon(mark.kind, tint, 10.dp)
            Text(
                text = shortTitle(mark.title),
                fontSize = 9.sp,
                lineHeight = 10.sp,
                color = if (mark.done) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f),
            )
        } else {
            Text(
                text = " ",
                fontSize = 9.sp,
                lineHeight = 10.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun shortTitle(title: String): String =
    if (title.length > 11) title.take(10) + "…" else title

/** Symbole der Arten wie `typeIcon` der Web-App (Klausur = Dokument mit Stift, Abgabe = Haken, To-Do = Kästchen). */
@Composable
private fun CalendarTypeIcon(kind: CalendarEntryKind, color: Color, size: Dp) {
    if (kind == CalendarEntryKind.EVENT) return
    Canvas(modifier = Modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            CalendarEntryKind.TODO -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(3.5f * u, 3.5f * u),
                    size = Size(17f * u, 17f * u),
                    cornerRadius = CornerRadius(4f * u, 4f * u),
                    style = stroke,
                )
                val check = Path().apply {
                    moveTo(8f * u, 12.5f * u)
                    lineTo(11f * u, 15.5f * u)
                    lineTo(16f * u, 9.5f * u)
                }
                drawPath(check, color, style = stroke)
            }
            CalendarEntryKind.ABGABE, CalendarEntryKind.KLAUSUR -> {
                val doc = Path().apply {
                    moveTo(14f * u, 3f * u)
                    lineTo(6f * u, 3f * u)
                    quadraticBezierTo(4f * u, 3f * u, 4f * u, 5f * u)
                    lineTo(4f * u, 19f * u)
                    quadraticBezierTo(4f * u, 21f * u, 6f * u, 21f * u)
                    lineTo(18f * u, 21f * u)
                    quadraticBezierTo(20f * u, 21f * u, 20f * u, 19f * u)
                    lineTo(20f * u, 9f * u)
                    close()
                }
                drawPath(doc, color, style = stroke)
                drawLine(color, Offset(14f * u, 3f * u), Offset(14f * u, 9f * u), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(14f * u, 9f * u), Offset(20f * u, 9f * u), stroke.width, StrokeCap.Round)
                if (kind == CalendarEntryKind.ABGABE) {
                    val check = Path().apply {
                        moveTo(9f * u, 15f * u)
                        lineTo(11f * u, 17f * u)
                        lineTo(15f * u, 13f * u)
                    }
                    drawPath(check, color, style = stroke)
                } else {
                    val pen = Path().apply {
                        moveTo(10f * u, 17f * u)
                        lineTo(11.2f * u, 13.8f * u)
                        lineTo(15.5f * u, 9.5f * u)
                        lineTo(17.5f * u, 11.5f * u)
                        lineTo(13.2f * u, 15.8f * u)
                        close()
                    }
                    drawPath(pen, color, style = stroke)
                }
            }
            CalendarEntryKind.EVENT -> Unit
        }
    }
}

/** Tagesfenster wie `dayModalUI` der Web-App: Datum, Einträge, „Im Stundenplan“ und „+ Eintrag“. */
@Composable
private fun DayPanelDialog(
    iso: String,
    panel: CalendarDayPanel,
    collapsedTodoIds: List<String>,
    onToggleTodoCollapsed: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onNewTodoForDate: (String) -> Unit,
    onOpenWeekDay: (String) -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val closeLabel = stringResource(R.string.calendar_close)
    val emptyText = stringResource(R.string.calendar_day_empty)
    val maxListHeight = (LocalConfiguration.current.screenHeightDp * 0.58f).dp
    val buttonShape = RoundedCornerShape(14.dp)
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
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = CalendarLogic.formatDotDate(iso),
                            color = onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.semantics { contentDescription = closeLabel },
                        ) {
                            AppIconView(AppIcon.CLOSE, size = 20.dp)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxListHeight)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (panel.isEmpty) {
                            // `.empty-day`: Text und „+ Aufgabe anlegen“ für diesen Tag.
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(text = emptyText, color = muted, fontSize = 14.sp)
                                OutlinedButton(
                                    onClick = { onNewTodoForDate(iso) },
                                    shape = buttonShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(stringResource(R.string.calendar_new_task_button), fontSize = 13.sp)
                                }
                            }
                        }
                        panel.events.forEach { entry ->
                            DayEventRow(entry = entry, onClick = { onOpenEvent(entry.title) })
                        }
                        panel.openTodos.forEach { item ->
                            DayPanelTodoRow(
                                item = item,
                                collapsed = collapsedTodoIds.contains(item.todo.id),
                                onToggleCollapsed = { onToggleTodoCollapsed(item.todo.id) },
                                onOpenTodo = onOpenTodo,
                                onToggleTodo = onToggleTodo,
                            )
                        }
                        if (panel.isEmpty) {
                            // `.empty` mit Funken wie im Web (gleicher Text).
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppIconView(AppIcon.SPARK, modifier = Modifier.alpha(0.7f), size = 28.dp)
                                Text(
                                    text = emptyText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = muted,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        panel.doneTodos.forEach { item ->
                            DayPanelTodoRow(
                                item = item,
                                collapsed = collapsedTodoIds.contains(item.todo.id),
                                onToggleCollapsed = { onToggleTodoCollapsed(item.todo.id) },
                                onOpenTodo = onOpenTodo,
                                onToggleTodo = onToggleTodo,
                            )
                        }
                    }
                    // `sheet-actions`: links „Im Stundenplan“, rechts „+ Eintrag“.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onOpenWeekDay(iso) },
                            shape = buttonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(stringResource(R.string.calendar_go_week), fontSize = 14.sp)
                        }
                        Button(
                            onClick = { onNewTodoForDate(iso) },
                            shape = buttonShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(stringResource(R.string.calendar_new_entry_button), fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Zeile im Tagesfenster: ein Tipp öffnet direkt den Editor (wie `#modalRoot` im Web). */
@Composable
private fun DayPanelTodoRow(
    item: CalendarOverviewItem,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
) {
    TodoOverviewRow(
        item = item,
        collapsed = collapsed,
        onToggleCollapsed = onToggleCollapsed,
        onOpen = { onOpenTodo(item.todo.id) },
        onToggleDone = { onToggleTodo(item.todo.id) },
        onRowTap = { onOpenTodo(item.todo.id) },
        enableDrag = false,
    )
}

/** Vorlesungszeile im Tagesfenster wie `.listrow` mit `.pdot` der Web-App (Tippen öffnet das Modul). */
@Composable
private fun DayEventRow(entry: CalendarEntry, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val subtitle = listOfNotNull(
        entry.timeLabel,
        entry.subtitle?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(Color(entry.colorArgb), CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AllEntriesCard(
    items: List<CalendarOverviewItem>,
    openCount: Int,
    filterType: String,
    showDone: Boolean,
    collapsedGroups: List<String>,
    collapsedTodoIds: List<String>,
    onToggleTodoCollapsed: (String) -> Unit,
    onFilterType: (String) -> Unit,
    onShowDone: (Boolean) -> Unit,
    onToggleGroup: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onTodoDragStart: TodoDragStart,
    onTodoDragMove: TodoDragMove,
    onTodoDragEnd: () -> Unit,
    onTodoDragCancel: () -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val haptic = LocalHapticFeedback.current
    var lastTapId by remember { mutableStateOf<String?>(null) }
    var lastTapAt by remember { mutableStateOf(0L) }
    // Doppeltippen auf eine Zeile öffnet den Editor; ein einfacher Tipp tut nichts wie im Web.
    val onRowTap: (String) -> Unit = { id ->
        val now = System.currentTimeMillis()
        if (CalendarLogic.isRowDoubleTap(lastTapId, lastTapAt, id, now)) {
            lastTapId = null
            lastTapAt = 0L
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onOpenTodo(id)
        } else {
            lastTapId = id
            lastTapAt = now
        }
    }
    val chipDefs = listOf(
        "alle" to stringResource(R.string.calendar_filter_chip_all),
        "klausur" to stringResource(R.string.calendar_filter_chip_exams),
        "abgabe" to stringResource(R.string.calendar_filter_chip_submissions),
        "todo" to stringResource(R.string.calendar_filter_chip_todos),
    )
    val types = if (filterType == "alle") listOf("klausur", "abgabe", "todo") else listOf(filterType)
    val groups = types.mapNotNull { type ->
        val arr = items.filter { it.todo.type == type }
        if (arr.isEmpty()) null else type to arr
    }
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.calendar_all_entries),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.calendar_open_count, openCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                chipDefs.forEach { (value, label) ->
                    val chipModifier = Modifier.height(34.dp)
                    val chipPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    val chipShape = MaterialTheme.shapes.medium
                    if (filterType == value) {
                        Button(
                            onClick = { onFilterType(value) },
                            modifier = chipModifier,
                            shape = chipShape,
                            contentPadding = chipPadding,
                        ) {
                            Text(label, fontSize = 12.sp, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onFilterType(value) },
                            modifier = chipModifier,
                            shape = chipShape,
                            contentPadding = chipPadding,
                        ) {
                            Text(label, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onShowDone(!showDone) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = showDone,
                    onCheckedChange = { onShowDone(it) },
                )
                Text(
                    text = stringResource(R.string.calendar_show_done),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (groups.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIconView(AppIcon.SPARK, modifier = Modifier.alpha(0.7f), size = 28.dp)
                    Text(
                        text = stringResource(R.string.calendar_overview_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = muted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                groups.forEach { (type, arr) ->
                    val closed = collapsedGroups.contains(type)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleGroup(type) }
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = calendarTypeLabel(type),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = arr.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = muted,
                            modifier = Modifier.padding(end = 6.dp),
                        )
                        AppIconView(
                            AppIcon.CHEVRON_DOWN,
                            modifier = Modifier.graphicsLayer { rotationZ = if (closed) -90f else 0f },
                            size = 18.dp,
                        )
                    }
                    if (!closed) {
                        arr.forEach { item ->
                            TodoOverviewRow(
                                item = item,
                                collapsed = collapsedTodoIds.contains(item.todo.id),
                                onToggleCollapsed = { onToggleTodoCollapsed(item.todo.id) },
                                onOpen = { onOpenTodo(item.todo.id) },
                                onToggleDone = { onToggleTodo(item.todo.id) },
                                onRowTap = { onRowTap(item.todo.id) },
                                onTodoDragStart = onTodoDragStart,
                                onTodoDragMove = onTodoDragMove,
                                onTodoDragEnd = onTodoDragEnd,
                                onTodoDragCancel = onTodoDragCancel,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun calendarTypeLabel(type: String): String = when (type) {
    "klausur" -> stringResource(R.string.calendar_kind_klausur)
    "abgabe" -> stringResource(R.string.calendar_kind_abgabe)
    "todo" -> stringResource(R.string.calendar_kind_todo)
    else -> type
}

@Composable
private fun TodoOverviewRow(
    item: CalendarOverviewItem,
    collapsed: Boolean,
    onToggleCollapsed: () -> Unit,
    onOpen: () -> Unit,
    onToggleDone: () -> Unit,
    onRowTap: (() -> Unit)? = null,
    enableDrag: Boolean = true,
    onTodoDragStart: TodoDragStart = { _, _, _ -> },
    onTodoDragMove: TodoDragMove = { _ -> },
    onTodoDragEnd: () -> Unit = {},
    onTodoDragCancel: () -> Unit = {},
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = Color(item.colorArgb)
    val editLabel = stringResource(R.string.todo_actions_edit)
    val expandLabel = stringResource(R.string.calendar_group_expand)
    val collapseLabel = stringResource(R.string.calendar_group_collapse)
    val termFollows = stringResource(R.string.calendar_hit_term_follows)
    val meta = buildAnnotatedString {
        withStyle(SpanStyle(color = accent)) { append(item.typeLabel) }
        val time = item.todo.time?.takeIf { it.isNotEmpty() }
        if (time != null) append(" · $time")
        if (item.todo.date.isNullOrEmpty()) {
            append(" · ")
            append(termFollows)
        }
        val module = item.todo.module?.takeIf { it.isNotBlank() }
        if (module != null) {
            // `.modtag` im Web: Trennpunkt gedämpft, Modulname in Modulfarbe und halbfett.
            append(" · ")
            val moduleColor = item.moduleColorArgb?.let { Color(it) } ?: muted
            withStyle(SpanStyle(color = moduleColor, fontWeight = FontWeight.SemiBold)) { append(module) }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (enableDrag) {
                    Modifier.todoDragSource(
                        todoId = item.todo.id,
                        title = item.todo.title.trim().ifEmpty { "Ohne Titel" },
                        onDragStart = onTodoDragStart,
                        onDragMove = onTodoDragMove,
                        onDragEnd = onTodoDragEnd,
                        onDragCancel = onTodoDragCancel,
                    )
                } else {
                    Modifier
                },
            )
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = item.todo.done,
            enabled = item.canCheck,
            onCheckedChange = { onToggleDone() },
        )
        val currentRowTap = rememberUpdatedState(onRowTap)
        Column(
            modifier = if (onRowTap != null) {
                Modifier
                    .weight(1f)
                    .pointerInput(item.todo.id) {
                        detectTapGestures(onTap = { currentRowTap.value?.invoke() })
                    }
            } else {
                Modifier.weight(1f)
            },
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = item.todo.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = if (item.todo.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!collapsed) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CalendarTypeIcon(item.kind, accent, 12.dp)
                    Text(
                        text = meta,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        // `caltoggle` wie Web: Zeile ein-/ausklappen, Zustand nur im UI (`ui.calCollapsed`).
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleCollapsed)
                .semantics {
                    contentDescription = if (collapsed) expandLabel else collapseLabel
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (collapsed) "▸" else "▾",
                fontSize = 14.sp,
                color = muted,
                modifier = Modifier.alpha(0.7f),
            )
        }
        // Prioritäts-Abzeichen wie `.prio` der Web-App: hoch rot, mittel amber, niedrig grau.
        val priority = item.priorityLabel
        val priorityBackground = when (priority) {
            "hoch" -> Color(0x33EF4444)
            "mittel" -> Color(0x33F59E0B)
            "niedrig" -> MaterialTheme.colorScheme.outlineVariant
            else -> Color.Transparent
        }
        val priorityTextColor = when (priority) {
            "hoch" -> Color(0xFFF87171)
            "mittel" -> Color(0xFFFBBF24)
            else -> muted
        }
        Text(
            text = priority,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = priorityTextColor,
            maxLines = 1,
            modifier = Modifier
                .padding(start = 4.dp, end = 2.dp)
                .background(priorityBackground, RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpen)
                .semantics { contentDescription = editLabel },
            contentAlignment = Alignment.Center,
        ) {
            AppIconView(AppIcon.EDIT, size = 18.dp)
        }
    }
}

@Composable
private fun SearchHitsCard(
    result: CalendarSearchResult,
    onOpenTodo: (String) -> Unit,
    onOpenEventHit: (String) -> Unit,
) {
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.calendar_hits_count, result.total),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            if (result.total == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIconView(AppIcon.SEARCH, modifier = Modifier.alpha(0.7f), size = 28.dp)
                    Text(
                        text = stringResource(R.string.calendar_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                result.todoHits.forEach { hit ->
                    HitRow(
                        colorArgb = hit.colorArgb,
                        title = hit.title,
                        subtitle = hit.subtitle,
                        onClick = { onOpenTodo(hit.id) },
                    )
                }
                result.eventHits.forEach { hit ->
                    HitRow(
                        colorArgb = hit.colorArgb,
                        title = hit.title,
                        subtitle = hit.subtitle,
                        onClick = { onOpenEventHit(hit.dateIso) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HitRow(
    colorArgb: Long,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(8.dp)
                .background(Color(colorArgb), CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CalendarSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    filterOpen: Boolean,
    onFilterOpen: () -> Unit,
    onToggleFilter: () -> Unit,
    filterCount: Int,
    filtering: Boolean,
    fromIso: String,
    onFromChange: (String) -> Unit,
    toIso: String,
    onToChange: (String) -> Unit,
    type: String,
    onTypeChange: (String) -> Unit,
    module: String,
    onModuleChange: (String) -> Unit,
    moduleNames: List<String>,
    onReset: () -> Unit,
) {
    val typeOptions = listOf(
        "" to stringResource(R.string.calendar_filter_all_types),
        "todo" to stringResource(R.string.calendar_filter_type_todos),
        "abgabe" to stringResource(R.string.calendar_filter_type_submissions),
        "klausur" to stringResource(R.string.calendar_filter_type_exams),
        "vorlesung" to stringResource(R.string.calendar_filter_type_lectures),
    )
    val typeLabel = typeOptions.firstOrNull { it.first == type }?.second ?: typeOptions.first().second
    val moduleOptions = listOf("" to stringResource(R.string.calendar_filter_all_modules)) +
        moduleNames.map { it to it }
    val moduleLabel = moduleOptions.firstOrNull { it.first == module }?.second
        ?: module.ifEmpty { moduleOptions.first().second }
    val filtersVisible = filterOpen || filtering
    AppCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) onFilterOpen() },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.calendar_search_placeholder),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    textStyle = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = onToggleFilter,
                    modifier = Modifier.height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                ) {
                    Text(
                        text = if (filterCount > 0) {
                            stringResource(R.string.calendar_filter_button_count, filterCount)
                        } else {
                            stringResource(R.string.calendar_filter_button)
                        },
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            }
            if (filtersVisible) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DateFilterField(
                            label = stringResource(R.string.calendar_filter_from),
                            value = fromIso,
                            onChange = onFromChange,
                            modifier = Modifier.weight(1f),
                        )
                        DateFilterField(
                            label = stringResource(R.string.calendar_filter_to),
                            value = toIso,
                            onChange = onToChange,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    FilterDropdown(
                        selectedText = typeLabel,
                        options = typeOptions,
                        onSelect = onTypeChange,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilterDropdown(
                        selectedText = moduleLabel,
                        options = moduleOptions,
                        onSelect = onModuleChange,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (filtering) {
                        OutlinedButton(
                            onClick = onReset,
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.calendar_filter_reset),
                                fontSize = 13.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateFilterField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val display = if (value.isBlank()) "" else EventEditLogic.formatDateForInput(value)
    Box(modifier = modifier) {
        OutlinedTextField(
            value = display,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            label = { Text(label, fontSize = 12.sp) },
            placeholder = { Text(stringResource(R.string.calendar_filter_date_hint), fontSize = 12.sp) },
            trailingIcon = { AppIconView(AppIcon.CALENDAR, size = 18.dp) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            textStyle = MaterialTheme.typography.bodyMedium,
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(MaterialTheme.shapes.medium)
                .clickable { showPicker = true }
                .semantics { contentDescription = label },
        )
    }
    if (showPicker) {
        CalendarDatePickerDialog(
            initialIso = value,
            onPick = { iso ->
                onChange(iso)
                showPicker = false
            },
            onClear = {
                onChange("")
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDatePickerDialog(
    initialIso: String,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = CalendarLogic.isoToUtcMillis(initialIso),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onPick(CalendarLogic.utcMillisToIso(millis))
                    }
                },
                enabled = state.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.calendar_filter_date_ok))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initialIso.isNotBlank()) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.calendar_filter_date_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.calendar_filter_date_cancel))
                }
            }
        },
    ) {
        DatePicker(state = state, showModeToggle = false)
    }
}

@Composable
private fun FilterDropdown(
    selectedText: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Text(
                text = selectedText,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AppIconView(AppIcon.CHEVRON_DOWN, size = 18.dp)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontSize = 14.sp) },
                    onClick = {
                        open = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

/** Fenster „Kalender-Darstellung“ wie `calMenuUI` der Web-App. */
@Composable
private fun CalendarDisplayDialog(
    prefs: CalendarPrefs,
    onStyle: (String) -> Unit,
    onWidth: (Int) -> Unit,
    onHeight: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var style by remember { mutableStateOf(prefs.style) }
    var width by remember {
        mutableStateOf(prefs.width.coerceIn(CalendarSettings.WIDTH_MIN, CalendarSettings.WIDTH_MAX))
    }
    var height by remember {
        mutableStateOf(prefs.height.coerceIn(CalendarSettings.HEIGHT_MIN, CalendarSettings.HEIGHT_MAX))
    }
    val styleButtonPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    val styleShape = RoundedCornerShape(12.dp)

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
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.calendar_display_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.calendar_display_only_device),
                        color = muted,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = stringResource(R.string.calendar_display_entries_in_days),
                        color = muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CalendarSettings.STYLES.forEach { value ->
                            val label = stringResource(
                                when (value) {
                                    CalendarSettings.STYLE_PILL -> R.string.calendar_display_style_names
                                    CalendarSettings.STYLE_BAR -> R.string.calendar_display_style_icons
                                    else -> R.string.calendar_display_style_ring
                                },
                            )
                            if (style == value) {
                                Button(
                                    onClick = {
                                        style = value
                                        onStyle(value)
                                    },
                                    modifier = Modifier.height(38.dp),
                                    shape = styleShape,
                                    contentPadding = styleButtonPadding,
                                ) {
                                    Text(label, fontSize = 13.sp, maxLines = 1)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        style = value
                                        onStyle(value)
                                    },
                                    modifier = Modifier.height(38.dp),
                                    shape = styleShape,
                                    contentPadding = styleButtonPadding,
                                ) {
                                    Text(label, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.calendar_display_width, width),
                        color = onSurface,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    Slider(
                        value = width.toFloat(),
                        onValueChange = { raw ->
                            val rounded = ((raw / CalendarSettings.STEP).roundToInt() * CalendarSettings.STEP)
                                .coerceIn(CalendarSettings.WIDTH_MIN, CalendarSettings.WIDTH_MAX)
                            if (rounded != width) {
                                width = rounded
                                onWidth(rounded)
                            }
                        },
                        valueRange = CalendarSettings.WIDTH_MIN.toFloat()..CalendarSettings.WIDTH_MAX.toFloat(),
                        steps = 11,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = stringResource(R.string.calendar_display_height, height),
                        color = onSurface,
                        fontSize = 14.sp,
                    )
                    Slider(
                        value = height.toFloat(),
                        onValueChange = { raw ->
                            val rounded = ((raw / CalendarSettings.STEP).roundToInt() * CalendarSettings.STEP)
                                .coerceIn(CalendarSettings.HEIGHT_MIN, CalendarSettings.HEIGHT_MAX)
                            if (rounded != height) {
                                height = rounded
                                onHeight(rounded)
                            }
                        },
                        valueRange = CalendarSettings.HEIGHT_MIN.toFloat()..CalendarSettings.HEIGHT_MAX.toFloat(),
                        steps = 27,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                style = CalendarSettings.DEFAULT_STYLE
                                width = CalendarSettings.DEFAULT_WIDTH
                                height = CalendarSettings.DEFAULT_HEIGHT
                                onReset()
                            },
                            shape = styleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.calendar_display_reset), fontSize = 13.sp)
                        }
                        Button(
                            onClick = onDismiss,
                            shape = styleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        ) {
                            Text(stringResource(R.string.calendar_display_done), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

/** Ziehen eines To-Dos: langer Druck startet, Bewegung zieht den Titel, Loslassen legt ab. */
@Composable
private fun Modifier.todoDragSource(
    todoId: String,
    title: String,
    onDragStart: TodoDragStart,
    onDragMove: TodoDragMove,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    val coords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentStart = rememberUpdatedState(onDragStart)
    val currentMove = rememberUpdatedState(onDragMove)
    val currentEnd = rememberUpdatedState(onDragEnd)
    val currentCancel = rememberUpdatedState(onDragCancel)
    return this
        .onGloballyPositioned { coords.value = it }
        .pointerInput(todoId, title) {
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    val origin = coords.value?.positionInRoot() ?: Offset.Zero
                    currentStart.value(todoId, title, origin + offset)
                },
                onDrag = { change, _ ->
                    change.consume()
                    val origin = coords.value?.positionInRoot() ?: Offset.Zero
                    currentMove.value(origin + change.position)
                },
                onDragEnd = { currentEnd.value() },
                onDragCancel = { currentCancel.value() },
            )
        }
}
