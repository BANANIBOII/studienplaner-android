package de.bananiboii.studienplaner.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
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
    sectionOrder: List<String> = TodayLogic.DASH_SECTIONS,
    activeTapCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val overview = remember(data, nowMillis, timeZone) {
        TodayLogic.overview(data, nowMillis, timeZone)
    }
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
            val nextEvent = overview.nextEvent
            sectionOrder.forEach { sectionId ->
                when (sectionId) {
                    TodayLogic.SECTION_NOW -> {
                        if (nextEvent != null) {
                            NextEventCard(event = nextEvent, onClick = { onOpenEvent(nextEvent.id) })
                        }
                    }
                    TodayLogic.SECTION_EVENTS -> {
                        SectionTitle(
                            text = stringResource(R.string.today_events_title),
                            count = overview.events.size,
                        )
                        if (overview.events.isEmpty()) {
                            HintCard(text = stringResource(R.string.today_no_events))
                        } else {
                            overview.events.forEach { event ->
                                TodayEventRow(event = event, onClick = { onOpenEvent(event.id) })
                            }
                        }
                    }
                    TodayLogic.SECTION_TASKS -> {
                        SectionTitle(text = stringResource(R.string.today_tasks_title))
                        if (!overview.hasTasks) {
                            HintCard(text = stringResource(R.string.today_no_tasks))
                        } else {
                            overview.taskSections.filter { it.tasks.isNotEmpty() }.forEach { section ->
                                TaskGroupSection(
                                    section = section,
                                    onToggleTodo = onToggleTodo,
                                    onOpenTodo = onOpenTodo,
                                )
                            }
                        }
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

@Composable
private fun NextEventCard(event: TodayEvent, onClick: () -> Unit) {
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
private fun TodayEventRow(event: TodayEvent, onClick: () -> Unit) {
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
            TaskRow(task = task, onToggleTodo = onToggleTodo, onOpenTodo = onOpenTodo)
        }
    }
}

@Composable
private fun TaskRow(
    task: DueTask,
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
                onCheckedChange = { onToggleTodo(task.id) },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenTodo(task.id) }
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
