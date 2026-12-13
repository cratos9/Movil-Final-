package com.example.appscrum.presentation.team

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.appscrum.core.designsystem.theme.workflowAccent
import com.example.appscrum.data.remote.dto.team.EntradaDto
import com.example.appscrum.data.remote.dto.team.TareaDto
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal val acento: Color
    @Composable get() {
        val accent = MaterialTheme.workflowAccent
        val fondo = MaterialTheme.colorScheme.surface.luminance()
        if (fondo >= 0.3f) return accent.primary
        val contraste = (accent.tertiary.luminance() + 0.05f) / (fondo + 0.05f)
        return if (contraste >= 4.5f) accent.tertiary else accent.quaternary
    }
internal val tinta: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val gris: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

internal fun duracion(minutos: Int): String = when {
    minutos < 60 -> "$minutos min"
    minutos % 60 == 0 -> "${minutos / 60} h"
    else -> "${minutos / 60} h ${minutos % 60} min"
}

internal fun detalleTiempo(entrada: EntradaDto): String {
    if (entrada.fin == null) return "En curso"
    val segundos = entrada.segundos ?: 0
    val minutos = entrada.minutos
    return when {
        minutos > 0 -> duracion(minutos)
        segundos == 0 -> "Menos de 1 s"
        segundos < 60 -> "$segundos s"
        else -> "0 min reportados"
    }
}

internal fun horaLocal(utc: String, zona: TimeZone = TimeZone.getDefault()): String {
    val lector = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT)
    lector.timeZone = TimeZone.getTimeZone("UTC")
    val instante = runCatching { lector.parse(utc.take(19)) }.getOrNull() ?: return utc
    return SimpleDateFormat("d MMM yyyy · HH:mm", Locale.forLanguageTag("es-MX")).apply {
        timeZone = zona
    }.format(instante)
}

@Composable
internal fun Estado(texto: String) {
    val accent = MaterialTheme.workflowAccent
    val color = when (texto) {
        "En revisión" -> accent.tertiary
        "Por hacer" -> accent.secondary
        "Cerrado", "Leído" -> gris
        else -> accent.primary
    }
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = .10f)) {
        Text(texto, Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            color = tinta, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Resumen(tareas: List<TareaDto>) {
    val accent = MaterialTheme.workflowAccent
    val total = tareas.sumOf { it.minutes }
    val proyectos = tareas.map { it.project }.distinct()
    Surface(shape = RoundedCornerShape(22.dp), color = accent.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tiempo en tareas activas", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary)
            Text(duracion(total), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .18f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (proyectos.size == 1) proyectos.first() else "${proyectos.size} proyectos",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(if (tareas.size == 1) "1 tarea" else "${tareas.size} tareas",
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
internal fun Navegacion(actual: Int, pendientes: Int, elegir: (Int) -> Unit) {
    val accent = MaterialTheme.workflowAccent
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, windowInsets = WindowInsets(0)) {
        listOf("Tiempo", "Sprints", "Avisos").forEachIndexed { i, nombre ->
            NavigationBarItem(selected = actual == i, onClick = { elegir(i) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = accent.primary,
                    selectedTextColor = acento, indicatorColor = accent.quaternary,
                    unselectedIconColor = gris, unselectedTextColor = gris),
                label = { Text(nombre) },
                icon = {
                    BadgedBox(badge = {
                        if (i == 2 && pendientes > 0) {
                            Badge(containerColor = accent.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                                Text(pendientes.toString())
                            }
                        }
                    }) {
                        val color = LocalContentColor.current
                        Canvas(Modifier.size(24.dp)) {
                            val u = size.width / 24f
                            val trazo = Stroke(1.8f*u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            when (i) {
                                0 -> {
                                    drawCircle(color, 9*u, style = trazo)
                                    drawLine(color, center, Offset(12*u, 7*u), 1.8f*u, StrokeCap.Round)
                                    drawLine(color, center, Offset(15*u, 14*u), 1.8f*u, StrokeCap.Round)
                                }
                                1 -> {
                                    for (j in 0..2) {
                                        val x = (5 + j*7)*u
                                        drawLine(color, Offset(x, 5*u), Offset(x, listOf(18, 12, 15)[j]*u),
                                            4*u, StrokeCap.Round)
                                    }
                                }
                                else -> {
                                    val silueta = Path().apply {
                                        moveTo(4*u, 17*u)
                                        lineTo(6*u, 14*u)
                                        lineTo(6*u, 10*u)
                                        cubicTo(6*u, 1*u, 18*u, 1*u, 18*u, 10*u)
                                        lineTo(18*u, 14*u)
                                        lineTo(20*u, 17*u)
                                        close()
                                    }
                                    drawPath(silueta, color, style = trazo)
                                    drawLine(color, Offset(11*u, 20*u), Offset(13*u, 20*u), 2*u, StrokeCap.Round)
                                }
                            }
                        }
                    }
                })
        }
    }
}
