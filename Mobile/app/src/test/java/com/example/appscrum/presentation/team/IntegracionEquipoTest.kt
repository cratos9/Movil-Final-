package com.example.appscrum.presentation.team

import com.example.appscrum.data.remote.api.AuthApi
import com.example.appscrum.data.remote.api.EquipoApi
import com.example.appscrum.data.remote.dto.auth.UserLoginRequest
import com.example.appscrum.data.remote.dto.team.AvisoDto
import com.example.appscrum.data.remote.dto.team.CambioPreferencia
import com.example.appscrum.data.remote.dto.team.Dispositivo
import com.example.appscrum.data.remote.dto.team.EntradaDto
import com.example.appscrum.data.remote.dto.team.PreferenciasDto
import com.example.appscrum.data.remote.dto.team.RegistroTiempo
import com.example.appscrum.data.remote.dto.team.TareaDto
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class IntegracionEquipoTest {
    @Test
    fun fechaDeCierreEnMexico() {
        val hora = horaLocal("2026-12-21T00:00:00Z", TimeZone.getTimeZone("America/Mexico_City"))
        assertTrue(hora.startsWith("20 ") && hora.endsWith("18:00"))
    }

    @Test
    fun contratoDeSesionYEquipo() = runBlocking {
        val solicitudes = mutableListOf<Request>()
        val tipo = "application/json".toMediaType()
        val cliente = OkHttpClient.Builder().addInterceptor { cadena ->
            val solicitud = cadena.request()
            solicitudes.add(solicitud)
            val contenido = if (solicitud.url.encodedPath == "/api/v1/auth/login")
                """{"access_token":"prueba","refresh_token":"renovacion","expiration":3600,"user":{"id":"1","username":"dev","full_name":"Desarrollador","email":"dev@example.com"}}"""
            else when (solicitud.url.encodedPath) {
                "/api/v1/users/me/time-entries/active" -> "null"
                "/api/v1/projects/1/sprints" -> """[{"name":"Acceso","status":"active","start_date":"2026-12-13","end_date":"2026-12-20","ticket_titles":["Correo"]}]"""
                "/api/v1/users/me/notification-preferences" -> """{"push_critical_bug":false,"push_code_review":true}"""
                "/api/v1/users/me/time-entries/tasks" -> """[{"id":"1","title":"Perfil","status":"to_do","project":"Portal","sprint":null,"minutes":30}]"""
                "/api/v1/users/me/sprint-projects" -> """[{"id":"1","name":"Portal"}]"""
                "/api/v1/notifications/tickets/1/reviewers" -> """[{"id":"2","full_name":"Revisor"}]"""
                "/api/v1/notifications" -> """[{"id":"1","title":"Revisión","message":"Perfil","created_at":"2026-12-13","read_at":null}]"""
                "/api/v1/tickets/1/time-entries" -> """[{"id":"2","ticket_id":"1","started_at":"2026-12-13","ended_at":null,"reported_minutes":0}]"""
                else -> "[]"
            }
            Response.Builder().request(solicitud).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(contenido.toResponseBody(tipo)).build()
        }.build()
        val retrofit = Retrofit.Builder().client(cliente).baseUrl("http://127.0.0.1:8000/")
            .addConverterFactory(GsonConverterFactory.create()).build()
        val sesion = retrofit.create(AuthApi::class.java).login(UserLoginRequest("dev@example.com", "prueba"))
        val api = retrofit.create(EquipoApi::class.java)
        val header = "Bearer ${sesion.accessToken}"
        assertEquals(listOf("Correo"), api.sprints(header, "1").single().titulos)
        api.guardar(header, "1", RegistroTiempo(30))
        api.leer(header, "1")
        api.retirar(header, Dispositivo("dispositivo"))
        assertEquals(listOf("POST", "GET", "POST", "PATCH", "DELETE"), solicitudes.map { it.method })
        assertEquals("/api/v1/projects/1/sprints", solicitudes[1].url.encodedPath)
        assertEquals("/api/v1/tickets/1/time-entries", solicitudes[2].url.encodedPath)
        assertEquals("/api/v1/notifications/1/read", solicitudes[3].url.encodedPath)
        assertEquals("/api/v1/devices/fcm-token", solicitudes[4].url.encodedPath)
        fun cuerpo(indice: Int) = Buffer().also { solicitudes[indice].body!!.writeTo(it) }.readUtf8()
        assertEquals("""{"reported_minutes":30}""", cuerpo(2))
        assertEquals("""{"token":"dispositivo"}""", cuerpo(4))
        assertEquals(null, api.activo(header).body())
        api.iniciar(header, "1")
        api.detener(header, "2")
        assertEquals("{}", cuerpo(6))
        assertEquals("{}", cuerpo(7))
        val preferencias = PreferenciasDto(false, true)
        assertEquals(preferencias, api.configurar(header, CambioPreferencia(criticos = false)))
        assertEquals("""{"push_critical_bug":false}""", cuerpo(8))
        assertEquals(30, api.tareas(header).single().minutes)
        assertEquals("Portal", api.proyectos(header).single().name)
        assertEquals("1", api.historial(header, "1").single().ticketId)
        assertEquals(null, api.avisos(header).single().lectura)
        assertEquals(preferencias, api.preferencias(header))
        api.registrar(header, Dispositivo("dispositivo"))
        assertEquals(cuerpo(4), cuerpo(14))
        assertEquals("/api/v1/devices/fcm-token", solicitudes.last().url.encodedPath)
        assertEquals("POST", solicitudes.last().method)
        assertTrue(solicitudes.drop(1).all { it.header("Authorization") == "Bearer prueba" })
        val revisores = api.revisores(header, "1")
        assertEquals("2", revisores.single().id)
        assertEquals("Revisor", revisores.single().nombre)
        api.solicitarRevision(header, "1", revisores.single().id)
        assertEquals("POST", solicitudes.last().method)
        assertEquals("/api/v1/notifications/tickets/1/review/2", solicitudes.last().url.encodedPath)
        assertTrue(solicitudes.takeLast(2).all { it.header("Authorization") == "Bearer prueba" })
    }

    @Test
    fun resumenDeProyectosYAvisos() {
        val tarea = TareaDto("1", "Perfil", "to_do", "Portal", null, 30)
        val aviso = AvisoDto("1", "Revisión", "Perfil", "2026-12-13", null)
        val estado = EquipoUiState(
            tareas = listOf(tarea, tarea.copy(id = "2")),
            avisos = listOf(aviso, aviso.copy(id = "2", lectura = "2026-12-14"))
        )
        assertEquals(1, estado.pendientes)
        assertTrue(!estado.variosProyectos)
        assertTrue(estado.copy(tareas = estado.tareas + tarea.copy(project = "Tienda")).variosProyectos)
    }

    @Test
    fun historialConCronometroYMinutos() {
        val entrada = EntradaDto("1", "2", "2026-12-13T12:00:00Z", null, null, 0, null)
        assertEquals("En curso", detalleTiempo(entrada))
        val cerrada = entrada.copy(fin = "2026-12-13T12:00:20Z", segundos = 20)
        assertEquals("20 s", detalleTiempo(cerrada))
        assertEquals("1 h 30 min", detalleTiempo(cerrada.copy(minutos = 90)))
    }
}
