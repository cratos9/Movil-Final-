package com.example.appscrum.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun WorkflowTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, accentColor: AccentColor = AccentColor.RED, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()

    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val accent = AccentPalettes.get(accentColor)
    val colorScheme = workflowColorScheme(isDark = isDark, accent = AccentPalettes.get(accentColor))

    MaterialTheme(colorScheme = colorScheme, typography = WorkflowTypography, shapes = WorkflowShapes) {
        CompositionLocalProvider(LocalWorkflowAccent provides accent, content = content)
    }
}