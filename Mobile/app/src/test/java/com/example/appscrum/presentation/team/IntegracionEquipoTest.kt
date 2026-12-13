package com.example.appscrum.presentation.team

import com.example.appscrum.data.remote.api.EquipoApi
import com.example.appscrum.data.remote.api.AuthApi
import com.example.appscrum.data.remote.dto.auth.UserLoginRequest
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.TimeZone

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
            else "[]"
            Response.Builder().request(solicitud).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(contenido.toResponseBody(tipo)).build()
        }.build()
        val retrofit = Retrofit.Builder().client(cliente).baseUrl("http://127.0.0.1:8000/")
            .addConverterFactory(GsonConverterFactory.create()).build()
        val sesion = retrofit.create(AuthApi::class.java).login(UserLoginRequest("dev@example.com", "prueba"))
        val api = retrofit.create(EquipoApi::class.java)
        val header = "Bearer ${sesion.accessToken}"
        val body = "{}".toRequestBody(tipo)
        api.consultar("api/v1/projects/1/sprints", header).close()
        api.crear("api/v1/tickets/1/time-entries", header, body).close()
        api.editar("api/v1/notifications/1/read", header, body).close()
        api.retirar("api/v1/devices/fcm-token", header, body).close()
        assertEquals(listOf("POST", "GET", "POST", "PATCH", "DELETE"), solicitudes.map { it.method })
        assertEquals("/api/v1/projects/1/sprints", solicitudes[1].url.encodedPath)
        assertTrue(solicitudes.drop(1).all { it.header("Authorization") == "Bearer prueba" })
        assertTrue(solicitudes.last().body != null)
    }
}
