package com.panel2.launcher

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Colours for the GNOME 2 style panels and menus. */
data class PanelColors(
    val panelTop: Color,
    val panelBottom: Color,
    val panelEdge: Color,
    val text: Color,
    val dimText: Color,
    val iconTint: Color,
    val menu: Color,
    val menuText: Color,
    val menuBorder: Color,
    val highlight: Color,
    val highlightText: Color,
    val button: Color,
    val buttonActive: Color,
    val buttonBorder: Color,
    val isDark: Boolean,
)

fun panelColors(dark: Boolean, accent: Color, opacity: Float): PanelColors {
    val a = opacity.coerceIn(0.3f, 1f)
    return if (dark) {
        PanelColors(
            panelTop = Color(0xFF474B4D).copy(alpha = a),
            panelBottom = Color(0xFF2C2F30).copy(alpha = a),
            panelEdge = Color(0xFF151718),
            text = Color(0xFFEEEEEC),
            dimText = Color(0xFFA3A7A8),
            iconTint = lerp(accent, Color.White, 0.45f),
            menu = Color(0xFF33373A),
            menuText = Color(0xFFEEEEEC),
            menuBorder = Color(0xFF151718),
            highlight = lerp(accent, Color.White, 0.1f),
            highlightText = Color.White,
            button = Color(0x1FFFFFFF),
            buttonActive = Color(0x66000000),
            buttonBorder = Color(0x55000000),
            isDark = true,
        )
    } else {
        PanelColors(
            panelTop = Color(0xFFF5F4F2).copy(alpha = a),
            panelBottom = Color(0xFFD9D6D1).copy(alpha = a),
            panelEdge = Color(0xFFA19D97),
            text = Color(0xFF2E3436),
            dimText = Color(0xFF6B7072),
            iconTint = accent,
            menu = Color(0xFFFAFAF9),
            menuText = Color(0xFF2E3436),
            menuBorder = Color(0xFF9E9A94),
            highlight = accent,
            highlightText = Color.White,
            button = Color(0x40FFFFFF),
            buttonActive = Color(0x2E000000),
            buttonBorder = Color(0x40000000),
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
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
