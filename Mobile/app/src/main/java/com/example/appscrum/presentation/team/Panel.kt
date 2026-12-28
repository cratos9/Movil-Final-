package com.example.appscrum.presentation.team

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.appscrum.core.designsystem.theme.workflowAccent
import com.example.appscrum.data.remote.dto.team.CambioPreferencia
import com.example.appscrum.data.remote.dto.team.EntradaDto
import com.example.appscrum.data.remote.dto.team.TareaDto
import com.example.appscrum.data.repository.EquipoRepository
import com.google.firebase.FirebaseApp
import java.util.TimeZone

@Composable
internal fun Panel(
    api: EquipoRepository,
    correo: String,
    perfil: () -> Unit,
    apariencia: () -> Unit,
    salir: () -> Unit
) {
    val modelo: EquipoViewModel = viewModel { EquipoViewModel(api) }
    val accent = MaterialTheme.workflowAccent
    val contexto = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val datos by modelo.uiState.collectAsState()
    val tareas = datos.tareas
    val ocupado = datos.ocupado
    var seccion by rememberSaveable { mutableIntStateOf(0) }
    var denegado by rememberSaveable { mutableStateOf(false) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denegado = !it
    }
    val desplazamiento = key(seccion) { rememberScrollState() }
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val cerrar by rememberUpdatedState(salir)
    val scroll by rememberUpdatedState(desplazamiento)
    LaunchedEffect(modelo) {
        modelo.eventos.collect { evento ->
            when (evento) {
                EventoEquipo.INICIO -> scroll.scrollTo(0)
                EventoEquipo.SALIR -> cerrar()
            }
        }
    }
    var solicitado by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(modelo) {
        if (FirebaseApp.getApps(contexto).isNotEmpty()) {
            if (!solicitado && Build.VERSION.SDK_INT >= 33 &&
                contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) {
                solicitado = true
                permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            modelo.registrar()
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(desplazamiento)
                .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("AppScrum", Modifier.weight(1f), color = acento, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge)
                    TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), onClick = modelo::actualizar, enabled = !ocupado) { Text("Actualizar") }
                    Box {
                        TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), onClick = { menu = true }, enabled = !ocupado) { Text("Cuenta") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Mi perfil") }, onClick = {
                                menu = false
                                perfil()
                            })
                            DropdownMenuItem(text = { Text("Apariencia") }, onClick = {
                                menu = false
                                apariencia()
                            })
                            DropdownMenuItem(text = { Text("Cerrar sesión") }, onClick = {
                                menu = false
                                modelo.cerrarSesion()
                            })
                        }
                    }
                }
                if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth(), color = acento, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                if (datos.mensaje.isNotEmpty()) Text(datos.mensaje, color = MaterialTheme.colorScheme.error)
                if (datos.confirmacion.isNotEmpty()) Text(datos.confirmacion, color = acento)
                Text(listOf("Mis tareas", "Sprints", "Avisos")[seccion],
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(correo.trim(), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                when (seccion) {
                    0 -> {
                        Resumen(tareas)
                        datos.activo?.let { reloj ->
                            Tarjeta("Cronómetro activo", tareas.find {
                                it.id == reloj.ticketId
                            }?.title ?: "Tarea asignada") {
                                Cronometro(reloj.inicio)

                                Button(colors = ButtonDefaults.buttonColors(containerColor = accent.primary),
                                    enabled = !ocupado, onClick = { modelo.detener(reloj.id) }) { Text("Detener y guardar") }
                            }
                        }
                        if (tareas.isEmpty()) Text("Sin tareas activas asignadas")
                        val variosProyectos = datos.variosProyectos
                        tareas.forEach { tarea ->
                            val id = tarea.id
                            key(id) {
                                TarjetaTarea(
                                    tarea = tarea,
                                    variosProyectos = variosProyectos,
                                    ocupado = ocupado,
                                    puedeIniciar = datos.activo == null,
                                    entradas = datos.historial?.takeIf { it.first == id }?.second,
                                    solicitarRevision = { modelo.elegirRevision(tarea) },
                                    iniciar = { modelo.iniciar(id) },
                                    alternarHistorial = { modelo.alternarHistorial(id) },
                                    registro = datos.ultimoRegistro?.takeIf { it.first == id }?.second,
                                    guardar = { modelo.guardar(id, it) }
                                )
                            }
                        }
                    }
                    1 -> {
                        if (datos.ciclos.isEmpty()) Text("Sin sprints en tus proyectos")
                        datos.ciclos.forEach { (proyecto, ciclo) ->
                            val estado = when (ciclo.status) {
                                "planned" -> "Planificado"
                                "active" -> "Activo"
                                "completed" -> "Cerrado"
                                else -> "Cancelado"
                            }
                            Tarjeta(proyecto, ciclo.name) {
                                Estado(estado)
                                ciclo.goal?.let { Text(it) }
                                val zona = remember { TimeZone.getTimeZone("America/Mexico_City") }
                                Text("Horario de Ciudad de México", style = MaterialTheme.typography.labelMedium, color = gris)
                                Text("Inicio · " + horaLocal(ciclo.inicio, zona))
                                Text("Fin · " + horaLocal(ciclo.fin, zona))
                                val titulos = ciclo.titulos
                                if (titulos != null) {
                                    HorizontalDivider()
                                    val etiqueta = if (estado == "Cerrado") "Historial de tareas" else "Tareas del sprint"
                                    Text("$etiqueta · ${titulos.size}", color = acento, fontWeight = FontWeight.SemiBold)
                                    titulos.forEach { titulo ->
                                        Text("• " + titulo, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text(if (denegado) "Avisos del sistema desactivados" else datos.estadoPush, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                        datos.preferencias?.let { opciones ->
                            Tarjeta("Preferencias", "Avisos del sistema") {
                                Preferencia("Bugs críticos", opciones.criticos, !ocupado) {
                                    modelo.configurar(CambioPreferencia(criticos = it))
                                }
                                Preferencia("Revisión de código", opciones.revisiones, !ocupado) {
                                    modelo.configurar(CambioPreferencia(revisiones = it))
                                }
                            }
                        }
                        if (datos.avisos.isEmpty()) Text("Tu bandeja está vacía")
                        datos.avisos.forEach { aviso ->
                            val nuevo = aviso.lectura == null
                            Tarjeta(if (nuevo) "Nuevo" else "Leído", aviso.title) {
                                Text(aviso.message)
                                Text(horaLocal(aviso.fecha), color = gris,
                                    style = MaterialTheme.typography.bodySmall)
                                if (nuevo) TextButton(enabled = !ocupado, colors = ButtonDefaults.textButtonColors(contentColor = acento),
                                    onClick = { modelo.leer(aviso.id) }) { Text("Marcar como leído") }
                            }
                        }
                    }
                }
            }
            Navegacion(seccion, datos.pendientes) {
                foco.clearFocus()
                seccion = it
            }
        }
    }
    datos.revision?.let {
        DialogoRevision(it, ocupado, datos.mensaje, modelo::cancelarRevision, modelo::solicitarRevision)
    }
}

@Composable
private fun Preferencia(etiqueta: String, valor: Boolean, habilitada: Boolean, cambiar: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(etiqueta, Modifier.weight(1f))
        Switch(
            checked = valor, enabled = habilitada, onCheckedChange = cambiar,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.workflowAccent.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedBorderColor = acento
            )
        )
    }
}

@Composable
private fun Tarjeta(etiqueta: String, titulo: String, contenido: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface, contentColor = tinta)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(etiqueta, color = acento, fontWeight = FontWeight.Bold)
            Text(titulo, style = MaterialTheme.typography.titleLarge)
            contenido()
        }
    }
}

