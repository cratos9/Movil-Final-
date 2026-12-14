package com.example.appscrum.presentation.team

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
internal fun Cronometro(inicio: String) {
    val fecha = remember(inicio) {
        val formato = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT)
        formato.timeZone = TimeZone.getTimeZone("UTC")
        runCatching { formato.parse(inicio.take(19))?.time }.getOrNull()
    } ?: return
    var segundos by remember(fecha) { mutableLongStateOf(0L) }
    LaunchedEffect(fecha) {
        while (true) {
            segundos = (System.currentTimeMillis() - fecha).coerceAtLeast(0L) / 1000
            delay(500)
        }
    }
    Text(
        String.format(Locale.ROOT, "%02d:%02d:%02d", segundos / 3600, segundos / 60 % 60, segundos % 60),
        style = MaterialTheme.typography.headlineLarge
    )
    Text("Se acumulan minutos completos.", style = MaterialTheme.typography.bodySmall)
}
