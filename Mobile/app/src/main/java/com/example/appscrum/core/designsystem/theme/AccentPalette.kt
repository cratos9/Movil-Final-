package com.example.appscrum.core.designsystem.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color

enum class AccentColor {
    RED, BLUE, CYAN, PURPLE, BROWN, GREEN, ORANGE, PINK
}

data class AccentPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val quaternary: Color
)

object AccentPalettes {

    val Red = AccentPalette(
        Color(0xFFB4233D),
        Color(0xFFE53958),
        Color(0xFFFF6B81),
        Color(0xFFFFE4E9)
    )

    val Blue = AccentPalette(
        Color(0xFF1746A2),
        Color(0xFF2563EB),
        Color(0xFF5B8DEF),
        Color(0xFFE2ECFF)
    )

    val Cyan = AccentPalette(
        Color(0xFF087E8B),
        Color(0xFF0E9FB0),
        Color(0xFF36C5D2),
        Color(0xFFDDF8FA)
    )

    val Purple = AccentPalette(
        Color(0xFF5A03AF),
        Color(0xFF8514FF),
        Color(0xFF8D3BFF),
        Color(0xFFECE4FF)
    )

    val Brown = AccentPalette(
        Color(0xFF68452F),
        Color(0xFF8B5E3C),
        Color(0xFFB9855D),
        Color(0xFFF2E6DC)
    )

    val Green = AccentPalette(
        Color(0xFF066B4B),
        Color(0xFF07875C),
        Color(0xFF35B889),
        Color(0xFFDDF5EA)
    )

    val Orange = AccentPalette(
        Color(0xFFA94F0B),
        Color(0xFFC96A16),
        Color(0xFFF08B36),
        Color(0xFFFFF0DF)
    )

    val Pink = AccentPalette(
        Color(0xFF982052),
        Color(0xFFC02670),
        Color(0xFFE45A9B),
        Color(0xFFFCE4F0)
    )

    fun get(color: AccentColor): AccentPalette =
        when (color) {
            AccentColor.RED -> Red
            AccentColor.BLUE -> Blue
            AccentColor.CYAN -> Cyan
            AccentColor.PURPLE -> Purple
            AccentColor.BROWN -> Brown
            AccentColor.GREEN -> Green
            AccentColor.ORANGE -> Orange
            AccentColor.PINK -> Pink
        }
}

val LocalWorkflowAccent = staticCompositionLocalOf {
    AccentPalettes.Purple
}

val MaterialTheme.workflowAccent: AccentPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalWorkflowAccent.current