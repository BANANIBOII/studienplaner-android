package de.bananiboii.studienplaner.ui.modules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.coach.CoachBadge
import de.bananiboii.studienplaner.ui.coach.CoachLogic
import de.bananiboii.studienplaner.ui.components.AddIconButton
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.HintCard
import de.bananiboii.studienplaner.ui.components.RefreshIconButton
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.StaleDataBanner
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.components.TopLevelHeader
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.TimeZone

@Composable
fun ModulesScreen(
    data: UserData,
    isRefreshing: Boolean,
    staleMessage: String?,
    onRefresh: () -> Unit,
    onOpenModule: (String) -> Unit,
    onAddModule: () -> Unit,
    onSaveGradeGoal: (Double, Int, Double) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var kindFilter by rememberSaveable { mutableStateOf("") }
    var statusFilterName by rememberSaveable { mutableStateOf(ModuleStatusFilter.ALL.name) }
    var goalDialogOpen by remember { mutableStateOf(false) }

    val allModules = data.modules
    val events = data.events
    val settings = data.settings
    val todayIso = remember(data) { WeekLogic.isoDate(System.currentTimeMillis(), TimeZone.getDefault()) }
    val coachBadges = remember(data, todayIso) { CoachLogic.coachBadges(data, todayIso) }
    val statusFilter = runCatching { ModuleStatusFilter.valueOf(statusFilterName) }
        .getOrDefault(ModuleStatusFilter.ALL)
    val archivedCount = remember(allModules) { ModuleLogic.archivedCount(allModules) }
    val overview = remember(allModules) { ModuleLogic.overview(allModules) }
    val kinds = remember(allModules, events, settings) { ModuleLogic.filterKinds(allModules, events, settings) }
    val result = remember(allModules, events, settings, query, kindFilter, statusFilter, showArchived) {
        ModuleLogic.browse(
            modules = allModules,
            events = events,
            settings = settings,
            query = query,
            kindFilter = kindFilter.takeIf { it.isNotEmpty() },
            statusFilter = statusFilter,
            showArchived = showArchived,
        )
    }
    val goal = ModuleLogic.gradeGoal(data)
    val goalOverview = remember(allModules, goal) { ModuleLogic.goalOverview(allModules, goal) }
    val goalHints = remember(allModules, goalOverview) {
        allModules.mapValues { (_, module) -> ModuleLogic.goalHint(module, goalOverview) }
    }
    val activeItems = result.modules.filter { !it.archived }
    val archivedItems = result.modules.filter { it.archived }
    val filtersActive = query.isNotBlank() || kindFilter.isNotEmpty() || statusFilter != ModuleStatusFilter.ALL
    val activeFilterParts = ArrayList<String>()
    if (query.isNotBlank()) {
        activeFilterParts.add(stringResource(R.string.modules_filter_active_search, query.trim()))
    }
    if (kindFilter.isNotEmpty()) {
        activeFilterParts.add(
            stringResource(R.string.modules_filter_active_kind, ModuleLogic.kindLabel(kindFilter, settings)),
        )
    }
    if (statusFilter != ModuleStatusFilter.ALL) {
        val statusLabel = stringResource(
            if (statusFilter == ModuleStatusFilter.OPEN) {
                R.string.modules_filter_status_open
            } else {
                R.string.modules_filter_status_graded
            },
        )
        activeFilterParts.add(stringResource(R.string.modules_filter_active_status, statusLabel))
    }
    val resetFilters: () -> Unit = {
        query = ""
        kindFilter = ""
        statusFilterName = ModuleStatusFilter.ALL.name
    }

    val headerActions: @Composable RowScope.() -> Unit = {
        AddIconButton(
            onAdd = onAddModule,
            description = stringResource(R.string.module_add),
        )
        RefreshIconButton(isRefreshing = isRefreshing, onRefresh = onRefresh)
    }
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            SubScreenHeader(
                title = stringResource(R.string.modules_page_title),
                onBack = onBack,
                actions = headerActions,
            )
        } else {
            TopLevelHeader(
                kicker = stringResource(R.string.modules_title),
                title = stringResource(R.string.modules_subtitle),
                actions = headerActions,
            )
        }

        StaleDataBanner(
            staleMessage = staleMessage,
            isRefreshing = isRefreshing,
            onRetry = onRefresh,
        )

        Column(
            modifier = Modifier
            .weight(1f)
            .widthIn(max = AppSpacing.wideContent)
            .fillMaxWidth()
            .align(Alignment.CenterHorizontally)
            .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            if (allModules.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.modules_search_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )

                FilterChipRow(label = stringResource(R.string.modules_filter_kind)) {
                    FilterChip(
                        selected = kindFilter.isEmpty(),
                        onClick = { kindFilter = "" },
                        label = { Text(stringResource(R.string.modules_filter_all)) },
                        shape = MaterialTheme.shapes.small,
                    )
                    kinds.forEach { kind ->
                        FilterChip(
                            selected = kindFilter == kind.id,
                            onClick = { kindFilter = if (kindFilter == kind.id) "" else kind.id },
                            label = { Text(kind.label) },
                            shape = MaterialTheme.shapes.small,
                        )
                    }
                }

                FilterChipRow(label = stringResource(R.string.modules_filter_status)) {
                    FilterChip(
                        selected = statusFilter == ModuleStatusFilter.ALL,
                        onClick = { statusFilterName = ModuleStatusFilter.ALL.name },
                        label = { Text(stringResource(R.string.modules_filter_all)) },
                        shape = MaterialTheme.shapes.small,
                    )
                    FilterChip(
                        selected = statusFilter == ModuleStatusFilter.OPEN,
                        onClick = {
                            statusFilterName = if (statusFilter == ModuleStatusFilter.OPEN) {
                                ModuleStatusFilter.ALL.name
                            } else {
                                ModuleStatusFilter.OPEN.name
                            }
                        },
                        label = { Text(stringResource(R.string.modules_filter_status_open)) },
                        shape = MaterialTheme.shapes.small,
                    )
                    FilterChip(
                        selected = statusFilter == ModuleStatusFilter.GRADED,
                        onClick = {
                            statusFilterName = if (statusFilter == ModuleStatusFilter.GRADED) {
                                ModuleStatusFilter.ALL.name
                            } else {
                                ModuleStatusFilter.GRADED.name
                            }
                        },
                        label = { Text(stringResource(R.string.modules_filter_status_graded)) },
                        shape = MaterialTheme.shapes.small,
                    )
                }

                if (archivedCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = showArchived,
                            onClick = { showArchived = !showArchived },
                            label = { Text(stringResource(R.string.modules_show_archived)) },
                            shape = MaterialTheme.shapes.small,
                        )
                        Text(
                            text = stringResource(R.string.modules_archived_count, archivedCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (filtersActive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.modules_filter_active,
                                activeFilterParts.joinToString(" · "),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = resetFilters,
                            modifier = Modifier.height(AppSpacing.buttonHeight),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Text(stringResource(R.string.modules_filter_reset))
                        }
                    }
                }
            }

            if (overview != null) {
                GradeOverviewCard(overview = overview)
            }

            if (allModules.isNotEmpty()) {
                GradeGoalCard(
                    overview = goalOverview,
                    onEdit = { goalDialogOpen = true },
                )
            }

            if (allModules.isEmpty()) {
                HintCard(text = stringResource(R.string.modules_empty))
            } else if (result.searching) {
                SectionTitle(
                    text = stringResource(R.string.modules_search_modules_title),
                    count = result.modules.size,
                )
                if (result.modules.isEmpty() && result.notes.isEmpty()) {
                    HintCard(text = stringResource(R.string.modules_search_empty))
                }
                result.modules.forEach { item ->
                    ModuleRow(
                        item = item,
                        goalHint = goalHints[item.name],
                        badge = coachBadges[item.name],
                        onClick = { onOpenModule(item.name) },
                    )
                }
                if (result.notes.isNotEmpty()) {
                    SectionTitle(
                        text = stringResource(R.string.modules_search_notes_title),
                        count = result.notes.size,
                    )
                    result.notes.forEach { note ->
                        NoteHitCard(note = note, onClick = { onOpenModule(note.moduleName) })
                    }
                }
            } else {
                if (activeItems.isEmpty() && archivedItems.isEmpty()) {
                    HintCard(
                        text = stringResource(
                            if (filtersActive) R.string.modules_filter_empty else R.string.modules_empty_active,
                        ),
                    )
                }
                activeItems.forEach { item ->
                    ModuleRow(
                        item = item,
                        goalHint = goalHints[item.name],
                        badge = coachBadges[item.name],
                        onClick = { onOpenModule(item.name) },
                    )
                }
                if (archivedItems.isNotEmpty()) {
                    SectionTitle(text = stringResource(R.string.modules_archived_section))
                    archivedItems.forEach { item ->
                        ModuleRow(
                            item = item,
                            goalHint = goalHints[item.name],
                            badge = coachBadges[item.name],
                            onClick = { onOpenModule(item.name) },
                        )
                    }
                }
            }
        }
    }

    if (goalDialogOpen) {
        GradeGoalDialog(
            initial = goal,
            onDismiss = { goalDialogOpen = false },
            onSave = { avg, ects, scenario ->
                onSaveGradeGoal(avg, ects, scenario)
                goalDialogOpen = false
            },
        )
    }
}

