package app.phosphor.tracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.R
import app.phosphor.tracker.data.PhosphorThemeMode

@Immutable
data class PhosphorPalette(
    val mode: PhosphorThemeMode,
    val isLight: Boolean,
    val bgResId: Int,
    val bgDeep: Color,
    val bgScrim: Color,
    val bgPanel: Color,         // Frosted translucent surface over background scene!
    val bgPanelHeader: Color,
    val bgElevated: Color,
    val bgInput: Color,
    val border: Color,
    val borderBright: Color,
    val accent: Color,
    val accentDim: Color,
    val accentMuted: Color,
    val accentGlow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val warn: Color,
    val danger: Color,
    val info: Color,
    val onAccent: Color,
    val gridLine: Color,
    val targetFill: Color,
    val particleColor: Color
)

fun paletteFor(mode: PhosphorThemeMode): PhosphorPalette = when (mode) {
    // Screenshot #1 — Sakura Night (blossoms + hot pink on frosted plum-charcoal glass)
    PhosphorThemeMode.SAKURA -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_sakura,
        bgDeep = Color(0xFF140D12),
        bgScrim = Color(0x55140C12),
        bgPanel = Color(0xD61A1418),
        bgPanelHeader = Color(0xE0231B20),
        bgElevated = Color(0xE8281E24),
        bgInput = Color(0xCC110C10),
        border = Color(0xFF47333F),
        borderBright = Color(0xFFFF3E8E),
        accent = Color(0xFFFF3E8E),
        accentDim = Color(0xFFC22D6D),
        accentMuted = Color(0x38FF3E8E),
        accentGlow = Color(0x66FF3E8E),
        textPrimary = Color(0xFFF9F1F4),
        textSecondary = Color(0xFFC4B2BA),
        textMuted = Color(0xFF8A757F),
        warn = Color(0xFFF6B74E),
        danger = Color(0xFFFF5964),
        info = Color(0xFF7AD7F0),
        onAccent = Color(0xFF14060C),
        gridLine = Color(0x44FFFFFF),
        targetFill = Color(0x20FF3E8E),
        particleColor = Color(0xFFFF9EC7)
    )
    // Screenshot #6 — Emerald Forest (misty pines + glowing emerald)
    PhosphorThemeMode.FOREST -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_forest,
        bgDeep = Color(0xFF07110D),
        bgScrim = Color(0x5006120D),
        bgPanel = Color(0xD60C1813),
        bgPanelHeader = Color(0xE011221B),
        bgElevated = Color(0xE813261E),
        bgInput = Color(0xCC07100C),
        border = Color(0xFF234535),
        borderBright = Color(0xFF34D380),
        accent = Color(0xFF3DFF8F),
        accentDim = Color(0xFF1FAA61),
        accentMuted = Color(0x333DFF8F),
        accentGlow = Color(0x663DFF8F),
        textPrimary = Color(0xFFF0FAF4),
        textSecondary = Color(0xFFA8C6B5),
        textMuted = Color(0xFF6B8E7A),
        warn = Color(0xFFF6B74E),
        danger = Color(0xFFFF5D73),
        info = Color(0xFF47E5FF),
        onAccent = Color(0xFF04140B),
        gridLine = Color(0x2856D693),
        targetFill = Color(0x223DFF8F),
        particleColor = Color(0xFF7CFFAE)
    )
    // Screenshot #8 — Midnight Rain (pixel night city + crisp white & charcoal)
    PhosphorThemeMode.MIDNIGHT -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_midnight,
        bgDeep = Color(0xFF090A0C),
        bgScrim = Color(0x45050608),
        bgPanel = Color(0xDA0F1114),
        bgPanelHeader = Color(0xE416191E),
        bgElevated = Color(0xEA1B1F25),
        bgInput = Color(0xCC080A0D),
        border = Color(0xFF30353D),
        borderBright = Color(0xFFBFC8D4),
        accent = Color(0xFFF2F5F8),
        accentDim = Color(0xFF9EA7B3),
        accentMuted = Color(0x29FFFFFF),
        accentGlow = Color(0x55FFFFFF),
        textPrimary = Color(0xFFF7F9FC),
        textSecondary = Color(0xFFB5BDC8),
        textMuted = Color(0xFF737B87),
        warn = Color(0xFFF6B74E),
        danger = Color(0xFFFF5E6C),
        info = Color(0xFF8CC5FF),
        onAccent = Color(0xFF0A0B0D),
        gridLine = Color(0x28FFFFFF),
        targetFill = Color(0x18FFFFFF),
        particleColor = Color(0xFFC7D3E3)
    )
    // Screenshot #9 — Winter Cabin (pixel snowy pines & cabin + berry red accent)
    PhosphorThemeMode.WINTER -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_winter,
        bgDeep = Color(0xFF0E1520),
        bgScrim = Color(0x3D0B121C),
        bgPanel = Color(0xDA131B26),
        bgPanelHeader = Color(0xE4192331),
        bgElevated = Color(0xEA1E2B3B),
        bgInput = Color(0xCC0D131B),
        border = Color(0xFF2D3E54),
        borderBright = Color(0xFFFF4658),
        accent = Color(0xFFFF4658),
        accentDim = Color(0xFFC23241),
        accentMuted = Color(0x30FF4658),
        accentGlow = Color(0x66FF4658),
        textPrimary = Color(0xFFF2F6FC),
        textSecondary = Color(0xFFB0BFD3),
        textMuted = Color(0xFF74869E),
        warn = Color(0xFFF6C256),
        danger = Color(0xFFFF6677),
        info = Color(0xFF7CC8FF),
        onAccent = Color(0xFFFFFFFF),
        gridLine = Color(0x28B8D0F0),
        targetFill = Color(0x227CC8FF),
        particleColor = Color(0xFFFFFFFF)
    )
    // Screenshot #7 — Daylight Pixel City (CLEAN LIGHT MODE! Crisp black ink on frosted white glass)
    PhosphorThemeMode.DAYLIGHT -> PhosphorPalette(
        mode = mode, isLight = true, bgResId = R.drawable.bg_daylight,
        bgDeep = Color(0xFFE4E7EB),
        bgScrim = Color(0x20FFFFFF),
        bgPanel = Color(0xE6F7F8FA),
        bgPanelHeader = Color(0xF0ECEEF2),
        bgElevated = Color(0xF2FFFFFF),
        bgInput = Color(0xF0FFFFFF),
        border = Color(0xFF3E444D),
        borderBright = Color(0xFF14161A),
        accent = Color(0xFF14161A),
        accentDim = Color(0xFF3C424A),
        accentMuted = Color(0x1814161A),
        accentGlow = Color(0x3014161A),
        textPrimary = Color(0xFF121418),
        textSecondary = Color(0xFF474E57),
        textMuted = Color(0xFF717985),
        warn = Color(0xFFA86508),
        danger = Color(0xFFC62828),
        info = Color(0xFF165B8A),
        onAccent = Color(0xFFFFFFFF),
        gridLine = Color(0x2214161A),
        targetFill = Color(0x181A8A55),
        particleColor = Color(0xFF6B737E)
    )
    // Screenshot #2 — Golden Dusk / Sunset (warm peach-coral on plum-slate glass)
    PhosphorThemeMode.SUNSET -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_sunset,
        bgDeep = Color(0xFF17121E),
        bgScrim = Color(0x4D17111F),
        bgPanel = Color(0xD6211A29),
        bgPanelHeader = Color(0xE02A2134),
        bgElevated = Color(0xE830263B),
        bgInput = Color(0xCC16111D),
        border = Color(0xFF4B3D54),
        borderBright = Color(0xFFFF8F6B),
        accent = Color(0xFFFF8F6B),
        accentDim = Color(0xFFC4684B),
        accentMuted = Color(0x30FF8F6B),
        accentGlow = Color(0x66FF8F6B),
        textPrimary = Color(0xFFFAF2EF),
        textSecondary = Color(0xFFC8B6BE),
        textMuted = Color(0xFF8C7986),
        warn = Color(0xFFF6C25E),
        danger = Color(0xFFFF5E6D),
        info = Color(0xFF89C4FF),
        onAccent = Color(0xFF1A0D09),
        gridLine = Color(0x28FFD0BF),
        targetFill = Color(0x22FF8F6B),
        particleColor = Color(0xFFFFCBA8)
    )
    // Screenshot #3 — Deep Ocean (cyan-blue on twilight teal glass)
    PhosphorThemeMode.OCEAN -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_ocean,
        bgDeep = Color(0xFF07131A),
        bgScrim = Color(0x4D06141C),
        bgPanel = Color(0xD60C1F28),
        bgPanelHeader = Color(0xE0112935),
        bgElevated = Color(0xE814303E),
        bgInput = Color(0xCC07151C),
        border = Color(0xFF214A5C),
        borderBright = Color(0xFF2ED8FF),
        accent = Color(0xFF2ED8FF),
        accentDim = Color(0xFF1B9CB8),
        accentMuted = Color(0x2E2ED8FF),
        accentGlow = Color(0x662ED8FF),
        textPrimary = Color(0xFFEFF9FD),
        textSecondary = Color(0xFFA2C4D2),
        textMuted = Color(0xFF648897),
        warn = Color(0xFFF6C25E),
        danger = Color(0xFFFF5F73),
        info = Color(0xFF62F0B2),
        onAccent = Color(0xFF03151B),
        gridLine = Color(0x2856DAFF),
        targetFill = Color(0x222ED8FF),
        particleColor = Color(0xFF9EEBFF)
    )
    // Screenshot #4 — Crimson Alley (vivid crimson on dark oxblood glass)
    PhosphorThemeMode.CRIMSON -> PhosphorPalette(
        mode = mode, isLight = false, bgResId = R.drawable.bg_crimson,
        bgDeep = Color(0xFF13090B),
        bgScrim = Color(0x52140709),
        bgPanel = Color(0xD81B0E11),
        bgPanelHeader = Color(0xE2241317),
        bgElevated = Color(0xEA2B161B),
        bgInput = Color(0xCC12080A),
        border = Color(0xFF522A31),
        borderBright = Color(0xFFFF3040),
        accent = Color(0xFFFF3040),
        accentDim = Color(0xFFC2212E),
        accentMuted = Color(0x32FF3040),
        accentGlow = Color(0x66FF3040),
        textPrimary = Color(0xFFFBF0F1),
        textSecondary = Color(0xFFCBAEB2),
        textMuted = Color(0xFF8C6B70),
        warn = Color(0xFFF6B74E),
        danger = Color(0xFFFF5563),
        info = Color(0xFF7AD7F0),
        onAccent = Color(0xFFFFFFFF),
        gridLine = Color(0x28FF7A85),
        targetFill = Color(0x22FF3040),
        particleColor = Color(0xFFFF6D78)
    )
}

val LocalPhosphorPalette = staticCompositionLocalOf { paletteFor(PhosphorThemeMode.FOREST) }

val MonoTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 32.sp, fontFeatureSettings = "tnum"),
    headlineMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 22.sp, fontFeatureSettings = "tnum"),
    titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.6.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.5.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, lineHeight = 15.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, letterSpacing = 0.7.sp)
)

@Composable
fun PhosphorTheme(
    mode: PhosphorThemeMode,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(mode)
    val cs = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accentDim,
            background = palette.bgDeep,
            surface = palette.bgPanel,
            surfaceVariant = palette.bgElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accentDim,
            background = palette.bgDeep,
            surface = palette.bgPanel,
            surfaceVariant = palette.bgElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger
        )
    }
    CompositionLocalProvider(LocalPhosphorPalette provides palette) {
        MaterialTheme(
            colorScheme = cs,
            typography = MonoTypography,
            content = content
        )
    }
}
