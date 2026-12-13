package com.example.appscrum.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.appscrum.core.designsystem.theme.AccentColor
import com.example.appscrum.core.designsystem.theme.AccentPalettes
import com.example.appscrum.core.designsystem.theme.ThemeMode

@Composable
fun ThemeSettingsScreen(viewModel: ThemeViewModel) {
    val preferences by viewModel.uiState.collectAsState()

    val isDark = when (preferences.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    val accentPalette = AccentPalettes.get(preferences.accentColor)
    val selectedAccent = accentPalette.primary

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Apariencia", style = MaterialTheme.typography.titleLarge)
            Text(text = "Selecciona cómo quieres visualizar Workflow.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ThemeMode.values().forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { viewModel.updateThemeMode(mode) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = preferences.themeMode == mode,
                        onClick = { viewModel.updateThemeMode(mode) }
                    )

                    Text(
                        text = when (mode) {
                            ThemeMode.DARK -> "Oscuro"
                            ThemeMode.LIGHT -> "Claro"
                            ThemeMode.SYSTEM -> "Sistema"
                        },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Color de acento", style = MaterialTheme.typography.titleLarge)
            Text(text = "Personaliza el color principal de tu aplicación.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AccentColor.values()
                .toList()
                .chunked(4)
                .forEach { colors ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        colors.forEach { color ->
                            AccentColorOption(
                                color = color,
                                selected = preferences.accentColor == color,
                                onClick = { viewModel.updateAccentColor(color) }
                            )
                        }
                    }
                }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Vista previa", style = MaterialTheme.typography.titleLarge)

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text = "Mi proyecto", style = MaterialTheme.typography.titleMedium)
                    Text(text = "Implementación de funcionalidades", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("Crear tarea") }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Progreso")
                        Text(text = "75%", color = selectedAccent)
                    }

                    Surface(modifier = Modifier.fillMaxWidth(), color = accentPalette.quaternary, shape = RoundedCornerShape(8.dp)) {
                        LinearProgressIndicator(
                            progress = { 0.75f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = accentPalette.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            accentPalette.primary,
                            accentPalette.secondary,
                            accentPalette.tertiary,
                            accentPalette.quaternary
                        ).forEach { color ->
                            Box(modifier = Modifier.weight(1f).height(32.dp).background(color = color, shape = RoundedCornerShape(6.dp)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccentColorOption(color: AccentColor, selected: Boolean, onClick: () -> Unit) {
    val palette = AccentPalettes.get(color)
    val label = when (color) {
        AccentColor.RED -> "Rojo"
        AccentColor.BLUE -> "Azul"
        AccentColor.CYAN -> "Cian"
        AccentColor.PURPLE -> "Morado"
        AccentColor.BROWN -> "Café"
        AccentColor.GREEN -> "Verde"
        AccentColor.ORANGE -> "Naranja"
        AccentColor.PINK -> "Rosa"
    }

    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (selected) {
                        Modifier.border(width = 3.dp, color = MaterialTheme.colorScheme.onBackground, shape = CircleShape)
                    } else {
                        Modifier
                    }
                ),
            color = palette.primary,
            shape = CircleShape
        ) {}
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}