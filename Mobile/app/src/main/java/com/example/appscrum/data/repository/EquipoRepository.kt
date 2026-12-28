package com.example.appscrum.data.repository

import com.example.appscrum.core.network.RetrofitClient
import com.example.appscrum.data.local.session.SessionManager
import com.example.appscrum.data.remote.api.EquipoApi
import com.example.appscrum.data.remote.dto.team.CambioPreferencia
import com.example.appscrum.data.remote.dto.team.Dispositivo
import com.example.appscrum.data.remote.dto.team.RegistroTiempo
import com.example.appscrum.data.remote.dto.team.SprintDto
import com.google.gson.JsonParser
import retrofit2.HttpException

internal data class SprintProyecto(val proyecto: String, val sprint: SprintDto)

internal class EquipoRepository(
    private val sesion: SessionManager,
    private val auth: AuthRepository,
    private val api: EquipoApi = RetrofitClient.equipo
) {
    private suspend fun <T> solicitar(accion: suspend (String) -> T): T {
        val token = sesion.getAccessToken() ?: error("Inicia sesión para continuar.")
        return try {
            auth.executeWithRefresh(token) { accion("Bearer $it") }
        } catch (e: HttpException) {
            val detalle = runCatching {
                JsonParser.parseString(e.response()?.errorBody()?.string().orEmpty())
                    .asJsonObject.get("detail")?.takeIf { it.isJsonPrimitive }?.asString
            }.getOrNull()
            error(detalle ?: "No se pudo completar la operación (${e.code()}).")
        }
    }

    suspend fun tareas() = solicitar { api.tareas(it) }
    suspend fun activo() = solicitar {
        val respuesta = api.activo(it)
        if (!respuesta.isSuccessful) throw HttpException(respuesta)
        respuesta.body()
    }

    suspend fun sprints() = solicitar { api.proyectos(it) }.flatMap { proyecto ->
        solicitar { api.sprints(it, proyecto.id) }.map { SprintProyecto(proyecto.name, it) }
    }

    suspend fun historial(id: String) = solicitar { api.historial(it, id) }
    suspend fun iniciar(id: String) = solicitar { api.iniciar(it, id) }
    suspend fun detener(id: String) = solicitar { api.detener(it, id) }
    suspend fun guardar(id: String, minutos: Int) = solicitar { api.guardar(it, id, RegistroTiempo(minutos)) }
    suspend fun avisos() = solicitar { api.avisos(it) }
    suspend fun leer(id: String) = solicitar { api.leer(it, id) }
    suspend fun revisores(id: String) = solicitar { api.revisores(it, id) }
    suspend fun solicitarRevision(id: String, usuario: String) = solicitar { api.solicitarRevision(it, id, usuario) }
    suspend fun preferencias() = solicitar { api.preferencias(it) }
    suspend fun configurar(opciones: CambioPreferencia) = solicitar { api.configurar(it, opciones) }
    suspend fun registrar(token: String) = solicitar { api.registrar(it, Dispositivo(token)) }
    suspend fun retirar(token: String) = solicitar { api.retirar(it, Dispositivo(token)) }
}
