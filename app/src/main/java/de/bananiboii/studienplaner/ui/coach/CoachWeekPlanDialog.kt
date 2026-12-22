package de.bananiboii.studienplaner.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.theme.AppColors
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.Locale

/**
 * Dialog „Woche planen“ wie `wochePlanUI` der Web-App: Vorschlag für die nächsten 7 Tage,
 * Tageslast mit Balken, Warnung bei Überlast und „Lernblöcke anlegen“.
 */
@Composable
fun CoachWeekPlanDialog(
    data: UserData,
    todayIso: String,
    onDismiss: () -> Unit,
    onApply: (List<CoachWeekPlanItem>) -> Unit,
) {
    val plan = remember(data, todayIso) { CoachLogic.weekPlan(data, todayIso) }
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val warnColor = AppColors.accent(0xFFF43F5EL, dark)
    val proposal = plan.proposal
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coach_week_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.coach_week_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (plan.days.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        plan.days.forEach { day ->
                            val load = day.load
                            val fraction = (day.totalHours / 8f).coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = hoursLabel(day.totalHours),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    if (day.totalHours > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(fraction.coerceAtLeast(0.04f))
                                                .background(
                                                    color = if (day.warn) warnColor else MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                                ),
                                        )
                                    }
                                }
                                Text(
                                    text = load.weekdayShort,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = dayNumberLabel(day.dateIso),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (plan.warnDays.isNotEmpty()) {
                    val details = plan.warnDays.joinToString(" · ") { day ->
                        val load = day.load
                        buildString {
                            append(load.weekdayLong)
                            append(' ')
                            append(String.format(Locale.GERMANY, "%.1f", day.totalHours))
                            append(" h")
                            if (load.due >= 4) append(" · ${load.due} Aufgaben")
                            if (load.exams > 0) append(" · Klausur")
                        }
                    }
                    Text(
                        text = stringResource(R.string.coach_week_warn, details),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.coach_week_ok),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = stringResource(
                        R.string.coach_week_proposal,
                        pluralStringResource(R.plurals.coach_week_blocks, proposal.size, proposal.size),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (proposal.isEmpty()) {
                    Text(
                        text = stringResource(R.string.coach_week_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    proposal.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        AppColors.accent(WeekLogic.moduleColorArgb(item.module, data.modules), dark),
                                        CircleShape,
                                    ),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = item.module,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${item.weekdayLong} ${CoachLogic.formatDisplayDate(item.dateIso)} · " +
                                        "${CoachLogic.formatMinutes(item.startMin)}–${CoachLogic.formatMinutes(item.endMin)} · " +
                                        item.topic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (proposal.isNotEmpty()) {
                        onApply(proposal)
                        onDismiss()
                    }
                },
                enabled = proposal.isNotEmpty(),
            ) {
                Text(stringResource(R.string.coach_lernplan_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.coach_cancel)) }
        },
    )
}

private fun hoursLabel(value: Float): String =
    if (value <= 0f) "–" else String.format(Locale.GERMANY, "%.1f", value)

private fun dayNumberLabel(isoDate: String): String {
    val day = isoDate.takeIf { it.length >= 10 }?.substring(8, 10)?.toIntOrNull() ?: return ""
    return "$day."
}
