package com.example.appscrum.data.remote.api

import com.example.appscrum.data.remote.dto.team.AvisoDto
import com.example.appscrum.data.remote.dto.team.CambioPreferencia
import com.example.appscrum.data.remote.dto.team.Dispositivo
import com.example.appscrum.data.remote.dto.team.EntradaDto
import com.example.appscrum.data.remote.dto.team.PreferenciasDto
import com.example.appscrum.data.remote.dto.team.ProyectoDto
import com.example.appscrum.data.remote.dto.team.RegistroTiempo
import com.example.appscrum.data.remote.dto.team.RevisorDto
import com.example.appscrum.data.remote.dto.team.SprintDto
import com.example.appscrum.data.remote.dto.team.TareaDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

internal interface EquipoApi {
    @GET("api/v1/users/me/time-entries/tasks")
    suspend fun tareas(@Header("Authorization") auth: String): List<TareaDto>

    @GET("api/v1/users/me/time-entries/active")
    suspend fun activo(@Header("Authorization") auth: String): Response<EntradaDto>

    @GET("api/v1/users/me/sprint-projects")
    suspend fun proyectos(@Header("Authorization") auth: String): List<ProyectoDto>

    @GET("api/v1/projects/{id}/sprints")
    suspend fun sprints(@Header("Authorization") auth: String, @Path("id") id: String): List<SprintDto>

    @GET("api/v1/tickets/{id}/time-entries")
    suspend fun historial(@Header("Authorization") auth: String, @Path("id") id: String): List<EntradaDto>

    @POST("api/v1/tickets/{id}/time-entries")
    suspend fun guardar(@Header("Authorization") auth: String, @Path("id") id: String, @Body registro: RegistroTiempo)

    @POST("api/v1/tickets/{id}/time-entries/start")
    suspend fun iniciar(@Header("Authorization") auth: String, @Path("id") id: String, @Body datos: Map<String, String> = emptyMap())

    @POST("api/v1/time-entries/{id}/finish")
    suspend fun detener(@Header("Authorization") auth: String, @Path("id") id: String, @Body datos: Map<String, String> = emptyMap())

    @GET("api/v1/notifications/tickets/{id}/reviewers")
    suspend fun revisores(@Header("Authorization") auth: String, @Path("id") id: String): List<RevisorDto>

    @POST("api/v1/notifications/tickets/{id}/review/{usuario}")
    suspend fun solicitarRevision(@Header("Authorization") auth: String, @Path("id") id: String, @Path("usuario") usuario: String)

    @GET("api/v1/notifications")
    suspend fun avisos(@Header("Authorization") auth: String): List<AvisoDto>

    @PATCH("api/v1/notifications/{id}/read")
    suspend fun leer(@Header("Authorization") auth: String, @Path("id") id: String)

    @GET("api/v1/users/me/notification-preferences")
    suspend fun preferencias(@Header("Authorization") auth: String): PreferenciasDto

    @PATCH("api/v1/users/me/notification-preferences")
    suspend fun configurar(@Header("Authorization") auth: String, @Body opciones: CambioPreferencia): PreferenciasDto

    @POST("api/v1/devices/fcm-token")
    suspend fun registrar(@Header("Authorization") auth: String, @Body dispositivo: Dispositivo)

    @HTTP(method = "DELETE", path = "api/v1/devices/fcm-token", hasBody = true)
    suspend fun retirar(@Header("Authorization") auth: String, @Body dispositivo: Dispositivo)
}
