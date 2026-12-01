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

/** Colours for the panels and menus. Flat themes use the same colour for top and bottom. */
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

private const val CLEARLOOKS_BLUE = 0xFF86ABD9
private const val BREEZE_BLUE = 0xFF3DAEE9
private const val KALI_BLUE = 0xFF367BF0
private const val PARROT_TEAL = 0xFF1EB6A6

enum class ThemeLook { CLEARLOOKS, BREEZE, BREEZE_DARK, KALI, PARROT }

fun lookFor(dark: Boolean, s: PanelSettings): ThemeLook = when {
    dark -> when (s.darkStyle) {
        DarkStyle.KALI -> ThemeLook.KALI
        DarkStyle.PARROT -> ThemeLook.PARROT
        DarkStyle.BREEZE_DARK -> ThemeLook.BREEZE_DARK
    }
    s.lightStyle == LightStyle.BREEZE -> ThemeLook.BREEZE
    else -> ThemeLook.CLEARLOOKS
}

fun accentFor(look: ThemeLook, accent: Accent): Color =
    if (accent == Accent.AUTO) {
        Color(
            when (look) {
                ThemeLook.CLEARLOOKS -> CLEARLOOKS_BLUE
                ThemeLook.KALI -> KALI_BLUE
                ThemeLook.PARROT -> PARROT_TEAL
                else -> BREEZE_BLUE
            }
        )
    } else {
        Color(accent.argb)
    }

fun panelColors(look: ThemeLook, accent: Color, opacity: Float): PanelColors {
    val a = opacity.coerceIn(0.3f, 1f)
    return when (look) {
        // GNOME 2's Clearlooks: soft vertical gradients and bevelled edges.
        ThemeLook.CLEARLOOKS -> PanelColors(
            panelTop = Color(0xFFF4F3F2).copy(alpha = a),
            panelBottom = Color(0xFFDBD8D3).copy(alpha = a),
            panelEdge = Color(0xFF9F9B95),
            panelHighlight = Color(0xCCFFFFFF),
            text = Color(0xFF1F2223),
            dimText = Color(0xFF6B7072),
            iconTint = lerp(accent, Color.Black, 0.25f),
            menu = Color(0xFFFCFCFB),
            menuText = Color(0xFF1F2223),
            menuBorder = Color(0xFF9C9891),
            highlight = lerp(accent, Color.Black, 0.12f),
            highlightTop = lerp(accent, Color.White, 0.3f),
            highlightBorder = lerp(accent, Color.Black, 0.35f),
            highlightText = Color.White,
            buttonTop = Color(0xFFFDFDFC),
            buttonBottom = Color(0xFFE3E0DB),
            buttonActiveTop = Color(0xFFC9C5BF),
            buttonActiveBottom = Color(0xFFDCD9D4),
            buttonBorder = Color(0xFF8F8B85),
            isDark = false,
        )
        // KDE Breeze: flat surfaces, thin borders, bright blue selection.
        ThemeLook.BREEZE -> PanelColors(
            panelTop = Color(0xFFEFF0F1).copy(alpha = a),
            panelBottom = Color(0xFFEFF0F1).copy(alpha = a),
            panelEdge = Color(0xFFBDC3C7),
            panelHighlight = Color(0x00FFFFFF),
            text = Color(0xFF232627),
            dimText = Color(0xFF7F8C8D),
            iconTint = lerp(accent, Color.Black, 0.2f),
            menu = Color(0xFFFCFCFC),
            menuText = Color(0xFF232627),
            menuBorder = Color(0xFFBDC3C7),
            highlight = accent,
            highlightTop = accent,
            highlightBorder = accent,
            highlightText = Color.White,
            buttonTop = Color(0xFFFCFCFC),
            buttonBottom = Color(0xFFFCFCFC),
            buttonActiveTop = lerp(Color(0xFFFCFCFC), accent, 0.25f),
            buttonActiveBottom = lerp(Color(0xFFFCFCFC), accent, 0.25f),
            buttonBorder = Color(0xFFBDC3C7),
            isDark = false,
        )
        // Kali Linux: near-black panels and menus, Kali blue selection.
        ThemeLook.KALI -> darkPanel(
            accent, a,
            panel = Color(0xFF111316), menu = Color(0xFF1A1D21), border = Color(0xFF2C3036),
            button = Color(0xFF1E2227), text = Color(0xFFE6E8EB), dim = Color(0xFF8A9099),
        )
        // Parrot OS: charcoal panels and menus, teal selection.
        ThemeLook.PARROT -> darkPanel(
            accent, a,
            panel = Color(0xFF151515), menu = Color(0xFF1E1E1E), border = Color(0xFF303030),
            button = Color(0xFF232323), text = Color(0xFFE2E2E2), dim = Color(0xFF8E8E8E),
        )
        ThemeLook.BREEZE_DARK -> PanelColors(
            panelTop = Color(0xFF31363B).copy(alpha = a),
            panelBottom = Color(0xFF31363B).copy(alpha = a),
            panelEdge = Color(0xFF1B1E20),
            panelHighlight = Color(0x00FFFFFF),
            text = Color(0xFFEFF0F1),
            dimText = Color(0xFFA1A9B1),
            iconTint = lerp(accent, Color.White, 0.15f),
            menu = Color(0xFF232629),
            menuText = Color(0xFFEFF0F1),
            menuBorder = Color(0xFF4D5257),
            highlight = accent,
            highlightTop = accent,
            highlightBorder = accent,
            highlightText = Color.White,
            buttonTop = Color(0xFF3B4045),
            buttonBottom = Color(0xFF3B4045),
            buttonActiveTop = lerp(Color(0xFF31363B), accent, 0.35f),
            buttonActiveBottom = lerp(Color(0xFF31363B), accent, 0.35f),
            buttonBorder = Color(0xFF5A6066),
            isDark = true,
        )
    }
}

