package com.example.appscrum.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val DarkBackground = Color(0xFF0B0D12)
private val DarkSurface = Color(0xFF11151D)
private val DarkCard = Color(0xFF181E29)
private val DarkElevated = Color(0xFF202735)
private val DarkBorder = Color(0xFF2A3342)

private val LightBackground = Color(0xFFF5F7FA)
private val LightSurface = Color(0xFFFFFFFF)
private val LightElevated = Color(0xFFEDF1F6)
private val LightBorder = Color(0xFFE2E8F0)

private val DarkText = Color(0xFFF1F5F9)
private val DarkSecondaryText = Color(0xFF94A3B8)

private val LightText = Color(0xFF172033)
private val LightSecondaryText = Color(0xFF64748B)

fun workflowColorScheme(isDark: Boolean, accent: AccentPalette): ColorScheme {

    return if (isDark) {

        darkColorScheme(

            primary = accent.primary,
            onPrimary = Color.White,
            primaryContainer = accent.quaternary,
            onPrimaryContainer = Color(0xFF24113D),

            secondary = accent.secondary,
            onSecondary = Color.White,
            secondaryContainer = accent.secondary.copy(alpha = 0.18f),
            onSecondaryContainer = DarkText,

            tertiary = accent.tertiary,
            onTertiary = Color.White,
            tertiaryContainer = accent.tertiary.copy(alpha = 0.18f),
            onTertiaryContainer = DarkText,

            background = DarkBackground,
            onBackground = DarkText,

            surface = DarkSurface,
            onSurface = DarkText,

            surfaceVariant = DarkCard,
            onSurfaceVariant = DarkSecondaryText,

            outline = DarkBorder,
            outlineVariant = DarkElevated,

            error = Color(0xFFFF647C),
            onError = Color(0xFF0B0D12)
        )

    } else {

        lightColorScheme(

            primary = accent.primary,
            onPrimary = Color.White,
            primaryContainer = accent.quaternary,
            onPrimaryContainer = Color(0xFF24113D),

            secondary = accent.secondary,
            onSecondary = Color.White,
            secondaryContainer = accent.quaternary,
            onSecondaryContainer = accent.primary,

            tertiary = accent.tertiary,
            onTertiary = Color.White,
            tertiaryContainer = accent.quaternary,
            onTertiaryContainer = accent.primary,

            background = LightBackground,
            onBackground = LightText,

            surface = LightSurface,
            onSurface = LightText,

            surfaceVariant = LightElevated,
            onSurfaceVariant = LightSecondaryText,

            outline = LightBorder,
            outlineVariant = LightElevated,

            error = Color(0xFFDC2626),
            onError = Color.White
        )
    }
}