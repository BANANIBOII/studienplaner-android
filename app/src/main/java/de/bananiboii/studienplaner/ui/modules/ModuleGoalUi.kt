package de.bananiboii.studienplaner.ui.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.GradeGoal
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing

/** Text, der zum Zustand des Notenziels gehört (wie `gradeGoalUI` der Web-App). */
@Composable
internal fun goalStateText(overview: ModuleGoalOverview): String = when (overview.state) {
    GoalState.NO_GRADES -> stringResource(R.string.modules_goal_no_grades)
    GoalState.REACHED -> stringResource(R.string.modules_goal_reached, overview.doneEctsLabel)
    GoalState.UNREACHABLE -> stringResource(R.string.modules_goal_unreachable, overview.bestSchnittLabel ?: "–")
    GoalState.SAFE -> stringResource(R.string.modules_goal_safe, overview.goalAvgLabel)
    GoalState.NEEDED -> stringResource(
        R.string.modules_goal_needed,
        overview.missingEctsLabel,
        overview.needLabel,
        overview.goalAvgLabel,
    )
}

/** Kurze Notenziel-Zeile unter einem Modul in der Liste. */
@Composable
internal fun goalRowText(hint: ModuleGoalHint): String = when (hint.status) {
    ModuleGoalStatus.GRADED -> stringResource(R.string.modules_goal_row_graded, hint.ectsLabel ?: "–")
    ModuleGoalStatus.GRADED_NO_ECTS, ModuleGoalStatus.OPEN_NO_ECTS ->
        stringResource(R.string.modules_goal_row_no_ects)
    ModuleGoalStatus.OPEN_NEEDED -> stringResource(R.string.modules_goal_row_needed, hint.needLabel ?: "–")
    ModuleGoalStatus.OPEN_SAFE -> stringResource(R.string.modules_goal_row_safe)
    ModuleGoalStatus.OPEN_UNREACHABLE -> stringResource(R.string.modules_goal_row_unreachable)
    ModuleGoalStatus.OPEN_REACHED -> stringResource(R.string.modules_goal_row_reached)
}

/** Zeile im Moduldetail: was dieses Modul zum Notenziel beiträgt. */
@Composable
internal fun goalModuleLine(hint: ModuleGoalHint): String = when (hint.status) {
    ModuleGoalStatus.GRADED ->
        stringResource(R.string.module_goal_this_graded, hint.gradeLabel ?: "–", hint.ectsLabel ?: "–")
    ModuleGoalStatus.GRADED_NO_ECTS ->
        stringResource(R.string.module_goal_this_graded_no_ects, hint.gradeLabel ?: "–")
    ModuleGoalStatus.OPEN_NEEDED ->
        stringResource(R.string.module_goal_this_open_needed, hint.ectsLabel ?: "–", hint.needLabel ?: "–")
    ModuleGoalStatus.OPEN_SAFE ->
        stringResource(R.string.module_goal_this_open_safe, hint.ectsLabel ?: "–")
    ModuleGoalStatus.OPEN_UNREACHABLE ->
        stringResource(R.string.module_goal_this_open_unreachable, hint.ectsLabel ?: "–")
    ModuleGoalStatus.OPEN_REACHED ->
        stringResource(R.string.module_goal_this_open_reached, hint.ectsLabel ?: "–")
    ModuleGoalStatus.OPEN_NO_ECTS -> stringResource(R.string.module_goal_this_open_no_ects)
}

@Composable
internal fun goalProgressText(overview: ModuleGoalOverview): String {
    val parts = ArrayList<String>()
    parts.add(
        stringResource(
            R.string.modules_goal_progress,
            overview.doneEctsLabel,
            overview.goalEctsLabel,
            overview.pct,
        ),
    )
    overview.averageLabel?.let { parts.add(stringResource(R.string.modules_goal_progress_avg, it)) }
    if (overview.openCount > 0) {
        parts.add(pluralStringResource(R.plurals.modules_goal_progress_open, overview.openCount, overview.openCount))
    }
    return parts.joinToString(" · ")
}

@Composable
internal fun GoalProgressBar(pct: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val fraction = pct.coerceIn(0, 100) / 100f
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

/**
 * Karte „Notenziel“: Ziel, Fortschritt und der Hinweis, was noch nötig ist. Im Moduldetail
 * kommt die Zeile für dieses Modul dazu; in der Modulliste lässt sich das Ziel ändern.
 */
@Composable
internal fun GradeGoalCard(
    overview: ModuleGoalOverview,
    hint: ModuleGoalHint? = null,
    onEdit: (() -> Unit)? = null,
) {
    AppCard {
        Column(
            modifier = Modifier.padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.modules_goal_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (onEdit != null) {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.height(AppSpacing.buttonHeight),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Text(stringResource(R.string.modules_goal_edit))
                    }
                }
            }
            Text(
                text = stringResource(R.string.modules_goal_target, overview.goalAvgLabel, overview.goalEctsLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            GoalProgressBar(pct = overview.pct)
            Text(
                text = goalProgressText(overview),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = goalStateText(overview),
                style = MaterialTheme.typography.bodyMedium,
                color = if (overview.state == GoalState.UNREACHABLE) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (hint != null) {
                Text(
                    text = goalModuleLine(hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.modules_goal_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Dialog für Ziel-Schnitt und Ziel-ECTS wie die Eingabefelder der Web-App. */
@Composable
internal fun GradeGoalDialog(
    initial: GradeGoal,
    onDismiss: () -> Unit,
    onSave: (Double, Int, Double) -> Unit,
) {
    var avgText by remember {
        mutableStateOf(ModuleEditLogic.formatGradeForInput(initial.avg).ifEmpty { "2,5" })
    }
    var ectsText by remember {
        mutableStateOf(ModuleEditLogic.formatNumberForInput(initial.ects.toDouble()).ifEmpty { "180" })
    }
    var errors by remember { mutableStateOf(GoalFormErrors()) }

    fun clearErrors() {
        if (errors.hasErrors) errors = GoalFormErrors()
    }

    val save: () -> Unit = {
        val validation = ModuleEditLogic.validateGoal(avgText, ectsText)
        errors = validation.errors
        val avg = validation.avg
        val ects = validation.ects
        if (avg != null && ects != null) {
            onSave(avg, ects, initial.scenario)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.modules_goal_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = avgText,
                    onValueChange = {
                        avgText = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.modules_goal_avg_label)) },
                    isError = errors.avg,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.avg) {
                    Text(
                        text = stringResource(R.string.modules_goal_avg_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = ectsText,
                    onValueChange = {
                        ectsText = it
                        clearErrors()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.modules_goal_ects_label)) },
                    isError = errors.ects,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                )
                if (errors.ects) {
                    Text(
                        text = stringResource(R.string.modules_goal_ects_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = save) {
                Text(stringResource(R.string.event_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.event_cancel))
            }
        },
    )
}
