package com.example.appscrum.presentation.team

import com.example.appscrum.core.notifications.Mensajeria
import com.example.appscrum.data.repository.Conexion
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import com.example.appscrum.core.designsystem.theme.workflowAccent
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.TimeZone

@Composable
internal fun Panel(
    api: Conexion,
    correo: String,
    perfil: () -> Unit,
    apariencia: () -> Unit,
    salir: () -> Unit
) {
    val accent = MaterialTheme.workflowAccent
    val contexto = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var tareas by remember { mutableStateOf(emptyList<JSONObject>()) }
    var avisos by remember { mutableStateOf(emptyList<JSONObject>()) }
    var ciclos by remember { mutableStateOf(emptyList<JSONObject>()) }
    var activo by remember { mutableStateOf<JSONObject?>(null) }
    var seccion by rememberSaveable { mutableIntStateOf(0) }
    var ocupado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var preferencias by remember { mutableStateOf<JSONObject?>(null) }
    var historial by remember { mutableStateOf<Pair<String, List<JSONObject>>?>(null) }
    var estadoPush by remember { mutableStateOf("") }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) estadoPush = "Avisos del sistema desactivados"
    }
    val alcance = rememberCoroutineScope()

    suspend fun cargar(api: Conexion) {
        historial = null
        tareas = api.lista("users/me/time-entries/tasks")
        activo = api.pedir("users/me/time-entries/active").let { if (it == "null") null else JSONObject(it) }
        avisos = api.lista("notifications")
        preferencias = JSONObject(api.pedir("users/me/notification-preferences"))
        ciclos = api.lista("users/me/sprint-projects").flatMap { proyecto ->
            api.lista("projects/${proyecto.getString("id")}/sprints").map {
                it.put("project", proyecto.getString("name"))
            }
        }
    }

    fun ejecutar(accion: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        mensaje = ""
        alcance.launch {
            try {
                accion()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: java.io.IOException) {
                mensaje = "No hay conexión con el servidor. Verifica la dirección y actualiza."
            } catch (e: Exception) {
                mensaje = e.message ?: "No se pudo completar la operación"
            } finally {
                ocupado = false
            }
        }
    }

    val desplazamiento = key(seccion, api) { rememberScrollState() }
    val foco = androidx.compose.ui.platform.LocalFocusManager.current

    DisposableEffect(api) {
        Mensajeria.sesion = api
        onDispose { if (Mensajeria.sesion === api) Mensajeria.sesion = null }
    }
    LaunchedEffect(api) {
        ejecutar { cargar(api) }
        estadoPush = "Bandeja interna · Firebase sin configurar"
        if (FirebaseApp.getApps(contexto).isNotEmpty()) {
            estadoPush = "Registro de dispositivo pendiente"
            if (Build.VERSION.SDK_INT >= 33 &&
                contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) {
                permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            runCatching {
                withTimeoutOrNull(8000) {
                    val token = FirebaseMessaging.getInstance().token.await()
                    api.pedir("devices/fcm-token", "POST", JSONObject().put("token", token))
                    if (estadoPush == "Registro de dispositivo pendiente") estadoPush = "Dispositivo registrado"
                }
            }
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
                    TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), onClick = { ejecutar { cargar(api) } }, enabled = !ocupado) { Text("Actualizar") }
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
                                ejecutar {
                                    Mensajeria.sesion = null
                                    if (FirebaseApp.getApps(contexto).isNotEmpty()) {
                                        runCatching {
                                            withTimeoutOrNull(5000) {
                                                val token = FirebaseMessaging.getInstance().token.await()
                                                api.pedir("devices/fcm-token", "DELETE", JSONObject().put("token", token))
                                            }
                                        }
                                    }
                                    salir()
                                }
                            })
                        }
                    }
                }
                if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth(), color = acento, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                if (mensaje.isNotEmpty()) Text(mensaje, color = MaterialTheme.colorScheme.error)
                Text(listOf("Mis tareas", "Sprints", "Avisos")[seccion],
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(correo.trim(), color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                when (seccion) {
                    0 -> {
                        Resumen(tareas)
                        activo?.let { reloj ->
                            Tarjeta("Cronómetro activo", tareas.find {
                                it.getString("id") == reloj.getString("ticket_id")
                            }?.getString("title") ?: "Tarea asignada") {
                                Cronometro(reloj.getString("started_at"))

                                Button(colors = ButtonDefaults.buttonColors(containerColor = accent.primary), onClick = { ejecutar {
                                    api.pedir("time-entries/${reloj.getString("id")}/finish", "POST")
                                    cargar(api)
                                } }) { Text("Detener y guardar") }
                            }
                        }
                        if (tareas.isEmpty()) Text("Sin tareas activas asignadas")
                        val variosProyectos = tareas.map { it.getString("project") }.distinct().size > 1
                        tareas.forEach { tarea ->
                            val id = tarea.getString("id")
                            key(id) {
                                TarjetaTarea(
                                    tarea = tarea,
                                    variosProyectos = variosProyectos,
                                    ocupado = ocupado,
                                    puedeIniciar = activo == null,
                                    entradas = historial?.takeIf { it.first == id }?.second,
                                    iniciar = {
                                        ejecutar {
                                            api.pedir("tickets/$id/time-entries/start", "POST")
                                            cargar(api)
                                            desplazamiento.scrollTo(0)
                                        }
                                    },
                                    alternarHistorial = {
                                        ejecutar {
                                            historial = if (historial?.first == id) null
                                                else id to api.lista("tickets/$id/time-entries")
                                        }
                                    },
                                    guardar = { minutos, confirmar ->
                                        ejecutar {
                                            api.pedir("tickets/$id/time-entries", "POST",
                                                JSONObject().put("reported_minutes", minutos))
                                            confirmar()
                                            cargar(api)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    1 -> {
                        if (ciclos.isEmpty()) Text("Sin sprints en tus proyectos")
                        ciclos.forEach { ciclo ->
                            val estado = when (ciclo.getString("status")) {
                                "planned" -> "Planificado"
                                "active" -> "Activo"
                                "completed" -> "Cerrado"
                                else -> "Cancelado"
                            }
                            Tarjeta(ciclo.getString("project"), ciclo.getString("name")) {
                                Estado(estado)
                                if (!ciclo.isNull("goal")) Text(ciclo.getString("goal"))
                                val zona = remember { TimeZone.getTimeZone("America/Mexico_City") }
                                Text("Horario de Ciudad de México", style = MaterialTheme.typography.labelMedium, color = gris)
                                Text("Inicio · " + horaLocal(ciclo.getString("start_date"), zona))
                                Text("Fin · " + horaLocal(ciclo.getString("end_date"), zona))
                                val titulos = ciclo.optJSONArray("ticket_titles")
                                if (titulos != null) {
                                    HorizontalDivider()
                                    val etiqueta = if (estado == "Cerrado") "Historial de tareas" else "Tareas del sprint"
                                    Text("$etiqueta · ${titulos.length()}", color = acento, fontWeight = FontWeight.SemiBold)
                                    for (i in 0 until titulos.length()) {
                                        Text("• " + titulos.getString(i), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text(estadoPush, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodySmall)
                        preferencias?.let { opciones ->
                            Tarjeta("Preferencias", "Avisos del sistema") {
                                listOf("push_critical_bug" to "Bugs críticos",
                                    "push_code_review" to "Revisión de código").forEach { (campo, etiqueta) ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                        Text(etiqueta, Modifier.weight(1f))
                                        Switch(checked = opciones.getBoolean(campo), enabled = !ocupado,
                                            colors = SwitchDefaults.colors(checkedTrackColor = accent.primary,
                                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                                checkedBorderColor = acento),
                                            onCheckedChange = { nuevo -> ejecutar {
                                                preferencias = JSONObject(api.pedir("users/me/notification-preferences",
                                                    "PATCH", JSONObject().put(campo, nuevo)))
                                            } })
                                    }
                                }
                            }
                        }
                        if (avisos.isEmpty()) Text("Tu bandeja está vacía")
                        avisos.forEach { aviso ->
                            val nuevo = aviso.isNull("read_at")
                            Tarjeta(if (nuevo) "Nuevo" else "Leído", aviso.getString("title")) {
                                Text(aviso.getString("message"))
                                Text(horaLocal(aviso.getString("created_at")), color = gris,
                                    style = MaterialTheme.typography.bodySmall)
                                if (nuevo) TextButton(colors = ButtonDefaults.textButtonColors(contentColor = acento), onClick = { ejecutar {
                                    api.pedir("notifications/${aviso.getString("id")}/read", "PATCH")
                                    cargar(api)
                                } }) { Text("Marcar como leído") }
                            }
                        }
                    }
                }
            }
            Navegacion(seccion, avisos.count { it.isNull("read_at") }) {
                foco.clearFocus()
                seccion = it
            }
        }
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
    tarea: JSONObject,
    variosProyectos: Boolean,
    ocupado: Boolean,
    puedeIniciar: Boolean,
    entradas: List<JSONObject>?,
    iniciar: () -> Unit,
    alternarHistorial: () -> Unit,
    guardar: (Int, () -> Unit) -> Unit,
) {
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val accent = MaterialTheme.workflowAccent
    var valor by remember { mutableStateOf("") }
    val minutos = tarea.getInt("minutes")
    var expandida by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = tinta)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val estado = when (tarea.getString("status")) {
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
            Text(tarea.getString("title"), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            if (variosProyectos || !tarea.isNull("sprint")) {
                Text(tarea.getString("project") + if (tarea.isNull("sprint")) "" else " · " + tarea.getString("sprint"),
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
                        guardar(valor.toInt()) {
                            valor = ""
                            expandida = false
                            foco.clearFocus()
                        }
                    }) { Text("Guardar") }
                }
            }
            if (entradas != null) {
                if (entradas.isEmpty()) Text("Sin registros")
                entradas.forEach { entrada ->
                    HorizontalDivider()
                    val inicio = horaLocal(entrada.getString("started_at"))
                    Text("$inicio · ${detalleTiempo(entrada)}", color = acento,
                        style = MaterialTheme.typography.labelLarge)
                    if (!entrada.isNull("description")) Text(entrada.getString("description"))
                }
            }
        }
    }
}
