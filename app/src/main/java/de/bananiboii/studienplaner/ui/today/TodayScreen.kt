package de.bananiboii.studienplaner.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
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
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.coach.CoachLogic
import de.bananiboii.studienplaner.ui.components.AddIconButton
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.week.WeekLogic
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
    dashCards: List<DashCardSpec> = TodayLogic.DASH_SECTIONS.map { TodayLogic.newDashCard(it) },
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
    val todayIso = remember(nowMillis, timeZone) { WeekLogic.isoDate(nowMillis, timeZone) }
    val deadlines = remember(data, todayIso) { TodayLogic.nextDeadlines(data, todayIso) }
    val countdown = remember(data, todayIso) { TodayLogic.countdownGroups(data, todayIso) }
    val coachStats = remember(data, todayIso) { CoachLogic.stats(data, todayIso) }
    val chatLabel = stringResource(R.string.chat_open)
    val mensaLabel = stringResource(R.string.mensa_open)
    val scrollState = rememberScrollState()
    var handledTap by rememberSaveable { mutableStateOf(activeTapCount) }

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

    val visibleCards = remember(dashCards, overview.nextEvent, data.modules, layoutEdit) {
        if (layoutEdit) {
            dashCards
        } else {
            dashCards.filter { card ->
                when (card.id) {
                    TodayLogic.SECTION_NOW -> overview.nextEvent != null
                    TodayLogic.SECTION_COACH -> data.modules.isNotEmpty()
                    else -> true
                }
            }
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
                                    editMode = layoutEdit,
                                    onOpenEvent = onOpenEvent,
                                    onOpenTodo = onOpenTodo,
                                    onToggleTodo = onToggleTodo,
                                    onOpenCoach = onOpenCoach,
                                    onEditCustomCard = onEditCustomCard,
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
    editMode: Boolean,
    onOpenEvent: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onToggleTodo: (String) -> Unit,
    onOpenCoach: () -> Unit,
    onEditCustomCard: (String) -> Unit,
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
            overview = overview,
            editMode = editMode,
            onOpenEvent = onOpenEvent,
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

        TodayLogic.SECTION_COACH -> CoachCard(
            today = coachToday,
            goal = coachGoal,
            onOpenCoach = onOpenCoach,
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

/** „Heute im Stundenplan“ wie die Stundenplan-Karte im Web-Raster. */
@Composable
private fun PlanCard(
    overview: TodayOverview,
    editMode: Boolean,
    onOpenEvent: (String) -> Unit,
) {
    DashboardPanel {
        Text(
            text = stringResource(R.string.dash_plan_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (overview.events.isEmpty()) {
            Text(
                text = stringResource(R.string.dash_plan_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
@Composable
private fun CoachCard(today: Int, goal: Int, onOpenCoach: () -> Unit) {
    val safeGoal = goal.coerceAtLeast(1)
    val fraction = (today.toFloat() / safeGoal).coerceIn(0f, 1f)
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
    AppCard {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = AppSpacing.rowHorizontal, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(
                checked = task.done,
                onCheckedChange = { if (!editMode) onToggleTodo(task.id) },
                enabled = !editMode,
            )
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
        }
    }
}
