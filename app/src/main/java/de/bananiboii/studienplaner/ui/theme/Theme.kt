package de.bananiboii.studienplaner.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppFont
import de.bananiboii.studienplaner.data.AppLook
import de.bananiboii.studienplaner.data.DeviceDesign
import de.bananiboii.studienplaner.data.ThemeColors
import de.bananiboii.studienplaner.data.parseHexColor

/** Farbe der roten Jetzt-Linie und der „entfällt“-Markierung, wie `--now` der Web-App. */
val LocalNowColor = staticCompositionLocalOf<Color?> { null }

/** Haken bei Listen rechts vom Namen, wie `.check-right` der Web-App (`settings.checkSide`). */
val LocalCheckRight = staticCompositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B60),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA7F2E4),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E1),
    onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF456179),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCBE6FF),
    onTertiaryContainer = Color(0xFF001E31),
    background = Color(0xFFF6FAF8),
    onBackground = Color(0xFF171D1B),
    surface = Color(0xFFF6FAF8),
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFDAE5E1),
    onSurfaceVariant = Color(0xFF3F4946),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5F2),
    surfaceContainer = Color(0xFFEAF0ED),
    surfaceContainerHigh = Color(0xFFE4EAE7),
    surfaceContainerHighest = Color(0xFFDEE4E1),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AD5C8),
    onPrimary = Color(0xFF003730),
    primaryContainer = Color(0xFF0B5148),
    onPrimaryContainer = Color(0xFFA7F2E4),
    secondary = Color(0xFFB1CCC6),
    onSecondary = Color(0xFF1C3531),
    secondaryContainer = Color(0xFF334B47),
    onSecondaryContainer = Color(0xFFCCE8E1),
    tertiary = Color(0xFFADCAE5),
    onTertiary = Color(0xFF173349),
    tertiaryContainer = Color(0xFF2F4A61),
    onTertiaryContainer = Color(0xFFCBE6FF),
    background = Color(0xFF0E1514),
    onBackground = Color(0xFFDDE4E1),
    surface = Color(0xFF0E1514),
    onSurface = Color(0xFFDDE4E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    outline = Color(0xFF889390),
    outlineVariant = Color(0xFF3F4946),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    surfaceContainerLowest = Color(0xFF090F0E),
    surfaceContainerLow = Color(0xFF161D1C),
    surfaceContainer = Color(0xFF1A2120),
    surfaceContainerHigh = Color(0xFF252B2A),
    surfaceContainerHighest = Color(0xFF303735),
)

// Eigene Farben für „Papier“ und „Expressiv“, wenn keine Systemfarben (Material You) verfügbar sind.
private val PaperLight = ThemeColors("#8b5a2b", "#f6f3ea", "#fffdf7", "#2b2620", "#75695a", "#b91c1c", "#e2dac9")
private val PaperDark = ThemeColors("#d6a77a", "#1a1612", "#26211b", "#f1e9dc", "#a89a86", "#f87171", "#362f27")
private val ExpressivLight = ThemeColors("#6750a4", "#fbf6e6", "#ffffff", "#1d1b20", "#625b71", "#e11d48", "#e7e0cf")
private val ExpressivDark = ThemeColors("#d0bcff", "#15141a", "#26232e", "#e6e0e9", "#cac4d0", "#f43f5e", "#3b3742")

private val StudienplanerTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
)

private val ExpressiveTypography = Typography(
    displayLarge = StudienplanerTypography.displayLarge,
    displayMedium = StudienplanerTypography.displayMedium,
    displaySmall = StudienplanerTypography.displaySmall,
    headlineLarge = StudienplanerTypography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
    headlineMedium = StudienplanerTypography.headlineMedium,
    headlineSmall = StudienplanerTypography.headlineSmall,
    titleLarge = StudienplanerTypography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 29.sp),
    titleMedium = StudienplanerTypography.titleMedium.copy(fontWeight = FontWeight.Bold),
    titleSmall = StudienplanerTypography.titleSmall,
    bodyLarge = StudienplanerTypography.bodyLarge,
    bodyMedium = StudienplanerTypography.bodyMedium,
    bodySmall = StudienplanerTypography.bodySmall,
    labelLarge = StudienplanerTypography.labelLarge,
    labelMedium = StudienplanerTypography.labelMedium,
    labelSmall = StudienplanerTypography.labelSmall,
)

private val StudienplanerShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val PaperShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(34.dp),
    extraLarge = RoundedCornerShape(42.dp),
)

private fun colorOf(value: String?, fallback: Long): Color = Color(parseHexColor(value) ?: fallback)

/** Schriftfarbe auf der Akzentfläche: die Farbe mit dem höheren Kontrast gewinnt (wie `accentInk` im Web). */
private fun accentInk(accent: Color): Color {
    val lum = accent.luminance()
    val contrastWhite = 1.05f / (lum + 0.05f)
    val contrastDark = (lum + 0.05f) / 0.0616f
    return if (contrastWhite > contrastDark) Color.White else Color(0xFF04211D)
}

