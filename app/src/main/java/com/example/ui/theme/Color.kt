package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// CodeStudio Dark Palette (VS Code / GitHub Dark Inspired)
val DarkBackground = Color(0xFF0D1117)
val DarkSidebar = Color(0xFF161B22)
val DarkSurfaceElevated = Color(0xFF1F242D)
val DarkBorder = Color(0xFF30363D)
val DarkAccentBlue = Color(0xFF3794FF)
val DarkSuccessGreen = Color(0xFF3FB950)
val DarkWarningAmber = Color(0xFFD29922)
val DarkErrorRed = Color(0xFFF85149)
val DarkTextPrimary = Color(0xFFE6EDF3)
val DarkTextMuted = Color(0xFF8B949E)

// CodeStudio Light Palette
val LightBackground = Color(0xFFFFFFFF)
val LightSidebar = Color(0xFFF6F8FA)
val LightSurfaceElevated = Color(0xFFEFF2F5)
val LightBorder = Color(0xFFD0D7DE)
val LightAccentBlue = Color(0xFF0969DA)
val LightSuccessGreen = Color(0xFF1A7F37)
val LightWarningAmber = Color(0xFF9A6700)
val LightErrorRed = Color(0xFFCF222E)
val LightTextPrimary = Color(0xFF1F2328)
val LightTextMuted = Color(0xFF656D76)

@Immutable
data class SyntaxColorPalette(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val function: Color,
    val typeOrTag: Color,
    val operatorOrPunctuation: Color,
    val gutterText: Color,
    val activeLineBackground: Color,
    val terminalBackground: Color
)

val DarkSyntaxColors = SyntaxColorPalette(
    keyword = Color(0xFFFF7B72),
    string = Color(0xFFA5D6FF),
    comment = Color(0xFF8B949E),
    number = Color(0xFF79C0FF),
    function = Color(0xFFD2A8FF),
    typeOrTag = Color(0xFF7EE787),
    operatorOrPunctuation = Color(0xFFC9D1D9),
    gutterText = Color(0xFF6E7681),
    activeLineBackground = Color(0xFF161B22),
    terminalBackground = Color(0xFF090C10)
)

val LightSyntaxColors = SyntaxColorPalette(
    keyword = Color(0xFFCF222E),
    string = Color(0xFF0A3069),
    comment = Color(0xFF6E7781),
    number = Color(0xFF0550AE),
    function = Color(0xFF8250DF),
    typeOrTag = Color(0xFF116329),
    operatorOrPunctuation = Color(0xFF24292F),
    gutterText = Color(0xFF8C959F),
    activeLineBackground = Color(0xFFF6F8FA),
    terminalBackground = Color(0xFFF6F8FA)
)

val LocalSyntaxColors = staticCompositionLocalOf { DarkSyntaxColors }