private fun darkPanel(
    accent: Color, alpha: Float,
    panel: Color, menu: Color, border: Color, button: Color, text: Color, dim: Color,
) = PanelColors(
    panelTop = panel.copy(alpha = alpha),
    panelBottom = panel.copy(alpha = alpha),
    panelEdge = Color.Black,
    panelHighlight = Color(0x00FFFFFF),
    text = text,
    dimText = dim,
    iconTint = lerp(accent, Color.White, 0.2f),
    menu = menu,
    menuText = text,
    menuBorder = border,
    highlight = accent,
    highlightTop = accent,
    highlightBorder = accent,
    highlightText = Color.White,
    buttonTop = button,
    buttonBottom = button,
    buttonActiveTop = lerp(panel, accent, 0.35f),
    buttonActiveBottom = lerp(panel, accent, 0.35f),
    buttonBorder = border,
    isDark = true,
)

val LocalPanelColors = staticCompositionLocalOf {
    panelColors(ThemeLook.CLEARLOOKS, Color(CLEARLOOKS_BLUE), 1f)
}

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
    val look = lookFor(dark, settings)
    val accent = accentFor(look, settings.accent)
    val scheme = when (look) {
        ThemeLook.KALI, ThemeLook.PARROT -> {
            val kali = look == ThemeLook.KALI
            darkColorScheme(
                primary = accent,
                onPrimary = Color.White,
                secondary = accent,
                background = Color(if (kali) 0xFF111316 else 0xFF151515),
                surface = Color(if (kali) 0xFF111316 else 0xFF151515),
                surfaceVariant = Color(if (kali) 0xFF1E2227 else 0xFF232323),
                surfaceContainer = Color(if (kali) 0xFF1A1D21 else 0xFF1E1E1E),
                surfaceContainerHigh = Color(if (kali) 0xFF1E2227 else 0xFF232323),
                surfaceContainerHighest = Color(if (kali) 0xFF262A30 else 0xFF2A2A2A),
                onBackground = Color(0xFFE6E8EB),
                onSurface = Color(0xFFE6E8EB),
                onSurfaceVariant = Color(0xFF9AA0A8),
                outline = Color(if (kali) 0xFF3A3F46 else 0xFF3C3C3C),
            )
        }
        ThemeLook.BREEZE_DARK -> darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            background = Color(0xFF31363B),
            surface = Color(0xFF31363B),
            surfaceVariant = Color(0xFF3B4045),
            surfaceContainer = Color(0xFF2A2E32),
            surfaceContainerHigh = Color(0xFF3B4045),
            surfaceContainerHighest = Color(0xFF43494F),
            onBackground = Color(0xFFEFF0F1),
            onSurface = Color(0xFFEFF0F1),
            onSurfaceVariant = Color(0xFFA1A9B1),
            outline = Color(0xFF5A6066),
        )
        ThemeLook.BREEZE -> lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            background = Color(0xFFEFF0F1),
            surface = Color(0xFFEFF0F1),
            surfaceVariant = Color(0xFFE3E5E7),
            surfaceContainer = Color(0xFFFCFCFC),
            surfaceContainerHigh = Color(0xFFFCFCFC),
            surfaceContainerHighest = Color(0xFFF4F5F6),
            onBackground = Color(0xFF232627),
            onSurface = Color(0xFF232627),
            outline = Color(0xFFBDC3C7),
        )
        ThemeLook.CLEARLOOKS -> lightColorScheme(
            primary = lerp(accent, Color.Black, 0.3f),
            onPrimary = Color.White,
            secondary = lerp(accent, Color.Black, 0.3f),
            background = Color(0xFFEDECEB),
            surface = Color(0xFFEDECEB),
            surfaceVariant = Color(0xFFDCD9D4),
            surfaceContainer = Color(0xFFFCFCFB),
            surfaceContainerHigh = Color(0xFFFCFCFB),
            surfaceContainerHighest = Color(0xFFF4F3F2),
            onBackground = Color(0xFF1F2223),
            onSurface = Color(0xFF1F2223),
            outline = Color(0xFF9C9891),
        )
    }
    CompositionLocalProvider(LocalPanelColors provides panelColors(look, accent, settings.panelOpacity)) {
        MaterialTheme(colorScheme = scheme, typography = Panel2Typography, content = content)
    }
}