@Composable
private fun TarjetaTarea(
    tarea: TareaDto,
    variosProyectos: Boolean,
    ocupado: Boolean,
    puedeIniciar: Boolean,
    entradas: List<EntradaDto>?,
    solicitarRevision: () -> Unit,
    iniciar: () -> Unit,
    alternarHistorial: () -> Unit,
    registro: Long?,
    guardar: (Int) -> Unit,
) {
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val accent = MaterialTheme.workflowAccent
    var valor by remember { mutableStateOf("") }
    val minutos = tarea.minutes
    var expandida by remember { mutableStateOf(false) }
    LaunchedEffect(registro) {
        if (registro != null && expandida) {
            valor = ""
            expandida = false
            foco.clearFocus()
        }
    }
    Card(Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = tinta)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val estado = when (tarea.status) {
                "doing" -> "En curso"
                "code_review" -> "En revisión"
                "done" -> "Terminada"
                else -> "Por hacer"
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Estado(estado)
                Spacer(Modifier.weight(1f))
                Text(duracion(minutos), fontWeight = FontWeight.Bold, color = acento)
            }
            Text(tarea.title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            if (variosProyectos || tarea.sprint != null) {
                Text(tarea.project + (tarea.sprint?.let { " · $it" } ?: ""),
                    color = gris, style = MaterialTheme.typography.bodySmall)
            }
            val abierto = entradas != null
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), onClick = { expandida = !expandida }) {
                    Text(if (expandida) "Cancelar" else "+ Tiempo")
                }
                TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), enabled = puedeIniciar && !ocupado, onClick = iniciar) { Text("Cronómetro") }
                TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), enabled = !ocupado, onClick = alternarHistorial) {
                    Text(if (abierto) "Ocultar" else "Historial")
                }
            }
            if (expandida) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(valor, { valor = it.filter(Char::isDigit).take(4) },
                        Modifier.weight(1f), label = { Text("Minutos") }, singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedLabelColor = acento, focusedBorderColor = acento, cursorColor = acento
                        ),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    Button(colors = ButtonDefaults.buttonColors(containerColor = accent.primary),
                        enabled = (valor.toIntOrNull() ?: 0) in 1..1440 && !ocupado, onClick = {
                        guardar(valor.toInt())
                    }) { Text("Guardar") }
                }
            }
            TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento),
                enabled = !ocupado, onClick = solicitarRevision) { Text("Solicitar revisión") }
            if (entradas != null) {
                if (entradas.isEmpty()) Text("Sin registros")
                entradas.forEach { entrada ->
                    HorizontalDivider()
                    val inicio = horaLocal(entrada.inicio)
                    Text("$inicio · ${detalleTiempo(entrada)}", color = acento,
                        style = MaterialTheme.typography.labelLarge)
                    entrada.description?.let { Text(it) }
                }
            }
        }
    }
}

@Composable
private fun DialogoRevision(
    revision: RevisionPendiente,
    ocupado: Boolean,
    mensaje: String,
    cancelar: () -> Unit,
    confirmar: (String) -> Unit
) {
    var seleccionado by remember(revision.tareaId) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!ocupado) cancelar() },
        title = { Text("Solicitar revisión de código") },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(revision.titulo, fontWeight = FontWeight.SemiBold)
                if (revision.revisores.isEmpty()) Text("No hay integrantes disponibles para revisar esta tarea.")
                revision.revisores.forEach { revisor ->
                    Row(Modifier.fillMaxWidth().clickable(enabled = !ocupado) { seleccionado = revisor.id },
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = seleccionado == revisor.id, enabled = !ocupado,
                            onClick = { seleccionado = revisor.id })
                        Text(revisor.nombre)
                    }
                }
                if (mensaje.isNotEmpty()) Text(mensaje, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !ocupado && seleccionado != null,
                onClick = { seleccionado?.let(confirmar) }) { Text("Solicitar") }
        },
        dismissButton = {
            TextButton(enabled = !ocupado, onClick = cancelar) { Text("Cancelar") }
        }
    )
}
