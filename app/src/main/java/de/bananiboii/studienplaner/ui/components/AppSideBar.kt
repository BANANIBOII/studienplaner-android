package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R

/**
 * Linke Seitenleiste wie `.sidebar` der Web-App bei `body.nav-left`: Marke, dieselben vier
 * Reiter, Werkzeuge (Suche, Rückgängig/Wiederholen, KI-Chat) und unten der Profilknopf.
 */
@Composable
fun AppSideBar(
    selectedKey: String,
    email: String?,
    sync: ProfileSync,
    syncText: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onTabClick: (String) -> Unit,
    onSearch: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenChat: () -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accentSoft = accent.copy(alpha = 0.16f)

    val items = listOf(
        Triple("dashboard", AppIcon.DASHBOARD, R.string.tab_dashboard),
        Triple("stundenplan", AppIcon.STUNDENPLAN, R.string.tab_stundenplan),
        Triple("kalender", AppIcon.CALENDAR, R.string.topbar_kalender),
        Triple("lerncoach", AppIcon.SPARK, R.string.tab_lerncoach),
    )

    Row(
        modifier = modifier
            .width(232.dp)
            .fillMaxHeight()
            .background(card),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 4.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "S",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    color = onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            items.forEach { (key, icon, labelRes) ->
                val active = key == selectedKey
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) accentSoft else Color.Transparent)
                        .clickable { onTabClick(key) }
                        .padding(horizontal = 10.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tint = if (active) accent else muted
                    CompositionLocalProvider(LocalContentColor provides tint) {
                        AppIconView(icon = icon, size = 20.dp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(labelRes),
                        color = if (active) accent else onSurface,
                        fontSize = 14.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))
            HorizontalDivider(color = line.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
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
            }
            SideToolRow(icon = AppIcon.SEARCH, label = stringResource(R.string.top_search), onClick = onSearch)
            SideToolRow(icon = AppIcon.SPARK, label = stringResource(R.string.side_chat), onClick = onOpenChat)

            Spacer(modifier = Modifier.padding(top = 6.dp))
            HorizontalDivider(color = line.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onProfileClick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProfileButton(email = email, sync = sync, onClick = onProfileClick)
                Spacer(modifier = Modifier.width(2.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!email.isNullOrBlank()) email else stringResource(R.string.profile_local),
                        color = onSurface,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (syncText.isNotEmpty()) {
                        Text(
                            text = syncText,
                            color = muted,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CompositionLocalProvider(LocalContentColor provides muted) {
                    AppIconView(icon = AppIcon.CHEVRON_RIGHT, size = 18.dp)
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(line),
        )
    }
}

@Composable
private fun SideToolRow(icon: AppIcon, label: String, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides muted) {
            AppIconView(icon = icon, size = 19.dp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            color = onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
