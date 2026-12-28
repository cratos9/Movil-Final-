package com.example.appscrum.presentation.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appscrum.core.notifications.Mensajeria
import com.example.appscrum.data.remote.dto.team.AvisoDto
import com.example.appscrum.data.remote.dto.team.CambioPreferencia
import com.example.appscrum.data.remote.dto.team.EntradaDto
import com.example.appscrum.data.remote.dto.team.PreferenciasDto
import com.example.appscrum.data.remote.dto.team.RevisorDto
import com.example.appscrum.data.remote.dto.team.TareaDto
import com.example.appscrum.data.repository.EquipoRepository
import com.example.appscrum.data.repository.SprintProyecto
import com.google.firebase.messaging.FirebaseMessaging
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal data class RevisionPendiente(val tareaId: String, val titulo: String, val revisores: List<RevisorDto>)

internal data class EquipoUiState(
    val tareas: List<TareaDto> = emptyList(),
    val activo: EntradaDto? = null,
    val avisos: List<AvisoDto> = emptyList(),
    val preferencias: PreferenciasDto? = null,
    val ciclos: List<SprintProyecto> = emptyList(),
    val historial: Pair<String, List<EntradaDto>>? = null,
    val ocupado: Boolean = false,
    val mensaje: String = "",
    val estadoPush: String = "Bandeja interna · Firebase sin configurar",
    val ultimoRegistro: Pair<String, Long>? = null,
    val revision: RevisionPendiente? = null,
    val confirmacion: String = ""
) {
    val pendientes get() = avisos.count { it.lectura == null }
    val variosProyectos get() = tareas.map { it.project }.distinct().size > 1
}

internal enum class EventoEquipo { INICIO, SALIR }

internal class EquipoViewModel(private val equipo: EquipoRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(EquipoUiState())
    val uiState = _uiState.asStateFlow()
    private val canal = Channel<EventoEquipo>(Channel.BUFFERED)
    val eventos = canal.receiveAsFlow()
    private var registro: Job? = null
    private var dispositivoRegistrado = false

    init { actualizar() }

    private fun ejecutar(accion: suspend () -> Unit) {
        if (_uiState.value.ocupado) return
        _uiState.update { it.copy(ocupado = true, mensaje = "", confirmacion = "") }
        viewModelScope.launch {
            try {
                accion()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val mensaje = if (e is IOException) "No hay conexión con el servidor. Verifica la dirección y actualiza."
                    else e.message ?: "No se pudo completar la operación"
                _uiState.update { it.copy(mensaje = mensaje) }
            } finally {
                _uiState.update { it.copy(ocupado = false) }
            }
        }
    }

    private suspend fun cargar() {
        val tareas = equipo.tareas()
        val activo = equipo.activo()
        val avisos = equipo.avisos()
        val preferencias = equipo.preferencias()
        val ciclos = equipo.sprints()
        _uiState.update { it.copy(tareas = tareas, activo = activo, avisos = avisos,
            preferencias = preferencias, ciclos = ciclos, historial = null) }
    }

    fun actualizar() = ejecutar {
        cargar()
        if (registro != null) registrar()
    }

    fun iniciar(id: String) = ejecutar {
        equipo.iniciar(id)
        cargar()
        canal.send(EventoEquipo.INICIO)
    }

    fun detener(id: String) = ejecutar {
        equipo.detener(id)
        cargar()
    }

    fun guardar(id: String, minutos: Int) = ejecutar {
        require(minutos in 1..1440) { "Indica entre 1 y 1440 minutos" }
        equipo.guardar(id, minutos)
        _uiState.update { it.copy(ultimoRegistro = id to ((it.ultimoRegistro?.second ?: 0L) + 1)) }
        cargar()
    }

    fun elegirRevision(tarea: TareaDto) = ejecutar {
        val revisores = equipo.revisores(tarea.id)
        _uiState.update { it.copy(revision = RevisionPendiente(tarea.id, tarea.title, revisores)) }
    }

    fun cancelarRevision() {
        if (!_uiState.value.ocupado) _uiState.update { it.copy(revision = null, mensaje = "") }
    }

    fun solicitarRevision(usuario: String) = ejecutar {
        val revision = _uiState.value.revision ?: return@ejecutar
        require(revision.revisores.any { it.id == usuario }) { "Selecciona un integrante disponible" }
        equipo.solicitarRevision(revision.tareaId, usuario)
        _uiState.update { it.copy(revision = null, confirmacion = "Revisión solicitada") }
        cargar()
    }

    fun alternarHistorial(id: String) = ejecutar {
        val entradas = if (_uiState.value.historial?.first == id) null else id to equipo.historial(id)
        _uiState.update { it.copy(historial = entradas) }
    }

    fun configurar(opciones: CambioPreferencia) = ejecutar {
        val preferencias = equipo.configurar(opciones)
        _uiState.update { it.copy(preferencias = preferencias) }
    }

    fun leer(id: String) = ejecutar {
        equipo.leer(id)
        cargar()
    }

    private suspend fun sincronizar(retirar: Boolean): Boolean = try {
        withTimeoutOrNull(if (retirar) 5000L else 8000L) {
            val token = FirebaseMessaging.getInstance().token.await()
            if (retirar) equipo.retirar(token) else equipo.registrar(token)
            true
        } ?: false
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    fun registrar() {
        if (registro?.isActive == true || dispositivoRegistrado) return
        Mensajeria.sesion = equipo
        _uiState.update { it.copy(estadoPush = "Registro de dispositivo pendiente") }
        registro = viewModelScope.launch {
            dispositivoRegistrado = sincronizar(false)
            _uiState.update {
                it.copy(estadoPush = if (dispositivoRegistrado)
                    "Dispositivo registrado"
                else "Registro pendiente. Actualiza para reintentar.")
            }
        }
    }

    fun cerrarSesion() = ejecutar {
        if (Mensajeria.sesion === equipo) Mensajeria.sesion = null
        registro?.cancelAndJoin()
        if (registro != null) sincronizar(true)
        canal.send(EventoEquipo.SALIR)
    }

    override fun onCleared() {
        if (Mensajeria.sesion === equipo) Mensajeria.sesion = null
        canal.close()
    }
}
