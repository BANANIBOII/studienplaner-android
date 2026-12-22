package de.bananiboii.studienplaner.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.Card
import de.bananiboii.studienplaner.data.MensaDish
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.coach.CoachLernplanDialog
import de.bananiboii.studienplaner.ui.coach.CoachLernstandDialog
import de.bananiboii.studienplaner.ui.coach.CoachLernstandEntry
import de.bananiboii.studienplaner.ui.coach.CoachLogic
import de.bananiboii.studienplaner.ui.coach.CoachWeekPlanDialog
import de.bananiboii.studienplaner.ui.coach.CoachWeekPlanItem
import de.bananiboii.studienplaner.ui.coach.copyText
import de.bananiboii.studienplaner.ui.coach.openNotebookFor
import de.bananiboii.studienplaner.ui.coach.toast
import de.bananiboii.studienplaner.ui.components.AddIconButton
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.mensa.MensaDayItem
import de.bananiboii.studienplaner.ui.mensa.MensaLogic
import de.bananiboii.studienplaner.ui.mensa.MensaUiState
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.week.GridRange
import de.bananiboii.studienplaner.ui.week.PositionedEvent
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.Locale
import java.util.TimeZone

@Composable
fun TodayScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onNewTodo: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onNewEvent: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenMensa: () -> Unit,
    onOpenCoach: () -> Unit = {},
    onPlanLernblocks: (String, String, Int) -> Unit = { _, _, _ -> },
    onSnoozeTopic: (String, String) -> Unit = { _, _ -> },
    onApplyLernstand: (String, List<CoachLernstandEntry>) -> Unit = { _, _ -> },
    onWeekPlanApply: (List<CoachWeekPlanItem>) -> Unit = { _ -> },
    dashCards: List<DashCardSpec> = TodayLogic.DASH_SECTIONS.map { TodayLogic.newDashCard(it) },
    mensaState: MensaUiState = MensaUiState(),
    onLoadMensa: () -> Unit = {},
    layoutEdit: Boolean = false,
    onLayoutCard: (String, Int) -> Unit = { _, _ -> },
    onEditCustomCard: (String) -> Unit = {},
    activeTapCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val overview = remember(data, nowMillis, timeZone) {
        TodayLogic.overview(data, nowMillis, timeZone)
    }
    // Heutiger Stundenplan-Ausschnitt wie `todayPlanHTML` der Web-App: Termine, Aufgaben mit Uhrzeit
    // und Erinnerungen, unabhängig vom Zeitraum der Stundenplan-Einstellungen.
    val todayPlanItems = remember(data, nowMillis, timeZone) {
        WeekLogic.scheduleForDay(data, nowMillis, 0, timeZone, rangeOverride = GridRange(0, 24 * 60)).events
    }
    val todayIso = remember(nowMillis, timeZone) { WeekLogic.isoDate(nowMillis, timeZone) }
    val deadlines = remember(data, todayIso) { TodayLogic.nextDeadlines(data, todayIso) }
    val countdown = remember(data, todayIso) { TodayLogic.countdownGroups(data, todayIso) }
    val coachStats = remember(data, todayIso) { CoachLogic.stats(data, todayIso) }
    val cockpit = remember(data, todayIso) { TodayLogic.cockpit(data, todayIso) }
    val weekReview = remember(data, todayIso) { TodayLogic.weekReview(data, todayIso) }
    val coachFocus = remember(data, todayIso) { CoachLogic.focus(data, todayIso) }
    val chatLabel = stringResource(R.string.chat_open)
    val mensaLabel = stringResource(R.string.mensa_open)
    val scrollState = rememberScrollState()
    var handledTap by rememberSaveable { mutableStateOf(activeTapCount) }
    var weekPlanOpen by rememberSaveable { mutableStateOf(false) }
    var lernplanFor by rememberSaveable { mutableStateOf<String?>(null) }

    // Tipp auf den aktiven Reiter wie `dashNextCard` der Web-App: zur nächsten Karte, sonst nach oben.
    LaunchedEffect(activeTapCount) {
        if (activeTapCount > handledTap) {
            if (scrollState.value < scrollState.maxValue) {
                val step = (scrollState.maxValue / 4).coerceAtLeast(480)
                scrollState.animateScrollTo((scrollState.value + step).coerceAtMost(scrollState.maxValue))
            } else {
                scrollState.animateScrollTo(0)
            }
        }
        handledTap = activeTapCount
    }

    val visibleCards = remember(dashCards, overview.nextEvent, data.modules, data.cards, cockpit, layoutEdit) {
        if (layoutEdit) {
            dashCards
        } else {
            dashCards.filter { card ->
                when (card.id) {
                    TodayLogic.SECTION_NOW -> overview.nextEvent != null
                    TodayLogic.SECTION_COACH -> data.modules.isNotEmpty()
                    TodayLogic.SECTION_READY -> cockpit != null
                    TodayLogic.SECTION_LINKS -> data.cards.isNotEmpty()
                    else -> true
                }
            }
        }
    }

    // Mensa-Karte lädt die aktuelle Woche, sobald sie im Raster steht (wie `mensaPrefetchNeighbors` im Web).
    val wantsMensa = visibleCards.any { it.id == TodayLogic.SECTION_MENSA || it.id == TodayLogic.SECTION_MORE }
    LaunchedEffect(wantsMensa, mensaState.weekOffset) {
        if (wantsMensa && (mensaState.weekOffset != 0 || (!mensaState.loadedOnce && !mensaState.isLoading))) {
            onLoadMensa()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Kopf oben wie im Web: Titel und Datum stehen in der Kopfzeile, hier bleiben die Aktionen.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = AppSpacing.screenHorizontal, end = 8.dp, top = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onOpenChat,
                modifier = Modifier.semantics { contentDescription = chatLabel },
            ) {
                AppIconView(AppIcon.CHAT)
            }
            IconButton(
                onClick = onOpenMensa,
                modifier = Modifier.semantics { contentDescription = mensaLabel },
            ) {
                AppIconView(AppIcon.MENSA)
            }
            AddIconButton(onAdd = onNewEvent)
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
            // 12-Spalten-Raster wie `.lay` der Web-App: Karten in gespeicherter Reihenfolge,
            // Breite in Spalten; Karten, die nicht mehr in die Zeile passen, beginnen eine neue.
            dashRows(visibleCards).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    var used = 0
                    row.forEach { card ->
                        val weight = card.w.coerceIn(1, TodayLogic.DASH_COLS)
                        used += weight
                        Box(modifier = Modifier.weight(weight.toFloat())) {
                            DashboardCardFrame(
                                editMode = layoutEdit,
                                onClickInEdit = { onLayoutCard(card.id, card.w) },
                            ) {
                                DashboardCardContent(
                                    card = card,
                                    data = data,
                                    overview = overview,
                                    deadlines = deadlines,
                                    countdown = countdown,
                                    coachToday = coachStats.todayTotal,
                                    coachGoal = coachStats.goal,
                                    cockpit = cockpit,
                                    weekReview = weekReview,
                                    mensaState = mensaState,
                                    todayIso = todayIso,
                                    editMode = layoutEdit,
                                    onOpenEvent = onOpenEvent,
                                    onOpenTodo = onOpenTodo,
                                    onToggleTodo = onToggleTodo,
                                    onOpenCoach = onOpenCoach,
                                    onEditCustomCard = onEditCustomCard,
                                    onLoadMensa = onLoadMensa,
                                    todayPlanItems = todayPlanItems,
                                    coachFocusName = coachFocus?.name,
                                    onSnoozeTopic = onSnoozeTopic,
                                    onApplyLernstand = onApplyLernstand,
                                    onWeekPlan = { weekPlanOpen = true },
                                    onLernplan = { moduleName -> lernplanFor = moduleName },
                                )
                            }
                        }
                    }
                    val remaining = TodayLogic.DASH_COLS - used
                    if (remaining > 0) {
                        Spacer(modifier = Modifier.weight(remaining.toFloat()))
                    }
                }
            }
            OutlinedButton(
                onClick = onNewTodo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.todo_add))
            }
        }
        if (weekPlanOpen) {
            CoachWeekPlanDialog(
                data = data,
                todayIso = todayIso,
                onDismiss = { weekPlanOpen = false },
                onApply = { items -> onWeekPlanApply(items) },
            )
        }
        lernplanFor?.let { moduleName ->
            CoachLernplanDialog(
                moduleName = moduleName,
                data = data,
                todayIso = todayIso,
                onDismiss = { lernplanFor = null },
                onPlan = { name, time, length -> onPlanLernblocks(name, time, length) },
            )
        }
    }
}

