package de.bananiboii.studienplaner.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.reminders.ReminderNotifications
import de.bananiboii.studienplaner.ui.SettingsLogic
import de.bananiboii.studienplaner.ui.theme.AppColors

/** Kopf einer Einstellungs-Unterseite wie `settingsHeadHTML` der Web-App: „‹ Zurück“, Symbol, Titel. */
@Composable
fun SettingsPageHeader(
    title: String,
    colorArgb: Long,
    icon: AppIcon,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val color = AppColors.accent(colorArgb, dark)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onBack,
            shape = MaterialTheme.shapes.medium,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.height(40.dp),
        ) {
            Text(stringResource(R.string.settings_back_page), maxLines = 1)
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides color) {
                AppIconView(icon = icon, size = 18.dp)
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Eintrag der Einstellungsliste wie `.setrow` der Web-App: farbiges Symbol, Titel, Beschreibung, „›“. */
@Composable
fun SettingsListRow(
    section: SettingsLogic.Section,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val color = AppColors.accent(section.colorArgb, dark)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides color) {
                AppIconView(icon = settingsSectionIcon(section.key), size = 18.dp)
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = section.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Eintrag der Benachrichtigungen wie `.setrow` in `NF_SUBS` der Web-App (ohne Symbol). */
@Composable
fun NotifyListRow(
    page: SettingsLogic.NotifyPage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = page.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = page.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "›",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SettingsListDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
}

fun settingsSectionIcon(key: String): AppIcon = when (key) {
    SettingsLogic.SECTION_APPEARANCE -> AppIcon.SPARK
    SettingsLogic.SECTION_SCHEDULE -> AppIcon.STUNDENPLAN
    SettingsLogic.SECTION_SWITCH -> AppIcon.SWAP
    SettingsLogic.SECTION_KINDS -> AppIcon.MODULES
    SettingsLogic.SECTION_COACH -> AppIcon.COACH
    SettingsLogic.SECTION_REMINDERS -> AppIcon.BELL
    SettingsLogic.SECTION_NAVIGATION -> AppIcon.LIST
    SettingsLogic.SECTION_KI -> AppIcon.SPARK
    SettingsLogic.SECTION_DEVICES -> AppIcon.DEVICES
    SettingsLogic.SECTION_DIAGNOSE -> AppIcon.PULSE
    else -> AppIcon.DATABASE
}

/** Testnachrichten wie `testNotifyUI` der Web-App: schickt sofort eine Beispielnachricht. */
@Composable
fun TestNotifyCard(
    onTestReminder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheduledText = stringResource(R.string.reminders_test_scheduled)
    var permissionDenied by remember { mutableStateOf(false) }
    val runtimePermissionMissing = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDenied = false
            onTestReminder()
            Toast.makeText(context, scheduledText, Toast.LENGTH_SHORT).show()
        } else {
            permissionDenied = true
        }
    }
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.notify_test_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (permissionDenied) {
                Text(
                    text = stringResource(R.string.reminders_permission_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = {
                    if (ReminderNotifications.areNotificationsAllowed(context)) {
                        onTestReminder()
                        Toast.makeText(context, scheduledText, Toast.LENGTH_SHORT).show()
                    } else if (runtimePermissionMissing && !permissionDenied) {
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        ReminderNotifications.openNotificationSettings(context)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.notify_test_send))
            }
        }
    }
}

/** Konto-Karte wie `cloudUI` der Web-App: angemeldete E-Mail, Konto öffnen, abmelden. */
@Composable
fun KontoCard(
    email: String,
    onOpenAccount: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.account_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.account_signed_in_as),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = email,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            OutlinedButton(
                onClick = onOpenAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_open_account))
            }
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.action_sign_out))
            }
        }
    }
}

/** Papierkorb-Karte wie `trashUI` der Web-App: Anzahl, Hinweis und „Papierkorb öffnen“. */
@Composable
fun TrashCard(
    trashCount: Int = 0,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_trash_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (trashCount > 0) {
                    stringResource(R.string.settings_trash_count, trashCount)
                } else {
                    stringResource(R.string.settings_trash_empty)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.settings_trash_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onOpenTrash,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.settings_trash_open))
            }
        }
    }
}

/** Werkzeuge wie `toolsUI` der Web-App: Layout bearbeiten und Leiste wechseln. */
@Composable
fun ToolsCard(
    onEditLayout: (() -> Unit)?,
    onSwitchBar: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (onEditLayout == null && onSwitchBar == null) return
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_tools_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (onEditLayout != null) {
                OutlinedButton(
                    onClick = onEditLayout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.profile_edit_layout))
                }
            }
            if (onSwitchBar != null) {
                OutlinedButton(
                    onClick = onSwitchBar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppSpacing.buttonHeight),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.profile_switch_bar))
                }
            }
        }
    }
}
