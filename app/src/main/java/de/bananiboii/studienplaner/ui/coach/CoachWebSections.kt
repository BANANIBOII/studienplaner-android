package de.bananiboii.studienplaner.ui.coach

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.components.AppSpacing

data class CoachActions(
    val onOpenModule: (String) -> Unit = {},
    val onSetConfidence: (String, String, CoachConfidence) -> Unit = { _, _, _ -> },
    val onSnoozeTopic: (String, String) -> Unit = { _, _ -> },
    val onSnoozeBlock: (String) -> Unit = {},
    val onLearnBlock: (String, CoachConfidence) -> Unit = { _, _ -> },
    val onCompleteGap: (String, String) -> Unit = { _, _ -> },
    val onPlanLernblocks: (String, String, Int) -> Unit = { _, _, _ -> },
    val onPlanGap: (Int, Int, String?) -> Unit = { _, _, _ -> },
)

fun toast(context: Context, text: String) {
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

fun copyText(context: Context, text: String, okText: String = "Kopiert") {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (manager != null && text.isNotEmpty()) {
        manager.setPrimaryClip(ClipData.newPlainText("Studienplaner", text))
        toast(context, okText)
    } else {
        toast(context, "Kopieren hat nicht geklappt")
    }
}

fun safeNotebookUrl(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    return if (value.startsWith("https://", ignoreCase = true) || value.startsWith("http://", ignoreCase = true)) {
        value
    } else {
        null
    }
}

/** Öffnet die NotebookLM-Seite eines Moduls; ohne Link passiert nichts. */
fun openNotebookFor(context: Context, data: UserData, moduleName: String, uriHandler: androidx.compose.ui.platform.UriHandler) {
    val url = safeNotebookUrl(data.modules[moduleName]?.notebookUrl)
    if (url == null) {
        toast(context, "Kein Notebook-Link hinterlegt")
        return
    }
    runCatching { uriHandler.openUri(url) }.onFailure { toast(context, "Link konnte nicht geöffnet werden") }
}

/**
 * Web-Lernbalken `coachBarsUI`: Kopf „heute von ziel heute“, „W in 7 Tagen · N Tage Serie“,
 * Fortschritt, Neustart-Hinweis und 14 Tagesbalken mit Track und Anfangsbuchstaben.
 */
@Composable
fun CoachBarsCard(stats: CoachStats, modifier: Modifier = Modifier) {
    val weekdays = stringArrayResource(R.array.coach_weekdays_short)
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(0xFF60A5FA, dark)
    val goalFraction = (stats.todayTotal.toFloat() / stats.goal).coerceIn(0f, 1f)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.coach_history_today, stats.todayTotal, stats.goal),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (stats.streak > 0) {
                    stringResource(
                        R.string.coach_history_week_streak,
                        stats.weekTotal,
                        stringResource(
                            if (stats.streak == 1) R.string.coach_serie_day_one else R.string.coach_serie_days,
                            stats.streak,
                        ),
                    )
                } else {
                    stringResource(R.string.coach_history_week, stats.weekTotal)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { goalFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = accent,
        )
        if (stats.streak == 0 && stats.todayTotal == 0) {
            Text(
                text = stringResource(R.string.coach_history_restart),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            stats.history.forEach { day ->
                val weekdayFull = weekdays.getOrElse(day.weekdayIndex) { "" }
                val weekday = weekdayFull.take(1)
                val date = CoachLogic.formatShortDate(day.isoDate) ?: day.isoDate
                val units = pluralStringResource(R.plurals.coach_units, day.total, day.total)
                val breakdown = if (day.learned > 0) {
                    stringResource(
                        R.string.coach_history_bar_breakdown,
                        day.checked,
                        day.reviewed,
                        day.learned,
                    )
                } else {
                    stringResource(R.string.coach_history_bar_breakdown_short, day.checked, day.reviewed)
                }
                val description = stringResource(R.string.coach_history_bar_description, weekdayFull, date, units) +
                    " " + breakdown
                val reachedGoal = day.total >= stats.goal
                val barHeight = if (day.total <= 0) {
                    0.dp
                } else {
                    maxOf(3.dp, (64f * day.total / stats.maxTotal.coerceAtLeast(1)).dp)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics { contentDescription = description },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .height(64.dp)
                            .fillMaxWidth(0.62f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (day.total > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .background(if (reachedGoal) accent else accent.copy(alpha = 0.45f)),
                            )
                        }
                    }
                    Text(
                        text = weekday,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Große Coach-Karte wie `coachCardUI` der Web-App: heuteFrage, Lerncoach-Kopf mit
 * Klausur-Bereitschaft, Lernbalken, Fokus/Lücke, „Heute geplant“, „Heute üben“ und Details.
 * Mit `only` für die Modul-Detailansicht.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachCard(
    data: UserData,
    todayIso: String,
    only: String?,
    actions: CoachActions,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val stats = remember(data, todayIso, only) {
        if (only == null) CoachLogic.stats(data, todayIso) else CoachLogic.statsForModule(data, only, todayIso)
    }
    val ready = remember(data, todayIso) { CoachLogic.readiness(data, todayIso) }
    val readyForModule = remember(ready, only) { ready.filter { only == null || it.name == only } }
    val avg = if (readyForModule.isEmpty()) 0 else Math.round(readyForModule.sumOf { it.score }.toDouble() / readyForModule.size).toInt()
    val focus = remember(data, todayIso, only) { CoachLogic.focus(data, todayIso, only) }
    val freeGaps = remember(data, todayIso) {
        CoachLogic.freeGaps(data, todayIso, CoachLogic.minutesOfDay(System.currentTimeMillis()))
    }
    val gap = freeGaps.firstOrNull()
    val blocks = remember(data, todayIso, only) { CoachLogic.todayBlocks(data, todayIso, only) }
    val groups = remember(data, todayIso, only) { CoachLogic.practiceGroups(data, todayIso, only) }
    val question = remember(data, todayIso, only) { CoachLogic.todayQuestion(data, todayIso, only) }
    val unclearGaps = remember(data, only) { CoachLogic.unclearGaps(data, only) }
    val detailKey = "coach-detail-${only ?: "all"}"
    var detailsOpen by rememberSaveable(detailKey) { mutableStateOf(false) }
    var lernplanFor by rememberSaveable { mutableStateOf<String?>(null) }
    var lernBlock by remember { mutableStateOf<CoachBlock?>(null) }

    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val accent = AppColors.accent(0xFF60A5FA, dark)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // „Was mache ich heute?“
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.coach_ask_today),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (question) {
                // Wie `.heute-frage` im Web: Titel und Zusatz laufen im selben Textfluss und
                // brechen bei Platzmangel in die nächste Zeile um, statt gequetscht zu werden.
                is CoachTodayQuestion.Block -> FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    itemVerticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = question.block.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "· ${question.block.module} · ${CoachLogic.formatMinutes(question.block.startMin)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                is CoachTodayQuestion.Topic -> FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                    itemVerticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = question.item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "· ${question.item.module}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                CoachTodayQuestion.None -> Text(
                    text = stringResource(R.string.coach_nothing_urgent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Kopf „Lerncoach“ + Bereitschaft
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.coach_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            val ownReady = only?.let { readyForModule.firstOrNull() }
            if (only != null && ownReady != null) {
                val pillColor = AppColors.accent(ownReady.statusColorArgb, dark)
                Text(
                    text = ownReady.status,
                    style = MaterialTheme.typography.labelMedium,
                    color = pillColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillColor.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            } else if (only == null && readyForModule.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.coach_readiness_avg, avg),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        CoachBarsCard(stats = stats)

        // Fokus + freie Lücke (ch-today)
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.rowHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = focus?.name ?: stringResource(R.string.coach_no_exam_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (focus != null) {
                            val parts = ArrayList<String>()
                            parts.add(pluralStringResource(R.plurals.coach_exam_in, focus.days, focus.days))
                            parts.add(pluralStringResource(R.plurals.coach_open_topics, focus.openTopics, focus.openTopics))
                            parts.add(
                                pluralStringResource(
                                    R.plurals.coach_blocks_per_day,
                                    focus.blocksPerDay,
                                    focus.blocksPerDay,
                                ),
                            )
                            Text(
                                text = parts.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    if (only != null) R.string.coach_no_exam_module else R.string.coach_no_exam_all,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (focus != null) {
                        SmallGhostButton(
                            text = stringResource(R.string.coach_lernplan),
                            onClick = {
                                val message = CoachLogic.lernplanMessage(data, focus.name)
                                if (message != null) toast(context, message) else lernplanFor = focus.name
                            },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (gap != null) {
                                stringResource(R.string.coach_gap_free, gap.fromLabel, gap.toLabel)
                            } else {
                                stringResource(R.string.coach_no_gap_today_short)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                if (gap != null) R.string.coach_gap_sub else R.string.coach_no_gap_sub,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (gap != null) {
                        SmallGhostButton(
                            text = stringResource(R.string.coach_btn_einplanen),
                            onClick = { actions.onPlanGap(gap.fromMin, gap.toMin, focus?.name ?: only.orEmpty()) },
                        )
                    }
                }
            }
        }

        // Heute geplant
        if (blocks.isNotEmpty()) {
            SectionHeading(stringResource(R.string.coach_sec_today_planned))
            blocks.forEach { block ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = block.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = buildString {
                                append(block.module)
                                append(" · ")
                                append(block.timeLabel)
                                if (block.learned) append(" · ").append(stringResource(R.string.coach_learned_suffix))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!block.topicId.isNullOrEmpty() && !block.learned) {
                        SmallButton(
                            text = stringResource(R.string.coach_btn_gelernt),
                            onClick = { lernBlock = block },
                            modifier = Modifier.height(36.dp),
                        )
                    }
                }
            }
        }

        // Heute üben / Was zuerst üben
        SectionHeading(stringResource(if (only == null) R.string.coach_sec_practice_all else R.string.coach_sec_practice_module))
        if (groups.isEmpty()) {
            Text(
                text = stringResource(R.string.coach_practice_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            groups.forEachIndexed { index, group ->
                PracticeGroupBlock(
                    group = group,
                    defaultOpen = index == 0,
                    actions = actions,
                )
            }
        }

        // Details (aufklappbar)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { detailsOpen = !detailsOpen }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (detailsOpen) "▾" else "▸",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.coach_details),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (unclearGaps.isNotEmpty()) {
                Text(
                    text = unclearGaps.size.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        if (detailsOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (focus != null) {
                    SectionHeading(stringResource(R.string.coach_sec_focus_today))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = focus.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val examLabel = remember(focus.examIso) { CoachLogic.formatDisplayDate(focus.examIso) }
                            Text(
                                text = stringResource(R.string.coach_focus_exam_on, examLabel) + " · " +
                                    pluralStringResource(R.plurals.coach_open_topics, focus.openTopics, focus.openTopics),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SmallGhostButton(
                            text = stringResource(R.string.coach_lern_prompt),
                            onClick = {
                                copyText(
                                    context,
                                    CoachLogic.lernPromptText(data, focus.name, todayIso),
                                    "Stand kopiert – in NotebookLM einfügen",
                                )
                                openNotebookFor(context, data, focus.name, uriHandler)
                            },
                        )
                    }
                }
                SectionHeading(stringResource(R.string.coach_sec_free_today))
                if (freeGaps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.coach_no_gap_today),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val focusName = focus?.name.orEmpty()
                    freeGaps.forEach { timeGap ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.coach_free_gap_row,
                                    timeGap.fromLabel,
                                    timeGap.toLabel,
                                ) + if (focusName.isNotEmpty()) {
                                    " – " + stringResource(R.string.coach_free_gap_ideal, focusName)
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            SmallGhostButton(
                                text = stringResource(R.string.coach_btn_einplanen),
                                onClick = {
                                    actions.onPlanGap(timeGap.fromMin, timeGap.toMin, focusName.ifEmpty { only.orEmpty() })
                                },
                            )
                        }
                    }
                }
                SectionHeading(stringResource(R.string.coach_sec_open_gaps))
                if (unclearGaps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.coach_gaps_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    unclearGaps.forEach { gapItem ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = gapItem.text.trim(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = gapItem.displayTitle.ifEmpty { gapItem.module },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SmallGhostButton(
                                text = stringResource(R.string.coach_btn_open),
                                onClick = { actions.onOpenModule(gapItem.module) },
                            )
                            SmallButton(
                                text = stringResource(R.string.coach_btn_abgehakt),
                                onClick = { actions.onCompleteGap(gapItem.module, gapItem.gapKey) },
                            )
                        }
                    }
                }
            }
        }
    }

    lernplanFor?.let { moduleName ->
        CoachLernplanDialog(
            moduleName = moduleName,
            data = data,
            todayIso = todayIso,
            onDismiss = { lernplanFor = null },
            onPlan = { name, time, length -> actions.onPlanLernblocks(name, time, length) },
        )
    }
    lernBlock?.let { block ->
        CoachLernBlockDialog(
            block = block,
            onDismiss = { lernBlock = null },
            onLearn = { confidence ->
                actions.onLearnBlock(block.eventId, confidence)
                lernBlock = null
            },
            onSnooze = {
                actions.onSnoozeBlock(block.eventId)
                lernBlock = null
            },
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun PracticeGroupBlock(
    group: CoachPracticeGroup,
    defaultOpen: Boolean,
    actions: CoachActions,
) {
    var open by rememberSaveable(group.module) { mutableStateOf(defaultOpen) }
    var showMore by rememberSaveable(group.module) { mutableStateOf(false) }
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(AppColors.accent(group.colorArgb, dark), CircleShape),
            )
            Text(
                text = group.module,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.coach_open_count, group.count),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (open) {
            val visible = if (showMore) group.items else group.items.take(3)
            visible.forEach { item ->
                PracticeRow(item = item, actions = actions)
            }
            if (group.count > 3) {
                Text(
                    text = stringResource(R.string.coach_more_count, group.count - 3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { showMore = !showMore }
                        .padding(vertical = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PracticeRow(item: CoachPracticeItem, actions: CoachActions) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (item.hasGap) {
                Text(
                    text = stringResource(R.string.coach_luecke_pill),
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.accent(0xFFF59E0B, AppColors.isDark(MaterialTheme.colorScheme.surface)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            AppColors.accent(0xFFF59E0B, AppColors.isDark(MaterialTheme.colorScheme.surface))
                                .copy(alpha = 0.12f),
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        val due = item.dueInDays
        if (due != null) {
            val dueText = if (due <= 0) {
                stringResource(R.string.coach_topic_due_today)
            } else {
                pluralStringResource(R.plurals.coach_topic_due_in, due, due)
            }
            Text(
                text = dueText,
                style = MaterialTheme.typography.labelSmall,
                color = if (due <= 0) {
                    AppColors.accent(0xFFF43F5E, AppColors.isDark(MaterialTheme.colorScheme.surface))
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ConfidenceButton(
                label = stringResource(R.string.coach_confidence_secure),
                confidence = CoachConfidence.SECURE,
                current = item.confidence,
                colorHex = 0xFF22C55E,
                onClick = { actions.onSetConfidence(item.module, item.topicId, CoachConfidence.SECURE) },
            )
            ConfidenceButton(
                label = stringResource(R.string.coach_confidence_wobbly),
                confidence = CoachConfidence.WOBBLY,
                current = item.confidence,
                colorHex = 0xFFF59E0B,
                onClick = { actions.onSetConfidence(item.module, item.topicId, CoachConfidence.WOBBLY) },
            )
            ConfidenceButton(
                label = stringResource(R.string.coach_confidence_practice),
                confidence = CoachConfidence.PRACTICE,
                current = item.confidence,
                colorHex = 0xFFF43F5E,
                onClick = { actions.onSetConfidence(item.module, item.topicId, CoachConfidence.PRACTICE) },
            )
            SmallGhostButton(
                text = stringResource(R.string.coach_btn_spaeter),
                onClick = { actions.onSnoozeTopic(item.module, item.topicId) },
            )
        }
    }
}

@Composable
private fun ConfidenceButton(
    label: String,
    confidence: CoachConfidence,
    current: CoachConfidence?,
    colorHex: Long,
    onClick: () -> Unit,
) {
    val color = AppColors.accent(colorHex, AppColors.isDark(MaterialTheme.colorScheme.surface))
    if (current == confidence) {
        Button(
            onClick = onClick,
            modifier = Modifier.height(36.dp),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = color,
                contentColor = Color.White,
            ),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.height(36.dp),
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun SmallButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun SmallGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Dialog „Lernplan anlegen“ wie im Web (`lernplanUI`). */
@Composable
fun CoachLernplanDialog(
    moduleName: String,
    data: UserData,
    todayIso: String,
    onDismiss: () -> Unit,
    onPlan: (String, String, Int) -> Unit,
) {
    val module = data.modules[moduleName]
    val openCount = module?.topics.orEmpty().count { !CoachLogic.topicComplete(it) }
    val exam = CoachLogic.examDateIso(data, moduleName, todayIso)
    val days = exam?.let { CoachLogic.daysBetween(todayIso, it) } ?: 0
    var time by rememberSaveable(moduleName) { mutableStateOf("17:00") }
    var length by rememberSaveable(moduleName) { mutableStateOf(60) }
    val examText = if (exam != null) {
        pluralStringResource(R.plurals.coach_exam_short_in, days, days)
    } else {
        stringResource(R.string.coach_lernplan_no_exam)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coach_lernplan_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.coach_open_topics, openCount, openCount) + " · " + examText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.coach_lernplan_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text(stringResource(R.string.coach_lernplan_time)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    text = stringResource(R.string.coach_lernplan_length),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CoachLogic.LERNPLAN_LENGTHS.forEach { option ->
                        if (option == length) {
                            Button(
                                onClick = { length = option },
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(stringResource(R.string.coach_minutes, option), style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { length = option },
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(stringResource(R.string.coach_minutes, option), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.coach_lernplan_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTime = if (Regex("^\\d{2}:\\d{2}$").matches(time.trim())) time.trim() else "17:00"
                    val cleanLength = length.coerceIn(15, 180)
                    onPlan(moduleName, cleanTime, cleanLength)
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.coach_lernplan_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_cancel)) }
        },
    )
}

/** Dialog „Gelernt: …“ mit „Wie sicher bist du?“ wie `lernModalUI`/`lernblockUI`. */
@Composable
fun CoachLernBlockDialog(
    block: CoachBlock,
    onDismiss: () -> Unit,
    onLearn: (CoachConfidence) -> Unit,
    onSnooze: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coach_learned_title, block.title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.coach_how_sure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = { onLearn(CoachConfidence.SECURE) }) {
                        Text(stringResource(R.string.coach_confidence_secure))
                    }
                    OutlinedButton(onClick = { onLearn(CoachConfidence.WOBBLY) }) {
                        Text(stringResource(R.string.coach_confidence_wobbly))
                    }
                    OutlinedButton(onClick = { onLearn(CoachConfidence.PRACTICE) }) {
                        Text(stringResource(R.string.coach_confidence_practice))
                    }
                    OutlinedButton(onClick = onSnooze) {
                        Text(stringResource(R.string.coach_btn_heute_nicht))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_cancel)) }
        },
    )
}

/** Dialog „Ergebnis aus NotebookLM“ mit Vorschau, Fehlern und Übernahme (`lernstandDialogUI`). */
@Composable
fun CoachLernstandDialog(
    moduleName: String,
    data: UserData,
    onDismiss: () -> Unit,
    onApply: (String, List<CoachLernstandEntry>) -> Unit,
    initialText: String = "",
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val startParsed = remember(moduleName, initialText) {
        initialText.takeIf { it.isNotBlank() }?.let { CoachLogic.parseLernstand(data, moduleName, it) }
    }
    var text by rememberSaveable(moduleName, initialText) { mutableStateOf(initialText) }
    var preview by remember(moduleName, initialText) { mutableStateOf(startParsed) }
    var selected by remember(moduleName, initialText) {
        mutableStateOf(startParsed?.entries?.indices?.toSet() ?: emptySet())
    }
    val result = preview
    val entries = result?.entries.orEmpty()
    val errors = result?.errors.orEmpty()

    if (result == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.coach_lernstand_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_lernstand_step1),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(onClick = {
                        copyText(context, CoachLogic.topicsCopyText(data, moduleName), "Themen kopiert")
                    }) {
                        Text(stringResource(R.string.coach_lernstand_copy_topics))
                    }
                    Text(
                        text = stringResource(R.string.coach_lernstand_step2),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 5,
                        maxLines = 10,
                        placeholder = { Text(stringResource(R.string.coach_lernstand_block_placeholder)) },
                    )
                    TextButton(onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isBlank()) {
                            toast(context, "Zwischenablage leer oder nicht erlaubt – bitte das Textfeld nutzen")
                        } else {
                            text = pasted
                        }
                    }) {
                        Text(stringResource(R.string.coach_lernstand_paste))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = CoachLogic.parseLernstand(data, moduleName, text)
                        preview = parsed
                        selected = parsed.entries.indices.toSet()
                    },
                    enabled = text.isNotBlank(),
                ) {
                    Text(stringResource(R.string.coach_lernstand_preview))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_cancel)) }
            },
        )
        return
    }

    if (entries.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.coach_lernstand_nothing_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_lernstand_nothing_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    errors.forEach { error ->
                        Text(
                            text = stringResource(R.string.coach_lernstand_error_row, error.raw, error.reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_close)) }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coach_lernstand_preview)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.coach_lernstand_preview_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                entries.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Checkbox(
                            checked = index in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + index else selected - index
                            },
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = entry.topicTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val parts = ArrayList<String>()
                            entry.stand?.let { newStand ->
                                parts.add(
                                    stringResource(
                                        R.string.coach_lernstand_stand_change,
                                        standLabel(entry.oldStand),
                                        standLabel(newStand),
                                    ),
                                )
                            }
                            entry.confidence?.let { newConfidence ->
                                parts.add(
                                    stringResource(
                                        R.string.coach_lernstand_confidence_change,
                                        confidenceLabel(entry.oldConfidence),
                                        confidenceLabel(newConfidence),
                                    ),
                                )
                            }
                            if (parts.isNotEmpty()) {
                                Text(
                                    text = parts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (entry.note.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.coach_lernstand_note_row, entry.note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (errors.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.coach_lernstand_not_recognized, errors.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    errors.forEach { error ->
                        Text(
                            text = stringResource(R.string.coach_lernstand_error_row, error.raw, error.reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = entries.filterIndexed { index, _ -> index in selected }
                    onApply(moduleName, chosen)
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.coach_lernstand_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_cancel)) }
        },
    )
}

private fun standLabel(value: String): String = when (value.trim().lowercase()) {
    "dran" -> "Dran"
    "fertig" -> "Abgeschlossen"
    "offen" -> "Offen"
    else -> "Offen"
}

private fun confidenceLabel(value: String): String = when (value.trim().lowercase()) {
    "sicher" -> "Sicher"
    "wackelig" -> "Wackelig"
    "ueben", "üben" -> "Üben"
    else -> "–"
}

/** Dialog „Themen einfügen“ wie `themenUI` der Web-App. */
@Composable
fun CoachThemenDialog(
    moduleName: String,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    val context = LocalContext.current
    var text by rememberSaveable(moduleName) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coach_themen_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.coach_themen_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    maxLines = 10,
                    placeholder = { Text(stringResource(R.string.coach_themen_placeholder)) },
                )
                OutlinedButton(
                    onClick = {
                        copyText(context, CoachLogic.themenPromptText(moduleName), "Themen-Prompt kopiert")
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.coach_themen_copy_prompt))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(moduleName, text)
                    onDismiss()
                },
                enabled = text.isNotBlank(),
            ) {
                Text(stringResource(R.string.coach_themen_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_cancel)) }
        },
    )
}
