package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppLook
import de.bananiboii.studienplaner.data.DayTimeDesign
import de.bananiboii.studienplaner.data.DesignColors
import de.bananiboii.studienplaner.data.DesignPresets
import de.bananiboii.studienplaner.data.Preset
import de.bananiboii.studienplaner.data.ThemeColors
import de.bananiboii.studienplaner.data.parseHexColor
import java.util.Calendar

private val ColorPalette = listOf(
    "#2dd4bf", "#14b8a6", "#0f766e", "#38bdf8", "#2563eb", "#60a5fa", "#6366f1", "#7c3aed", "#a78bfa",
    "#d946ef", "#db2777", "#f472b6", "#fb7185", "#e11d48", "#be123c", "#f43f5e", "#f97316", "#fb923c",
    "#f59e0b", "#facc15", "#fde047", "#84cc16", "#22c55e", "#10b981", "#0b0d10", "#14171c", "#1f2937",
    "#334155", "#64748b", "#9aa4b2", "#e5e7eb", "#f6f7f9", "#ffffff", "#fbf6e6", "#f6f3ea", "#e2dac9",
    "#111827", "#1c1917", "#7c2d12", "#8b5a2b", "#0e7490", "#065f46",
)

private fun swatch(value: String?, fallback: Long): Color = Color(parseHexColor(value) ?: fallback)

private fun presetColors(p: Preset): DesignColors? = p.colors?.let { DesignColors.fromJson(it) }

private fun presetMatches(p: Preset, current: DesignColors): Boolean {
    val c = presetColors(p) ?: return false
    return c.dark.toMap() == current.dark.toMap() && c.light.toMap() == current.light.toMap()
}