/** Teilt Karten in Zeilen des 12-Spalten-Rasters: volle Zeile oder neue Zeile. */
private fun dashRows(cards: List<DashCardSpec>): List<List<DashCardSpec>> {
    val rows = mutableListOf<MutableList<DashCardSpec>>()
    var used = TodayLogic.DASH_COLS
    cards.forEach { card ->
        val width = card.w.coerceIn(1, TodayLogic.DASH_COLS)
        if (rows.isEmpty() || used + width > TodayLogic.DASH_COLS) {
            rows.add(mutableListOf(card))
            used = width
        } else {
            rows.last().add(card)
            used += width
        }
    }
    return rows
}

/** Gestrichelter Rahmen im Bearbeitungsmodus wie `.lay-edit .lcard`; Tippen öffnet „Karte anpassen“. */
@Composable
private fun DashboardCardFrame(
    editMode: Boolean,
    onClickInEdit: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (!editMode) {
        content()
        return
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val stroke = 2.dp.toPx()
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(stroke, stroke),
                    size = Size(size.width - stroke * 2, size.height - stroke * 2),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    ),
                )
            }
            .clickable { onClickInEdit() }
            .padding(7.dp),
    ) {
        content()
    }
}

@Composable
private fun DashboardCardContent(
    card: DashCardSpec,
    data: UserData,
    overview: TodayOverview,
    deadlines: List<DashDeadline>,
    countdown: List<DashCountdownGroup>,
    coachToday: Int,
    coachGoal: Int,
    cockpit: DashCockpit?,
    weekReview: DashWeekReview,
    mensaState: MensaUiState,
    todayIso: String,
    editMode: Boolean,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onOpenCoach: () -> Unit,
    onEditCustomCard: (String) -> Unit,
    onLoadMensa: () -> Unit,
    todayPlanItems: List<PositionedEvent> = emptyList(),
    coachFocusName: String? = null,
    onSnoozeTopic: (String, String) -> Unit = { _, _ -> },
    onApplyLernstand: (String, List<CoachLernstandEntry>) -> Unit = { _, _ -> },
    onWeekPlan: () -> Unit = {},
    onLernplan: (String) -> Unit = {},
) {
    when (card.id) {
        TodayLogic.SECTION_NOW -> {
            overview.nextEvent?.let { event ->
                NextEventCard(
                    event = event,
                    onClick = { onOpenEvent(event.id) },
                    enabled = !editMode,
                )
            }
        }

        TodayLogic.SECTION_EVENTS -> EventsCard(
            overview = overview,
            editMode = editMode,
            onOpenEvent = onOpenEvent,
        )

        TodayLogic.SECTION_TASKS -> TasksCard(
            overview = overview,
            editMode = editMode,
            onToggleTodo = onToggleTodo,
            onOpenTodo = onOpenTodo,
        )

        TodayLogic.SECTION_PLAN -> PlanCard(
            items = todayPlanItems,
            editMode = editMode,
            onOpenEvent = onOpenEvent,
            onOpenTodo = onOpenTodo,
        )

        TodayLogic.SECTION_COUNT -> CountdownCard(
            groups = countdown,
            plan = data.settings.plan,
            editMode = editMode,
            onOpenTodo = onOpenTodo,
        )

        TodayLogic.SECTION_NEXT -> NextDeadlineCard(
            deadlines = deadlines,
            plan = data.settings.plan,
            editMode = editMode,
            onOpenTodo = onOpenTodo,
        )

        TodayLogic.SECTION_COACH -> DashboardCoachCard(
            data = data,
            todayIso = todayIso,
            today = coachToday,
            goal = coachGoal,
            editMode = editMode,
            onOpenCoach = onOpenCoach,
            onSnoozeTopic = onSnoozeTopic,
            onApplyLernstand = onApplyLernstand,
        )

        TodayLogic.SECTION_READY -> cockpit?.let { cockpitData ->
            ReadyCard(
                cockpit = cockpitData,
                focusName = coachFocusName,
                editMode = editMode,
                onWeekPlan = onWeekPlan,
                onLernplan = onLernplan,
            )
        }

        TodayLogic.SECTION_MENSA -> MensaCard(
            state = mensaState,
            todayIso = todayIso,
            editMode = editMode,
            onReload = onLoadMensa,
        )

        TodayLogic.SECTION_RUECK -> RueckblickCard(
            review = weekReview,
            editMode = editMode,
            onOpenTodo = onOpenTodo,
        )

        TodayLogic.SECTION_LINKS -> LinksCard(
            cards = data.cards,
            editMode = editMode,
            onEditCustomCard = onEditCustomCard,
        )

        TodayLogic.SECTION_MORE -> MoreCard(
            state = mensaState,
            todayIso = todayIso,
            review = weekReview,
            cards = data.cards,
            editMode = editMode,
            onOpenTodo = onOpenTodo,
            onEditCustomCard = onEditCustomCard,
            onReload = onLoadMensa,
        )

        else -> {
            if (TodayLogic.isCustomCardId(card.id)) {
                val cardId = card.id.removePrefix(TodayLogic.CARD_PREFIX)
                data.cards.firstOrNull { it.id == cardId }?.let { custom ->
                    CustomLinkCard(
                        card = custom,
                        editMode = editMode,
                        onEdit = { onEditCustomCard(custom.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EventsCard(
    overview: TodayOverview,
    editMode: Boolean,
    onOpenEvent: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(
            text = stringResource(R.string.today_events_title),
            count = overview.events.size,
        )
        if (overview.events.isEmpty()) {
            HintCard(text = stringResource(R.string.today_no_events))
        } else {
            overview.events.forEach { event ->
                TodayEventRow(
                    event = event,
                    onClick = { onOpenEvent(event.id) },
                    enabled = !editMode,
                )
            }
        }
    }
}

@Composable
private fun TasksCard(
    overview: TodayOverview,
    editMode: Boolean,
    onToggleTodo: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(text = stringResource(R.string.today_tasks_title))
        if (!overview.hasTasks) {
            HintCard(text = stringResource(R.string.today_no_tasks))
        } else {
            overview.taskSections.filter { it.tasks.isNotEmpty() }.forEach { section ->
                TaskGroupSection(
                    section = section,
                    editMode = editMode,
                    onToggleTodo = onToggleTodo,
                    onOpenTodo = onOpenTodo,
                )
            }
        }
    }
}

@Composable
private fun DashboardPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

/** „Heute im Stundenplan“ wie die Stundenplan-Karte im Web-Raster: Termine, Aufgaben mit Uhrzeit und Erinnerungen. */
@Composable
private fun PlanCard(
    items: List<PositionedEvent>,
    editMode: Boolean,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
) {
    DashboardPanel {
        Text(
            text = stringResource(R.string.dash_plan_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.dash_plan_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            items.forEach { item ->
                TodayPlanRow(
                    item = item,
                    editMode = editMode,
                    onOpenEvent = onOpenEvent,
                    onOpenTodo = onOpenTodo,
                )
            }
        }
    }
}

/** Zeile im Dashboard-Stundenplan: Termin, Aufgabe mit Uhrzeit oder Erinnerung wie die Blöcke im Web-Raster. */
@Composable
private fun TodayPlanRow(
    item: PositionedEvent,
    editMode: Boolean,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
) {
    val isEvent = item.kind == WeekLogic.KIND_EVENT
    val isReminder = item.kind == WeekLogic.KIND_ERINNERUNG
    val accent = if (isReminder) MaterialTheme.colorScheme.primary else Color(item.colorArgb)
    val clickable = !editMode && !isReminder && item.id.isNotEmpty()
    val kindLabel = when (item.kind) {
        WeekLogic.KIND_EVENT -> if (item.cancelled) {
            stringResource(R.string.today_event_cancelled)
        } else {
            stringResource(R.string.plan_kind_event)
        }
        WeekLogic.KIND_ERINNERUNG -> stringResource(R.string.plan_kind_erinnerung)
        WeekLogic.KIND_ABGABE -> stringResource(R.string.plan_kind_abgabe)
        WeekLogic.KIND_KLAUSUR -> stringResource(R.string.plan_kind_klausur)
        else -> if (item.done) stringResource(R.string.plan_kind_done) else stringResource(R.string.plan_kind_todo)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (item.cancelled || item.done) 0.78f else 1f)
            .then(
                if (clickable) {
                    Modifier.clickable {
                        if (isEvent) onOpenEvent(item.id) else onOpenTodo(item.id)
                    }
                } else {
                    Modifier
                },
            ),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = AppSpacing.rowHorizontal, vertical = AppSpacing.rowVertical),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.timeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = kindLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = item.title.trim().ifEmpty { stringResource(R.string.plan_kind_erinnerung) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.cancelled || item.done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val room = item.room
                if (isEvent && !room.isNullOrEmpty()) {
                    Text(
                        text = room,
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

/** „Nächste Frist“ wie `nextDeadlineUI` der Web-App: nächste offene Klausur oder Abgabe. */
@Composable
private fun NextDeadlineCard(
    deadlines: List<DashDeadline>,
    plan: PlanColors?,
    editMode: Boolean,
    onOpenTodo: (String) -> Unit,
) {
    if (deadlines.isEmpty()) {
        HintCard(text = stringResource(R.string.dash_next_empty))
        return
    }
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        deadlines.forEach { deadline ->
            val accent = AppColors.accent(TodayLogic.groupColor(plan, deadline.group), dark)
            val container = AppColors.container(
                argb = TodayLogic.groupColor(plan, deadline.group),
                surface = MaterialTheme.colorScheme.surfaceContainerLow,
                darkTheme = dark,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !editMode) { onOpenTodo(deadline.id) },
                shape = MaterialTheme.shapes.large,
                color = container,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .fillMaxHeight()
                            .background(accent),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = when (deadline.group) {
                                DueGroup.ABGABE -> stringResource(R.string.task_group_abgabe)
                                DueGroup.KLAUSUR -> stringResource(R.string.task_group_klausur)
                                else -> stringResource(R.string.task_group_todo)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = deadline.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (deadline.time != null) {
                                "${deadline.dateLabel} · ${deadline.time}"
                            } else {
                                deadline.dateLabel
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .width(72.dp)
                            .padding(end = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = deadline.big,
                            color = accent,
                            fontSize = if (deadline.days > 1) 26.sp else 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        if (deadline.days > 1) {
                            Text(
                                text = stringResource(R.string.dash_next_days),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** „Countdown“ wie `countdownBlockUI` der Web-App: drei Spalten mit je den nächsten drei Einträgen. */
@Composable
private fun CountdownCard(
    groups: List<DashCountdownGroup>,
    plan: PlanColors?,
    editMode: Boolean,
    onOpenTodo: (String) -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val urgentColor = AppColors.accent(0xFFF43F5EL, dark)
    DashboardPanel {
        Text(
            text = stringResource(R.string.dash_card_countdown),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { group ->
                val base = TodayLogic.groupColor(plan, group.group)
                val accent = AppColors.accent(base, dark)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(accent, CircleShape),
                        )
                        Text(
                            text = when (group.group) {
                                DueGroup.TODO -> stringResource(R.string.dash_card_countdown_todos)
                                DueGroup.ABGABE -> stringResource(R.string.dash_card_countdown_abgaben)
                                DueGroup.KLAUSUR -> stringResource(R.string.dash_card_countdown_klausuren)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (group.items.isEmpty()) {
                        Text(
                            text = stringResource(R.string.dash_card_countdown_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        group.items.forEach { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !editMode) { onOpenTodo(item.id) },
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = countdownLabel(item),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.hasDate && item.days != null && item.days in 0..3) {
                                        urgentColor
                                    } else {
                                        accent
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun countdownLabel(item: DashCountdownItem): String {
    val days = item.days
    if (!item.hasDate || days == null) return stringResource(R.string.dash_card_countdown_follows)
    return when {
        days < 0 -> stringResource(R.string.dash_countdown_past)
        days == 0 -> stringResource(R.string.dash_countdown_today)
        days == 1 -> stringResource(R.string.dash_countdown_tomorrow)
        else -> stringResource(R.string.dash_countdown_days, days)
    }
}

/** „Lerncoach“-Karte wie `lerncoachUI` der Web-App: heute von Ziel, Fortschritt, „Zum Lerncoach“. */
/**
 * Dashboard-Karte „Lerncoach“ wie `lerncoachUI`/`jetztDranUI` der Web-App: heute von Ziel,
 * „Jetzt dran“ mit dringendstem Thema, Klausur-Abstand und offener Lücke, Start in NotebookLM,
 * Abschluss-Prompt, Einfügen, Später und „Abschluss-Zeile aus NotebookLM einfügen“.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DashboardCoachCard(
    data: UserData,
    todayIso: String,
    today: Int,
    goal: Int,
    editMode: Boolean,
    onOpenCoach: () -> Unit,
    onSnoozeTopic: (String, String) -> Unit,
    onApplyLernstand: (String, List<CoachLernstandEntry>) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val now = remember(data, todayIso) { CoachLogic.nowTopic(data, todayIso) }
    var insertOpen by rememberSaveable { mutableStateOf(false) }
    var insertText by rememberSaveable(now?.module, now?.topicId) { mutableStateOf("") }
    var lernstandFor by remember { mutableStateOf<String?>(null) }
    var lernstandText by remember { mutableStateOf("") }
    val safeGoal = goal.coerceAtLeast(1)
    val fraction = (today.toFloat() / safeGoal).coerceIn(0f, 1f)
    val gapColor = AppColors.accent(0xFFF59E0BL, dark)
    DashboardPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tab_lerncoach),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.coach_today_of_goal, today, goal),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (now != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.coach_now_label, now.module),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (now.examDays != null) {
                        Text(
                            text = stringResource(R.string.coach_exam_in_days, now.examDays),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = now.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!now.gapText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, gapColor),
                    ) {
                        Text(
                            text = stringResource(R.string.coach_now_gap, now.gapText.take(60)),
                            fontSize = 12.sp,
                            color = gapColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Button(
                onClick = {
                    copyText(context, CoachLogic.lernPromptText(data, now.module, todayIso), "Lern-Prompt kopiert")
                    openNotebookFor(context, data, now.module, uriHandler)
                },
                enabled = !editMode,
                modifier = Modifier.fillMaxWidth().height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.coach_now_start))
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        copyText(context, CoachLogic.abschlussPromptText(now.module), "Abschluss-Prompt kopiert")
                    },
                    enabled = !editMode,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.coach_now_finish_prompt), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isBlank()) {
                            toast(context, "Zwischenablage leer oder nicht erlaubt – bitte das Textfeld nutzen")
                        } else {
                            lernstandText = pasted
                            lernstandFor = now.module
                        }
                    },
                    enabled = !editMode,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.coach_now_paste), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { onSnoozeTopic(now.module, now.topicId) },
                    enabled = !editMode,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.coach_btn_spaeter), fontSize = 12.sp)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !editMode) { insertOpen = !insertOpen }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (insertOpen) "▾" else "▸",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.coach_now_insert_title),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (insertOpen) {
                OutlinedTextField(
                    value = insertText,
                    onValueChange = { insertText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    placeholder = { Text(stringResource(R.string.coach_lernstand_placeholder)) },
                    shape = MaterialTheme.shapes.medium,
                )
                Button(
                    onClick = {
                        if (insertText.isNotBlank()) {
                            lernstandText = insertText
                            lernstandFor = now.module
                        }
                    },
                    enabled = insertText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.coach_lernstand_preview))
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Button(
            onClick = onOpenCoach,
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.coach_go))
        }
        lernstandFor?.let { moduleName ->
            CoachLernstandDialog(
                moduleName = moduleName,
                data = data,
                initialText = lernstandText,
                onDismiss = { lernstandFor = null },
                onApply = { name, entries -> onApplyLernstand(name, entries) },
            )
        }
    }
}

/** Eigene Karte (`cards`) wie `.linkcard` der Web-App: Titel, Notiz, Link, Farbe, Stift zum Bearbeiten. */
@Composable
private fun CustomLinkCard(
    card: Card,
    editMode: Boolean,
    onEdit: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val fallback = MaterialTheme.colorScheme.primary.toArgb().toLong() and 0xFFFFFFFFL
    val base = WeekLogic.parseColorArgb(card.color) ?: fallback
    val accent = AppColors.accent(base, dark)
    val container = AppColors.container(base, MaterialTheme.colorScheme.surfaceContainerLow, dark, strong = true)
    val border = AppColors.border(base, dark)
    val url = card.url?.trim()?.takeIf { it.isNotEmpty() }
    val editLabel = stringResource(R.string.module_edit)
    val openable = !editMode && url != null
    val openModifier = if (openable) {
        Modifier.clickable { runCatching { uriHandler.openUri(url) } }
    } else {
        Modifier
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(openModifier),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, border),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val note = card.note?.trim()?.takeIf { it.isNotEmpty() }
                    if (note != null) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (url != null) {
                        Text(
                            text = url.replace(Regex("^https?://", RegexOption.IGNORE_CASE), ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(36.dp)
                        .semantics { contentDescription = editLabel },
                ) {
                    AppIconView(AppIcon.EDIT)
                }
            }
        }
    }
}

/** „Klausur-Bereitschaft & Wochenlast“ wie `cockpitUI` der Web-App. */
@Composable
private fun ReadyCard(
    cockpit: DashCockpit,
    focusName: String?,
    editMode: Boolean,
    onWeekPlan: () -> Unit,
    onLernplan: (String) -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val dottedDueSuffix = " · "
    val examSuffix = stringResource(R.string.dash_load_warn_exam)
    DashboardPanel {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dash_card_ready),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = cockpit.avg?.let { "$it %" } ?: "–",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.dash_ready_avg_label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.dash_ready_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (cockpit.ready.isEmpty()) {
            Text(
                text = stringResource(R.string.dash_ready_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            cockpit.ready.take(4).forEachIndexed { index, item ->
                val moduleColor = AppColors.accent(item.colorArgb, dark)
                val statusColor = AppColors.accent(item.statusColorArgb, dark)
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (index == 0) 0.dp else 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(moduleColor, CircleShape),
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, statusColor),
                        ) {
                            Text(
                                text = item.status,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = if (item.days == 0) {
                                stringResource(R.string.dash_ready_today)
                            } else {
                                stringResource(R.string.dash_ready_days, item.days)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((item.score / 100f).coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(statusColor),
                        )
                    }
                    Text(
                        text = stringResource(R.string.dash_ready_score, item.score, item.next),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (cockpit.ready.size > 4) {
                Text(
                    text = stringResource(R.string.dash_ready_more, cockpit.ready.size - 4),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = stringResource(R.string.dash_load_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            cockpit.load.forEach { day ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        val fraction = (day.hours / 8f).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction.coerceAtLeast(0.08f))
                                .background(
                                    color = if (day.warn) {
                                        AppColors.accent(0xFFF43F5EL, dark)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                ),
                        )
                    }
                    Text(
                        text = day.weekdayShort,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        val warn = cockpit.warn
        if (warn.isEmpty()) {
            Text(
                text = stringResource(R.string.dash_load_ok),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val details = warn.joinToString(", ") { day ->
                buildString {
                    append(day.weekdayLong)
                    append(' ')
                    append(String.format(Locale.GERMANY, "%.1f", day.hours))
                    append(" h")
                    if (day.due >= 4) append("$dottedDueSuffix${day.due}")
                    if (day.exams > 0) append(examSuffix)
                }
            }
            Text(
                text = stringResource(
                    if (warn.size == 1) R.string.dash_load_warn_one else R.string.dash_load_warn_many,
                    warn.size,
                    details,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onWeekPlan,
                enabled = !editMode,
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.coach_week_title))
            }
            if (!focusName.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onLernplan(focusName) },
                    enabled = !editMode,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.coach_lernplan_for, focusName))
                }
            }
        }
    }
}

/** „Mensa“ wie `mensaCardUI` der Web-App: Titel, Datum, Tagesnavigation, Gerichte und Hinweise. */
@Composable
private fun MensaCard(
    state: MensaUiState,
    todayIso: String,
    editMode: Boolean,
    onReload: () -> Unit,
) {
    DashboardPanel {
        MensaContent(
            state = state,
            todayIso = todayIso,
            compact = false,
            editMode = editMode,
            onReload = onReload,
        )
    }
}

@Composable
private fun MensaContent(
    state: MensaUiState,
    todayIso: String,
    compact: Boolean,
    editMode: Boolean,
    onReload: () -> Unit,
) {
    val days = state.days
    var selectedIso by rememberSaveable { mutableStateOf("") }
    var noMeat by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val weekFirst = days.firstOrNull()?.info?.iso.orEmpty()
    val weekLast = days.lastOrNull()?.info?.iso.orEmpty()
    val inWeek = todayIso.isNotEmpty() && weekFirst.isNotEmpty() && todayIso >= weekFirst && todayIso <= weekLast
    val defaultTarget = if (inWeek) todayIso else weekFirst
    val targetIso = if (days.any { it.info.iso == selectedIso }) selectedIso else defaultTarget
    val index = days.indexOfFirst { it.info.iso == targetIso }
    val item = days.getOrNull(index)
    val errorText = stringResource(R.string.dash_mensa_error)
    val loadingText = stringResource(R.string.dash_mensa_loading)
    val prevLabel = stringResource(R.string.dash_mensa_prev_day)
    val nextLabel = stringResource(R.string.dash_mensa_next_day)
    val externalLabel = stringResource(R.string.dash_mensa_external)
    val reloadLabel = stringResource(R.string.dash_mensa_reload)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!compact && item != null) {
                Text(
                    text = if (item.info.isToday) {
                        stringResource(R.string.dash_mensa_title)
                    } else {
                        stringResource(R.string.dash_mensa_title_day, item.info.weekdayName)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item != null) {
                Text(
                    text = item.info.dateLabel,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = { if (index > 0) selectedIso = days[index - 1].info.iso },
                enabled = index > 0,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = prevLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_LEFT, size = 18.dp)
            }
            OutlinedButton(
                onClick = { selectedIso = "" },
                modifier = Modifier.height(32.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            ) {
                Text(
                    text = if (inWeek) stringResource(R.string.mensa_today) else MensaLogic.WEEKDAYS.first(),
                    fontSize = 13.sp,
                )
            }
            IconButton(
                onClick = { if (index >= 0 && index < days.lastIndex) selectedIso = days[index + 1].info.iso },
                enabled = index in 0 until days.lastIndex,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = nextLabel },
            ) {
                AppIconView(AppIcon.CHEVRON_RIGHT, size = 18.dp)
            }
            IconButton(
                onClick = { runCatching { uriHandler.openUri("https://werkswelt.de/?id=mohm") } },
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = externalLabel },
            ) {
                Text("↗", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(
                onClick = onReload,
                enabled = !state.isLoading,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = reloadLabel },
            ) {
                AppIconView(AppIcon.REFRESH, size = 18.dp)
            }
        }
    }

    val day = item?.data
    when {
        day == null || !day.loaded -> {
            Text(
                text = if (state.error != null && !state.isLoading) errorText else loadingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        !day.matchesDate -> {
            Text(
                text = stringResource(R.string.dash_mensa_no_data),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        day.dishes.isNotEmpty() -> {
            val shown = if (noMeat) {
                day.dishes.filter { dish ->
                    dish.tags.none { it.trim().lowercase(Locale.ROOT) in MENSA_MEAT_TAGS }
                }.ifEmpty { day.dishes }
            } else {
                day.dishes
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shown.forEachIndexed { i, dish ->
                    if (i > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        )
                    }
                    DashboardMensaDishRow(dish = dish)
                }
            }
            val symbolsText = stringResource(R.string.dash_mensa_symbols) +
                if (day.symbols == true) "" else stringResource(R.string.dash_mensa_symbols_none)
            Text(
                text = symbolsText,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.dash_mensa_student_prices),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (day.symbols == true) {
                OutlinedButton(
                    onClick = { noMeat = !noMeat },
                    modifier = Modifier.height(32.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (noMeat) R.string.dash_mensa_filter_all else R.string.dash_mensa_filter_no_meat,
                        ),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        else -> {
            Text(
                text = day.note?.takeIf { it.isNotBlank() } ?: stringResource(R.string.mensa_no_plan),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val MENSA_MEAT_TAGS = setOf("schwein", "rind", "gefluegel", "fisch", "lamm")

@Composable
private fun DashboardMensaDishRow(dish: MensaDish) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(MensaLogic.dishColorArgb(dish), dark)
    val price = MensaLogic.primaryPrice(dish.price)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(accent, RoundedCornerShape(2.dp)),
        )
        Text(
            text = dish.label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = dish.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (dish.allergens.isNotBlank()) {
                Text(
                    text = stringResource(R.string.mensa_allergens, dish.allergens),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (price.isNotBlank()) {
            Text(
                text = price,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** „Diese Woche“ wie `rueckblickCardUI` der Web-App: Zähler und die letzten vier erledigten Aufgaben. */
@Composable
private fun RueckblickCard(
    review: DashWeekReview,
    editMode: Boolean,
    onOpenTodo: (String) -> Unit,
) {
    DashboardPanel {
        RueckblickBody(
            review = review,
            editMode = editMode,
            onOpenTodo = onOpenTodo,
            showTitle = true,
        )
    }
}

@Composable
private fun RueckblickBody(
    review: DashWeekReview,
    editMode: Boolean,
    onOpenTodo: (String) -> Unit,
    showTitle: Boolean,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    if (showTitle) {
        Text(
            text = stringResource(R.string.dash_rueck_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Text(
        text = stringResource(
            R.string.dash_rueck_summary,
            review.doneCount,
            review.notesCount,
            review.eventsCount,
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (review.done.isEmpty()) {
        Text(
            text = stringResource(R.string.dash_rueck_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        review.done.forEach { done ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !editMode) { onOpenTodo(done.id) }
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(AppColors.accent(done.colorArgb, dark), CircleShape),
                )
                Text(
                    text = done.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** „Links“ wie `linksFlowUI`/`linkItemHTML` der Web-App: alle eigenen Karten als Linkfläche. */
@Composable
private fun LinksCard(
    cards: List<Card>,
    editMode: Boolean,
    onEditCustomCard: (String) -> Unit,
) {
    DashboardPanel {
        LinksBody(cards = cards, editMode = editMode, onEditCustomCard = onEditCustomCard)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinksBody(
    cards: List<Card>,
    editMode: Boolean,
    onEditCustomCard: (String) -> Unit,
) {
    if (cards.isEmpty()) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2,
    ) {
        cards.forEach { card ->
            LinkTile(
                card = card,
                editMode = editMode,
                onEdit = { onEditCustomCard(card.id) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun LinkTile(
    card: Card,
    editMode: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val fallback = MaterialTheme.colorScheme.primary.toArgb().toLong() and 0xFFFFFFFFL
    val base = WeekLogic.parseColorArgb(card.color) ?: fallback
    val accent = AppColors.accent(base, dark)
    val url = card.url?.trim()?.takeIf { it.isNotEmpty() }
    val editLabel = stringResource(R.string.module_edit)
    val openModifier = if (!editMode && url != null) {
        Modifier.clickable { runCatching { uriHandler.openUri(url) } }
    } else {
        Modifier
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(2.dp, accent),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(openModifier),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val note = card.note?.trim()?.takeIf { it.isNotEmpty() }
                if (note != null) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (url != null) {
                    Text(
                        text = "↗ " + url.replace(Regex("^https?://", RegexOption.IGNORE_CASE), ""),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(32.dp)
                        .semantics { contentDescription = editLabel },
                ) {
                    AppIconView(AppIcon.EDIT, size = 18.dp)
                }
            }
        }
    }
}

/** „Mehr“ wie `moreHTML` der Web-App: Klappen für Mensa, Diese Woche und Links. */
@Composable
private fun MoreCard(
    state: MensaUiState,
    todayIso: String,
    review: DashWeekReview,
    cards: List<Card>,
    editMode: Boolean,
    onOpenTodo: (String) -> Unit,
    onEditCustomCard: (String) -> Unit,
    onReload: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.dash_more_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MoreFold(title = stringResource(R.string.mensa_title)) {
            MensaContent(
                state = state,
                todayIso = todayIso,
                compact = true,
                editMode = editMode,
                onReload = onReload,
            )
        }
        MoreFold(title = stringResource(R.string.dash_rueck_title)) {
            RueckblickBody(
                review = review,
                editMode = editMode,
                onOpenTodo = onOpenTodo,
                showTitle = false,
            )
        }
        if (cards.isNotEmpty()) {
            MoreFold(title = stringResource(R.string.module_links_title) + " " + cards.size) {
                LinksBody(cards = cards, editMode = editMode, onEditCustomCard = onEditCustomCard)
            }
        }
    }
}

@Composable
private fun MoreFold(title: String, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { open = !open },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                AppIconView(
                    icon = if (open) AppIcon.CHEVRON_DOWN else AppIcon.CHEVRON_RIGHT,
                    size = 18.dp,
                )
            }
        }
        if (open) {
            DashboardPanel {
                content()
            }
        }
    }
}

@Composable
private fun NextEventCard(event: TodayEvent, onClick: () -> Unit, enabled: Boolean = true) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(event.colorArgb, dark)
    val container = AppColors.container(
        argb = event.colorArgb,
        surface = MaterialTheme.colorScheme.surfaceContainerLow,
        darkTheme = dark,
        strong = true,
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, AppColors.border(event.colorArgb, dark)),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(accent, CircleShape),
                )
                Text(
                    text = stringResource(
                        if (event.isNow) R.string.today_now else R.string.today_next_event,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (event.cancelled) {
                    Text(
                        text = stringResource(R.string.today_event_cancelled),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textDecoration = if (event.cancelled) TextDecoration.LineThrough else null,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = event.timeLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val room = event.room
                if (room != null) {
                    Text(
                        text = stringResource(R.string.today_room, room),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayEventRow(event: TodayEvent, onClick: () -> Unit, enabled: Boolean = true) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(event.colorArgb, dark)
    val container = if (event.isNext) {
        AppColors.container(
            argb = event.colorArgb,
            surface = MaterialTheme.colorScheme.surfaceContainerLow,
            darkTheme = dark,
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (event.isNext) {
        BorderStroke(1.dp, AppColors.border(event.colorArgb, dark))
    } else {
        null
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (event.isPast && !event.cancelled) 0.78f else 1f),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = border,
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = AppSpacing.rowHorizontal, vertical = AppSpacing.rowVertical),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = event.timeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (event.isNext) {
                        Text(
                            text = stringResource(
                                if (event.isNow) R.string.today_now else R.string.today_next_event,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (event.cancelled) {
                        Text(
                            text = stringResource(R.string.today_event_cancelled),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (event.cancelled) TextDecoration.LineThrough else null,
                )
                val room = event.room
                if (room != null) {
                    Text(
                        text = stringResource(R.string.today_room, room),
                        style = MaterialTheme.typography.bodyMedium,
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
private fun TaskGroupSection(
    section: DueTaskSection,
    editMode: Boolean,
    onToggleTodo: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val base = AppColors.accent(section.colorArgb, dark)
    val label = when (section.group) {
        DueGroup.TODO -> stringResource(R.string.task_group_todo)
        DueGroup.ABGABE -> stringResource(R.string.task_group_abgabe)
        DueGroup.KLAUSUR -> stringResource(R.string.task_group_klausur)
    }

    Column(
        modifier = Modifier.padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(base, CircleShape),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = section.tasks.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        section.tasks.forEach { task ->
            TaskRow(
                task = task,
                editMode = editMode,
                onToggleTodo = onToggleTodo,
                onOpenTodo = onOpenTodo,
            )
        }
    }
}

@Composable
private fun TaskRow(
    task: DueTask,
    editMode: Boolean,
    onToggleTodo: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val checkRight = de.bananiboii.studienplaner.ui.theme.LocalCheckRight.current
    AppCard {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = AppSpacing.rowHorizontal, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!checkRight) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = { if (!editMode) onToggleTodo(task.id) },
                    enabled = !editMode,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = !editMode) { onOpenTodo(task.id) }
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.done) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val time = task.time
                    Text(
                        text = if (time != null) {
                            stringResource(R.string.today_due_with_time, task.dueLabel, time)
                        } else {
                            task.dueLabel
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    val module = task.module
                    if (module != null) {
                        val moduleColor = AppColors.accent(task.moduleColorArgb ?: 0xFF64748BL, dark)
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(moduleColor, CircleShape),
                        )
                        Text(
                            text = module,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (checkRight) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = { if (!editMode) onToggleTodo(task.id) },
                    enabled = !editMode,
                )
            }
        }
    }
}
