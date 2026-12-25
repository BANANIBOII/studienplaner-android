package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R

/** Auswahlwerte des Tagesziels wie `seiteCoachUI` der Web-App. */
private val COACH_GOAL_VALUES = listOf(1, 2, 3, 4, 5, 8)

/**
 * „Tagesziel“ in den Einstellungen wie `seiteCoachUI` der Web-App: dieselben Werte
 * (1, 2, 3, 4, 5, 8) und derselbe Speicherort `settings.coachGoal`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachGoalCard(
    goal: Int,
    onGoalChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = when {
        goal == 0 -> 3
        goal < 1 -> 1
        else -> goal
    }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.coach_goal_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.coach_goal_explain),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                COACH_GOAL_VALUES.forEach { value ->
                    val label = value.toString()
                    if (value == current) {
                        Button(
                            onClick = { onGoalChange(value) },
                            modifier = Modifier.height(AppSpacing.buttonHeight),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(label)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onGoalChange(value) },
                            modifier = Modifier.height(AppSpacing.buttonHeight),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(label)
                        }
                    }
                }
            }
            val units = pluralStringResource(R.plurals.coach_goal_units, current, current)
            val prefix = stringResource(R.string.coach_goal_current_prefix)
            val suffix = stringResource(R.string.coach_goal_current_suffix)
            Text(
                text = buildAnnotatedString {
                    append(prefix)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(units) }
                    append(suffix)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
