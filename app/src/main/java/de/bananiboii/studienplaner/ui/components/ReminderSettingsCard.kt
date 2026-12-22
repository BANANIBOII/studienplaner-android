package de.bananiboii.studienplaner.ui.components

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.reminders.ReminderLead
import de.bananiboii.studienplaner.reminders.ReminderLogic
import de.bananiboii.studienplaner.reminders.ReminderNotifications
import de.bananiboii.studienplaner.reminders.ReminderSettings

@Composable
fun ReminderSettingsCard(
    settings: ReminderSettings,
    onEnabledChange: (Boolean) -> Unit,
    onTimeChange: (Int) -> Unit,
    onLeadChange: (ReminderLead) -> Unit,
    onTestReminder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val testScheduledText = stringResource(R.string.reminders_test_scheduled)
    val timePickerTitle = stringResource(R.string.reminders_time_picker_title)
    var notificationsAllowed by remember { mutableStateOf(ReminderNotifications.areNotificationsAllowed(context)) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var pendingTest by rememberSaveable { mutableStateOf(false) }

    val runtimePermissionMissing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notificationsAllowed = ReminderNotifications.areNotificationsAllowed(context)
        if (granted) {
            permissionDenied = false
            if (pendingTest) {
                pendingTest = false
                onTestReminder()
                Toast.makeText(context, testScheduledText, Toast.LENGTH_SHORT).show()
            }
        } else {
            permissionDenied = true
            pendingTest = false
        }
    }

    DisposableEffect(activity, context) {
        val lifecycleOwner = activity as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = ReminderNotifications.areNotificationsAllowed(context)
                if (notificationsAllowed) permissionDenied = false
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
        }
    }

    fun runTestReminder() {
        onTestReminder()
        Toast.makeText(context, testScheduledText, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.reminders_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_enabled_title),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.reminders_enabled_text),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { checked ->
                            onEnabledChange(checked)
                            if (checked && !notificationsAllowed &&
                                runtimePermissionMissing && !permissionDenied
                            ) {
                                pendingTest = false
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                }

                if (!notificationsAllowed && (settings.enabled || permissionDenied)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reminders_permission_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            TextButton(
                                onClick = {
                                    if (runtimePermissionMissing && !permissionDenied) {
                                        pendingTest = false
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        ReminderNotifications.openNotificationSettings(context)
                                    }
                                },
                            ) {
                                Text(
                                    text = if (runtimePermissionMissing && !permissionDenied) {
                                        stringResource(R.string.reminders_permission_allow)
                                    } else {
                                        stringResource(R.string.reminders_open_settings)
                                    },
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_time_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.reminders_time_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    val hour = settings.timeMinutes.coerceIn(0, 23 * 60 + 59) / 60
                    val minute = settings.timeMinutes.coerceIn(0, 23 * 60 + 59) % 60
                    OutlinedButton(
                        onClick = {
                            val dialog = TimePickerDialog(
                                context,
                                { _, selectedHour, selectedMinute ->
                                    onTimeChange(selectedHour * 60 + selectedMinute)
                                },
                                hour,
                                minute,
                                true,
                            )
                            dialog.setTitle(timePickerTitle)
                            dialog.show()
                        },
                        enabled = settings.enabled,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(ReminderLogic.formatClock(settings.timeMinutes))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.reminders_lead_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.reminders_lead_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ReminderLead.entries.forEach { lead ->
                        val selected = settings.lead == lead
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected,
                                    enabled = settings.enabled,
                                    role = Role.RadioButton,
                                    onClick = { onLeadChange(lead) },
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                enabled = settings.enabled,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = reminderLeadLabel(lead),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (settings.enabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                },
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (ReminderNotifications.areNotificationsAllowed(context)) {
                            notificationsAllowed = true
                            permissionDenied = false
                            runTestReminder()
                        } else {
                            notificationsAllowed = false
                            if (runtimePermissionMissing && !permissionDenied) {
                                pendingTest = true
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                ReminderNotifications.openNotificationSettings(context)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.reminders_test))
                }
            }
        }
    }
}

@Composable
private fun reminderLeadLabel(lead: ReminderLead): String = stringResource(
    when (lead) {
        ReminderLead.OFF -> R.string.reminders_lead_off
        ReminderLead.DAY_BEFORE -> R.string.reminders_lead_day_before
        ReminderLead.ONE_HOUR_BEFORE -> R.string.reminders_lead_one_hour
    },
)

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
