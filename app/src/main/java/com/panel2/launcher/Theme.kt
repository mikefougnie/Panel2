package com.panel2.launcher

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** DejaVu Sans, the default GNOME 2 desktop font. */
val DejaVuSans = FontFamily(
    Font(R.font.dejavu_sans, FontWeight.Normal),
    Font(R.font.dejavu_sans_bold, FontWeight.Bold),
)

/** Colours modelled on the Clearlooks theme GNOME 2 shipped with. */
data class PanelColors(
    val panelTop: Color,
    val panelBottom: Color,
    val panelEdge: Color,
    val panelHighlight: Color,
    val text: Color,
    val dimText: Color,
    val iconTint: Color,
    val menu: Color,
    val menuText: Color,
    val menuBorder: Color,
    val highlight: Color,
    val highlightTop: Color,
    val highlightBorder: Color,
    val highlightText: Color,
    val buttonTop: Color,
    val buttonBottom: Color,
    val buttonActiveTop: Color,
    val buttonActiveBottom: Color,
    val buttonBorder: Color,
    val isDark: Boolean,
)

fun panelColors(dark: Boolean, accent: Color, opacity: Float): PanelColors {
    val a = opacity.coerceIn(0.3f, 1f)
    return if (dark) {
        val hl = lerp(accent, Color.White, 0.1f)
        PanelColors(
            panelTop = Color(0xFF4A4E50).copy(alpha = a),
            panelBottom = Color(0xFF2E3132).copy(alpha = a),
            panelEdge = Color(0xFF131415),
            panelHighlight = Color(0x22FFFFFF),
            text = Color(0xFFEEEEEC),
            dimText = Color(0xFFA3A7A8),
            iconTint = lerp(accent, Color.White, 0.45f),
            menu = Color(0xFF34383A),
            menuText = Color(0xFFEEEEEC),
            menuBorder = Color(0xFF131415),
            highlight = hl,
            highlightTop = lerp(hl, Color.White, 0.25f),
            highlightBorder = lerp(hl, Color.Black, 0.35f),
            highlightText = Color.White,
            buttonTop = Color(0xFF5A5E60),
            buttonBottom = Color(0xFF404446),
            buttonActiveTop = Color(0xFF242628),
            buttonActiveBottom = Color(0xFF34383A),
            buttonBorder = Color(0xFF151617),
            isDark = true,
        )
    } else {
        PanelColors(
            panelTop = Color(0xFFF4F3F2).copy(alpha = a),
            panelBottom = Color(0xFFDBD8D3).copy(alpha = a),
            panelEdge = Color(0xFF9F9B95),
            panelHighlight = Color(0xCCFFFFFF),
            text = Color(0xFF1F2223),
            dimText = Color(0xFF6B7072),
            iconTint = accent,
            menu = Color(0xFFFCFCFB),
            menuText = Color(0xFF1F2223),
            menuBorder = Color(0xFF9C9891),
            highlight = accent,
            highlightTop = lerp(accent, Color.White, 0.3f),
            highlightBorder = lerp(accent, Color.Black, 0.25f),
            highlightText = Color.White,
            buttonTop = Color(0xFFFDFDFC),
            buttonBottom = Color(0xFFE3E0DB),
            buttonActiveTop = Color(0xFFC9C5BF),
            buttonActiveBottom = Color(0xFFDCD9D4),
            buttonBorder = Color(0xFF8F8B85),
            isDark = false,
        )
    }
}

val LocalPanelColors = staticCompositionLocalOf { panelColors(false, Color(0xFF3465A4), 1f) }

@Composable
fun isDarkFor(settings: PanelSettings): Boolean = when (settings.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

private fun dejaVuTypography(): Typography {
    val t = Typography()
    return t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = DejaVuSans),
        displayMedium = t.displayMedium.copy(fontFamily = DejaVuSans),
        displaySmall = t.displaySmall.copy(fontFamily = DejaVuSans),
        headlineLarge = t.headlineLarge.copy(fontFamily = DejaVuSans),
        headlineMedium = t.headlineMedium.copy(fontFamily = DejaVuSans),
        headlineSmall = t.headlineSmall.copy(fontFamily = DejaVuSans),
        titleLarge = t.titleLarge.copy(fontFamily = DejaVuSans),
        titleMedium = t.titleMedium.copy(fontFamily = DejaVuSans),
        titleSmall = t.titleSmall.copy(fontFamily = DejaVuSans),
        bodyLarge = t.bodyLarge.copy(fontFamily = DejaVuSans),
        bodyMedium = t.bodyMedium.copy(fontFamily = DejaVuSans),
        bodySmall = t.bodySmall.copy(fontFamily = DejaVuSans),
        labelLarge = t.labelLarge.copy(fontFamily = DejaVuSans),
        labelMedium = t.labelMedium.copy(fontFamily = DejaVuSans),
        labelSmall = t.labelSmall.copy(fontFamily = DejaVuSans),
    )
}

private val Panel2Typography = dejaVuTypography()

@Composable
fun Panel2Theme(settings: PanelSettings, content: @Composable () -> Unit) {
    val dark = isDarkFor(settings)
    val accent = Color(settings.accent.argb)
    val scheme = if (dark) {
        darkColorScheme(
            primary = lerp(accent, Color.White, 0.4f),
            secondary = lerp(accent, Color.White, 0.55f),
        )
    } else {
        lightColorScheme(primary = accent, secondary = accent)
    }
    CompositionLocalProvider(LocalPanelColors provides panelColors(dark, accent, settings.panelOpacity)) {
        MaterialTheme(colorScheme = scheme, typography = Panel2Typography, content = content)
    }
}
