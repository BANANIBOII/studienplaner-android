package de.bananiboii.studienplaner.ui.week

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.DeviceStand
import de.bananiboii.studienplaner.data.PlanMark
import de.bananiboii.studienplaner.data.PlanOptions
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.ui.theme.AppColors
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Stundenplan-Menü wie `planMenuUI` der Web-App: alle Optionen mit denselben Namen und
 * derselben Wirkung, gespeichert an denselben Stellen (`geraetStand`, `settings.planMarks`).
 */
@Composable
fun PlanSettingsDialog(
    options: PlanOptions,
    zoom: Float,
    onZoomCommit: (Float) -> Unit,
    onField: (String, JsonElement) -> Unit,
    onLook: (String, String) -> Unit,
    onResetLook: () -> Unit,
    onMarks: (List<PlanMark>) -> Unit,
    onPlanEdit: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val errorColor = MaterialTheme.colorScheme.error
    var colorTarget by remember { mutableStateOf<String?>(null) }
    var rangeError by remember { mutableStateOf<String?>(null) }
    var marks by remember(options.marks) { mutableStateOf(options.marks) }
    var zoomSlider by remember(zoom) { mutableStateOf((zoom * 100f).coerceIn(100f, 200f)) }
    val dark = AppColors.isDark(MaterialTheme.colorScheme.surface)
    val gridFallback = if (dark) "#14171c" else "#ffffff"
    val nowFallback = if (dark) "#f43f5e" else "#e11d48"
    // Leisten & Pausen erst beim Schließen speichern (wie das `change`-Ereignis im Web)
    val close: () -> Unit = {
        if (marks != options.marks) onMarks(marks)
        onDismiss()
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val maxDialogHeight = maxHeight * 0.9f
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .heightIn(max = maxDialogHeight),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.plan_settings_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    TextButton(
                        onClick = {
                            onPlanEdit()
                            close()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.plan_edit_menu_entry),
                            color = onSurface,
                            fontSize = 14.sp,
                        )
                    }

                    SectionTitle(stringResource(R.string.plan_settings_section_view))

                    CheckRow(
                        label = stringResource(R.string.plan_settings_weekend),
                        checked = options.weekend,
                        onCheckedChange = { checked ->
                            onField(DeviceStand.FIELD_WEEKEND, JsonPrimitive(checked))
                        },
                    )
                    CheckRow(
                        label = stringResource(R.string.plan_settings_autorange),
                        checked = options.autoRange,
                        onCheckedChange = { checked ->
                            onField(DeviceStand.FIELD_AUTO_RANGE, JsonPrimitive(checked))
                        },
                    )

                    // Abstand der Zeitachse
                    var stepOpen by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.plan_settings_step),
                            color = onSurface,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Box {
                            OutlinedButton(
                                onClick = { stepOpen = true },
                                modifier = Modifier.height(38.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Text(text = stepText(options.planStep), fontSize = 14.sp, maxLines = 1)
                            }
                            DropdownMenu(expanded = stepOpen, onDismissRequest = { stepOpen = false }) {
                                PlanOptions.PLAN_STEPS.forEach { value ->
                                    DropdownMenuItem(
                                        text = { Text(text = stepText(value)) },
                                        onClick = {
                                            stepOpen = false
                                            onField(DeviceStand.FIELD_PLAN_STEP, JsonPrimitive(value))
                                        },
                                    )
                                }
                            }
                        }
                    }

                    CheckRow(
                        label = stringResource(R.string.plan_settings_lines),
                        checked = options.planLines,
                        onCheckedChange = { checked ->
                            onField(DeviceStand.FIELD_PLAN_LINES, JsonPrimitive(checked))
                        },
                    )
                    CheckRow(
                        label = stringResource(R.string.plan_settings_bounds),
                        checked = options.planBounds,
                        onCheckedChange = { checked ->
                            onField(DeviceStand.FIELD_PLAN_BOUNDS, JsonPrimitive(checked))
                        },
                    )

                    // Höhe: N %
                    val zoomPct = zoomSlider.roundToInt()
                    Text(
                        text = stringResource(R.string.plan_settings_height, zoomPct),
                        color = onSurface,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Slider(
                        value = zoomSlider,
                        onValueChange = { value ->
                            zoomSlider = (round(value / 5f) * 5f).coerceIn(100f, 200f)
                        },
                        onValueChangeFinished = {
                            onZoomCommit(PlanZoom.normalize(zoomSlider / 100f))
                        },
                        valueRange = 100f..200f,
                        steps = 19,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.plan_settings_zoom_hint),
                        color = muted,
                        fontSize = 13.sp,
                    )

                    SectionTitle(
                        text = if (options.autoRange) {
                            stringResource(R.string.plan_settings_section_range_auto)
                        } else {
                            stringResource(R.string.plan_settings_section_range)
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val startItems = halfHourOptions(6.0, 11.5, options.dayStart).map { value ->
                            value to formatHours(value)
                        }
                        val endItems = halfHourOptions(14.0, 23.5, options.dayEnd).map { value ->
                            value to formatHours(value)
                        }
                        SelectField(
                            label = stringResource(R.string.plan_settings_start),
                            currentLabel = formatHours(options.dayStart),
                            items = startItems,
                            enabled = !options.autoRange,
                            onSelect = { value ->
                                if (options.dayEnd <= value) {
                                    rangeError = "end_before_start"
                                } else {
                                    rangeError = null
                                    onField(DeviceStand.FIELD_DAY_START, hoursJson(value))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SelectField(
                            label = stringResource(R.string.plan_settings_end),
                            currentLabel = formatHours(options.dayEnd),
                            items = endItems,
                            enabled = !options.autoRange,
                            onSelect = { value ->
                                if (value <= options.dayStart) {
                                    rangeError = "end_before_start"
                                } else {
                                    rangeError = null
                                    onField(DeviceStand.FIELD_DAY_END, hoursJson(value))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rangeError != null) {
                        Text(
                            text = stringResource(R.string.plan_settings_range_error),
                            color = errorColor,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    SectionTitle(stringResource(R.string.plan_settings_section_colors))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ColorField(
                            label = stringResource(R.string.plan_settings_background),
                            value = options.gridColor,
                            fallbackHex = gridFallback,
                            onClick = { colorTarget = "grid" },
                            modifier = Modifier.weight(1f),
                        )
                        ColorField(
                            label = stringResource(R.string.plan_settings_now),
                            value = options.nowColor,
                            fallbackHex = nowFallback,
                            onClick = { colorTarget = "now" },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    SectionTitle(stringResource(R.string.plan_settings_section_marks))
                    Text(
                        text = stringResource(R.string.plan_settings_marks_hint),
                        color = muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    marks.forEachIndexed { index, mark ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = mark.time,
                                    onValueChange = { value ->
                                        marks = marks.toMutableList().also { it[index] = mark.copy(time = value) }
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = { Text(stringResource(R.string.plan_settings_mark_start), fontSize = 11.sp) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    shape = MaterialTheme.shapes.medium,
                                )
                                OutlinedTextField(
                                    value = mark.end,
                                    onValueChange = { value ->
                                        marks = marks.toMutableList().also { it[index] = mark.copy(end = value) }
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = { Text(stringResource(R.string.plan_settings_mark_end), fontSize = 11.sp) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    shape = MaterialTheme.shapes.medium,
                                )
                                val deleteLabel = stringResource(R.string.plan_settings_mark_delete)
                                TextButton(
                                    onClick = {
                                        marks = marks.toMutableList().also { it.removeAt(index) }
                                    },
                                    modifier = Modifier.semantics { contentDescription = deleteLabel },
                                ) {
                                    Text(text = "✕", color = errorColor, fontSize = 16.sp)
                                }
                            }
                            OutlinedTextField(
                                value = mark.label,
                                onValueChange = { value ->
                                    marks = marks.toMutableList().also { it[index] = mark.copy(label = value) }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                placeholder = { Text(stringResource(R.string.plan_settings_mark_name)) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                shape = MaterialTheme.shapes.medium,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            marks = marks + PlanMark(
                                id = "mk-" + UUID.randomUUID().toString().take(10),
                                time = "12:00",
                                end = "",
                                label = "",
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.plan_settings_mark_add))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        OutlinedButton(
                            onClick = {
                                rangeError = null
                                onResetLook()
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.plan_settings_reset))
                        }
                        Button(
                            onClick = close,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.plan_settings_done))
                        }
                    }
                }
            }
        }
    }

    val target = colorTarget
    if (target != null) {
        val current = if (target == "grid") options.gridColor else options.nowColor
        val fallback = if (target == "grid") gridFallback else nowFallback
        PlanColorDialog(
            initial = current.ifEmpty { fallback },
            onDismiss = { colorTarget = null },
            onPick = { value ->
                onLook(target, value)
                colorTarget = null
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f),
        )
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> SelectField(
    label: String,
    currentLabel: String,
    items: List<Pair<T, String>>,
    enabled: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = modifier) {
        Text(text = label, color = muted, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Box {
            OutlinedButton(
                onClick = { open = true },
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(text = currentLabel, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                items.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text = text) },
                        onClick = {
                            open = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun stepText(step: Int): String =
    if (step == 60) stringResource(R.string.plan_settings_hour) else stringResource(R.string.plan_settings_minutes, step)

@Composable
private fun ColorField(
    label: String,
    value: String,
    fallbackHex: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.outlineVariant
    val shownHex = value.ifEmpty { fallbackHex }
    val shownColor = PlanSettings.parseHexArgb(shownHex)?.let { Color(it) } ?: Color.Transparent
    val shape = RoundedCornerShape(10.dp)
    Column(modifier = modifier) {
        Text(text = label, color = muted, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(shape)
                .border(1.dp, line, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shownColor)
                    .border(1.dp, line, RoundedCornerShape(6.dp)),
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = shownHex,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Farbwahl wie `<input type="color">` der Web-App mit Farbfeldern und Hex-Eingabe. */
@Composable
private fun PlanColorDialog(
    initial: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var text by remember(initial) { mutableStateOf(initial) }
    val normalized = normalizeHex(text)
    val swatches = remember {
        listOf(
            "#2dd4bf", "#0f766e", "#60a5fa", "#3b82f6", "#22c55e", "#f59e0b",
            "#f43f5e", "#e11d48", "#8b5cf6", "#64748b", "#14171c", "#ffffff",
        )
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                shape = RoundedCornerShape(22.dp),
                color = card,
                border = BorderStroke(1.dp, line),
                shadowElevation = 16.dp,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.plan_settings_color_title),
                        color = onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        swatches.forEach { swatch ->
                            val selected = normalized.equals(swatch, ignoreCase = true)
                            val fill = PlanSettings.parseHexArgb(swatch)?.let { Color(it) } ?: Color.Transparent
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(fill)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) onSurface else line,
                                        shape = CircleShape,
                                    )
                                    .clickable { text = swatch }
                                    .semantics { contentDescription = swatch },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.plan_settings_color_hex)) },
                        singleLine = true,
                        isError = normalized == null,
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (normalized == null) {
                        Text(
                            text = stringResource(R.string.plan_settings_color_invalid),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(onClick = { onPick("") }) {
                            Text(stringResource(R.string.plan_settings_reset), color = muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.plan_settings_color_cancel))
                            }
                            Button(
                                onClick = { normalized?.let(onPick) },
                                enabled = normalized != null,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.plan_settings_color_apply))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun halfHourOptions(from: Double, to: Double, current: Double): List<Double> {
    val out = ArrayList<Double>()
    var half = (from * 2).roundToInt()
    val last = (to * 2).roundToInt()
    while (half <= last) {
        out.add(half / 2.0)
        half += 1
    }
    if (out.none { abs(it - current) < 0.001 }) {
        out.add(current)
        out.sort()
    }
    return out
}

private fun formatHours(hours: Double): String {
    val total = (hours * 60).roundToInt().coerceIn(0, 24 * 60)
    return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
}

private fun hoursJson(hours: Double): JsonPrimitive {
    val rounded = round(hours)
    return if (abs(hours - rounded) < 0.0001) JsonPrimitive(rounded.toInt()) else JsonPrimitive(hours)
}

/** Leerer Wert ist erlaubt (Standardfarbe); sonst `#RGB`/`#RRGGBB` in Kleinbuchstaben. */
private fun normalizeHex(raw: String): String? {
    val trimmed = raw.trim().lowercase(Locale.US)
    if (trimmed.isEmpty()) return ""
    val value = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
    return if (Regex("""^#([0-9a-f]{3}|[0-9a-f]{6})$""").matches(value)) value else null
}
