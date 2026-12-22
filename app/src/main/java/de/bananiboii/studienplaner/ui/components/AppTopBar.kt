package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.ui.TabSwipeLogic

/** Zustand des kleinen Punktes am Profilknopf wie `data-sync` der Web-App. */
enum class ProfileSync { OK, BUSY, ERROR }

/**
 * Kopfzeile oben wie `.topbar` der Web-App: Titel und Untertitel links, dann Suche,
 * Rückgängig/Wiederholen und der Profilknopf (runder Kreis mit Anfangsbuchstabe) rechts.
 */
@Composable
fun AppTopBar(
    title: String,
    subtitle: String,
    email: String?,
    sync: ProfileSync,
    onProfileClick: () -> Unit,
    onSearch: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    tabIndex: Int? = null,
    tabCount: Int = 0,
    swipeEnabled: Boolean = true,
    onSwipeTab: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val background = MaterialTheme.colorScheme.background
    val line = MaterialTheme.colorScheme.outlineVariant
    val onBackground = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(background.copy(alpha = 0.94f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    // Seitliches Wischen auf der Kopfzeile wechselt wie im Web den Reiter.
                    .pointerInput(swipeEnabled, tabIndex, tabCount) {
                        if (!swipeEnabled || tabIndex == null) return@pointerInput
                        val minPx = TabSwipeLogic.MIN_SWIPE_DP.dp.toPx()
                        var start = Offset.Zero
                        var last = Offset.Zero
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                start = offset
                                last = offset
                            },
                            onHorizontalDrag = { change, _ -> last = change.position },
                            onDragEnd = {
                                TabSwipeLogic.headerTarget(
                                    current = tabIndex,
                                    count = tabCount,
                                    dx = last.x - start.x,
                                    dy = last.y - start.y,
                                    minPx = minPx,
                                )?.let(onSwipeTab)
                            },
                        )
                    },
            ) {
                Text(
                    text = title,
                    color = onBackground,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    letterSpacing = (-0.2).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            TopCircleButton(
                icon = AppIcon.SEARCH,
                label = stringResource(R.string.top_search),
                onClick = onSearch,
            )
            TopCircleButton(
                icon = AppIcon.UNDO,
                label = stringResource(R.string.top_undo),
                enabled = canUndo,
                onClick = onUndo,
            )
            TopCircleButton(
                icon = AppIcon.REDO,
                label = stringResource(R.string.top_redo),
                enabled = canRedo,
                onClick = onRedo,
            )
            ProfileButton(
                email = email,
                sync = sync,
                onClick = onProfileClick,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
        HorizontalDivider(color = line.copy(alpha = 0.6f), thickness = 1.dp)
    }
}

/**
 * Runder Kopf-Knopf wie `.hist-btn` der Web-App (Suche, Rückgängig, Wiederholen):
 * 44 dp Tippfläche, innen ein 36-dp-Kreis mit 18-dp-Symbol.
 */
@Composable
fun TopCircleButton(
    icon: AppIcon,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(card.copy(alpha = 0.9f))
                .border(1.dp, line.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides tint) {
                AppIconView(icon = icon, size = 18.dp)
            }
        }
    }
}

/** Runder Profilknopf wie `.profile-btn` der Web-App: 36 dp, Akzentfläche, Initiale, Sync-Punkt. */
@Composable
fun ProfileButton(
    email: String?,
    sync: ProfileSync,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val accentSoft = lerp(card, accent, 0.22f)
    val line = MaterialTheme.colorScheme.outlineVariant
    val initial = profileInitial(email)
    val dotColor = when (sync) {
        ProfileSync.OK -> Color(0xFF22C55E)
        ProfileSync.BUSY -> Color(0xFFFACC15)
        ProfileSync.ERROR -> Color(0xFFEF4444)
    }
    val label = stringResource(R.string.profile_open)

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.size(36.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentSoft)
                    .border(1.dp, line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    color = accent,
                    fontSize = 15.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(2.dp, card, CircleShape),
            )
        }
    }
}

private fun profileInitial(email: String?): String {
    val first = email?.trim()?.firstOrNull()
    return if (first != null) first.uppercaseChar().toString() else "S"
}

/** Profil-Fenster wie `profileUI` der Web-App: Kopf mit Avatar, E-Mail und Sync-Status, darunter die Einträge. */
@Composable
fun ProfileMenuDialog(
    email: String?,
    syncText: String,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditLayout: () -> Unit,
    onSwitchBar: () -> Unit,
    onSignOut: () -> Unit,
    layoutEditActive: Boolean = false,
    onQuickMenu: () -> Unit = {},
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hasEmail = !email.isNullOrBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = profileInitial(email),
                                color = onAccent,
                                fontSize = 20.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasEmail) email.orEmpty() else stringResource(R.string.profile_local),
                                color = onSurface,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (syncText.isNotEmpty()) {
                                Text(
                                    text = syncText,
                                    color = muted,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = line.copy(alpha = 0.6f))
                    ProfileRow(
                        icon = AppIcon.GEAR,
                        label = stringResource(R.string.profile_settings),
                        onClick = onOpenSettings,
                    )
                    ProfileRow(
                        icon = AppIcon.LAYOUT,
                        label = stringResource(if (layoutEditActive) R.string.profile_exit_layout else R.string.profile_edit_layout),
                        onClick = onEditLayout,
                    )
                    ProfileRow(
                        icon = AppIcon.SWAP,
                        label = stringResource(R.string.profile_switch_bar),
                        onClick = onSwitchBar,
                    )
                    ProfileRow(
                        icon = AppIcon.SPARK,
                        label = stringResource(R.string.profile_quick_menu),
                        onClick = onQuickMenu,
                    )
                    if (hasEmail) {
                        ProfileRow(
                            icon = AppIcon.LOGOUT,
                            label = stringResource(R.string.action_sign_out),
                            onClick = onSignOut,
                            danger = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(
    icon: AppIcon,
    label: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val textColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides iconColor) {
                AppIconView(icon = icon, size = 20.dp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                color = textColor,
                fontSize = 16.sp,
                lineHeight = 20.sp,
            )
        }
        HorizontalDivider(color = line.copy(alpha = 0.45f))
    }
}