/** Baut das Farbschema aus den Farben der Web-App (`accent`, `bg`, `card`, `text`, `muted`, `now`, `line`). */
private fun schemeFromThemeColors(raw: ThemeColors, dark: Boolean): ColorScheme {
    val c = raw.mergedWithDefaults(dark)
    val accent = colorOf(c.accent, 0xFF2DD4BF)
    val bg = colorOf(c.bg, 0xFF0B0D10)
    val card = colorOf(c.card, 0xFF14171C)
    val text = colorOf(c.text, 0xFFEEF1F5)
    val muted = colorOf(c.muted, 0xFF9AA4B2)
    val now = colorOf(c.now, 0xFFF43F5E)
    val line = colorOf(c.line, 0xFF232830)
    val onAccent = accentInk(accent)
    val accentSoft = lerp(card, accent, 0.22f)
    val accentStrong = lerp(card, accent, 0.34f)
    val bar = lerp(bg, card, 0.55f)
    val high = lerp(card, text, if (dark) 0.08f else 0.05f)
    val highest = lerp(card, text, if (dark) 0.14f else 0.09f)
    val errorContainer = lerp(card, now, 0.22f)
    val errorOn = accentInk(now)
    return if (dark) {
        darkColorScheme(
            primary = accent, onPrimary = onAccent, primaryContainer = accentStrong, onPrimaryContainer = text,
            secondary = muted, onSecondary = card, secondaryContainer = accentSoft, onSecondaryContainer = text,
            tertiary = accent, onTertiary = onAccent, tertiaryContainer = accentSoft, onTertiaryContainer = text,
            background = bg, onBackground = text, surface = bg, onSurface = text,
            surfaceVariant = card, onSurfaceVariant = muted,
            outline = line, outlineVariant = line,
            error = now, onError = errorOn, errorContainer = errorContainer, onErrorContainer = text,
            surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = bar,
            surfaceContainerHigh = high, surfaceContainerHighest = highest,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onAccent, primaryContainer = accentStrong, onPrimaryContainer = text,
            secondary = muted, onSecondary = card, secondaryContainer = accentSoft, onSecondaryContainer = text,
            tertiary = accent, onTertiary = onAccent, tertiaryContainer = accentSoft, onTertiaryContainer = text,
            background = bg, onBackground = text, surface = bg, onSurface = text,
            surfaceVariant = card, onSurfaceVariant = muted,
            outline = line, outlineVariant = line,
            error = now, onError = errorOn, errorContainer = errorContainer, onErrorContainer = text,
            surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = bar,
            surfaceContainerHigh = high, surfaceContainerHighest = highest,
        )
    }
}

private fun fontFamilyFor(font: AppFont): FontFamily = when (font) {
    AppFont.INTER -> FontFamily(Font(R.font.inter))
    AppFont.SYSTEM -> FontFamily.SansSerif
    AppFont.SERIF -> FontFamily(Font(R.font.source_serif))
    AppFont.ROUNDED -> FontFamily(Font(R.font.nunito))
}

private fun Typography.withFontFamily(fontFamily: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = fontFamily),
    displayMedium = displayMedium.copy(fontFamily = fontFamily),
    displaySmall = displaySmall.copy(fontFamily = fontFamily),
    headlineLarge = headlineLarge.copy(fontFamily = fontFamily),
    headlineMedium = headlineMedium.copy(fontFamily = fontFamily),
    headlineSmall = headlineSmall.copy(fontFamily = fontFamily),
    titleLarge = titleLarge.copy(fontFamily = fontFamily),
    titleMedium = titleMedium.copy(fontFamily = fontFamily),
    titleSmall = titleSmall.copy(fontFamily = fontFamily),
    bodyLarge = bodyLarge.copy(fontFamily = fontFamily),
    bodyMedium = bodyMedium.copy(fontFamily = fontFamily),
    bodySmall = bodySmall.copy(fontFamily = fontFamily),
    labelLarge = labelLarge.copy(fontFamily = fontFamily),
    labelMedium = labelMedium.copy(fontFamily = fontFamily),
    labelSmall = labelSmall.copy(fontFamily = fontFamily),
)

@Composable
fun StudienplanerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    design: DeviceDesign = DeviceDesign(),
    font: AppFont = AppFont.INTER,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val look = design.look
    val stored = design.colors.forMode(darkTheme)
    val hasCustom = !stored.isEmpty()
    val canDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val palette: ThemeColors = when {
        hasCustom -> stored
        look == AppLook.PAPIER -> if (darkTheme) PaperDark else PaperLight
        look == AppLook.EXPRESSIV -> if (darkTheme) ExpressivDark else ExpressivLight
        else -> if (darkTheme) ThemeColors.DARK_DEFAULTS else ThemeColors.LIGHT_DEFAULTS
    }
    val colorScheme: ColorScheme = when {
        hasCustom -> schemeFromThemeColors(stored, darkTheme)
        look == AppLook.PAPIER -> schemeFromThemeColors(palette, darkTheme)
        look == AppLook.EXPRESSIV && !canDynamic -> schemeFromThemeColors(palette, darkTheme)
        canDynamic -> if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        look == AppLook.M3 -> if (darkTheme) darkColorScheme() else lightColorScheme()
        darkTheme -> DarkColors
        else -> LightColors
    }
    val shapes = when (look) {
        AppLook.PAPIER -> PaperShapes
        AppLook.EXPRESSIV -> ExpressiveShapes
        else -> StudienplanerShapes
    }
    val baseTypography = if (look == AppLook.EXPRESSIV) ExpressiveTypography else StudienplanerTypography
    val typography = baseTypography.withFontFamily(fontFamilyFor(font))
    val nowColor = Color(parseHexColor(palette.now) ?: if (darkTheme) 0xFFF43F5E else 0xFFE11D48)
    CompositionLocalProvider(LocalNowColor provides nowColor) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