@Composable
private fun FilterChipRow(
    label: String,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
private fun NoteHitCard(note: ModuleSearchNote, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Column(
            modifier = Modifier.padding(
                horizontal = AppSpacing.rowHorizontal,
                vertical = AppSpacing.rowVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = buildString {
                    note.dateLabel?.let {
                        append(it)
                        append(" · ")
                    }
                    append(note.moduleName)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            note.done?.let { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            note.todo?.let { text ->
                Text(
                    text = stringResource(R.string.modules_search_note_todo, text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GradeOverviewCard(overview: ModuleOverview) {
    AppCard {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.modules_overview_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.modules_overview_average, overview.averageLabel),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.modules_overview_ects, overview.achievedEctsLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ModuleRow(
    item: ModuleListItem,
    goalHint: ModuleGoalHint?,
    badge: CoachBadge?,
    onClick: () -> Unit,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(item.colorArgb, dark)
    AppCard(onClick = onClick) {
        Row(
            modifier = Modifier.padding(
                horizontal = AppSpacing.rowHorizontal,
                vertical = AppSpacing.rowVertical,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(accent, CircleShape),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.archived) {
                        ArchivedBadge()
                    }
                }
                Text(
                    text = stringResource(
                        R.string.module_meta,
                        item.gradeLabel ?: "–",
                        item.ectsLabel ?: "–",
                        item.topicCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (goalHint != null) {
                    Text(
                        text = goalRowText(goalHint),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (goalHint.status == ModuleGoalStatus.OPEN_UNREACHABLE) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                if (badge != null) {
                    CoachBadgeRow(badge = badge, dark = dark)
                }
            }
        }
    }
}

/** Coach-Badge der Modulkarte wie `coachBadgeUI` der Web-App: Status, Bereitschaft und Sicherheitsbalken. */
@Composable
private fun CoachBadgeRow(badge: CoachBadge, dark: Boolean) {
    val statusColor = AppColors.accent(badge.readiness.statusColorArgb, dark)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, statusColor),
            ) {
                Text(
                    text = badge.readiness.status,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            Text(
                text = stringResource(R.string.dash_ready_score, badge.readiness.score, badge.readiness.next),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (badge.topics > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            ) {
                if (badge.secure > 0) {
                    Box(
                        modifier = Modifier
                            .weight(badge.secure.toFloat())
                            .fillMaxHeight()
                            .background(AppColors.accent(0xFF22C55E, dark)),
                    )
                }
                if (badge.wobbly > 0) {
                    Box(
                        modifier = Modifier
                            .weight(badge.wobbly.toFloat())
                            .fillMaxHeight()
                            .background(AppColors.accent(0xFFF59E0B, dark)),
                    )
                }
                if (badge.practice > 0) {
                    Box(
                        modifier = Modifier
                            .weight(badge.practice.toFloat())
                            .fillMaxHeight()
                            .background(AppColors.accent(0xFFF43F5E, dark)),
                    )
                }
                if (badge.none > 0) {
                    Box(
                        modifier = Modifier
                            .weight(badge.none.toFloat())
                            .fillMaxHeight()
                            .background(AppColors.accent(0xFF64748B, dark)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun ArchivedBadge() {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = stringResource(R.string.modules_archived_badge),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