/**
 * Design-Karte wie `viewDesignCardUI` der Web-App: Glas, Material 3, Papier und Expressiv,
 * aktuelles Design mit Vorschau, alle Vorlagen und „Aktuelles Design speichern“.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceCard(
    look: AppLook,
    colors: DesignColors,
    customPresets: List<Preset>,
    darkMode: Boolean = false,
    dynDay: Boolean = false,
    onLookChange: (AppLook) -> Unit,
    onColorsChange: (DesignColors) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onPresetApplied: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var saveDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Preset?>(null) }

    val activeName = if (dynDay) {
        val slot = DayTimeDesign.SLOTS[DayTimeDesign.slotIndex(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))]
        stringResource(R.string.design_auto_name, slot.label)
    } else {
        DesignPresets.BUILTIN.firstOrNull { it.isActive(colors) }?.name
            ?: customPresets.firstOrNull { presetMatches(it, colors) }?.name?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.design_custom_name)
    }

    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.design_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLook.entries.forEach { entry ->
                    FilterChip(
                        selected = look == entry,
                        onClick = { onLookChange(entry) },
                        label = { Text(lookLabel(entry), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = activeName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.design_device),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PresetPreview(
                    colors = colors.forMode(darkMode).mergedWithDefaults(darkMode),
                    dark = darkMode,
                )
            }
            Text(
                text = stringResource(R.string.design_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DesignPresets.BUILTIN.forEach { preset ->
                PresetRow(
                    name = preset.name,
                    colors = preset.colors,
                    active = !dynDay && preset.isActive(colors),
                    onApply = {
                        onColorsChange(preset.colors)
                        onPresetApplied()
                    },
                )
            }
            customPresets.forEach { p ->
                val pc = presetColors(p)
                if (pc != null) {
                    PresetRow(
                        name = p.name.orEmpty(),
                        colors = pc,
                        active = !dynDay && presetMatches(p, colors),
                        onApply = {
                            onColorsChange(pc)
                            onPresetApplied()
                        },
                        onDelete = if (!p.id.isNullOrBlank()) ({ deleteCandidate = p }) else null,
                    )
                }
            }
            OutlinedButton(
                onClick = { saveDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.design_save_current))
            }
        }
    }

    if (saveDialog) {
        var name by remember { mutableStateOf("") }
        var nameError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { saveDialog = false },
            title = { Text(stringResource(R.string.design_save_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            nameError = false
                        },
                        label = { Text(stringResource(R.string.design_save_name_label)) },
                        singleLine = true,
                        isError = nameError,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (nameError) {
                        Text(
                            text = stringResource(R.string.design_save_name_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = true
                    } else {
                        onSavePreset(name.trim())
                        saveDialog = false
                    }
                }) {
                    Text(stringResource(R.string.design_save_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { saveDialog = false }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }

    val candidate = deleteCandidate
    if (candidate != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(stringResource(R.string.design_delete_confirm)) },
            text = { Text(candidate.name.orEmpty()) },
            confirmButton = {
                TextButton(onClick = {
                    candidate.id?.let { onDeletePreset(it) }
                    deleteCandidate = null
                }) {
                    Text(stringResource(R.string.design_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text(stringResource(R.string.event_cancel))
                }
            },
        )
    }
}

/** Farben-Karte wie `seiteDarstUI` der Web-App: „Farben (Hell-Modus)“ mit eigenen Farben je Modus. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeColorsCard(
    darkMode: Boolean,
    colors: DesignColors,
    onColorsChange: (DesignColors) -> Unit,
    modifier: Modifier = Modifier,
) {
    var colorKey by remember { mutableStateOf<String?>(null) }
    val modeName = stringResource(if (darkMode) R.string.colors_mode_dark else R.string.colors_mode_light)
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.cardPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.colors_title_mode, modeName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.colors_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val effective = colors.forMode(darkMode).mergedWithDefaults(darkMode)
            ThemeColors.EDITABLE_KEYS.forEach { key ->
                ColorRow(
                    label = colorLabel(key),
                    value = effective.value(key).orEmpty(),
                    onClick = { colorKey = key },
                )
            }
            OutlinedButton(
                onClick = { onColorsChange(colors.withMode(darkMode, ThemeColors())) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.colors_reset))
            }
        }
    }

    val editingKey = colorKey
    if (editingKey != null) {
        ColorPickerDialog(
            title = stringResource(R.string.color_picker_title, colorLabel(editingKey)),
            current = colors.forMode(darkMode).value(editingKey),
            onPick = { picked ->
                val modeColors = colors.forMode(darkMode).with(editingKey, picked)
                onColorsChange(colors.withMode(darkMode, modeColors))
                colorKey = null
            },
            onDismiss = { colorKey = null },
        )
    }
}

@Composable
private fun PresetRow(
    name: String,
    colors: DesignColors,
    active: Boolean,
    onApply: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (active) {
                Text(
                    text = stringResource(R.string.design_active),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PresetPreview(colors = colors.dark, dark = true)
            PresetPreview(colors = colors.light, dark = false)
            Box(modifier = Modifier.weight(1f))
            if (onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.design_delete))
                }
            }
            Button(
                onClick = onApply,
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Text(stringResource(R.string.design_apply), maxLines = 1)
            }
        }
    }
}

@Composable
private fun PresetPreview(colors: ThemeColors, dark: Boolean) {
    val c = colors.mergedWithDefaults(dark)
    val bg = swatch(c.bg, if (dark) 0xFF0B0D10 else 0xFFF6F7F9)
    val card = swatch(c.card, if (dark) 0xFF14171C else 0xFFFFFFFF)
    val accent = swatch(c.accent, if (dark) 0xFF2DD4BF else 0xFF0F766E)
    val text = swatch(c.text, if (dark) 0xFFEEF1F5 else 0xFF111827)
    val muted = swatch(c.muted, if (dark) 0xFF9AA4B2 else 0xFF6B7280)
    val line = swatch(c.line, if (dark) 0xFF232830 else 0xFFE5E7EB)
    val shape = MaterialTheme.shapes.small
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 30.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, line, shape)
            .padding(3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(card)
                .padding(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Box(
                    modifier = Modifier
                        .size(width = 14.dp, height = 4.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(text),
                )
            }
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 4.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(muted),
            )
        }
    }
}

@Composable
internal fun ColorRow(label: String, value: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(swatch(value, 0xFF888888))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColorPickerDialog(
    title: String,
    current: String?,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ColorPalette.forEach { hex ->
                        val selected = current?.trim()?.lowercase() == hex
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(parseHexColor(hex) ?: 0L))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                )
                                .clickable { onPick(hex) },
                        )
                    }
                }
                TextButton(onClick = { onPick(null) }) {
                    Text(stringResource(R.string.color_picker_default))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun lookLabel(look: AppLook): String = stringResource(
    when (look) {
        AppLook.GLASS -> R.string.design_look_glass
        AppLook.M3 -> R.string.design_look_m3
        AppLook.PAPIER -> R.string.design_look_papier
        AppLook.EXPRESSIV -> R.string.design_look_expressiv
    },
)

@Composable
private fun colorLabel(key: String): String = stringResource(
    when (key) {
        "accent" -> R.string.color_accent
        "bg" -> R.string.color_bg
        "card" -> R.string.color_card
        "text" -> R.string.color_text
        "now" -> R.string.color_now
        else -> R.string.color_text
    },
)
