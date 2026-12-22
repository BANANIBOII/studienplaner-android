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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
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
    onOpenCalendar: () -> Unit,
    onOpenCoach: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val timeZone = remember { TimeZone.getDefault() }
    val overview = remember(data, nowMillis, timeZone) {
        TodayLogic.overview(data, nowMillis, timeZone)
    }
    val calendarLabel = stringResource(R.string.calendar_open)
    val coachLabel = stringResource(R.string.coach_open)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.today_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = overview.dateLabel,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            IconButton(
                onClick = onOpenCoach,
                modifier = Modifier.semantics { contentDescription = coachLabel },
            ) {
                AppIconView(AppIcon.COACH)
            }
            IconButton(
                onClick = onOpenCalendar,
                modifier = Modifier.semantics { contentDescription = calendarLabel },
            ) {
                AppIconView(AppIcon.CALENDAR)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val nextEvent = overview.nextEvent
            if (nextEvent != null) {
                NextEventCard(event = nextEvent, onClick = { onOpenEvent(nextEvent.id) })
            }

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
            OutlinedButton(
                onClick = onNewTodo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.todo_add))
            }
        }
    }
}

@Composable
private fun NextEventCard(event: TodayEvent, onClick: () -> Unit) {
    val base = Color(event.colorArgb)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val container = base.copy(alpha = if (isDark) 0.32f else 0.20f)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, base.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayEventRow(event: TodayEvent, onClick: () -> Unit) {
    val base = Color(event.colorArgb)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val container = if (event.isNext) {
        base.copy(alpha = if (isDark) 0.26f else 0.16f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (event.isNext) BorderStroke(1.dp, base.copy(alpha = 0.6f)) else null

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (event.isPast && !event.cancelled) 0.72f else 1f),
        shape = MaterialTheme.shapes.medium,
        color = container,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = border,
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(base),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
    val base = Color(section.colorArgb)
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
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
                        val moduleColor = Color(task.moduleColorArgb ?: 0xFF64748BL)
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
                        )
                    }
                }
            }
        }
    }
}
